/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.impl.reg;

import com.google.common.collect.ListMultimap;
import com.google.common.collect.Multimaps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;
import net.neoforged.neoforge.data.event.GlobalDatapackRegistryGatherer;
import net.neoforged.neoforge.data.event.PackGatherer;
import net.neoforged.neoforge.data.loading.RegistryPackGatherer;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.neoforged.neoforge.resource.JarContentsPackResources;
import net.neoforged.testframework.registration.DeferredAttachmentTypes;
import net.neoforged.testframework.registration.DeferredBlocks;
import net.neoforged.testframework.registration.DeferredEntityTypes;
import net.neoforged.testframework.registration.DeferredItems;
import net.neoforged.testframework.registration.RegistrationHelper;
import org.jspecify.annotations.Nullable;

public class RegistrationHelperImpl implements RegistrationHelper {
    private ModContainer owner;

    public RegistrationHelperImpl(String modId) {
        this.modId = modId;
    }

    private interface DataGenProvider<T extends DataProvider> {
        T create(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, DataGenerator generator, String modId, List<Consumer<T>> consumers);
    }

    private static final Map<Class<?>, DataGenProvider<?>> PROVIDERS;
    static {
        final Map<Class<?>, DataGenProvider<?>> providers = new IdentityHashMap<>();
        class ProviderRegistrar {
            <T extends DataProvider> void register(Class<T> type, DataGenProvider<T> provider) {
                providers.put(type, provider);
            }
        }
        final var reg = new ProviderRegistrar();

        reg.register(LanguageProvider.class, (output, registries, generator, modId, consumers) -> new LanguageProvider(output, "en_us") {
            @Override
            protected void addTranslations() {
                consumers.forEach(c -> c.accept(this));
            }
        });
        reg.register(GlobalLootModifierProvider.class, (output, registries, generator, modId, consumers) -> new GlobalLootModifierProvider(output, registries) {
            @Override
            protected void start() {
                consumers.forEach(c -> c.accept(this));
            }
        });

        PROVIDERS = Map.copyOf(providers);
    }

    private final String modId;
    private final ListMultimap<Class<?>, Consumer<? extends DataProvider>> clientProviders = Multimaps.newListMultimap(new IdentityHashMap<>(), ArrayList::new);
    private final ListMultimap<Class<?>, Consumer<? extends DataProvider>> serverProviders = Multimaps.newListMultimap(new IdentityHashMap<>(), ArrayList::new);
    private final List<Consumer<GlobalDatapackRegistryGatherer>> registryGatherers = new ArrayList<>();
    private final ListMultimap<@Nullable String, Consumer<PackGatherer.WithRegistries>> directClientProviders = Multimaps.newListMultimap(new HashMap<>(), ArrayList::new);
    private final ListMultimap<@Nullable String, Consumer<PackGatherer.WithRegistries>> directServerProviders = Multimaps.newListMultimap(new HashMap<>(), ArrayList::new);
    private final Map<ResourceKey<? extends Registry<?>>, DeferredRegister<?>> registrars = new ConcurrentHashMap<>();
    @Nullable
    private RegistrySetBuilder worldRegistrySetBuilder;
    @Nullable
    private RegistrySetBuilder reloadableRegistrySetBuilder;

    @Override
    public <T> DeferredRegister<T> registrar(ResourceKey<Registry<T>> registry) {
        return (DeferredRegister<T>) registrars.computeIfAbsent(registry, k -> {
            final var dr = DeferredRegister.create(registry, modId);
            if (this.bus != null) dr.register(bus);
            return dr;
        });
    }

    private DeferredBlocks blocks;

    @Override
    public DeferredBlocks blocks() {
        if (blocks == null) {
            blocks = new DeferredBlocks(modId, this);
            registrars.put(Registries.BLOCK, blocks);
            if (this.bus != null) blocks.register(bus);
        }
        return blocks;
    }

    private DeferredItems items;

    @Override
    public DeferredItems items() {
        if (items == null) {
            items = new DeferredItems(modId, this);
            registrars.put(Registries.ITEM, items);
            if (this.bus != null) items.register(bus);
        }
        return items;
    }

    private DeferredEntityTypes entityTypes;

    @Override
    public DeferredEntityTypes entityTypes() {
        if (entityTypes == null) {
            entityTypes = new DeferredEntityTypes(modId, this);
            registrars.put(Registries.ENTITY_TYPE, entityTypes);
            if (this.bus != null) entityTypes.register(bus);
        }
        return entityTypes;
    }

    private final DeferredRegistrar<AttachmentType<?>, DeferredAttachmentTypes> attachments = new DeferredRegistrar<>((namespace, reg) -> new DeferredAttachmentTypes(namespace));

    @Override
    public DeferredAttachmentTypes attachments() {
        return attachments.get();
    }

    @Override
    public <M extends DataMapType<?, ?>> M registerDataMap(M map) {
        eventListeners().accept((final RegisterDataMapTypesEvent event) -> event.register((DataMapType) map));
        return map;
    }

    @Override
    public <R, T extends R> DeferredHolder<R, T> register(ResourceKey<? extends Registry<R>> registry, String name, BiFunction<Registry<R>, Identifier, T> registrar) {
        var key = Identifier.fromNamespaceAndPath(modId, name);
        var dh = DeferredHolder.<R, T>create(registry, key);
        eventListeners().accept((final RegisterEvent event) -> {
            if (event.getRegistryKey() == registry) {
                registrar.apply((Registry<R>) event.getRegistry(), key);
            }
        });
        return dh;
    }

    @Override
    public String modId() {
        return modId;
    }

    @Override
    public String registerSubpack(String name) {
        final String newName = modId + "_" + name;
        eventListeners().accept((final AddPackFindersEvent event) -> {
            if (event.getPackType() == PackType.SERVER_DATA) {
                event.addRepositorySource(acceptor -> acceptor.accept(
                        new Pack(
                                new PackLocationInfo(newName, Component.literal(newName), PackSource.BUILT_IN, Optional.empty()),
                                new JarContentsPackResources.JarContentsResourcesSupplier(
                                        owner.getModInfo().getOwningFile().getFile().getContents(), newName),
                                new Pack.Metadata(
                                        Component.empty(),
                                        PackCompatibility.COMPATIBLE,
                                        FeatureFlags.DEFAULT_FLAGS,
                                        List.of(),
                                        true),
                                new PackSelectionConfig(true, Pack.Position.TOP, true))));
            }
        });
        return newName;
    }

    @Override
    public <T extends DataProvider> void serverProvider(Class<T> type, Consumer<T> consumer) {
        serverProviders.put(type, consumer);
    }

    @Override
    public <T extends DataProvider> void clientProvider(Class<T> type, Consumer<T> consumer) {
        clientProviders.put(type, consumer);
    }

    @Override
    public <T extends DataProvider> void addClientProvider(DataProvider.Factory<T> factory) {
        directClientProviders.put(null, pack -> pack.addProvider(factory));
    }

    @Override
    public <T extends DataProvider> void addClientProvider(PackGatherer.FactoryWithRegistries<T> factory) {
        directClientProviders.put(null, pack -> pack.addProvider(factory));
    }

    @Override
    public <T extends DataProvider> void addServerProvider(DataProvider.Factory<T> factory) {
        directServerProviders.put(null, pack -> pack.addProvider(factory));
    }

    @Override
    public <T extends DataProvider> void addServerProvider(PackGatherer.FactoryWithRegistries<T> factory) {
        directServerProviders.put(null, pack -> pack.addProvider(factory));
    }

    @Override
    public void clientSubpack(String path, Consumer<PackGatherer.WithRegistries> subpack) {
        directClientProviders.put(path, subpack);
    }

    @Override
    public void serverSubpack(String path, Consumer<PackGatherer.WithRegistries> subpack) {
        directServerProviders.put(path, subpack);
    }

    @Override
    public void registries(Consumer<GlobalDatapackRegistryGatherer> consumer) {
        registryGatherers.add(consumer);
    }

    private IEventBus bus;

    @Override
    public void register(IEventBus bus, ModContainer container) {
        this.bus = bus;
        this.owner = container;
        bus.addListener(this::gatherRegistries);
        bus.addListener(this::gatherServer);
        bus.addListener(this::gatherClient);
        listeners.forEach(bus::addListener);
        registrars.values().forEach(r -> r.register(bus));
    }

    private final List<Consumer<? extends Event>> listeners = new ArrayList<>();

    @Override
    public Consumer<Consumer<? extends Event>> eventListeners() {
        return bus == null ? listeners::add : bus::addListener;
    }

    private void gatherRegistries(final GatherDataRegistryEntriesEvent event) {
        registryGatherers.forEach(c -> c.accept(event));
    }

    private void gatherServer(final GatherDataEvent.Server event) {
        gather(event, serverProviders, directServerProviders);
    }

    private void gatherClient(final GatherDataEvent.Client event) {
        gather(event, clientProviders, directClientProviders);
    }

    private <T extends GatherDataEvent> void gather(final T event, ListMultimap<Class<?>, Consumer<? extends DataProvider>> providers, ListMultimap<@Nullable String, Consumer<PackGatherer.WithRegistries>> directProviders) {
        providers.asMap().forEach((cls, cons) -> event.addProvider((output, registries) -> PROVIDERS.get(cls).create(
                output.withModId(modId), registries, event.getGenerator(), modId, (List) cons)));

        directProviders.asMap().forEach((path, packConsumers) -> {
            PackGatherer.WithRegistries pack;
            if (path == null) {
                // If `null`, create a wrapper around the default pack generator to prevent name collisions
                pack = RegistryPackGatherer.create(event.getGenerator().getPackGenerator(true, this.modId), event.registries());
            } else {
                // Otherwise create the subpack
                pack = event.subpack(path);
            }
            PackGatherer.WithRegistries modIdAwarePack = new WrappedPackGatherer(pack, this.modId);
            packConsumers.forEach(packConsumer -> packConsumer.accept(modIdAwarePack));
        });
    }

    private record WrappedPackGatherer(WithRegistries delegate, String modId) implements PackGatherer.WithRegistries {
        @Override
        public CompletableFuture<HolderLookup.Provider> registries() {
            return this.delegate.registries();
        }

        @Override
        public <T extends DataProvider> T addProvider(DataProvider.Factory<T> factory) {
            return this.delegate.addProvider(output -> factory.create(output.withModId(this.modId)));
        }
    }

    private final class DeferredRegistrar<R, T extends DeferredRegister<R>> implements Supplier<T> {
        private final BiFunction<String, RegistrationHelper, T> factory;

        private T cached;

        private DeferredRegistrar(BiFunction<String, RegistrationHelper, T> factory) {
            this.factory = factory;
        }

        @Override
        public T get() {
            if (cached == null) {
                cached = factory.apply(RegistrationHelperImpl.this.modId, RegistrationHelperImpl.this);
                registrars.put(cached.getRegistryKey(), cached);
                if (RegistrationHelperImpl.this.bus != null) cached.register(bus);
            }
            return cached;
        }
    }
}
