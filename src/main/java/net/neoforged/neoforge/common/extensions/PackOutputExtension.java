/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Objects;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.data.loading.ModIdAwarePackOutput;
import org.jspecify.annotations.Nullable;

public interface PackOutputExtension {
    /// {@return the mod ID owning this output}
    default @Nullable String getModId() {
        return null;
    }

    /// {@return the mod ID owning this output if known, else throws an exception}
    default String getModIdOrThrow() {
        return Objects.requireNonNull(getModId(), "Mod ID not specified");
    }

    /// {@return the mod ID owning this output if known, else returns {@value Identifier#DEFAULT_NAMESPACE}}
    default String getModIdOrDefault() {
        return Objects.requireNonNullElse(getModId(), Identifier.DEFAULT_NAMESPACE);
    }

    /// {@return a derived pack output with the given mod ID as its owner}
    default PackOutput withModId(String modId) {
        if (modId.equals(getModId())) {
            return self();
        }
        return new ModIdAwarePackOutput(self().getOutputFolder(), modId);
    }

    private PackOutput self() {
        return (PackOutput) this;
    }
}
