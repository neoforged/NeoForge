/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import com.mojang.logging.LogUtils;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public interface IBucketPickupExtension {
    @ApiStatus.Internal
    Logger LOGGER = LogUtils.getLogger();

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

    /// Picks up the fluid at the given position and returns the resultant [FluidStack]
    ///
    /// Default implementation runs through [BucketPickup#pickupBlock(LivingEntity, LevelAccessor, BlockPos, BlockState)] but overriders
    /// should ideally try to pick up the fluid directly rather than relying on bucket->fluid conversions
    ///
    /// @param user       Entity picking up the fluid, or null
    /// @param level      Level containing the fluid to be picked up
    /// @param pos        Position the fluid exists at
    /// @param blockState The fluids block state
    /// @return The picked up [FluidStack] or [FluidStack#EMPTY] if pickup was unsuccessful
    default FluidStack pickupFluid(@Nullable LivingEntity user, Level level, BlockPos pos, BlockState blockState) {
        ItemStack bucket = self().pickupBlock(user, level, pos, blockState);

        if (bucket.isEmpty()) {
            return FluidStack.EMPTY;
        }

        // let mods handle conversion directly via capabilities
        FluidStack fluid = FluidUtil.getFirstStackContained(bucket);

        // no fluid returned, but we got a bucket
        // let the fluid handle the conversion
        if (fluid.isEmpty()) {
            if (bucket.getItem() instanceof BucketItem item) {
                fluid = item.getContent().getFluidStackFromItemStack(bucket);
            } else {
                // Not a bucket, abort
                // Be loud since we are going to void the stack
                LOGGER.warn("Picked up stack is not a bucket. Fluid {} at {} in {} picked up as {}.", fluid.typeHolder().key(), pos, level.dimension().identifier(), blockState.typeHolder().key());
                return FluidStack.EMPTY;
            }
        }

        return fluid;
    }
}
