/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.client.gametest.ClientGameTestHooks;
import net.neoforged.neoforge.client.gametest.ClientGameTestOptions;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.client.screenshot.ClientScreenshot;
import net.neoforged.testframework.gametest.client.screenshot.ScreenshotComparisonOptions;
import net.neoforged.testframework.gametest.client.screenshot.ScreenshotOptions;
import org.jetbrains.annotations.ApiStatus;
import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;

/// Game test helper for client game tests: extends the extended helper with the client-side
/// assertion surface, so a client test takes the helper like any other game test and can use its
/// sequences - client input steps are available through {@link ClientGameTestSequence}.
///
/// Use it from game tests whose {@link net.neoforged.testframework.gametest.GameTest#side()} is
/// {@link net.neoforged.api.distmarker.Dist#CLIENT}; those only run in a client game test run against
/// the integrated world. Client state (screens,
/// rendering, input) lives on the render thread, while game test logic runs on the server thread:
/// every client access is hopped to the render thread, and the integrated server keeps ticking on
/// its own thread, so blocking the test thread does not freeze client rendering.
public class ClientGameTestHelper extends ExtendedGameTestHelper {
    private final TestInput input = new TestInputImpl();

    public ClientGameTestHelper(GameTestInfo testInfo) {
        super(testInfo);
    }

    /// Simulated client input for tests: synthetic key and mouse events dispatched through the same
    /// handlers real input uses.
    public TestInput getInput() {
        return input;
    }

    /// Runs the given runnable on the render thread, blocking the calling thread until it completed.
    public void runOnClient(Runnable runnable) {
        ClientGameTestHooks.runOnClient(runnable);
    }

    /// Runs the given callable on the render thread and blocks the calling thread until it returned.
    public <T> T computeOnClient(Callable<T> action) {
        return ClientGameTestHooks.computeOnClient(action);
    }

    /// Waits until the condition holds - checked on the render thread - or fails after the default timeout.
    public void waitFor(BooleanSupplier condition) {
        ClientGameTestHooks.waitFor(condition);
    }

    /// Waits until the condition holds - checked on the render thread - or fails after the timeout.
    ///
    /// @param timeoutTicks how many game ticks (at 20 ticks per second) to wait for the condition
    public void waitFor(BooleanSupplier condition, int timeoutTicks) {
        ClientGameTestHooks.waitFor(condition, timeoutTicks);
    }

    /// Waits until the given screen is shown, or - when {@code screenClass} is null - until no screen is shown.
    /// Fails after the default timeout.
    public void waitForScreen(@Nullable Class<? extends Screen> screenClass) {
        waitFor(() -> screenClass == null
                ? Minecraft.getInstance().gui.screen() == null
                : screenClass.isInstance(Minecraft.getInstance().gui.screen()));
    }

    /// Shows the given screen on the client, or closes the current one when {@code screen} is null.
    public void setScreen(@Nullable Screen screen) {
        runOnClient(() -> Minecraft.getInstance().gui.setScreen(screen));
    }

    /// Shows the given screen and waits until it is on screen. The returned handle closes the
    /// screen again - also when the body fails, because try-with-resources closes on every exit
    /// path. A screen left open routes keyboard input into it instead of the game, silently
    /// swallowing the next test's simulated keys.
    public ScreenHandle setAndWaitFor(Screen screen) {
        setScreen(screen);
        try {
            waitForScreen(screen.getClass());
        } catch (RuntimeException | Error e) {
            runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
            throw e;
        }
        return new ScreenHandle(() -> runOnClient(() -> Minecraft.getInstance().gui.setScreen(null)));
    }

    /// Handle for a screen opened by {@link #setAndWaitFor(Screen)}: closing it closes the screen.
    /// Deliberately free of checked exceptions so try-with-resources needs no catch at the call
    /// site.
    public static final class ScreenHandle implements AutoCloseable {
        private final Runnable onClose;

        private ScreenHandle(Runnable onClose) {
            this.onClose = onClose;
        }

        @Override
        public void close() {
            onClose.run();
        }
    }

    /// Waits until the integrated world has advanced by the given number of game ticks.
    public void waitTicks(int ticks) {
        ClientGameTestHooks.waitTicks(ticks);
    }

    /// Waits until the chunk at the given position is fully downloaded from the integrated server
    /// and loaded client-side.
    public void waitForChunksDownloaded(ChunkPos pos) {
        waitFor(() -> Minecraft.getInstance().level.getChunkSource().getChunk(pos.x(), pos.z(), ChunkStatus.FULL, false) != null);
    }

    /// Discards every entity in the client's level except the capturing player, so a scene
    /// screenshot reflects only static content. Mock players or entities left over from
    /// earlier tests render as sprites with nametags and move between runs, which can break
    /// screenshot comparisons. Call this before building or spawning the subjects of a
    /// screenshot test; the capturing player is never removed.
    public void clearEntitiesExceptPlayer() {
        runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            var entities = new ArrayList<Entity>();
            minecraft.level.entitiesForRendering().forEach(entities::add);
            entities.forEach(entity -> {
                if (entity != minecraft.player) {
                    entity.discard();
                }
            });
        });
    }

    /// Takes a screenshot of the current client frame and saves it in the game's screenshot
    /// directory, returning its path.
    public Path takeScreenshot(String name) {
        return ClientScreenshot.takeScreenshot(ScreenshotOptions.of(name));
    }

    /// Takes a screenshot with the given options, including the toast capture control; see
    /// {@link ScreenshotOptions}.
    public Path takeScreenshot(ScreenshotOptions options) {
        return ClientScreenshot.takeScreenshot(options);
    }

    /// Takes a screenshot of the current client frame and compares it against the template image
    /// resolved from the mod's resources; fails the test when they do not match within the
    /// comparison's tolerance. When the template does not exist yet, the current frame is saved
    /// as the baseline.
    public void assertScreenshotEquals(String templateResource) {
        ClientScreenshot.assertScreenshotEquals(ScreenshotComparisonOptions.of(templateResource));
    }

    /// Asserts against a template with the given comparison options, including the toast capture
    /// control; see {@link ScreenshotComparisonOptions}.
    public void assertScreenshotEquals(ScreenshotComparisonOptions options) {
        ClientScreenshot.assertScreenshotEquals(options);
    }

    /// Takes a screenshot of the current client frame and searches it for the template image;
    /// fails the test when the template is not contained in it, and returns the match position
    /// when it is.
    public Vector2i assertScreenshotContains(String templateResource) {
        return ClientScreenshot.assertScreenshotContains(ScreenshotComparisonOptions.of(templateResource));
    }

    /// Searches the current frame for a template with the given comparison options, including the
    /// toast capture control; see {@link ScreenshotComparisonOptions}.
    public Vector2i assertScreenshotContains(ScreenshotComparisonOptions options) {
        return ClientScreenshot.assertScreenshotContains(options);
    }

    /// Applies the deterministic game options client game tests rely on: no tutorial step, no clouds,
    /// no anisotropy, no chunk fade-in, no accessibility onboarding, reduced render distance and
    /// no music. Called automatically before each client game test by the runner; call it again
    /// to re-apply the settings in the middle of a test.
    @ApiStatus.Internal
    public void restoreDefaultGameOptions() {
        runOnClient(() -> ClientGameTestOptions.apply(Minecraft.getInstance()));
    }

    @Override
    public ClientGameTestSequence startSequence() {
        final var sq = new ClientGameTestSequence(this);
        testInfo.sequences.add(sq);
        return sq;
    }
}
