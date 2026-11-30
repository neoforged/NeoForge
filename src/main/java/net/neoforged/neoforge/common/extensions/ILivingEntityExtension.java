/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

public interface ILivingEntityExtension extends IEntityExtension {
    default LivingEntity self() {
        return (LivingEntity) this;
    }

    @Override
    default boolean canSwimInFluidType(Fluid fluid) {
        if (fluid == Fluids.WATER) {
            return !self().isSensitiveToWater();
        }
        return IEntityExtension.super.canSwimInFluidType(fluid);
    }

    /**
     * Performs what to do when an entity attempts to go up or "jump" in a fluid.
     *
     * @param fluid the type of the fluid
     */
    default void jumpInFluid(Fluid fluid) {
        // Apply swim speed only to WATER fluid types
        double multiplier = fluid == Fluids.WATER ? self().getAttributeValue(NeoForgeMod.SWIM_SPEED) : 1.0D;
        self().setDeltaMovement(self().getDeltaMovement().add(0.0D, (double) 0.04F * multiplier, 0.0D));
    }

    /**
     * Performs what to do when an entity attempts to go down or "sink" in a fluid.
     *
     * @param fluid the type of the fluid
     */
    default void sinkInFluid(Fluid fluid) {
        // Apply swim speed only to WATER fluid types
        double multiplier = fluid == Fluids.WATER ? self().getAttributeValue(NeoForgeMod.SWIM_SPEED) : 1.0D;
        self().setDeltaMovement(self().getDeltaMovement().add(0.0D, (double) -0.04F * multiplier, 0.0D));
    }

    /// Returns whether the entity can drown in the fluid.
    ///
    /// @param fluid the type of the fluid
    /// @return `true` if the entity can drown in the fluid, `false` otherwise
    default boolean canDrownInFluid(Fluid fluid) {
        if (fluid == Fluids.WATER) {
            return !self().canBreatheUnderwater();
        }
        return fluid.canDrownIn(self());
    }

    /// Performs how an entity moves when within the fluid. If using custom
    /// movement logic, the method should return `true`. Otherwise, the
    /// movement logic will default to water if [FluidType#getIsWaterLike()] returns
    /// `true` or no movement if it returns `false`.
    ///
    /// @param fluid           the type of the fluid
    /// @param movementVector the velocity of how the entity wants to move
    /// @param gravity        the gravity to apply to the entity
    /// @return `true` if custom movement logic is performed, `false` otherwise
    default boolean moveInFluid(Fluid fluid, Vec3 movementVector, double gravity) {
        return fluid.move(self(), movementVector, gravity);
    }

    /**
     * Executes in {@link LivingEntity#hurt(DamageSource, float)} after all damage and
     * effects have applied. Overriding this method is preferred over overriding the
     * hurt method in custom entities where special behavior is desired after vanilla
     * logic.
     *
     * @param damageContainer The aggregated damage details preceding this hook, which
     *                        includes changes made to the damage sequence by events.
     */
    default void onDamageTaken(DamageContainer damageContainer) {}
}
