/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.resources.Identifier;

public interface IdentifierExtension {
    /// Normal compare sorts by path first, this compares namespace first.
    default int compareNamespaced(Identifier o) {
        int ret = self().getNamespace().compareTo(o.getNamespace());
        return ret != 0 ? ret : self().getPath().compareTo(o.getPath());
    }

    private Identifier self() {
        return (Identifier) this;
    }
}
