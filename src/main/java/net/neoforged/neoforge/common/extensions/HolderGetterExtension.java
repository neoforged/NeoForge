/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Optional;
import net.minecraft.core.HolderGetter;
import net.neoforged.neoforge.registries.holdersets.AnyHolderSet;

public interface HolderGetterExtension<T> {
    //TODO: Default to empty? Currently not to make it easier to see what things might need a non empty default
    Optional<AnyHolderSet<T>> getCompleteHolderSet();

    default AnyHolderSet<T> getCompleteHolderSetOrThrow() {
        return this.getCompleteHolderSet().orElseThrow(() -> new IllegalStateException("The complete HolderSet (AnyHolderSet) is missing"));
    }

    private HolderGetter.Provider self() {
        return (HolderGetter.Provider) this;
    }
}
