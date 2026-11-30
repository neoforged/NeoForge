/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.fluids;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;

@FunctionalInterface
public interface InFluidPredicate<E extends Entity> {
    boolean test(E entity, Fluid fluid, double height);
}
