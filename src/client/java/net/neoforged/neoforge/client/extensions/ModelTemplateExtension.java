/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.data.models.model.ModelTemplate;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

public interface ModelTemplateExtension {
    /// {@return an extended template builder based on this template}
    /// Allows generating models using all vanilla features and/or NeoForge extensions of JSON models.
    default ExtendedModelTemplateBuilder extend() {
        return ExtendedModelTemplateBuilder.of(self());
    }

    private ModelTemplate self() {
        return (ModelTemplate) this;
    }
}
