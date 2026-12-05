/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.material.Fluid;

public interface IAbstractBoatExtension {
    private AbstractBoat self() {
        return (AbstractBoat) this;
    }

    /**
     * Returns whether the boat can be used on the fluid.
     *
     * @param fluid the fluid
     * @return {@code true} if the boat can be used, {@code false} otherwise
     */
    default boolean canBoatInFluid(Holder<Fluid> fluid) {
        return fluid.value().supportsBoating(self());
    }
}
