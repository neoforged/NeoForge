/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

public interface IBucketPickupExtension {
    private BucketPickup self() {
        return (BucketPickup) this;
    }

    /**
     * State sensitive variant of {@link BucketPickup#getPickupSound()}.
     *
     * Override to change the pickup sound based on the {@link BlockState} of the object being picked up.
     *
     * @param state State
     *
     * @return Sound event for pickup sound or empty if there isn't a pickup sound.
     */
    default Optional<SoundEvent> getPickupSound(BlockState state) {
        return self().getPickupSound();
    }

    default FluidStack pickupFluid(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos, BlockState blockState) {
        // instance checks here rather than patching in overloads
        // logic pulled from `pickupBlock` overloads
        if (this instanceof SimpleWaterloggedBlock) {
            // barrier blocks only allow taking the fluid for creative players
            var pickupAllowed = true;

            if (blockState.getBlock() instanceof BarrierBlock) {
                pickupAllowed = user instanceof Player player && player.isCreative();
            }

            if (pickupAllowed && blockState.getValue(BlockStateProperties.WATERLOGGED)) {
                level.setBlockAndUpdate(pos, blockState.setValue(BlockStateProperties.WATERLOGGED, false));

                if (!blockState.canSurvive(level, pos)) {
                    level.destroyBlock(pos, true);
                }

                return new FluidStack(Fluids.WATER, FluidInstance.BUCKET_VOLUME);
            }
        } else if (this instanceof BubbleColumnBlock) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
            return new FluidStack(Fluids.WATER, FluidInstance.BUCKET_VOLUME);
        } else if (this instanceof LiquidBlock liquid) {
            if (blockState.getValue(LiquidBlock.LEVEL) == 0) {
                var fluid = liquid.fluid.getFluidStackFromLevel(level, pos, blockState.getFluidState());

                if (!fluid.isEmpty()) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
                    return fluid;
                }
            }
        } /* else if(this instanceof PowderSnowBlock) {
             level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
          
             if(!level.isClientSide()) {
                 level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(blockState));
             }
          
             return new ItemStack(Items.POWDER_SNOW_BUCKET);
          }*/
        else {
            return blockState.getFluidState().getFluidStackFromLevel(level, pos);
        }

        return FluidStack.EMPTY;
    }
}
