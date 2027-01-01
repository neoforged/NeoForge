/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;

public interface ClockManagerExtension {
    /// Set the rate of the given clock
    default void setRate(Holder<WorldClock> definition, float rate) {}
}
