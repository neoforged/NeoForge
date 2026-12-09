/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.neoforged.neoforge.client.entity.animation.json.AnimationLoader;

public interface SpecialModelRendererBakingContextExtension {
    /// Provides access to the data-driven keyframe animations being loaded by the [AnimationLoader].
    default AnimationLoader.PendingAnimations pendingAnimations() {
        return AnimationLoader.PendingAnimations.EMPTY;
    }
}
