/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Map;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public interface LanguageExtension {
    /// {@return the full language data}
    default Map<String, String> getLanguageData() {
        return Map.of();
    }

    /// {@return the component for the given translation key}
    default @Nullable Component getComponent(String key) {
        return null;
    }
}
