/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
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

    private static void verifyBlockRoundtrip(ExtendedGameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        helper.startSequence()
            .thenExecute(() -> helper.setBlock(pos, Blocks.DIRT.defaultBlockState()))
            .thenExecute(() -> helper.assertBlockPresent(Blocks.DIRT, pos))
            .thenSucceed();
    }
}