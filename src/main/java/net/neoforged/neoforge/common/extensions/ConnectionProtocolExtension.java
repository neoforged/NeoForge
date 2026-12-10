/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.network.ConnectionProtocol;

public interface ConnectionProtocolExtension {
    /// {@return whether this is the play protocol}
    default boolean isPlay() {
        return this == ConnectionProtocol.PLAY;
    }

    /// {@return whether this is the configuration protocol}
    default boolean isConfiguration() {
        return this == ConnectionProtocol.CONFIGURATION;
    }
}
