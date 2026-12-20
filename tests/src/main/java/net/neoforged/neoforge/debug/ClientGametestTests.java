/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;

/**
 * Smoke tests for the client game test runner: they only use server-side helper functionality, so
 * they pass both in the server game test run and, when {@code neoforge.clientGametest} is set, in
 * the client game test run against the integrated world.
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

    private static void verifyBlockRoundtrip(ExtendedGameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        helper.startSequence()
            .thenExecute(() -> helper.setBlock(pos, Blocks.DIRT.defaultBlockState()))
            .thenExecute(() -> helper.assertBlockPresent(Blocks.DIRT, pos))
            .thenSucceed();
    }
}