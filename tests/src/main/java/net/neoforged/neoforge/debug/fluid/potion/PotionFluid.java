/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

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
    public FluidResource getFluidTypeFromLevel(BlockGetter level, BlockPos pos, FluidState fluidState) {
        if (!(level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity)) {
            return FluidResource.EMPTY;
        }

        return FluidResource.of(PotionFluidSetup.FLUID, DataComponentPatch.builder()
                .set(DataComponents.POTION_CONTENTS, blockEntity.getPotionContents())
                .build());
    }

    @Override
    public FluidStack getFluidStackFromItemStack(ItemStack stack) {
        FluidStack fluid = super.getFluidStackFromItemStack(stack);
        fluid.copyFrom(DataComponents.POTION_CONTENTS, stack);
        return fluid;
    }

    @Override
    protected void spreadTo(LevelAccessor level, BlockPos pos, BlockState blockState, Direction direction, FluidState fluidState) {
        super.spreadTo(level, pos, blockState, direction, fluidState);

        if (level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity) {
            BlockPos sourcePos = pos.relative(direction.getOpposite());

            if (level.getBlockEntity(sourcePos) instanceof PotionLiquidBlockEntity sourceBlockEntity) {
                blockEntity.setPotionContents(sourceBlockEntity.getPotionContents());
            }
        }
    }

    @Override
    public ItemStack getBucket(FluidStack stack) {
        ItemStack bucket = super.getBucket(stack);
        bucket.copyFrom(DataComponents.POTION_CONTENTS, stack);
        return bucket;
    }

    @Override
    public ItemStack getBucket(BlockGetter level, BlockPos pos, FluidState fluidState) {
        if (!(level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = new ItemStack(PotionFluidSetup.BUCKET.value());
        stack.set(DataComponents.POTION_CONTENTS, blockEntity.getPotionContents());
        return stack;
    }

    @Override
    public Component getDescription(FluidStack stack) {
        var potion = stack.get(DataComponents.POTION_CONTENTS);

        if (potion == null) {
            return super.getDescription(stack);
        }

        return potion.getName(stack.getDescriptionId() + ".effect.");
    }
}
