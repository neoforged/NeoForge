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
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.client.ClientGameTestContext;

/**
 * Smoke tests for the client game test runner: the block roundtrip only uses server-side helper
 * functionality, so it passes both in the server game test run and, when
 * {@code neoforge.clientGametest} is set, in the client game test run against the integrated world.
 * The context test is client-only and exercises the server-thread to render-thread hop.
 */
@ForEachTest(groups = ClientGametestTests.GROUP)
public final class ClientGametestTests {
    public static final String GROUP = "client_gametest";

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Verifies game tests execute on the client against the integrated world")
    static void runnerSmoke(final DynamicTest test) {
        test.onGameTest(ClientGametestTests::verifyBlockRoundtrip);
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies the client game test context hops between the server and render thread")
    static void clientContextSmoke(final DynamicTest test) {
        test.onGameTest(helper -> {
            // The player joined the integrated world during bootstrap; waitFor evaluates the
            // condition on the render thread, so the hop itself is the assertion.
            ClientGameTestContext.waitFor(() -> Minecraft.getInstance().player != null, 100);
            ClientGameTestContext.runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
            helper.succeed();
        });
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies waiting for a screen to open on the client")
    static void waitForScreenTest(final DynamicTest test) {
        test.onGameTest(helper -> {
            Screen screen = blankScreen();
            ClientGameTestContext.setScreen(screen);
            ClientGameTestContext.waitForScreen(screen.getClass());
            ClientGameTestContext.setScreen(null);
            helper.succeed();
        });
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies simulated input moves the player and toggles modifier state")
    static void inputSimulationTest(final DynamicTest test) {
        test.onGameTest(helper -> {
            ClientGameTestContext.waitFor(() -> Minecraft.getInstance().player != null, 100);
            double startZ = ClientGameTestContext.computeOnClient(() -> Minecraft.getInstance().player.position().z());
            // Holding W walks the player; the movement only reacts on client ticks, so wait for the
            // world to advance before measuring. The spawn facing is not fixed, so measure the
            // displacement along z rather than a direction.
            ClientGameTestContext.getInput().holdKey(InputConstants.KEY_W);
            ClientGameTestContext.waitTicks(20);
            double endZ = ClientGameTestContext.computeOnClient(() -> Minecraft.getInstance().player.position().z());
            ClientGameTestContext.getInput().releaseKey(InputConstants.KEY_W);
            if (Math.abs(endZ - startZ) < 0.5) {
                throw new AssertionError("Player did not walk while W was held: z stayed at %f".formatted(endZ));
            }
            // Modifier state: vanilla asks the keyboard state directly, so the synthetic hold has to
            // show up there too.
            ClientGameTestContext.getInput().holdShift();
            ClientGameTestContext.waitFor(() -> Minecraft.getInstance().hasShiftDown(), 100);
            ClientGameTestContext.getInput().releaseShift();
            ClientGameTestContext.waitFor(() -> !Minecraft.getInstance().hasShiftDown(), 100);
            helper.succeed();
        });
    }

    @GameTest(clientOnly = true)
    @EmptyTemplate
    @TestHolder(description = "Verifies screenshot capture and template comparison")
    static void screenshotTest(final DynamicTest test) {
        test.onGameTest(helper -> {
            Screen screen = blankScreen();
            ClientGameTestContext.setScreen(screen);
            ClientGameTestContext.waitForScreen(screen.getClass());
            // Let the screen actually render for a few frames first: capturing immediately can race
            // with the frame queue and grab the world behind the not-yet-drawn screen.
            ClientGameTestContext.waitTicks(2);
            // On the first run the current frame is saved as the baseline; later runs compare against it.
            ClientGameTestContext.assertScreenshotEquals("templates/gui_screen.png");
            ClientGameTestContext.setScreen(null);
            helper.succeed();
        });
    }

    /**
     * A screen that renders nothing but the vanilla screen background: identical on every driver
     * within the comparison tolerance, so its screenshot is a stable baseline.
     */
    private static Screen blankScreen() {
        return new Screen(Component.translatable("menu.game")) {
            @Override
            public void extractRenderState(GuiGraphicsExtractor graphics) {
            }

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