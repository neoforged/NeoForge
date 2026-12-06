/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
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

    /// Performs what to do when an entity attempts to go down or "sink" in a fluid.
    ///
    /// @param fluid the type of the fluid
    @SuppressWarnings("deprecation")
    default void goDownInLiquid(Fluid fluid) {
        if (fluid == Fluids.WATER) {
            self().goDownInWater();
            return;
        }
        // Apply swim speed only to swimmable fluids
        double multiplier = fluid.builtInRegistryHolder().is(FluidTags.SWIMMABLE) ? self().getAttributeValue(NeoForgeMod.SWIM_SPEED) : 1.0D;
        self().setDeltaMovement(self().getDeltaMovement().add(0.0D, (double) -0.04F * multiplier, 0.0D));
    }

    /// {@return whether the entity can breathe in the fluid}
    ///
    /// @param fluid the type of the fluid
    @SuppressWarnings("deprecation")
    default boolean canBreatheUnderFluid(Fluid fluid) {
        if (fluid == Fluids.WATER) {
            return self().canBreatheUnderwater();
        }
        return !fluid.canDrownIn(self());
    }

    /// Performs how an entity moves when within the fluid. If using custom
    /// movement logic, the method should return `true`. Otherwise, the
    /// movement logic will default to water if [FluidType#getIsWaterLike()] returns
    /// `true` or no movement if it returns `false`.
    ///
    /// @param fluid          the type of the fluid
    /// @param movementVector the velocity of how the entity wants to move
    /// @param gravity        the gravity to apply to the entity
    /// @return `true` if custom movement logic is performed, `false` otherwise
    default boolean moveInFluid(Fluid fluid, Vec3 movementVector, double gravity) {
        return fluid.move(self(), movementVector, gravity);
    }

    /// Apply the given acceleration for jumping in the given fluids.
    ///
    /// Applies the [NeoForgeMod#SWIM_SPEED] attribute if any of the given fluids are [swimmable][FluidTags#SWIMMABLE].
    ///
    /// @param fluidTypes The fluids the entity is jumping out of
    /// @param xd         The X axis acceleration to apply
    /// @param yd         The Y axis acceleration to apply
    /// @param zd         The Z axis acceleration to apply
    default void jumpInLiquid(List<Holder<Fluid>> fluidTypes, double xd, double yd, double zd) {
        double multiplier = 1;
        for (Holder<Fluid> fluid : fluidTypes) {
            if (fluid.is(FluidTags.SWIMMABLE)) {
                multiplier = self().getAttributeValue(NeoForgeMod.SWIM_SPEED);
                break;
            }
        }
        self().addDeltaMovement(xd * multiplier, yd * multiplier, zd * multiplier);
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
