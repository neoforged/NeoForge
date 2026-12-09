/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.neoforged.neoforge.client.submit.RenderPhaseKey;

public interface SubmitNodeCollectionExtension extends OrderedSubmitNodeCollectorExtension {
    @Override
    default <T extends SubmitNode, S extends T> void submitSpecial(RenderPhaseKey<T> phaseKey, S submitNode) {
        phaseKey.resolve(self()).submit(submitNode);
    }

    private SubmitNodeCollection self() {
        return (SubmitNodeCollection) this;
    }
}
