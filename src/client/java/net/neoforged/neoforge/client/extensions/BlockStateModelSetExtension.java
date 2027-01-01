/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public interface BlockStateModelSetExtension {
    /// {@return the level-aware particle material of the blockstate's model}
    default Material.Baked getParticleMaterial(BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
        return self().get(blockState).particleMaterial(level, pos, blockState);
    }

    private BlockStateModelSet self() {
        return (BlockStateModelSet) this;
    }
}
