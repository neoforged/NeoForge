/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.event;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.client.gui.HudLayer;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.ApiStatus;

/// Fired when a HUD layer is rendered to the screen.
/// See the two subclasses for listening to the two possible phases.
///
/// A layer that is not normally active (for example because the player pressed F1) cannot be forced to render.
/// In such cases, this event will however still fire.
///
/// @see Pre
/// @see Post
public abstract class RenderHudLayerEvent extends Event {
    private final GuiGraphicsExtractor guiGraphics;
    private final Identifier name;
    private final HudLayer layer;

    @ApiStatus.Internal
    protected RenderHudLayerEvent(GuiGraphicsExtractor guiGraphics, Identifier name, HudLayer layer) {
        this.guiGraphics = guiGraphics;
        this.name = name;
        this.layer = layer;
    }

    public GuiGraphicsExtractor getGuiGraphics() {
        return guiGraphics;
    }

    public Identifier getName() {
        return name;
    }

    public HudLayer getLayer() {
        return layer;
    }

    /// Fired **before** a HUD layer is rendered to the screen.
    ///
    /// This event is [cancellable][ICancellableEvent]. If this event is canceled, then the
    /// layer will not be rendered, and the corresponding [Post] event will not be fired.
    ///
    /// This event is fired on the [main game event bus][NeoForge#EVENT_BUS],
    /// only on the [logical client][LogicalSide#CLIENT].
    ///
    /// @see Post
    public static class Pre extends RenderHudLayerEvent implements ICancellableEvent {
        @ApiStatus.Internal
        public Pre(GuiGraphicsExtractor guiGraphics, Identifier name, HudLayer layer) {
            super(guiGraphics, name, layer);
        }
    }

    /// Fired **after** a HUD layer is rendered to the screen, if the corresponding [Pre] is not canceled.
    ///
    /// This event is not [cancellable][ICancellableEvent].
    ///
    /// This event is fired on the [main game event bus][NeoForge#EVENT_BUS],
    /// only on the [logical client][LogicalSide#CLIENT].
    public static class Post extends RenderHudLayerEvent {
        @ApiStatus.Internal
        public Post(GuiGraphicsExtractor guiGraphics, Identifier name, HudLayer layer) {
            super(guiGraphics, name, layer);
        }
    }
}
