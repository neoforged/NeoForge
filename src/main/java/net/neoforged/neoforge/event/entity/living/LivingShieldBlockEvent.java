/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.event.entity.living;

import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.BlocksAttacks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.jspecify.annotations.Nullable;

/// LivingShieldBlockEvent is fired when an entity is hurt and vanilla checks if the entity is attempting to block with a shield.
///
/// Cancelling this event will have the same impact as if the shield was not eligible to block.
///
/// The damage blocked cannot be set lower than zero or greater than the original value.
///
/// #### Note: This event fires whether the player is actively using a shield or not.
/// Vanilla shield blocking logic is captured and passed into the event via [#getOriginalBlock()].
/// If this is true, the shield item stack "should" be available from [LivingEntity#getUseItem()] at least for players.
///
/// @see DamageContainer for more information on the damage sequence
public class LivingShieldBlockEvent extends LivingEvent {
    private final DamageContainer container;
    private final Optional<Float> originalDmgBlocked;
    private final boolean originalBlocked;

    private int shieldDamage = -1;
    private boolean newBlocked;
    @Nullable
    private Float dmgBlocked;

    public LivingShieldBlockEvent(LivingEntity blocker, DamageContainer container, Optional<Float> blockedDamage, boolean originalBlockedState) {
        super(blocker);
        this.container = container;
        this.originalDmgBlocked = blockedDamage;
        this.originalBlocked = originalBlockedState;
        this.newBlocked = originalBlockedState;
    }

    public DamageContainer getDamageContainer() {
        return this.container;
    }

    /// @return The damage source.
    public DamageSource getDamageSource() {
        return this.getDamageContainer().getSource();
    }

    /// @return The original amount of damage blocked.
    public float getOriginalBlockedDamage() {
        return originalDmgBlocked.orElse(0F);
    }

    /// @return The current amount of damage blocked, as a result of this event.
    public float getBlockedDamage() {
        float damageBlocked = this.dmgBlocked == null ? this.getOriginalBlockedDamage() : this.dmgBlocked;
        return Math.min(damageBlocked, container.getNewDamage());
    }

    /// @return The current amount of damage blocked, as a result of this event, converted to an empty optional if no damage is being blocked.
    public Optional<Float> getOptionalBlockedDamage() {
        float damageBlocked = getBlockedDamage();
        if (damageBlocked == 0) {
            return Optional.empty();
        }
        return Optional.of(damageBlocked);
    }

    /// If the event is [blocked][#getBlocked()] and the user is holding a shield, the returned amount will be taken from the item's durability.
    ///
    /// @return The amount of shield durability damage to take.
    public int shieldDamage() {
        return newBlocked ? shieldDamage : 0;
    }

    /// Set how much damage is blocked by this action.
    ///
    /// @apiNote The initial blocked amount depends on the [BlocksAttacks#damageReductions()].
    public void setBlockedDamage(float blocked) {
        this.dmgBlocked = Math.clamp(blocked, 0, container.getNewDamage());
    }

    /// Set how much durability the shield will lose if [blocking][#getBlocked()] is `true`.
    /// Setting this to a value lower than `0` will apply the vanilla [BlocksAttacks#itemDamage()].
    ///
    /// @param damage the new durability value taken from the shield on successful block
    public void setShieldDamage(int damage) {
        this.shieldDamage = damage;
    }

    /// @return whether the damage would have been blocked by vanilla logic
    public boolean getOriginalBlock() {
        return originalBlocked;
    }

    /// Used in [LivingEntity#hurt(DamageSource, float)] to signify that a blocking action has occurred. If returning false, damage to the shield will not occur.
    ///
    /// @return `true` if the entity should be considered "blocking"
    public boolean getBlocked() {
        return newBlocked;
    }

    /// Sets the blocking state of the entity. By default, entities raising a shield, facing the damage source, and not being hit by a source that bypasses shields
    /// will be considered blocking. An entity can be considered blocking regardless passing `true` to this method.
    ///
    /// @param isBlocked should the entity be treated as if it is blocking
    public void setBlocked(boolean isBlocked) {
        this.newBlocked = isBlocked;
    }
}
