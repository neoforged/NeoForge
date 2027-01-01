/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

public interface HolderLookupRegistryLookupExtension<T> {
    /// {@return the data map value attached with the object with the key, or `null` if there's no attached value}
    ///
    /// @param type the type of the data map
    /// @param key  the object to get the value for
    /// @param <A>  the data type
    @Nullable
    default <A> A getData(DataMapType<T, A> type, ResourceKey<T> key) {
        return null;
    }

    /// {@return the data map of the given `type`}
    ///
    /// @param type the type of the data map
    /// @param <A>  the data type
    default <A> Map<ResourceKey<T>, A> getDataMap(DataMapType<T, A> type) {
        return Map.of();
    }
}
