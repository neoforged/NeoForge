/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/// An ItemDecorator that is used to render something on specific items, when the DurabilityBar and StackCount is rendered. Add it to an item using
/// [RegisterItemDecorationsEvent#register(ItemLike, IItemDecorator)].
public interface IItemDecorator {
    /// Is called after [GuiGraphicsExtractor#itemDecorations(Font, ItemStack, int, int, String)] has rendered the item bar, but before the cooldown overlay or the item
    /// count has been rendered.
    void renderMainDecorations(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y);

    /// Is called after [GuiGraphicsExtractor#itemDecorations(Font, ItemStack, int, int, String)] has rendered all decorations including the cooldown overlay and item count.
    default void renderAfterDecorations(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {}
}
