/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.config;

import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.ApiStatus;

public class NeoForgeStartupConfig {
    @ApiStatus.Internal
    public static final ModConfigSpec SPEC;
    public static final NeoForgeStartupConfig INSTANCE;

    public final ModConfigSpec.ConfigValue<String> defaultConfigsPath;
    public final ModConfigSpec.IntValue maxConfigBackups;

    private NeoForgeStartupConfig(ModConfigSpec.Builder builder) {
        defaultConfigsPath = builder
                .comment("The location for default config files under the game directory.",
                        "Files which match a registered config will be copied over as the initial config file if none yet exists.")
                .translation("neoforge.configgui.defaultConfigsPath")
                .define("defaultConfigsPath", "defaultconfigs");
        maxConfigBackups = builder
                .comment("The maximum number of backups to be kept for config files.",
                        "A new backup is made every time the config file is corrected (because of missing or invalid values).",
                        "If the maximum is reached, then the oldest backup is deleted.")
                .translation("neoforge.configgui.maxConfigBackups")
                .defineInRange("maxConfigBackups", 5, 0, 100);
    }

    static {
        final Pair<NeoForgeStartupConfig, ModConfigSpec> specPair = new ModConfigSpec.Builder().configure(
                NeoForgeStartupConfig::new);
        SPEC = specPair.getRight();
        INSTANCE = specPair.getLeft();
    }

    /// {@return the default configs path, as a [Path]}
    ///
    /// @see #defaultConfigsPath
    public Path defaultConfigsPath() {
        // In the case where this startup config itself is being loaded, the config value won't have a value, 
        // so we use the default value instead (since there's no better way to load it otherwise)
        String path = defaultConfigsPath.getDefault();
        // When the config is loaded, get the value from there
        if (SPEC.isLoaded()) {
            path = defaultConfigsPath.get();
        }
        return FMLPaths.getOrCreateGameRelativePath(Path.of(path));
    }

    /// {@return the maximum amount of backups for a config}
    ///
    /// @see #maxConfigBackups
    public int maxConfigBackups() {
        // When the config is loaded, get the value from there
        if (SPEC.isLoaded()) {
            return maxConfigBackups.getAsInt();
        }
        // In the case where this startup config itself is being loaded, the config value won't have a value, 
        // so we use the default value instead (since there's no better way to load it otherwise)
        return maxConfigBackups.getDefault();
    }
}
