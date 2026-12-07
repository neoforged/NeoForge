/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.fluids;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Util;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

@ApiStatus.Internal
public final class ExtendedFluidProperties {
    private final Fluid owner;
    @Nullable
    private String descriptionId;
    private final boolean canPushEntity;
    private final boolean canDrown;
    private final boolean canExtinguish;
    private final boolean supportsBoating;
    private final double itemMovementMultiplier;
    @Nullable
    private final PathType pathType;
    @Nullable
    private final PathType adjacentPathType;
    private final boolean canHydrate;
    private final int lightEmission;
    private final Rarity rarity;
    @Nullable
    private final DripstoneDripInfo dripInfo;
    private final Map<SoundAction, SoundEvent> sounds;

    private ExtendedFluidProperties(Fluid owner, Builder builder) {
        this.owner = owner;
        this.descriptionId = builder.descriptionId;
        this.canPushEntity = builder.canPushEntity;
        this.canDrown = builder.canDrown;
        this.canExtinguish = builder.canExtinguish;
        this.supportsBoating = builder.supportsBoating;
        this.itemMovementMultiplier = builder.itemMovementMultiplier;
        this.pathType = builder.pathType;
        this.adjacentPathType = builder.adjacentPathType;
        this.canHydrate = builder.canHydrate;
        this.lightEmission = builder.lightEmission;
        this.rarity = builder.rarity;
        this.dripInfo = builder.dripInfo;
        this.sounds = Map.copyOf(builder.sounds);
    }

    public boolean canPushEntity() {
        return canPushEntity;
    }

    public boolean canDrown() {
        return canDrown;
    }

    public boolean canExtinguish() {
        return canExtinguish;
    }

    public boolean supportsBoating() {
        return supportsBoating;
    }

    public double getItemMovementMultiplier() {
        return itemMovementMultiplier;
    }

    public @Nullable PathType getBlockPathType() {
        return pathType;
    }

    public @Nullable PathType getAdjacentBlockPathType() {
        return adjacentPathType;
    }

    public boolean canHydrate() {
        return canHydrate;
    }

    public int getLightEmission() {
        return lightEmission;
    }

    public Rarity getRarity() {
        return rarity;
    }

    public @Nullable DripstoneDripInfo getDripInfo() {
        return dripInfo;
    }

    public @Nullable SoundEvent getSound(SoundAction action) {
        return sounds.get(action);
    }

    public String getDescriptionId() {
        if (descriptionId == null) {
            descriptionId = Util.makeDescriptionId("fluid", BuiltInRegistries.FLUID.getKey(owner));
        }
        return descriptionId;
    }

    public static final class Builder {
        @Nullable
        private String descriptionId = null;
        private boolean canPushEntity = true;
        private boolean canDrown = true;
        private boolean canExtinguish = false;
        private boolean supportsBoating = false;
        private double itemMovementMultiplier = .99D;
        @Nullable
        private PathType pathType = PathType.WATER;
        @Nullable
        private PathType adjacentPathType = PathType.WATER_BORDER;
        private boolean canHydrate = false;
        private int lightEmission = 0;
        private Rarity rarity = Rarity.COMMON;
        @Nullable
        private DripstoneDripInfo dripInfo;
        private final Map<SoundAction, SoundEvent> sounds = new HashMap<>();

        public void descriptionId(String descriptionId) {
            this.descriptionId = descriptionId;
        }

        public void canPushEntity(boolean canPushEntity) {
            this.canPushEntity = canPushEntity;
        }

        public void canDrown(boolean canDrown) {
            this.canDrown = canDrown;
        }

        public void canExtinguish(boolean canExtinguish) {
            this.canExtinguish = canExtinguish;
        }

        public void supportsBoating(boolean supportsBoating) {
            this.supportsBoating = supportsBoating;
        }

        public void itemMovementMultiplier(double multiplier) {
            this.itemMovementMultiplier = multiplier;
        }

        public void pathType(@Nullable PathType pathType) {
            this.pathType = pathType;
        }

        public void adjacentPathType(@Nullable PathType adjacentPathType) {
            this.adjacentPathType = adjacentPathType;
        }

        public void canHydrate(boolean canHydrate) {
            this.canHydrate = canHydrate;
        }

        public void lightEmission(int lightEmission) {
            if (lightEmission < 0 || lightEmission > LightEngine.MAX_LEVEL) {
                throw new IllegalArgumentException("The light level must be between [0,15].");
            }
            this.lightEmission = lightEmission;
        }

        public void rarity(Rarity rarity) {
            this.rarity = rarity;
        }

        public void dripstoneTransfer(ParticleOptions dripParticle, Supplier<? extends Block> cauldron, @Nullable SoundEvent fillSound) {
            if (fillSound != null) {
                sound(SoundActions.CAULDRON_DRIP, fillSound);
            }
            this.dripInfo = new DripstoneDripInfo(dripParticle, cauldron);
        }

        public void sound(SoundAction action, SoundEvent sound) {
            this.sounds.put(action, sound);
        }

        public ExtendedFluidProperties build(Fluid owner) {
            return new ExtendedFluidProperties(owner, this);
        }
    }
}
