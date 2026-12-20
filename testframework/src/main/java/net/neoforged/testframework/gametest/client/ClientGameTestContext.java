/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client;

import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.joml.Vector2i;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.client.ClientGameTestHooks;
import net.neoforged.testframework.gametest.client.screenshot.ClientScreenshot;
import net.neoforged.testframework.gametest.client.screenshot.ScreenshotComparisonOptions;
import net.neoforged.testframework.gametest.client.screenshot.ScreenshotOptions;

/**
 * Client-side assertion surface for game tests: hops between the server thread, where game test
 * logic runs, and the render thread, where client state (screens, rendering, input) lives.
 * <p>
 * Use it from game tests marked with {@link net.neoforged.testframework.gametest.GameTest#clientOnly()};
 * those only run in a client game test run against the integrated world.
 */
public final class ClientGameTestContext {
    /**
     * How long waits wait by default, in ticks: 10 seconds.
     */
    public static final int DEFAULT_TIMEOUT_TICKS = 10 * 20;

    /**
     * Simulated client input for tests: synthetic key and mouse events dispatched through the same
     * handlers real input uses.
     */
    public static TestInput getInput() {
        return INPUT;
    }

    private static final TestInput INPUT = new TestInputImpl();

    private ClientGameTestContext() {
    }

    /**
     * Runs the given runnable on the render thread, blocking the calling thread until it completed.
     */
    public static void runOnClient(Runnable runnable) {
        ClientGameTestHooks.runOnClient(runnable);
    }

    /**
     * Runs the given callable on the render thread and blocks the calling thread until it returned.
     */
    public static <T> T computeOnClient(Callable<T> action) {
        return ClientGameTestHooks.computeOnClient(action);
    }

    /**
     * Waits until the condition holds - checked on the render thread - or fails after the default timeout.
     */
    public static void waitFor(BooleanSupplier condition) {
        waitFor(condition, DEFAULT_TIMEOUT_TICKS);
    }

    /**
     * Waits until the condition holds - checked on the render thread - or fails after the timeout.
     *
     * @param timeoutTicks how many game ticks (at 20 ticks per second) to wait for the condition
     */
    public static void waitFor(BooleanSupplier condition, int timeoutTicks) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(50L * timeoutTicks);
        while (true) {
            if (computeOnClient(condition::getAsBoolean)) {
                return;
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("Condition was not met within " + timeoutTicks + " ticks");
            }
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for the condition", e);
            }
        }
    }

    /**
     * Waits until the given screen is shown, or - when {@code screenClass} is null - until no screen is shown.
     * Fails after the default timeout.
     */
    public static void waitForScreen(@Nullable Class<? extends Screen> screenClass) {
        waitFor(() -> screenClass == null
            ? Minecraft.getInstance().gui.screen() == null
            : screenClass.isInstance(Minecraft.getInstance().gui.screen()));
    }

    /**
     * Shows the given screen on the client, or closes the current one when {@code screen} is null.
     */
    public static void setScreen(@Nullable Screen screen) {
        runOnClient(() -> Minecraft.getInstance().gui.setScreen(screen));
    }

    /**
     * Waits until the integrated world has advanced by the given number of game ticks.
     */
    public static void waitTicks(int ticks) {
        long start = computeOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                throw new IllegalStateException("No world is loaded, cannot wait for ticks");
            }
            return minecraft.level.getGameTime();
        });
        waitFor(() -> Minecraft.getInstance().level.getGameTime() >= start + ticks, ticks + DEFAULT_TIMEOUT_TICKS);
    }

    /**
     * Waits until the chunk at the given position is fully downloaded from the integrated server
     * and loaded client-side.
     */
    public static void waitForChunksDownloaded(ChunkPos pos) {
        waitFor(() -> Minecraft.getInstance().level.getChunkSource().getChunk(pos.x(), pos.z(), ChunkStatus.FULL, false) != null);
    }

    /**
     * Takes a screenshot of the current client frame and saves it in the game's screenshot
     * directory, returning its path.
     */
    public static Path takeScreenshot(String name) {
        return ClientScreenshot.takeScreenshot(ScreenshotOptions.of(name));
    }

    /**
     * Takes a screenshot of the current client frame and compares it against the template image
     * resolved from the mod's resources; fails the test when they do not match within the
     * comparison's tolerance. When the template does not exist yet, the current frame is saved
     * as the baseline.
     */
    public static void assertScreenshotEquals(String templateResource) {
        ClientScreenshot.assertScreenshotEquals(ScreenshotComparisonOptions.of(templateResource));
    }

    /**
     * Takes a screenshot of the current client frame and searches it for the template image;
     * fails the test when the template is not contained in it, and returns the match position
     * when it is.
     */
    public static Vector2i assertScreenshotContains(String templateResource) {
        return ClientScreenshot.assertScreenshotContains(ScreenshotComparisonOptions.of(templateResource));
    }

    /**
     * Applies the deterministic game options client game tests rely on: no tutorial step, no clouds,
     * no anisotropy, no chunk fade-in, no accessibility onboarding, reduced render distance and
     * no music. Called automatically before each client game test by the runner; call it again
     * to re-apply the settings in the middle of a test.
     */
    @ApiStatus.Internal
    public static void restoreDefaultGameOptions() {
        runOnClient(() -> net.neoforged.neoforge.gametest.client.ClientGameTestOptions.apply(Minecraft.getInstance()));
    }
}
