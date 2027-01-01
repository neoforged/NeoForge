/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.jspecify.annotations.Nullable;

public interface ProjectileWeaponItemExtension {
    /// Override this method if the weapon stack allows special projectile that would only be used if it's in hand.
    /// The default return value is a union-predicate of [ProjectileWeaponItem#getAllSupportedProjectiles(ItemStack)]
    /// and [ProjectileWeaponItem#getSupportedHeldProjectiles()]
    ///
    /// @param stack The ProjectileWeapon stack
    /// @return A predicate that returns true for supported projectile stack in hand
    @SuppressWarnings("deprecation")
    default Predicate<ItemStack> getSupportedHeldProjectiles(ItemStack stack) {
        return getAllSupportedProjectiles(stack).or(self().getSupportedHeldProjectiles());
    }

    /// Override this method if the allowed projectile is weapon stack dependent.
    ///
    /// @param stack The ProjectileWeapon stack
    /// @return A predicate that returns true for all supported projectile stack
    @SuppressWarnings("deprecation")
    default Predicate<ItemStack> getAllSupportedProjectiles(ItemStack stack) {
        return self().getAllSupportedProjectiles();
    }

    /// {@return the arrow entity to spawn}
    default AbstractArrow customArrow(AbstractArrow arrow, ItemStack projectileStack, ItemStack weaponStack) {
        return arrow;
    }

    /// Controls what ammo ItemStack that Creative Mode should return if the player has no valid ammo in inventory.
    /// Modded weapons should override this to return their own ammo if they do not use vanilla arrows.
    ///
    /// @param player               The player (if in context) firing the weapon
    /// @param projectileWeaponItem The weapon ItemStack the ammo is for
    /// @return The default ammo ItemStack for this weapon
    default ItemStack getDefaultCreativeAmmo(@Nullable Player player, ItemStack projectileWeaponItem) {
        return Items.ARROW.getDefaultInstance();
    }

    private ProjectileWeaponItem self() {
        return (ProjectileWeaponItem) this;
    }
}
