/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CauldronBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.ExtendedFluidProperties;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

public interface FluidPropertiesExtension {
    /// Sets the identifier representing the name of the fluid.
    ///
    /// @param descriptionId the identifier representing the name of the fluid
    /// @return the property holder instance
    default Fluid.Properties descriptionId(String descriptionId) {
        getExtendedProperties().descriptionId(descriptionId);
        return self();
    }

    /// Sets whether the fluid can push an entity.
    ///
    /// @param canPushEntity if the fluid can push an entity
    /// @return the property holder instance
    default Fluid.Properties canPushEntity(boolean canPushEntity) {
        getExtendedProperties().canPushEntity(canPushEntity);
        return self();
    }

    /// Sets whether the fluid can drown something.
    ///
    /// @param canDrown if the fluid can drown something
    /// @return the property holder instance
    default Fluid.Properties canDrown(boolean canDrown) {
        getExtendedProperties().canDrown(canDrown);
        return self();
    }

    /// Sets whether the fluid can extinguish.
    ///
    /// @param canExtinguish if the fluid can extinguish
    /// @return the property holder instance
    default Fluid.Properties canExtinguish(boolean canExtinguish) {
        getExtendedProperties().canExtinguish(canExtinguish);
        return self();
    }

    /// Sets whether the fluid supports boating.
    ///
    /// @param supportsBoating if the fluid supports boating
    /// @return the property holder instance
    default Fluid.Properties supportsBoating(boolean supportsBoating) {
        getExtendedProperties().supportsBoating(supportsBoating);
        return self();
    }

    /// Sets the movement multiplier for items in this fluid.
    ///
    /// @param multiplier The movement multiplier
    /// @return the property holder instance
    default Fluid.Properties itemMovementMultiplier(double multiplier) {
        getExtendedProperties().itemMovementMultiplier(multiplier);
        return self();
    }

    /// Sets the path type of this fluid.
    ///
    /// @param pathType the path type of this fluid
    /// @return the property holder instance
    default Fluid.Properties pathType(@Nullable PathType pathType) {
        getExtendedProperties().pathType(pathType);
        return self();
    }

    /// Sets the path type of the adjacent fluid. Path types with a negative
    /// malus are not traversable. Pathfinding will favor paths consisting of
    /// a lower malus.
    ///
    /// @param adjacentPathType the path type of this fluid
    /// @return the property holder instance
    default Fluid.Properties adjacentPathType(@Nullable PathType adjacentPathType) {
        getExtendedProperties().adjacentPathType(adjacentPathType);
        return self();
    }

    /// Sets whether the fluid can hydrate.
    ///
    /// Hydration is an arbitrary word which depends on the implementation.
    ///
    /// @param canHydrate if the fluid can hydrate
    /// @return the property holder instance
    default Fluid.Properties canHydrate(boolean canHydrate) {
        getExtendedProperties().canHydrate(canHydrate);
        return self();
    }

    /// Sets the light level emitted by the fluid.
    ///
    /// @param lightLevel the light level emitted by the fluid
    /// @return the property holder instance
    /// @throws IllegalArgumentException if light level is not between [0,15]
    default Fluid.Properties lightLevel(int lightLevel) {
        getExtendedProperties().lightLevel(lightLevel);
        return self();
    }

    /// Sets the density of the fluid.
    ///
    /// @param density the density of the fluid
    /// @return the property holder instance
    default Fluid.Properties density(int density) {
        getExtendedProperties().density(density);
        return self();
    }

    /// Sets the temperature of the fluid.
    ///
    /// @param temperature the temperature of the fluid
    /// @return the property holder instance
    default Fluid.Properties temperature(int temperature) {
        getExtendedProperties().temperature(temperature);
        return self();
    }

    /// Sets the viscosity, or thickness, of the fluid.
    ///
    /// @param viscosity the viscosity of the fluid
    /// @return the property holder instance
    /// @throws IllegalArgumentException if viscosity is negative
    default Fluid.Properties viscosity(int viscosity) {
        getExtendedProperties().viscosity(viscosity);
        return self();
    }

    /// Sets the rarity of the fluid.
    ///
    /// @param rarity the rarity of the fluid
    /// @return the property holder instance
    default Fluid.Properties rarity(Rarity rarity) {
        getExtendedProperties().rarity(rarity);
        return self();
    }

    /// Allows this fluid to drip from Pointed Dripstone stalactites and fill cauldrons below.
    ///
    /// @param chance       The chance that the cauldron below will be filled every time the Pointed Dripstone is randomly ticked
    /// @param dripParticle The particle that spawns randomly from the tip of the Pointed Dripstone when this fluid is above it
    /// @param cauldron     The block the Pointed Dripstone should replace an empty cauldron with when it successfully tries to fill the cauldron
    /// @param fillSound    The sound that plays when the Pointed Dripstone successfully tries to fill an empty cauldron. If null, no sound will play. Note that if your block class does not extend [CauldronBlock], this sound will not play regardless.
    /// @return the property holder instance
    default Fluid.Properties dripstoneTransfer(double chance, ParticleOptions dripParticle, Block cauldron, @Nullable SoundEvent fillSound) {
        getExtendedProperties().dripstoneTransfer(dripParticle, cauldron, fillSound);
        return self().dripstoneTransferProbability(chance);
    }

    /// Sets a sound to play when a certain action is performed.
    ///
    /// @param action the action being performed
    /// @param sound  the sound to play when performing the action
    /// @return the property holder instance
    default Fluid.Properties sound(SoundAction action, Holder<SoundEvent> sound) {
        return sound(action, sound.value());
    }

    /// Sets a sound to play when a certain action is performed.
    ///
    /// @param action the action being performed
    /// @param sound  the sound to play when performing the action
    /// @return the property holder instance
    default Fluid.Properties sound(SoundAction action, SoundEvent sound) {
        getExtendedProperties().sound(action, sound);
        return self();
    }

    @ApiStatus.Internal
    default Fluid.Properties applyExtendedEmptyProperties() {
        return descriptionId("block.minecraft.air")
                .canPushEntity(false)
                .canDrown(false)
                .pathType(null)
                .adjacentPathType(null)
                .density(0)
                .temperature(0)
                .viscosity(0);
    }

    @ApiStatus.Internal
    default Fluid.Properties applyExtendedWaterProperties() {
        return descriptionId("block.minecraft.water")
                .canExtinguish(true)
                .supportsBoating(true)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH)
                .canHydrate(true)
                .dripstoneTransfer(
                        PointedDripstoneBlock.MINIMUM_TRANSFER_PROBABILITY_PER_RANDOM_TICK,
                        ParticleTypes.DRIPPING_DRIPSTONE_WATER,
                        Blocks.WATER_CAULDRON,
                        SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON);
    }

    @ApiStatus.Internal
    default Fluid.Properties applyExtendedLavaProperties() {
        return descriptionId("block.minecraft.lava")
                .canDrown(false)
                .pathType(PathType.LAVA)
                .adjacentPathType(null)
                .itemMovementMultiplier(.95)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
                .lightLevel(15)
                .density(3000)
                .viscosity(6000)
                .temperature(1300)
                .dripstoneTransfer(
                        PointedDripstoneBlock.MINIMUM_TRANSFER_PROBABILITY_PER_RANDOM_TICK / 3F,
                        ParticleTypes.DRIPPING_DRIPSTONE_LAVA,
                        Blocks.LAVA_CAULDRON,
                        SoundEvents.POINTED_DRIPSTONE_DRIP_LAVA_INTO_CAULDRON);
    }

    @ApiStatus.Internal
    ExtendedFluidProperties.Builder getExtendedProperties();

    private Fluid.Properties self() {
        return (Fluid.Properties) this;
    }
}
