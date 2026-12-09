/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderHudEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.ApiStatus;

/// Manages individual components rendered as part of [the hud][Hud], allowing
/// modders to intercept rendering of these components and add their own in-between.
///
/// Overlays can be registered using the [RegisterHudLayersEvent] event.
@ApiStatus.Internal
public class HudLayerManager {
    private final List<NamedLayer> layers = new ArrayList<>();
    private boolean initialized = false;

    public record NamedLayer(Identifier name, HudLayer layer) {}

    public HudLayerManager add(Identifier name, HudLayer layer) {
        this.layers.add(new NamedLayer(name, layer));
        return this;
    }

    public HudLayerManager add(Identifier name, HudLayer layer, BooleanSupplier shouldRender) {
        this.layers.add(new NamedLayer(name, graphics -> {
            if (shouldRender.getAsBoolean()) {
                layer.render(graphics);
            }
        }));
        return this;
    }

    public HudLayerManager add(HudLayerManager child, BooleanSupplier shouldRender) {
        // Flatten the layers to allow mods to insert layers between vanilla layers.
        for (var entry : child.layers) {
            add(entry.name(), entry.layer, shouldRender);
        }
        return this;
    }

    public void render(GuiGraphicsExtractor guiGraphics) {
        if (NeoForge.EVENT_BUS.post(new RenderHudEvent.Pre(guiGraphics)).isCanceled()) {
            return;
        }

        renderInner(guiGraphics);

        NeoForge.EVENT_BUS.post(new RenderHudEvent.Post(guiGraphics));
    }

    private void renderInner(GuiGraphicsExtractor guiGraphics) {
        for (var layer : this.layers) {
            if (!NeoForge.EVENT_BUS.post(new RenderHudLayerEvent.Pre(guiGraphics, layer.name(), layer.layer())).isCanceled()) {
                layer.layer().render(guiGraphics);
                NeoForge.EVENT_BUS.post(new RenderHudLayerEvent.Post(guiGraphics, layer.name(), layer.layer()));
            }
        }
    }

    public void initModdedLayers() {
        if (initialized) {
            throw new IllegalStateException("Duplicate initialization of HudLayerManager");
        }
        initialized = true;
        ModLoader.postEvent(new RegisterHudLayersEvent(this.layers));
    }

    public int getLayerCount() {
        return this.layers.size();
    }
}
