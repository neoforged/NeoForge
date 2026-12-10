/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.ApiStatus;

public interface IMobEffectExtension {
    private MobEffect self() {
        return (MobEffect) this;
    }

    /**
     * Used for determining {@link MobEffect} sort order in GUIs.
     * Defaults to the {@link MobEffect}'s liquid color.
     *
     * @param effectInstance the {@link MobEffectInstance} containing this {@link MobEffect}
     * @return a value used to sort {@link MobEffect}s in GUIs
     */
    default int getSortOrder(MobEffectInstance effectInstance) {
        return self().getColor();
    }

    /// Override-Only. Call via [CommonHooks#canMobEffectBeApplied(LivingEntity, MobEffectInstance, Entity)].
    /// This method does not provide a full context of if an entity can be affected as it does not perform the vanilla logic
    /// done in [LivingEntity#canBeAffected(MobEffectInstance)]
    /// 
    /// @param instance Instance of this mob effect
    /// @param entity   The entity the effect is being added to.
    /// @return If the mob effect instance can be applied to the given entity.
    @ApiStatus.OverrideOnly
    default boolean canEntityBeAffected(MobEffectInstance instance, LivingEntity entity) {
        return true;
    }
}
