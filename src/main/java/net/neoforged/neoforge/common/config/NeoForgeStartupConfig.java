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

    private NeoForgeStartupConfig(ModConfigSpec.Builder builder) {
        defaultConfigsPath = builder
                .comment("The location for default config files under the game directory.",
                        "Files which match a registered config will be copied over as the initial config file if none yet exists.")
                .translation("neoforge.configgui.defaultConfigsPath")
                .define("defaultConfigsPath", "defaultconfigs");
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
        return FMLPaths.getOrCreateGameRelativePath(Path.of(defaultConfigsPath.get()));
    }
}
