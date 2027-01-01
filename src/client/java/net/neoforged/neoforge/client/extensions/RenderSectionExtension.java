/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.neoforged.neoforge.client.IRenderableSection;

public interface RenderSectionExtension extends IRenderableSection {
    /// {@return whether this section has no renderable geometry}
    @Override
    default boolean isEmpty() {
        return !self().getSectionMesh().hasRenderableLayers();
    }

    private SectionRenderDispatcher.RenderSection self() {
        return (SectionRenderDispatcher.RenderSection) this;
    }
}
