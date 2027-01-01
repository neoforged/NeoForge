/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.neoforged.neoforge.client.model.generators.blockstate.UnbakedMutator;

public interface MultiVariantExtension {
    /// Applies the given unbaked mutator.
    ///
    /// If this multi variant consists of plain Vanilla [variants][Variant], each variant will be
    /// temporarily converted to a [SingleVariant.Unbaked], mutated and then converted back to a plain variant.
    default MultiVariant with(UnbakedMutator mutator) {
        if (!self().customBlockStateModels().isEmpty()) {
            return new MultiVariant(self().variants(), self().customBlockStateModels().map(model -> model.with(mutator)));
        }
        return new MultiVariant(self().variants().map(v -> mutator.apply(new SingleVariant.Unbaked(v)).variant()));
    }

    private MultiVariant self() {
        return (MultiVariant) this;
    }
}
