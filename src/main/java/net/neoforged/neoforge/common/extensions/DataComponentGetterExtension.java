/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import org.jspecify.annotations.Nullable;

public interface DataComponentGetterExtension {
    /// Overload of [DataComponentGetter#get(DataComponentType)] for use with deferred holders.
    @Nullable
    default <T> T get(Supplier<? extends DataComponentType<? extends T>> componentType) {
        return self().get(componentType.get());
    }

    /// Overload of [DataComponentGetter#getOrDefault(DataComponentType, Object)] for use with deferred holders.
    default <T> T getOrDefault(Supplier<? extends DataComponentType<? extends T>> componentType, T value) {
        return self().getOrDefault(componentType.get(), value);
    }

    /// Overload of [DataComponentGetter#has(DataComponentType)] for use with deferred holders.
    default <T> boolean has(Supplier<? extends DataComponentType<? extends T>> componentType) {
        return get(componentType) != null;
    }

    /// Pulled up from [DataComponentHolder] and [DataComponentMap].
    default boolean has(DataComponentType<?> componentType) {
        return self().get(componentType) != null;
    }

    private DataComponentGetter self() {
        return (DataComponentGetter) this;
    }
}
