/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.world.phys.AABB;

public interface AABBExtension {
    /// Holds the infinite AABB
    AABB INFINITE = new AABB(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);

    /// {@return true if this AABB is infinite in all directions}
    default boolean isInfinite() {
        return self() == INFINITE || (Double.isInfinite(self().minX) && Double.isInfinite(self().minY) && Double.isInfinite(self().minZ)
                && Double.isInfinite(self().maxX) && Double.isInfinite(self().maxY) && Double.isInfinite(self().maxZ));
    }

    private AABB self() {
        return (AABB) this;
    }
}
