/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.client.ClientGameTestHelper;

/**
 * Smoke tests for the client game test runner: the block roundtrip only uses server-side helper
 * functionality, so it passes both in the server game test run and, when
 * {@code neoforge.clientGametest} is set, in the client game test run against the integrated world.
 * The remaining tests are client-only and exercise the server-thread to render-thread hop and the client-side assertion surface.
 */
@ForEachTest(groups = ClientGametestTests.GROUP)
public final class ClientGametestTests {
    public static final String GROUP = "client_gametest";

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Verifies game tests execute on the client against the integrated world")
    static void runnerSmoke(final ExtendedGameTestHelper helper) {
        verifyBlockRoundtrip(helper);
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies the client game test helper hops between the server and render thread")
    static void clientHelperSmoke(final ClientGameTestHelper helper) {
        // The player joined the integrated world during bootstrap; waitFor evaluates the
        // condition on the render thread, so the hop itself is the assertion.
        helper.waitFor(() -> Minecraft.getInstance().player != null, 100);
        helper.runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
        helper.succeed();
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies waiting for a screen to open on the client")
    static void waitForScreenTest(final ClientGameTestHelper helper) {
        Screen screen = blankScreen();
        helper.setScreen(screen);
        try {
            helper.waitForScreen(screen.getClass());
        } finally {
            // A failing wait must not leak the screen into the next test: vanilla routes keyboard
            // input to the open screen, so a leaked screen silently swallows the next test's
            // simulated keys.
            helper.runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
        }
        helper.succeed();
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies simulated input moves the player and toggles modifier state")
    static void inputSimulationTest(final ClientGameTestHelper helper) {
        helper.waitFor(() -> Minecraft.getInstance().player != null, 100);
        // Fix the facing to south so walking displacement shows up along z; the spawn facing is
        // not fixed, so an east/west spawn would walk along x and leave z untouched.
        helper.runOnClient(() -> Minecraft.getInstance().player.setYRot(0f));
        double startZ = helper.computeOnClient(() -> Minecraft.getInstance().player.position().z());
        // Holding W walks the player; the movement only reacts on client ticks, so wait for the
        // world to advance before measuring.
        helper.getInput().holdKey(InputConstants.KEY_W);
        // 60 ticks, not 20: the walk has to outlast transient client tick stalls (GC pauses,
        // display-server jitter), while a broken input simulation never walks at all.
        helper.waitTicks(60);
        double endZ = helper.computeOnClient(() -> Minecraft.getInstance().player.position().z());
        helper.getInput().releaseKey(InputConstants.KEY_W);
        if (Math.abs(endZ - startZ) < 0.5) {
            throw new AssertionError("Player did not walk while W was held: z stayed at %f".formatted(endZ));
        }
        // Modifier state: vanilla asks the keyboard state directly, so the synthetic hold has to
        // show up there too.
        helper.getInput().holdShift();
        helper.waitFor(() -> Minecraft.getInstance().hasShiftDown(), 100);
        helper.getInput().releaseShift();
        helper.waitFor(() -> !Minecraft.getInstance().hasShiftDown(), 100);
        helper.succeed();
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies screenshot capture and template comparison")
    static void screenshotTest(final ClientGameTestHelper helper) {
        Screen screen = blankScreen();
        helper.setScreen(screen);
        try {
            helper.waitForScreen(screen.getClass());
            // Let the screen actually render for a few frames first: capturing immediately can race
            // with the frame queue and grab the world behind the not-yet-drawn screen.
            helper.waitTicks(2);
            // On the first run the current frame is saved as the baseline; later runs compare
            // against it.
            helper.assertScreenshotEquals("templates/gui_screen.png");
        } finally {
            // A failing capture must not leak the screen into the next test: vanilla routes
            // keyboard input to the open screen, so a leaked screen silently swallows the next
            // test's simulated keys.
            helper.runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
        }
        helper.succeed();
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies a pause attempt is vetoed while a client game test run is in progress")
    static void pauseVetoTest(final ClientGameTestHelper helper) {
        Screen screenUnderTest = blankScreen();
        helper.setScreen(screenUnderTest);
        // A pause attempt - e.g. a stray Escape mid-test - must not swap the screen under test
        // for the pause menu nor stall the integrated server's game clock: pauseGame fires
        // ClientPauseChangeEvent.Pre, which the runner cancels for the duration of the run.
        Boolean[] outcome = helper.computeOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.pauseGame(false);
            return new Boolean[] { minecraft.isPaused(), minecraft.gui.screen() == screenUnderTest };
        });
        try {
            helper.assertTrue(!outcome[0], "The pause attempt was not vetoed; the game is paused during a test run");
            helper.assertTrue(outcome[1], "The screen under test was replaced by the pause menu");
        } finally {
            // Close the screen under test: leaking it would route the next test's keyboard input
            // into it instead of the game.
            helper.runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
        }
        helper.succeed();
    }

    /**
     * A screen that renders nothing but the vanilla screen background: identical on every driver
     * within the comparison tolerance, so its screenshot is a stable baseline.
     */
    private static Screen blankScreen() {
        return new Screen(Component.translatable("menu.game")) {
            @Override
            public void extractRenderState(GuiGraphicsExtractor graphics) {}

            @Override
            public void extractBackground(GuiGraphicsExtractor graphics) {
                // Opaque background: hide the world behind the screen so the captured frame
                // depends only on the screen itself, not on wandering entities or weather.
                graphics.fillGradient(0, 0, this.width, this.height, 0xFF000000 | 0x101420, 0xFF000000 | 0x1E2A47);
            }
        };
    }

    private static void verifyBlockRoundtrip(ExtendedGameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(pos, Blocks.DIRT.defaultBlockState()))
                .thenExecute(() -> helper.assertBlockPresent(Blocks.DIRT, pos))
                .thenSucceed();
    }
}
