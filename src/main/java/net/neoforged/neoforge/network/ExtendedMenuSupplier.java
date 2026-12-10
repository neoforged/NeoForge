/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuProviderExtension;

/// This extension of [MenuType.MenuSupplier] allows a mod to handle the extra data it sent to the client
/// when creating the client-side copy of a menu.
public interface ExtendedMenuSupplier<T extends AbstractContainerMenu> extends MenuType.MenuSupplier<T> {
    /// Constructs a menu instance on the client-side in response to a menu being opened on the server-side for a player.
    ///
    /// @param windowId  The [AbstractContainerMenu#containerId] of the menu on the server-side.
    /// @param inventory Player inventory of the player for whom the menu is being created.
    /// @param data      Additional data written by the server when the menu was opened.
    ///                  It contains any data written by [IMenuProviderExtension#writeClientSideData(ServerPlayer, AbstractContainerMenu, RegistryFriendlyByteBuf)].
    /// @return The menu instance to use on the client-side.
    T create(int windowId, Inventory inventory, RegistryFriendlyByteBuf data);

    @Override
    default T create(int windowId, Inventory inventory) {
        return create(windowId, inventory, null);
    }
}
