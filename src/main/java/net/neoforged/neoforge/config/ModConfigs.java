/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.config;

import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModContainer;
import org.jetbrains.annotations.ApiStatus;

/// Central class for mod configurations.
///
/// This class is injected into mod constructors, for use in registering the configs of that mod. For example:
/// {@snippet :
/// public ExampleMod(ModConfigs configs) {
///     configs.registerConfig(ModConfig.Type.SYNCED, ExampleModSyncedConfig::new);
/// }
/// }
/// 
public final class ModConfigs {
    /// {@return the list of mod configs associated with the given mod}
    public static List<ModConfig> getModConfigs(String modId) {
        return List.copyOf(ConfigTracker.INSTANCE.configsByMod.getOrDefault(modId, List.of()));
    }

    /// {@return the set of configs for the given type}
    public static Set<ModConfig> getConfigSet(ModConfig.Type type) {
        return Set.copyOf(ConfigTracker.INSTANCE.configSets.get(type));
    }

    /// {@return the map of filenames to mod configs}
    public static Map<String, ModConfig> getFileMap() {
        return Map.copyOf(ConfigTracker.INSTANCE.fileMap);
    }

    /// {@return the mod configs instance for a mod} This is primarily meant to allow accessing configs of other mods
    /// dynamically. Mods may also register configs for other mods, but this should be done with caution and with proper
    /// logging, as configs do not track which mod actually registered them.
    public static ModConfigs of(ModContainer container) {
        return new ModConfigs(container);
    }

    private final ModContainer container;

    @ApiStatus.Internal
    public ModConfigs(ModContainer container) {
        this.container = container;
    }

    /// Registers a new configuration of the given type, using the default filename for this type of config.
    ///
    /// @param type the mod config type
    /// @param spec the mod config spec
    @CanIgnoreReturnValue
    public ModConfig registerConfig(ModConfig.Type type, ConfigSpec spec) {
        return ConfigTracker.INSTANCE.registerConfig(type, spec, container.getModId());
    }

    /// Registers a new configuration of the given type, using a custom filename.
    ///
    /// @param type     the mod config type
    /// @param spec     the mod config spec
    /// @param fileName the mod file name
    @CanIgnoreReturnValue
    public ModConfig registerConfig(ModConfig.Type type, ConfigSpec spec, String fileName) {
        return ConfigTracker.INSTANCE.registerConfig(type, spec, container.getModId(), fileName);
    }
}
