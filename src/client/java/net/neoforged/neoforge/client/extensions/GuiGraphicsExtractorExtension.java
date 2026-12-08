/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import com.mojang.datafixers.util.Either;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Extension interface for {@link GuiGraphicsExtractor}.
 */
public interface GuiGraphicsExtractorExtension {
    private GuiGraphicsExtractor self() {
        return (GuiGraphicsExtractor) this;
    }

    int DEFAULT_BACKGROUND_COLOR = 0xF0100010;
    int DEFAULT_BORDER_COLOR_START = 0x505000FF;
    int DEFAULT_BORDER_COLOR_END = (DEFAULT_BORDER_COLOR_START & 0xFEFEFE) >> 1 | DEFAULT_BORDER_COLOR_START & 0xFF000000;
    String UNDO_CHAR = "\u21B6";
    String RESET_CHAR = "\u2604";
    String VALID = "\u2714";
    String INVALID = "\u2715";
    int[] TEXT_COLOR_CODES = new int[] { 0, 170, 43520, 43690, 11141120, 11141290, 16755200, 11184810, 5592405, 5592575, 5635925, 5636095, 16733525, 16733695, 16777045, 16777215,
            0, 42, 10752, 10794, 2752512, 2752554, 2763264, 2763306, 1381653, 1381695, 1392405, 1392447, 4134165, 4134207, 4144917, 4144959 };

    default int getColorFromFormattingCharacter(char c, boolean isLighter) {
        return TEXT_COLOR_CODES[isLighter ? "0123456789abcdef".indexOf(c) : "0123456789abcdef".indexOf(c) + 16];
    }

    /**
     * Draws a left-aligned string, with a scrolling effect if the string is too long.
     */
    default void drawScrollingString(ActiveTextCollector textCollector, Font font, Component text, int minX, int maxX, int y) {
        int maxWidth = maxX - minX;
        int textWidth = font.width(text.getVisualOrderText());
        if (textWidth <= maxWidth) {
            self().text(font, text, minX, y, -1);
        } else {
            textCollector.acceptScrollingWithDefaultCenter(text, minX, maxX, y - 1, y + font.lineHeight);
        }
    }

    default void blitInscribed(Identifier texture, int x, int y, int boundsWidth, int boundsHeight, int rectWidth, int rectHeight) {
        this.blitInscribed(texture, x, y, boundsWidth, boundsHeight, rectWidth, rectHeight, true, true);
    }

    default void blitInscribed(Identifier texture, int x, int y, int boundsWidth, int boundsHeight, int rectWidth, int rectHeight, boolean centerX, boolean centerY) {
        if (rectWidth * boundsHeight > rectHeight * boundsWidth) {
            int h = boundsHeight;
            boundsHeight = (int) (boundsWidth * ((double) rectHeight / rectWidth));
            if (centerY) y += (h - boundsHeight) / 2;
        } else {
            int w = boundsWidth;
            boundsWidth = (int) (boundsHeight * ((double) rectWidth / rectHeight));
            if (centerX) x += (w - boundsWidth) / 2;
        }

        self().blit(GuiPipeline.TEXTURED, texture, x, y, 0, 0, boundsWidth, boundsHeight, rectWidth, rectHeight, rectWidth, rectHeight);
    }

    /// Overload of [GuiGraphicsExtractor#setTooltipForNextFrame(Font, List, Optional, int, int, Identifier)] allowing lines before extra space to be specified
    default void setTooltipForNextFrame(Font font, List<Component> texts, Optional<TooltipComponent> optionalImage, int xo, int yo, @Nullable Identifier style, int linesBeforeExtraSpace) {
        self().setTooltipForNextFrame(font, texts, optionalImage, ItemStack.EMPTY, xo, yo, style, linesBeforeExtraSpace);
    }

    /// Overload of [GuiGraphicsExtractor#setTooltipForNextFrame(Font, List, Optional, int, int)] with stack context
    default void setTooltipForNextFrame(Font font, List<Component> texts, Optional<TooltipComponent> optionalImage, ItemStack stack, int xo, int yo) {
        self().setTooltipForNextFrame(font, texts, optionalImage, stack, xo, yo, null);
    }

    /// Overload of [GuiGraphicsExtractor#setTooltipForNextFrame(Font, List, Optional, int, int, Identifier)] with stack context
    default void setTooltipForNextFrame(Font font, List<Component> texts, Optional<TooltipComponent> optionalImage, ItemStack stack, int xo, int yo, @Nullable Identifier style) {
        self().setTooltipForNextFrame(font, texts, optionalImage, stack, xo, yo, style, 0);
    }

    /// Overload of [GuiGraphicsExtractor#setComponentTooltipForNextFrame(Font, List, int, int)] with stack context and support for arbitrary [FormattedText]
    default void setComponentTooltipForNextFrame(Font font, List<? extends FormattedText> tooltips, int mouseX, int mouseY, ItemStack stack) {
        self().setComponentTooltipForNextFrame(font, tooltips, mouseX, mouseY, stack, null);
    }

    /// Overload of [GuiGraphicsExtractor#setComponentTooltipForNextFrame(Font, List, int, int)] with stack context and support for arbitrary [FormattedText] and/or [TooltipComponent]s
    default void setComponentTooltipFromElementsForNextFrame(Font font, List<Either<FormattedText, TooltipComponent>> elements, int mouseX, int mouseY, ItemStack stack) {
        self().setComponentTooltipFromElementsForNextFrame(font, elements, mouseX, mouseY, stack, null);
    }
}
