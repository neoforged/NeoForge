/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.core.RegistrySetBuilder;
import net.neoforged.neoforge.common.data.RegistriesWithConditions;

public interface RegistrySetBuilderPatchedRegistriesExtension {
    default RegistriesWithConditions patchesWithConditions() {
        return new RegistriesWithConditions(self().patches(), self().conditionsByRegistry());
    }

    private RegistrySetBuilder.PatchedRegistries self() {
        return (RegistrySetBuilder.PatchedRegistries) this;
    }
}
