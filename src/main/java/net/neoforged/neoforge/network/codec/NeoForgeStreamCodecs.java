/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.network.codec;

import com.mojang.serialization.Codec;
import io.netty.handler.codec.DecoderException;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.NullOps;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.Lazy;

public final class NeoForgeStreamCodecs {
    public static <B, V> StreamCodec<B, V> lazy(Supplier<StreamCodec<B, V>> streamCodecSupplier) {
        return new LazyStreamCodec<>(streamCodecSupplier);
    }

    private static class LazyStreamCodec<B, V> implements StreamCodec<B, V> {
        private final Lazy<StreamCodec<B, V>> delegate;

        public LazyStreamCodec(Supplier<StreamCodec<B, V>> streamCodecSupplier) {
            delegate = Lazy.of(streamCodecSupplier);
        }

        @Override
        public void encode(B buf, V value) {
            delegate.get().encode(buf, value);
        }

        @Override
        public V decode(B buf) {
            return delegate.get().decode(buf);
        }
    }

    /// Based on vanilla's [ItemStack#validatedStreamCodec(StreamCodec)]
    /// 
    /// @param streamCodec        Stream codec to validate.
    /// @param codec              Codec to use to validate the stream codec's output.
    /// @param noValidationNeeded Check to see if validation can be skipped (for example if the object is empty)
    public static <V> StreamCodec<RegistryFriendlyByteBuf, V> validatedStreamCodec(StreamCodec<? super RegistryFriendlyByteBuf, V> streamCodec, Codec<V> codec,
            Predicate<V> noValidationNeeded) {
        return new StreamCodec<>() {
            @Override
            public V decode(RegistryFriendlyByteBuf input) {
                V value = streamCodec.decode(input);
                if (!noValidationNeeded.test(value)) {
                    RegistryOps<Unit> ops = input.registries().createSerializationContext(NullOps.INSTANCE);
                    codec.encodeStart(ops, value).getOrThrow(DecoderException::new);
                }
                return value;
            }

            @Override
            public void encode(RegistryFriendlyByteBuf output, V value) {
                streamCodec.encode(output, value);
            }
        };
    }

    /**
     * Creates a stream codec to encode and decode a {@link ResourceKey} that identifies a registry.
     */
    public static <B extends FriendlyByteBuf> StreamCodec<B, ResourceKey<? extends Registry<?>>> registryKey() {
        return StreamCodec.of(FriendlyByteBuf::writeResourceKey, FriendlyByteBuf::readRegistryKey);
    }

    /**
     * Creates a stream codec that uses different implementation depending on the {@link net.neoforged.neoforge.network.connection.ConnectionType}.
     * Should be used to keep vanilla connection compatibility.
     */
    public static <V> StreamCodec<RegistryFriendlyByteBuf, V> connectionAware(
            StreamCodec<? super RegistryFriendlyByteBuf, V> neoForgeCodec,
            StreamCodec<? super RegistryFriendlyByteBuf, V> otherCodec) {
        return new StreamCodec<>() {
            @Override
            public V decode(RegistryFriendlyByteBuf buf) {
                return switch (buf.getConnectionType()) {
                    case NEOFORGE -> neoForgeCodec.decode(buf);
                    case OTHER -> otherCodec.decode(buf);
                };
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, V value) {
                switch (buf.getConnectionType()) {
                    case NEOFORGE -> neoForgeCodec.encode(buf, value);
                    case OTHER -> otherCodec.encode(buf, value);
                }
            }
        };
    }

    /**
     * Similar to {@link StreamCodec#unit(Object)}, but without checks for the value to be encoded.
     */
    public static <B, V> StreamCodec<B, V> uncheckedUnit(final V defaultValue) {
        return new StreamCodec<>() {
            @Override
            public V decode(B buf) {
                return defaultValue;
            }

            @Override
            public void encode(B buf, V value) {}
        };
    }
}
