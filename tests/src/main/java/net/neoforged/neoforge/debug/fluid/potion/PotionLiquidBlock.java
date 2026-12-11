/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

final class PotionLiquidBlock extends LiquidBlock implements EntityBlock {
    PotionLiquidBlock(Properties properties) {
        super(PotionFluidSetup.FLUID.value(), properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState blockState) {
        return new PotionLiquidBlockEntity(pos, blockState);
    }

    @Override
    public ItemStack pickupBlock(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos, BlockState state) {
        return super.pickupBlock(user, level, pos, state);
    }

    @Override
    public FluidStack pickupFluid(@Nullable LivingEntity user, Level level, BlockPos pos, BlockState blockState) {
        if (blockState.getValue(LEVEL) != 0 || !(level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity)) {
            return FluidStack.EMPTY;
        }

        FluidStack stack = new FluidStack(PotionFluidSetup.FLUID, FluidInstance.BUCKET_VOLUME);
        stack.set(DataComponents.POTION_CONTENTS, blockEntity.getPotionContents());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        return stack;
    }
}
