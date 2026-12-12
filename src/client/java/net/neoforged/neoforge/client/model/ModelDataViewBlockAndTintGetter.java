/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.model.data.ModelData;
import org.jspecify.annotations.Nullable;

/// [BlockAndTintGetter] implementation providing access to the [BlockState] and [ModelData] of a single block position.
public interface ModelDataViewBlockAndTintGetter extends BlockAndTintGetter {
    BlockPos blockPos();

    BlockState blockState();

    ModelData modelData();

    @Override
    default BlockState getBlockState(BlockPos pos) {
        if (pos.equals(blockPos())) {
            return blockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    default FluidState getFluidState(BlockPos pos) {
        if (pos.equals(blockPos())) {
            return blockState().getFluidState();
        }
        return Fluids.EMPTY.defaultFluidState();
    }

    @Override
    default ModelData getModelData(BlockPos pos) {
        if (pos.equals(blockPos())) {
            return modelData();
        }
        return ModelData.EMPTY;
    }

    @Override
    default @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    default CardinalLighting cardinalLighting() {
        return CardinalLighting.DEFAULT;
    }

    @Override
    default LevelLightEngine getLightEngine() {
        return LevelLightEngine.EMPTY;
    }

    @Override
    default int getBlockTint(BlockPos pos, ColorResolver color) {
        return -1;
    }

    @Override
    default int getHeight() {
        return 1;
    }

    @Override
    default int getMinY() {
        return blockPos().getY();
    }
}
