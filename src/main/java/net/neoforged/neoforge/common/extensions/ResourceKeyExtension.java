/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.resources.ResourceKey;

public interface ResourceKeyExtension<T> extends Comparable<ResourceKey<?>> {
    @Override
    default int compareTo(ResourceKey<?> o) {
        int ret = self().registry().compareTo(o.registry());
        return ret != 0 ? ret : self().identifier().compareTo(o.identifier());
    }

    private ResourceKey<T> self() {
        return (ResourceKey<T>) this;
    }
}
