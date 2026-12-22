/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.config;

import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.neoforge.event.ModConfigEvent;
import org.jspecify.annotations.Nullable;

/// A mod config.
public final class ModConfig {
    private final Type type;
    private final ConfigSpec spec;
    private final String fileName;
    final String modId;
    @Nullable
    LoadedConfig loadedConfig;
    // NightConfig's config objects are threadsafe, but mod code may not be. This lock prevents multiple concurrent
    // config reloads or event dispatches
    final Lock lock;

    ModConfig(Type type, ConfigSpec spec, String modId, String fileName, ReentrantLock lock) {
        this.type = type;
        this.spec = spec;
        this.fileName = fileName;
        this.modId = modId;
        this.lock = lock;
    }

    /// {@return the type of this config}
    public Type getType() {
        return this.type;
    }

    /// {@return the file name for this config} This may be the default file name using the mod ID and the [config type
    /// file suffix][Type#suffix()] or a custom file name.
    public String getFileName() {
        return this.fileName;
    }

    /// {@return the config spec}
    public ConfigSpec getSpec() {
        return this.spec;
    }

    /// {@return the mod ID associated with this config}
    public String getModId() {
        return this.modId;
    }

    /// {@return the currently loaded config, or `null` if none is loaded yet} The config will change on reloads, and
    /// will be `null` when the config is not loaded.
    public ConfigSpec.@Nullable ILoadedConfig getLoadedConfig() {
        return loadedConfig;
    }

    /// {@return the file path of the current loaded config, or `null` if none is loaded or loaded from memory}
    public @Nullable Path getLoadedPath() {
        return loadedConfig != null ? loadedConfig.path() : null;
    }

    void setConfig(@Nullable LoadedConfig loadedConfig, Function<ModConfig, ModConfigEvent> eventConstructor) {
        lock.lock();

        try {
            this.loadedConfig = loadedConfig;
            spec.acceptConfig(loadedConfig);
            if (ModList.get() == null) return;
            fireEvent(eventConstructor);
        } finally {
            lock.unlock();
        }
    }

    void fireEvent(Function<ModConfig, ModConfigEvent> eventConstructor) {
        // The NeoForge startup config is loaded very early, before mods are constructed and the ModList exists.
        // In that special case, we ignore the event firing. This should have minimal impact on performance, and saves
        // us from having to handle that special case everywhere else. 
        if (ModList.get() == null) return;
        ModList.get().getModContainerById(modId).ifPresent(container -> container.acceptEvent(eventConstructor.apply(this)));
    }

    /// The type of the mod config. Different types may be loaded at different times, on different sides, and may or may
    /// not be synchronized to the client.
    public enum Type {
        /// Local configuration, present but non-synchronized on both [server][LogicalSide#SERVER] and
        /// [client][LogicalSide#CLIENT].
        ///
        /// This is loaded on both sides at an unspecified time before mod-loading completes.
        ///
        /// As this is non-synchronized, config values may differ between the server and client. Therefore, mods should
        /// not use this for any logic that must remain consistent between the server and the client; prefer [#SYNCED]
        /// for that instead.
        ///
        /// These are stored in the [global configuration directory][FMLConfig#defaultConfigPath()].
        LOCAL,
        /// Configuration only present on the [client][LogicalSide#CLIENT].
        ///
        /// This is non-synchronized, and loaded on the client side only at an unspecified time before mod-loading
        /// completes.
        ///
        /// This should be used for client-side config values that do not affect game logic, such as purely visual or
        /// cosmetic settings.
        ///
        /// These are stored in the [global configuration directory][FMLConfig#defaultConfigPath()].
        CLIENT,
        /// Configuration loaded on the [server][LogicalSide#SERVER] and synchronized to the client.
        ///
        /// This is loaded during server startup, and kept synchronized to clients.
        ///
        /// As this is synchronized, any changes to config values on the server are reflected to the client. This is
        /// therefore suitable for config values that affect game logic. This should **not** contain any sensitive or
        /// private information that clients should be unaware of (such as tokens or credentials); prefer [#LOCAL] for
        /// that instead.
        ///
        /// These are stored by default in the [global configuration directory][FMLConfig#defaultConfigPath()]. Each
        /// level directory may provide overrides for specific configs by placing them in the `syncedconfig`
        /// subdirectory.
        SYNCED,
        /// Startup (early-loading) configuration on both [server][LogicalSide#SERVER] and
        /// [client][LogicalSide#CLIENT].
        ///
        /// This is loaded as soon as it is registered, and is not synchronized. This makes it useful for activities or
        /// events that happen very early in mod loading before any other type of config is loaded; for example,
        /// registration of certain blocks, items, etc. may be made dependent on config values with this type.
        ///
        /// As this is non-synchronized, config values may differ between the server and client. Therefore, mods should
        /// not use this for any logic that must remain consistent between the server and the client; prefer [#SYNCED]
        /// for that instead.
        ///
        /// Additionally, because the common uses of these configs affect registration or early game state that cannot
        /// be changed after loading, changes to these configs after mod loading may be ineffective. (However, changes
        /// are still detected and reloaded as with other configs.)
        ///
        /// These are stored in the [global configuration directory][FMLConfig#defaultConfigPath()].
        STARTUP;

        /// {@return the suffix for default filenames} This is used if a filename is not explicitly specified, to
        /// disambiguate configs from the same mod.
        ///
        /// @implNote This returns the lowercased version of the [enum name](#name()).
        public String suffix() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
