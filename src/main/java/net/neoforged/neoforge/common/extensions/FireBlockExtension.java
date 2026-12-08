/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;

public interface FireBlockExtension {
    /// Level and side-sensitive overload of [FireBlock#canBurn(BlockState)]
    ///
    /// @param level The current level
    /// @param pos   Block position
    /// @param face  The side the fire is coming from
    /// @return True if the face can catch fire.
    default boolean canCatchFire(BlockGetter level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFlammable(level, pos, face);
    }
}
