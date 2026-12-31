/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.event;

import net.neoforged.bus.api.Event;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.neoforge.config.ModConfig;
import org.jetbrains.annotations.ApiStatus;

/// Events related to mod configs.
///
/// Fired on the [mod-specific event bus][ModContainer#getEventBus()].
///
/// @see ModConfigEvent.Loading
/// @see ModConfigEvent.Reloading
/// @see ModConfigEvent.Unloading
public sealed class ModConfigEvent extends Event implements IModBusEvent {
    private final ModConfig config;

    @ApiStatus.Internal
    ModConfigEvent(ModConfig config) {
        this.config = config;
    }

    /// {@return the mod config}
    public ModConfig getConfig() {
        return config;
    }

    /// Fired when a config is loaded for the first time. Any Config objects associated with this will be valid and can
    /// be queried directly.
    public static final class Loading extends ModConfigEvent {
        @ApiStatus.Internal
        public Loading(ModConfig config) {
            super(config);
        }
    }

    /// Fired when a config is changed, causing it to be reloaded. This can be caused by a change to the config from a
    /// UI or from editing the file itself.
    ///
    /// This can fire **at any time** and may not even be on the server or client threads. Ensure any resultant changes
    /// are properly synchronized.
    public static final class Reloading extends ModConfigEvent {
        @ApiStatus.Internal
        public Reloading(ModConfig config) {
            super(config);
        }
    }

    /// Fired when a config is unloaded. This can be caused by the server shutting down or by the client disconnecting
    /// from a remote server. The config file will be saved after this event has fired.
    public static final class Unloading extends ModConfigEvent {
        @ApiStatus.Internal
        public Unloading(ModConfig config) {
            super(config);
        }
    }
}
