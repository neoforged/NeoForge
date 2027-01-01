/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.common.conditions.ICondition;

public interface AdvancementHolderExtension {
    /// Add support for NeoForge loading conditions
    default void register(BootstrapContext<Advancement> output, ICondition... conditions) {
        output.register(ResourceKey.create(Registries.ADVANCEMENT, self().id()), self().value(), conditions);
    }

    private AdvancementHolder self() {
        return (AdvancementHolder) this;
    }
}
