/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.internal;

import java.util.Map;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.IBindingsProvider;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.config.ModConfigs;

public class NeoForgeBindings implements IBindingsProvider {
    @Override
    public IEventBus getGameBus() {
        return NeoForge.EVENT_BUS;
    }

    @Override
    public Map<Class<?>, ?> getModConstructorInjectables(ModContainer modContainer) {
        return Map.of(ModConfigs.class, new ModConfigs(modContainer));
    }
}
