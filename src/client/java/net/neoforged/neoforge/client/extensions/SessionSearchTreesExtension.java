/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.searchtree.SearchTree;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.CreativeModeTabSearchRegistry;

public interface SessionSearchTreesExtension {
    /// Overload of [SessionSearchTrees#creativeTagSearch()] with support for custom search tree keys used by modded creative tabs
    default SearchTree<ItemStack> creativeTagSearch(SessionSearchTrees.Key key) {
        return CreativeModeTabSearchRegistry.getTagSearchTree(key).join();
    }

    /// Overload of [SessionSearchTrees#creativeNameSearch()] with support for custom search tree keys used by modded creative tabs
    default SearchTree<ItemStack> creativeNameSearch(SessionSearchTrees.Key key) {
        return CreativeModeTabSearchRegistry.getNameSearchTree(key).join();
    }
}
