/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Optional;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.holdersets.AnyHolderSet;

public interface HolderGetterProviderExtension {
    default <T> Optional<AnyHolderSet<T>> getCompleteHolderSet(ResourceKey<? extends Registry<T>> registry) {
        return self().lookup(registry).flatMap(HolderGetterExtension::getCompleteHolderSet);
    }

    default <T> AnyHolderSet<T> getCompleteHolderSetOrThrow(ResourceKey<? extends Registry<T>> registry) {
        return getCompleteHolderSet(registry).orElseThrow(() -> new IllegalStateException("The complete HolderSet (AnyHolderSet) is missing for registry " + registry.identifier()));
    }

    private HolderGetter.Provider self() {
        return (HolderGetter.Provider) this;
    }
}
