/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.fluids;

import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/// A record that holds some information to let a fluid fill cauldrons below when dripping from Pointed Dripstone stalactites.
///
/// @param dripParticle   The particle that spawns randomly from the tip of the Pointed Dripstone when this fluid is above it
/// @param filledCauldron The block the Pointed Dripstone should replace an empty cauldron with when it successfully tries to fill the cauldron
public record DripstoneDripInfo(@Nullable ParticleOptions dripParticle, Supplier<? extends Block> filledCauldron) {}
