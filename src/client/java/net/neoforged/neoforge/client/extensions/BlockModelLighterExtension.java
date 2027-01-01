/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

public interface BlockModelLighterExtension {
    /// Reset the lighter's internal state to prepare for the next block
    default void reset() {}
}
