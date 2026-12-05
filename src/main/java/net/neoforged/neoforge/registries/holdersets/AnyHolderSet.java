/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.registries.holdersets;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import io.netty.handler.codec.EncoderException;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.Optionull;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.registries.BaseMappedRegistry;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

/**
 * <p>Holderset that represents all elements of a registry. Json format:</p>
 *
 * <pre>
 * {
 *   "type": "neoforge:any"
 * }
 * </pre>
 */
public final class AnyHolderSet<T> implements ICustomHolderSet<T> {
    private static final Optional<AnyHolderSet<?>> UNBOUND = Optional.of(new AnyHolderSet<>(null));

    @SuppressWarnings("unchecked")
    public static <T> Optional<AnyHolderSet<T>> unbound() {
        return UNBOUND.map(set -> (AnyHolderSet<T>) set);
    }

    @Nullable
    private final BaseMappedRegistry<T> registry;

    @ApiStatus.Internal
    public AnyHolderSet(@Nullable BaseMappedRegistry<T> registry) {
        this.registry = registry;
    }

    @Override
    public HolderSetType type() {
        return NeoForgeMod.ANY_HOLDER_SET.value();
    }

    @Override
    public Iterator<Holder<T>> iterator() {
        return this.stream().iterator();
    }

    @Override
    public Stream<Holder<T>> stream() {
        return this.registryLookup().listElements().map(Function.identity());
    }

    @Override
    public int size() {
        return (int) this.stream().count();
    }

    @Override
    public Either<TagKey<T>, List<Holder<T>>> unwrap() {
        return Either.right(this.stream().toList());
    }

    @Override
    public Optional<Holder<T>> getRandomElement(RandomSource random) {
        return Util.getRandomSafe(this.stream().toList(), random);
    }

    @Override
    public Holder<T> get(int i) {
        List<Holder<T>> holders = this.stream().toList();
        Holder<T> holder = i >= holders.size() ? null : holders.get(i);
        if (holder == null) {
            //Note: We know registry is not null here as otherwise stream would have thrown an exception
            throw new NoSuchElementException("No element " + i + " in registry " + Objects.requireNonNull(this.registry).key());
        }

        return holder;
    }

    @Override
    public boolean contains(Holder<T> holder) {
        ResourceKey<T> key = holder.keyOrNull();
        return key != null && this.registryLookup().get(key).isPresent();
    }

    @Override
    public boolean canSerializeIn(HolderOwner<T> holderOwner) {
        return true;
    }

    @Override
    public Optional<TagKey<T>> unwrapKey() {
        return Optional.empty();
    }

    @Override
    public boolean isImmediatelyResolvable() {
        //Lazily initialized similar to tags
        //TODO: Can this just return based on if it is bound?
        return false;
    }

    @Override
    public boolean isBound() {
        return this.registry != null;
    }

    private HolderLookup<T> registryLookup() {
        if (this.registry == null) {
            throw new IllegalStateException("Trying to access unbound complete HolderSet");
        }
        return this.registry;
    }

    @Override
    public String toString() {
        return "AnySet(" + Optionull.mapOrDefault(this.registry, Registry::key, "unbound") + ")";
    }

    public static class Type implements HolderSetType {
        @Override
        public <T> MapCodec<? extends ICustomHolderSet<T>> makeCodec(ResourceKey<? extends Registry<T>> registryKey, Codec<Holder<T>> holderCodec, boolean forceList) {
            return new MapCodec<AnyHolderSet<T>>() {
                @Override
                public <A> Stream<A> keys(DynamicOps<A> ops) {
                    return Stream.empty();
                }

                @Override
                public <A> DataResult<AnyHolderSet<T>> decode(DynamicOps<A> ops, MapLike<A> input) {
                    //Based on the logic of HolderSetCodec for capturing the registry
                    if (ops instanceof RegistryOps<A> registryOps) {
                        return registryOps.getter(registryKey)
                                .map(getter -> getter.getCompleteHolderSet()
                                        .map(DataResult::success)
                                        .orElseGet(() -> DataResult.error(() -> "Missing complete HolderSet for '" + registryKey.identifier() + "'")))
                                .orElseGet(() -> DataResult.error(() -> "Registry " + registryKey.identifier() + " is not available in this context"));
                    }
                    //TODO: Should this instead return an unbound any holderset?
                    return DataResult.error(() -> "Registries are not available in this context");
                }

                @Override
                public <A> RecordBuilder<A> encode(AnyHolderSet<T> input, DynamicOps<A> ops, RecordBuilder<A> prefix) {
                    return prefix;
                }
            };
        }

        @Override
        public <T> StreamCodec<RegistryFriendlyByteBuf, ? extends ICustomHolderSet<T>> makeStreamCodec(ResourceKey<? extends Registry<T>> registryKey) {
            return new StreamCodec<RegistryFriendlyByteBuf, AnyHolderSet<T>>() {
                @Override
                public AnyHolderSet<T> decode(RegistryFriendlyByteBuf buf) {
                    return buf.registries().getCompleteHolderSetOrThrow(registryKey);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, AnyHolderSet<T> holderSet) {
                    if (holderSet.registry != null && !holderSet.registry.key().equals(registryKey)) {
                        throw new EncoderException("Can not encode " + holderSet
                                + ", expected registry: " + registryKey.registry() + "/" + registryKey.identifier());
                    }
                }
            };
        }
    }
}
