/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.client.ClientGameTestHelper;
import net.neoforged.testframework.gametest.client.screenshot.ScreenshotComparison;
import net.neoforged.testframework.gametest.client.screenshot.ScreenshotComparisonOptions;

/// Smoke tests for the client game test runner: the block roundtrip only uses server-side helper
/// functionality, so it passes both in the server game test run and, when
/// {@code neoforge.clientGametest} is set, in the client game test run against the integrated world.
/// The remaining tests are client-only and exercise the server-thread to render-thread hop and the client-side assertion surface.
@ForEachTest(groups = ClientGametestTests.GROUP)
public final class ClientGametestTests {
    public static final String GROUP = "client_gametest";

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Verifies game tests execute on the client against the integrated world")
    static void runnerSmoke(final ExtendedGameTestHelper helper) {
        verifyBlockRoundtrip(helper);
    }

    @GameTest(timeoutTicks = 300, side = { Dist.CLIENT })
    @EmptyTemplate
    @TestHolder(description = "Verifies the client game test helper hops between the server and render thread")
    static void clientHelperSmoke(final ClientGameTestHelper helper) {
        // The player joined the integrated world during bootstrap; waitFor evaluates the
        // condition on the render thread, so the hop itself is the assertion.
        helper.waitFor(() -> Minecraft.getInstance().player != null, 100);
        helper.runOnClient(() -> Minecraft.getInstance().gui.setScreen(null));
        helper.succeed();
    }

    @GameTest(timeoutTicks = 300, side = { Dist.CLIENT })
    @EmptyTemplate
    @TestHolder(description = "Verifies waiting for a screen to open on the client")
    static void waitForScreenTest(final ClientGameTestHelper helper) {
        Screen screen = blankScreen();
        try (var screenHandle = helper.setAndWaitFor(screen)) {
            helper.assertTrue(
                    Minecraft.getInstance().gui.screen() == screen,
                    "The screen did not stay open while it was waited for");
        }
        helper.succeed();
    }

    @GameTest(timeoutTicks = 300, side = { Dist.CLIENT })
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

    @GameTest(timeoutTicks = 1200, side = { Dist.CLIENT })
    @EmptyTemplate
    @TestHolder(description = "Verifies screenshot capture and template comparison")
    static void screenshotTest(final ClientGameTestHelper helper) {
        Screen screen = blankScreen();
        try (var screenHandle = helper.setAndWaitFor(screen)) {
            // Let the screen actually render for a few frames first: capturing immediately can race
            // with the frame queue and grab the world behind the not-yet-drawn screen.
            helper.waitTicks(2);
            // On the first run the current frame is saved as the baseline; later runs compare
            // against it.
            helper.assertScreenshotEquals("templates/gui_screen.png");
        }
        helper.succeed();
    }

    @GameTest(side = { Dist.CLIENT })
    @EmptyTemplate
    @TestHolder(description = "Verifies screenshot comparison treats the alpha channel as significant")
    static void alphaComparisonTest(final ClientGameTestHelper helper) {
        // Two 2x2 images with identical red, green and blue, differing only in alpha: one fully
        // opaque, one translucent. Captures are always opaque - vanilla forces alpha 255 when
        // reading the framebuffer back - so a template carrying transparency must never silently
        // match one; every comparison mode has to treat these images as different.
        try (NativeImage opaque = new NativeImage(2, 2, true);
                NativeImage translucent = new NativeImage(2, 2, true)) {
            for (int i = 0; i < 4; i++) {
                opaque.setPixel(i % 2, i / 2, 0xFF7F3F1F);
                translucent.setPixel(i % 2, i / 2, 0x807F3F1F);
            }

            helper.assertTrue(ScreenshotComparison.findExact(opaque, translucent) == null,
                    "Exact matching ignored the alpha difference");
            helper.assertTrue(ScreenshotComparison.findExactGrayscale(opaque, translucent) == null,
                    "Grayscale exact matching ignored the alpha difference");
            helper.assertTrue(ScreenshotComparison.findMeanSquaredDifference(opaque, translucent, 0.01) == null,
                    "Mean squared difference matching ignored the alpha difference");
            helper.assertTrue(ScreenshotComparison.findMeanSquaredDifferenceGrayscale(opaque, translucent, 0.01) == null,
                    "Grayscale mean squared difference matching ignored the alpha difference");
            helper.assertTrue(ScreenshotComparison.meanSquaredDifference(opaque, translucent) > 0,
                    "The reported mean squared difference ignored the alpha difference");
            // Control: identical images still match, so the checks above are not vacuous.
            helper.assertNotNull(ScreenshotComparison.findMeanSquaredDifference(opaque, opaque, 0.01),
                    "Identical images did not match");
        }
        helper.succeed();
    }

    @GameTest(timeoutTicks = 1200, side = { Dist.CLIENT })
    @EmptyTemplate
    @TestHolder(description = "Verifies a screenshot of the 3D world environment captures deterministically")
    static void worldScreenshotTest(final ClientGameTestHelper helper) {
        helper.waitFor(() -> Minecraft.getInstance().player != null, 100);
        // Pin the clock to the noon marker: sky light shading is driven by the world clock's
        // day curve, and noon sits on the flat top of that curve, so the shading stays
        // identical for the whole run - and between runs - no matter when the test happens to
        // execute. The test world has no mobs and clear weather, so nothing else shades the
        // frame differently either.
        helper.setTime(6000);
        // Face south and look straight ahead: the runner teleports the player but leaves the
        // facing free, so the test fixes it to make the captured frame reproducible.
        helper.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.player.setYRot(0f);
            minecraft.player.setXRot(0f);
        });
        // A two-high dirt wall two blocks ahead: building it mid-test exercises the capture
        // settle against a world change - light update and section recompile - instead of
        // only pre-loaded terrain.
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                helper.setBlock(origin.offset(dx, dy, 2), Blocks.DIRT.defaultBlockState());
            }
        }
        // Earlier tests can leave entity entities in the world: mock players from earlier
        // test connections render as third-person sprites with nametags, floating in view,
        // and they move between runs. The scene this test verifies contains no entities,
        // so clear everything but the capturing player before capturing.
        helper.runOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            var entities = new ArrayList<Entity>();
            minecraft.level.entitiesForRendering().forEach(entities::add);
            entities.forEach(entity -> {
                if (entity != minecraft.player) {
                    entity.discard();
                }
            });
        });
        // Let the client see the wall and render a few frames before capturing.
        helper.waitTicks(2);
        // Compare only the world band: the HUD corners (debug text, toasts, advancement icons)
        // and the hotbar carry environment-dependent content that is not what this test
        // verifies. The band is derived from the live window size, so it follows the environment
        // the same way the baseline capture does.
        int[] size = helper.computeOnClient(() -> new int[] {
                Minecraft.getInstance().getWindow().getWidth(),
                Minecraft.getInstance().getWindow().getHeight() });
        helper.assertScreenshotEquals(ScreenshotComparisonOptions.of("templates/world_screen.png")
                .withRegion(0, (int) (size[1] * 0.32), size[0], (int) (size[1] * 0.56)));
        helper.succeed();
    }

    @GameTest(timeoutTicks = 300, side = { Dist.CLIENT })
    @EmptyTemplate
    @TestHolder(description = "Verifies a pause attempt is vetoed while a client game test run is in progress")
    static void pauseVetoTest(final ClientGameTestHelper helper) {
        Screen screenUnderTest = blankScreen();
        // A pause attempt - e.g. a stray Escape mid-test - must not swap the screen under test
        // for the pause menu nor stall the integrated server's game clock: pauseGame fires
        // ClientPauseRequestEvent, which the runner cancels for the duration of the run.
        try (var screenHandle = helper.setAndWaitFor(screenUnderTest)) {
            Boolean[] outcome = helper.computeOnClient(() -> {
                Minecraft minecraft = Minecraft.getInstance();
                minecraft.pauseGame(false);
                return new Boolean[] { minecraft.isPaused(), minecraft.gui.screen() == screenUnderTest };
            });
            helper.assertTrue(!outcome[0], "The pause attempt was not vetoed; the game is paused during a test run");
            helper.assertTrue(outcome[1], "The screen under test was replaced by the pause menu");
        }
        helper.succeed();
    }

    /// A screen that renders nothing but the vanilla screen background: identical on every driver
    /// within the comparison tolerance, so its screenshot is a stable baseline.
    private static Screen blankScreen() {
        return new Screen(Component.translatable("menu.game")) {
            @Override
            public void extractRenderState(GuiGraphicsExtractor graphics) {}

            @Override
            public void extractBackground(GuiGraphicsExtractor graphics) {
                // Opaque background: hide the world behind the screen so the captured frame
                // depends only on the screen itself, not on wandering entities or weather.
                // A solid fill, not a gradient: interpolated gradients round differently on
                // every graphics backend and even across runner GPUs, which makes the
                // screenshot baseline non-deterministic between drivers and machines.
                graphics.fill(0, 0, this.width, this.height, 0xFF000000 | 0x101420);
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
