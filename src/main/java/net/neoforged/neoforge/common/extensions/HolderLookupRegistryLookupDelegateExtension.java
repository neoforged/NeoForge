/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.holdersets.AnyHolderSet;
import org.jspecify.annotations.Nullable;

public interface HolderLookupRegistryLookupDelegateExtension<T> extends HolderLookupRegistryLookupExtension<T>, HolderGetterExtension<T> {
    @Nullable
    @Override
    default <A> A getData(DataMapType<T, A> type, ResourceKey<T> key) {
        return self().parent().getData(type, key);
    }

    @Override
    default <A> Map<ResourceKey<T>, A> getDataMap(DataMapType<T, A> type) {
        return self().parent().getDataMap(type);
    }

    @Override
    default Optional<AnyHolderSet<T>> getCompleteHolderSet() {
        return self().parent().getCompleteHolderSet();
    }

    private HolderLookup.RegistryLookup.Delegate<T> self() {
        return (HolderLookup.RegistryLookup.Delegate<T>) this;
    }
}
