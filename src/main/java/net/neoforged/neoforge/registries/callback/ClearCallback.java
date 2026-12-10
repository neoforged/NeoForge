/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.registries.callback;

import net.minecraft.core.Registry;

/// Fired when the registry is cleared.
/// This is done before a registry is reloaded from client or server.
@FunctionalInterface
public non-sealed interface ClearCallback<T> extends RegistryCallback<T> {
    /// Called when the registry is cleared before applying a registry snapshot
    /// when connecting to or disconnecting from a server.
    ///
    /// @param registry the registry
    void onClear(Registry<T> registry);
}
