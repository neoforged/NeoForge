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

    /// Called (**override-only**) for whether this mob effect can affect an entity.
    ///
    /// This method is not enough to determine whether an entity can be affected by this effect as the entity 
    /// is responsible for the final decision.
    /// 
    /// Call [CommonHooks#canMobEffectBeApplied(LivingEntity, MobEffectInstance, Entity)] instead.
    /// 
    /// @param instance instance of this mob effect
    /// @param entity   the entity the effect might be applied to
    /// @return whether the mob effect instance can be applied to the given entity
    /// @see LivingEntity#canBeAffected(MobEffectInstance)
    @ApiStatus.OverrideOnly
    default boolean canAffectEntity(MobEffectInstance instance, LivingEntity entity) {
        return true;
    }
}
