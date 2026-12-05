/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Optional;
import net.minecraft.core.HolderSet;

public interface HolderGetterExtension<T> {

    //Note: not defaulted to make it easier to find new places to patch between mc versions, but uses a normal holderset so multiloader mods can easily just default it in their common class
    Optional<HolderSet<T>> getCompleteHolderSet();

    default HolderSet<T> getCompleteHolderSetOrThrow() {
        return this.getCompleteHolderSet().orElseThrow(() -> new IllegalStateException("The complete HolderSet (AnyHolderSet) is missing"));
    }
}
