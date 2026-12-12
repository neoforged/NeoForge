/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.fluid;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.TypedInstance;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public interface FluidTintSource extends BlockTintSource {
    int color(FluidState state);

    default int colorInWorld(FluidState fluidState, BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
        return this.color(fluidState);
    }

        default <TFluid extends TypedInstance<Fluid> & DataComponentGetter> int colorAsStack(TFluid stack) {
        return this.color(stack.typeHolder().value().defaultFluidState());
    }

    @Override
    default int color(BlockState state) {
        return this.color(state.getFluidState());
    }

    @Override
    default int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return this.colorInWorld(state.getFluidState(), state, level, pos);
    }
}
