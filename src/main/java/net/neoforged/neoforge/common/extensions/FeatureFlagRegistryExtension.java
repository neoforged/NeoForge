/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import com.google.common.base.Preconditions;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlag;

public interface FeatureFlagRegistryExtension {
    Map<Identifier, FeatureFlag> getAllFlags();

    /// {@return the feature flag with the given name}
    default FeatureFlag getFlag(Identifier name) {
        return Preconditions.checkNotNull(getAllFlags().get(name), "Flag %s was not registered", name);
    }

    /// {@return whether this registry contains any modded feature flags}
    default boolean hasAnyModdedFlags() {
        return getAllFlags().values().stream().anyMatch(FeatureFlag::isModded);
    }
}
