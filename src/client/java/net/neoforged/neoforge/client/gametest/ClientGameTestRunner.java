/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.gametest;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.Collection;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.client.event.ClientPauseChangeEvent;
import net.neoforged.neoforge.client.event.ClientPauseRequestEvent;
import net.neoforged.neoforge.client.event.ClientResourceLoadFinishedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameTestRulesSetupEvent;
import net.neoforged.neoforge.gametest.GameTestRules;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/// Runs game tests on the client, against the integrated server's world, when
/// {@value #CLIENT_GAME_TEST_PROPERTY} is set to {@code true}.
///
/// Mirrors the lifecycle of {@link net.minecraft.gametest.framework.GameTestServer}, but instead of
/// creating a dedicated headless world, it waits until a singleplayer world with a joined player is
/// loaded, spawns the test structures in that world, and exits the JVM with the number of failed
/// required tests once all tests are done - the same exit code contract as the game test server.
@ApiStatus.Internal
public final class ClientGameTestRunner {
    /// System property that enables running game tests on the client. Set by the
    /// {@code gameTestClient} run configurations, or manually via {@code -Dneoforge.clientGametest=true}.
    public static final String CLIENT_GAME_TEST_PROPERTY = "neoforge.clientGametest";

    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean started;
    private static boolean worldRequested;
    // Written on the server thread when the tests start, polled on the render thread.
    private static volatile @Nullable MultipleTestTracker tracker;
    // Set once finish() starts tearing the run down.
    private static volatile boolean finished;
    // When world creation was requested, for the stuck-creation check below.
    private static volatile long worldRequestNanos;
    // Hard bound on the whole run: a hung wait would otherwise burn the CI job for hours.
    private static final long OVERALL_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(30);
    // Grace period for world creation before declaring it failed.
    private static final long WORLD_CREATION_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(5);

    private ClientGameTestRunner() {}

    /// @return whether client game tests should run in this JVM
    public static boolean isEnabled() {
        return Boolean.getBoolean(CLIENT_GAME_TEST_PROPERTY);
    }

    /// Registers the tick listener that drives the runner. Called from the client mod constructor.
    public static void initClient() {
        if (!isEnabled()) {
            return;
        }
        // Vanilla shows the accessibility onboarding (narrator selection) screen on the first start
        // of a game directory, and pauses singleplayer when the window loses focus. Both would stall
        // an automated run, so disable them once resources are ready.
        NeoForge.EVENT_BUS.addListener(ClientResourceLoadFinishedEvent.class, event -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.options.pauseOnLostFocus = false;
            ClientGameTestOptions.apply(minecraft);
            // From here on the run is automated: keep vanilla UI heuristics from closing screens.
            ClientGameTestHooks.setClientGameTestRunning(true);
        });
        // A pause would stall the integrated server's game clock and swap the screen under test
        // for the pause menu. Veto every pause attempt for the whole run, including the world
        // load before the first test starts: vanilla routes the Escape hotkey and lost-focus
        // pauses through pauseGame, which fires ClientPauseRequestEvent, and screen-derived
        // pauses through the pause derivation at the tail of the tick, which fires
        // ClientPauseChangeEvent.Pre.
        NeoForge.EVENT_BUS.addListener(ClientPauseRequestEvent.class, event -> {
            if (ClientGameTestHooks.isClientGameTestRunning()) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientPauseChangeEvent.Pre.class, event -> {
            if (ClientGameTestHooks.isClientGameTestRunning() && event.isPaused()) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientGameTestRunner::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(ClientGameTestRunner::onClientTickPost);
        // Hard bound on the whole run: a hung wait (a world creation that falls back to a menu,
        // a render-thread hop that never completes, a tracker that never finishes) would
        // otherwise burn the CI job for hours. Daemon thread: it never holds the JVM open.
        Thread watchdog = new Thread(ClientGameTestRunner::overallWatchdog, "ClientGameTestWatchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        // The integrated server saves the world on the unpause->pause transition tick; clearing
        // a pause screen (e.g. a stray Escape press) before the server tick keeps an automated
        // run from triggering a mid-test save. Only ever clear the pause menu itself: a test
        // that opened its own screen must survive a pause flag flicker.
        if (worldRequested && minecraft.isPaused() && minecraft.gui.screen() instanceof PauseScreen) {
            minecraft.gui.setScreen(null);
        }
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (tracker != null) {
            if (tracker.isDone()) {
                finish();
            }
            return;
        }
        if (worldRequested) {
            if (minecraft.isPaused() && minecraft.gui.screen() instanceof PauseScreen) {
                // Never sit on the pause screen during an automated run.
                minecraft.gui.setScreen(null);
                return;
            }
            // Wait for the created world to load fully with a joined player: test registration
            // happens during level load, and structures are anchored around the player.
            if (minecraft.level != null && minecraft.player != null && !minecraft.isPaused()) {
                IntegratedServer server = minecraft.getSingleplayerServer();
                // startTests is only queued once: the tracker becomes visible on the render thread
                // only after the server thread finished starting, and re-queueing in between would
                // run the whole test suite several times in parallel.
                if (server != null && !started) {
                    started = true;
                    // Level#getBlockEntity only answers on the world's own thread, and the test
                    // framework creates its test instance blocks through it; run the start-up
                    // where the vanilla game test server runs it. A rejection means the server is
                    // already shutting down: the run can never start.
                    try {
                        server.executeIfPossible(() -> startTests(minecraft, server));
                    } catch (RejectedExecutionException e) {
                        LOGGER.error("Client game test server rejected the test start-up; the run cannot continue.", e);
                        System.exit(-1);
                    }
                }
            } else if (minecraft.level == null
                    && (minecraft.gui.screen() instanceof TitleScreen || minecraft.gui.screen() instanceof SelectWorldScreen)
                    && System.nanoTime() - worldRequestNanos > WORLD_CREATION_TIMEOUT_NANOS) {
                        // createFreshLevel fell back to a menu instead of loading a world.
                        LOGGER.error("Client game test world creation failed; no world to run tests against.");
                        System.exit(-1);
                    } else
                if (minecraft.level == null && minecraft.gui.screen() == null) {
                    // createFreshLevel failed to load the world and dropped back to no screen.
                    LOGGER.error("Client game test world creation failed; no world to run tests against.");
                    System.exit(-1);
                }
            return;
        }
        // No world yet: create a singleplayer world through the same flow the select world screen uses.
        if (minecraft.gui.screen() instanceof TitleScreen) {
            worldRequested = true;
            worldRequestNanos = System.nanoTime();
            bootstrapWorld(minecraft);
        }
    }

    private static void bootstrapWorld(Minecraft minecraft) {
        // Mirror the vanilla game test server: superflat all dimensions, creative, debug world.
        LevelSettings settings = new LevelSettings("Client GameTest", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
        String levelId;
        try {
            levelId = FileUtil.findAvailableName(minecraft.getLevelSource().getBaseDir(), "Client GameTest", "");
        } catch (IOException e) {
            LOGGER.error("Failed to allocate a level id for the client game test world", e);
            System.exit(-1);
            return;
        }
        minecraft.createWorldOpenFlows().createFreshLevel(levelId, settings, SelectWorldScreen.TEST_OPTIONS, WorldPresets::createTestWorldDimensions, null);
    }

    private static void startTests(Minecraft minecraft, MinecraftServer server) {
        try {
            Collection<Holder.Reference<GameTestInstance>> tests = minecraft.level.registryAccess().lookupOrThrow(Registries.TEST_INSTANCE)
                    .listElements()
                    .filter(holder -> !holder.value().manualOnly())
                    .toList();
            if (tests.isEmpty()) {
                LOGGER.error("No game tests are registered, refusing to run client game tests against an empty registry.");
                System.exit(-1);
            }
            Collection<GameTestBatch> batches = GameTestBatchFactory.divideIntoBatches(tests, GameTestBatchFactory.DIRECT, server);
            // The integrated world is a normal world: apply the same deterministic rules the game test
            // server uses, so tests see identical world conditions on client and server runs.
            GameTestRules.apply(server.getGameRules());
            ModLoader.postEvent(new GameTestRulesSetupEvent(server.getGameRules(), server, true));
            // Vanilla's game test server anchors the structure grid far from the world origin and
            // respawns the player there; tests such as the boat dispenser test assert distance from
            // the origin and can never pass with the grid at the default spawn. Anchor at a fixed
            // far position and move the player to it so client runs see the same world conditions
            // as server runs.
            BlockPos anchor = new BlockPos(1024, 4, 1024);
            if (minecraft.player != null) {
                minecraft.player.teleportTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5);
            }
            GameTestRunner runner = GameTestRunner.Builder.fromBatches(batches, server)
                    .newStructureSpawner(new StructureGridSpawner(dimension -> anchor, 8, false))
                    .build();
            tracker = new MultipleTestTracker(runner.getTestInfos());
            LOGGER.info("{} game tests are now running on the client at {}!", tracker.getTotalCount(), anchor.toShortString());
            runner.start();
        } catch (Throwable t) {
            // An exception here would kill the server thread and stall the run silently.
            LOGGER.error("Failed to start client game tests", t);
            System.exit(-1);
        }
    }

    /// @return whether client game tests are currently running
    public static boolean isActive() {
        return tracker != null && !finished;
    }

    /// Hard bound on the whole run: after the timeout, log where the run is stuck and pull the
    /// plug. Anything that hangs - a world creation that falls back to a menu, a render-thread
    /// hop that never completes, a tracker that never finishes - ends the job with a diagnosable
    /// failure instead of burning CI for hours.
    private static void overallWatchdog() {
        try {
            TimeUnit.MILLISECONDS.sleep(TimeUnit.NANOSECONDS.toMillis(OVERALL_TIMEOUT_NANOS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        if (finished) {
            return; // Normal exit already in progress.
        }
        LOGGER.error("Client game test run did not finish within {} minutes; forcing exit.", TimeUnit.NANOSECONDS.toMinutes(OVERALL_TIMEOUT_NANOS));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            LOGGER.error("Stuck at: level={}, screen={}, worldRequested={}, started={}, trackerDone={}",
                    minecraft.level != null, minecraft.gui.screen(), worldRequested, started,
                    tracker != null && tracker.isDone());
        }
        System.exit(-1);
    }

    private static void finish() {
        finished = true;
        // Forget held keys so a test that left one down cannot leak into a later run.
        ClientGameTestHooks.clearTestKeys();
        var failedRequired = tracker.getFailedRequired();
        LOGGER.error("{} game tests finished on the client, {} required and {} optional test(s) failed.",
                tracker.getTotalCount(), failedRequired.size(), tracker.getFailedOptionalCount());
        boolean github = System.getenv("GITHUB_ACTIONS") != null;
        for (GameTestInfo info : failedRequired) {
            String id = info.id().toString();
            // The test framework wraps test exceptions in a RuntimeException whose own message
            // carries nothing about the cause, so log the whole chain: without it a failing
            // client test reports a wrapper message and no stack at all.
            Throwable error = info.getError();
            String reason = error.getMessage().replace('\n', ' ');
            LOGGER.error("Client game test {} failed: {}", id, reason, error);
            if (github) {
                // Mirror the GitHub annotations the game test server emits, so client test failures
                // show up in the workflow log even though this process exits before the summary dumper runs.
                System.out.printf("::error title=Client game test %s::%s%n", id, reason);
            }
        }
        System.exit(failedRequired.size());
    }
}
