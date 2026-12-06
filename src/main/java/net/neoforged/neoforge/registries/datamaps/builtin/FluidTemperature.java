/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.registries.datamaps.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;

/// Data map value for [fluid temperatures][NeoForgeDataMaps#FLUID_TEMPERATURES].
///
/// @param kelvin The temperature of the fluid in Kelvin.
public record FluidTemperature(int kelvin) {
    public static final Codec<FluidTemperature> KELVIN_CODEC = ExtraCodecs.NON_NEGATIVE_INT
            .xmap(FluidTemperature::new, FluidTemperature::kelvin);
    public static final Codec<FluidTemperature> CODEC = Codec.withAlternative(
            RecordCodecBuilder.create(in -> in.group(
                    ExtraCodecs.NON_NEGATIVE_INT.fieldOf("temperature").forGetter(FluidTemperature::kelvin)).apply(in, FluidTemperature::new)),
            KELVIN_CODEC);
    public static final int WATER_TEMPERATURE = 300;
    public static final int LAVA_TEMPERATURE = 1300;

    /// {@return the temperature of the fluid in degree Celcius}
    public int celcius() {
        return kelvin - 273;
    }

    /// {@return the temperature of the fluid in degree Fahrenheit}
    public int fahrenheit() {
        return Math.round((kelvin - 273) * 9F / 5F + 32);
    }
}
