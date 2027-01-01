/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.event;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.ApiStatus;

/// Fired when the HUD is rendered to the screen.
/// See the two subclasses for listening to the two possible phases.
///
/// @see Pre
/// @see Post
public abstract class RenderHudEvent extends Event {
    private final GuiGraphicsExtractor guiGraphics;

    @ApiStatus.Internal
    protected RenderHudEvent(GuiGraphicsExtractor guiGraphics) {
        this.guiGraphics = guiGraphics;
    }

    public GuiGraphicsExtractor getGuiGraphics() {
        return guiGraphics;
    }

    /// Fired **before** the HUD is rendered to the screen.
    ///
    /// This event is [cancellable][ICancellableEvent]. If this event is canceled, then the overlay will not be rendered,
    /// and the corresponding [Post] event will not be fired.
    ///
    /// This event is fired on the [main game event bus][NeoForge#EVENT_BUS],
    /// only on the [logical client][LogicalSide#CLIENT].
    ///
    /// @see Post
    public static class Pre extends RenderHudEvent implements ICancellableEvent {
        @ApiStatus.Internal
        public Pre(GuiGraphicsExtractor guiGraphics) {
            super(guiGraphics);
        }
    }

    /// Fired **after** the HUD is rendered to the screen, if the corresponding [Pre] is not cancelled.
    ///
    /// This event is not [cancellable][ICancellableEvent].
    ///
    /// This event is fired on the [main game event bus][NeoForge#EVENT_BUS],
    /// only on the [logical client][LogicalSide#CLIENT].
    public static class Post extends RenderHudEvent {
        @ApiStatus.Internal
        public Post(GuiGraphicsExtractor guiGraphics) {
            super(guiGraphics);
        }
    }
}
