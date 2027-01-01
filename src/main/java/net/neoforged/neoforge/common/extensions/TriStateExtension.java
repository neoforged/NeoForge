/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.util.TriState;

public interface TriStateExtension {
    /// {@return whether this tristate is TRUE}
    default boolean isTrue() {
        return this == TriState.TRUE;
    }

    /// {@return whether this tristate is DEFAULT}
    default boolean isDefault() {
        return this == TriState.DEFAULT;
    }

    /// {@return whether this tristate is FALSE}
    default boolean isFalse() {
        return this == TriState.FALSE;
    }
}
