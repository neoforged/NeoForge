/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;

final class PotionFluid extends BaseFlowingFluid {
    PotionFluid(Properties properties) {
        super(properties, PotionFluidSetup.BLOCK);
    }

    @Override
    public void onPlace(LevelAccessor level, BlockPos pos, FluidState fluidState, FluidStack stack) {
        if (level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity) {
            blockEntity.setPotionContents(stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY));
        }
    }

    @Override
    public FluidStack getFluidStackFromLevel(BlockGetter level, BlockPos pos, FluidState fluidState) {
        if (!(level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity)) {
            return FluidStack.EMPTY;
        }

        var stack = new FluidStack(PotionFluidSetup.FLUID, FluidInstance.BUCKET_VOLUME);
        stack.set(DataComponents.POTION_CONTENTS, blockEntity.getPotionContents());
        return stack;
    }

    @Override
    public FluidStack getFluidStackFromItemStack(ItemStack stack) {
        var fluid = super.getFluidStackFromItemStack(stack);
        fluid.copyFrom(DataComponents.POTION_CONTENTS, stack);
        return fluid;
    }

    @Override
    protected void entityInside(Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier) {
        if (level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity) {
            blockEntity.applyTo(entity);
        }
    }

    @Override
    protected void spreadTo(LevelAccessor level, BlockPos pos, BlockState blockState, Direction direction, FluidState fluidState) {
        super.spreadTo(level, pos, blockState, direction, fluidState);

        if (level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity) {
            var sourcePos = pos.relative(direction.getOpposite());

            if (level.getBlockEntity(sourcePos) instanceof PotionLiquidBlockEntity sourceBlockEntity) {
                blockEntity.setPotionContents(sourceBlockEntity.getPotionContents());
            }
        }
    }

    @Override
    public ItemStack getBucket(FluidStack stack) {
        var bucket = super.getBucket(stack);
        bucket.copyFrom(DataComponents.POTION_CONTENTS, stack);
        return bucket;
    }

    @Override
    public ItemStack getBucket(BlockGetter level, BlockPos pos, FluidState fluidState) {
        if (!(level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity)) {
            return ItemStack.EMPTY;
        }

        var stack = new ItemStack(PotionFluidSetup.BUCKET.value());
        stack.set(DataComponents.POTION_CONTENTS, blockEntity.getPotionContents());
        return stack;
    }

    @Override
    public Component getDescription(FluidStack stack) {
        var potion = stack.get(DataComponents.POTION_CONTENTS);

        if (potion == null) {
            return super.getDescription(stack);
        }

        return potion.getName(".effect.");
    }
}
