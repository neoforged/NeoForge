/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.data.models.ItemModelOutput;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

public interface ItemModelOutputExtension {
    /// Pulled up from [ModelProvider.ItemInfoCollector] to give modders full control over the [ClientItem] instead of
    /// just the [ItemModel.Unbaked] in [ItemModelOutput#accept(Item , ItemModel.Unbaked)].
    default void register(Item item, ClientItem clientItem) {}

    /// Allow generating arbitrarily named client item files.
    default void register(Identifier identifier, ClientItem clientItem) {}
}
