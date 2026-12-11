/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.model.item.DynamicFluidContainerModel;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.transfer.fluid.BucketResourceHandler;
import net.neoforged.testframework.TestFramework;
import net.neoforged.testframework.registration.RegistrationHelper;

interface PotionFluidSetup {
    String ID = "neotests_entity_fluids";

    RegistrationHelper REGISTRATION = RegistrationHelper.create("neotests_entity_fluids");

    DeferredBlock<PotionLiquidBlock> BLOCK = REGISTRATION.blocks().registerBlock(
            "potion",
            PotionLiquidBlock::new,
            properties -> properties
                    .mapColor(MapColor.WATER)
                    .replaceable()
                    .noCollision()
                    .strength(100F)
                    .pushReaction(PushReaction.POPPED)
                    .noLootTable()
                    .liquid()
                    .noSound());

    DeferredItem<PotionBucketItem> BUCKET = REGISTRATION.items().registerItem(
            "potion_bucket",
            PotionBucketItem::new,
            properties -> properties
                    .craftRemainder(Items.BUCKET)
                    .stacksTo(1)
                    .component(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                    .dispensed(DispenseBehaviorIds.FILLED_BUCKET));

    DeferredHolder<Fluid, PotionFluid> FLUID = REGISTRATION.registrar(Registries.FLUID).register(
            "potion",
            () -> new PotionFluid(Fluid.Properties.of()
                    .bucketItem(BUCKET.key())
                    .soundEvent(SoundEvents.BUCKET_FILL)
                    .explosionResistance(100F)
                    .drag(.8F)
                    .fogType(FogType.WATER)
                    .useCameraPositionForFogDetection()
                    .fallDistanceMultiplier(0F)
                    .dripstoneTransferProbability(PointedDripstoneBlock.MINIMUM_TRANSFER_PROBABILITY_PER_RANDOM_TICK)
                    .pathfindable()
                    .applyExtendedWaterProperties()
                    .dripstoneTransfer(
                            PointedDripstoneBlock.MINIMUM_TRANSFER_PROBABILITY_PER_RANDOM_TICK,
                            ParticleTypes.DRIPPING_DRIPSTONE_WATER,
                            BLOCK,
                            SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON)
                    .descriptionId(BLOCK.getId().toLanguageKey("fluid"))));

    DeferredHolder<BlockEntityType<?>, BlockEntityType<PotionLiquidBlockEntity>> BLOCK_ENTITY_TYPE = REGISTRATION.registrar(Registries.BLOCK_ENTITY_TYPE).register(
            "potion",
            () -> new BlockEntityType<>(PotionLiquidBlockEntity::new, BLOCK.value()));

    static void register(TestFramework framework) {
        REGISTRATION.register(framework.modEventBus(), framework.container());
        var events = REGISTRATION.eventListeners();

        events.accept((RegisterCapabilitiesEvent event) -> event.registerItem(
                Capabilities.Fluid.ITEM,
                (_, access) -> new BucketResourceHandler(access),
                BUCKET));

        REGISTRATION.registrar(Registries.CREATIVE_MODE_TAB).register(
                "potion_buckets",
                () -> CreativeModeTab.builder()
                        .icon(() -> new ItemStack(BUCKET.value()))
                        .title(Component.literal("Potion Buckets"))
                        .displayItems((parameters, output) -> parameters
                                .holders()
                                .lookupOrThrow(Registries.POTION)
                                .filterFeatures(parameters.enabledFeatures())
                                .listElements()
                                .map(potion -> PotionContents.createItemStack(BUCKET.value(), potion))
                                .forEach(output::accept))
                        .build());

        REGISTRATION.addClientProvider(event -> event.createProvider((output, lookupProvider) -> new TagsProvider<>(output, Registries.BLOCK, lookupProvider, ID) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                tag(BlockTags.WASHED_AWAY_BY_FLUIDS).add(BLOCK.key());
            }
        }));

        REGISTRATION.addClientProvider(event -> event.createProvider((output, lookupProvider) -> new TagsProvider<>(output, Registries.FLUID, lookupProvider, ID) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                // tag(FluidTags.ENTITY_FLOATABLE).add(FLUID.key()); // duplicate file moved to resources rather than datagen
                tag(Tags.Fluids.POTION).add(FLUID.key());
            }
        }));

        REGISTRATION.addClientProvider(event -> event.createProvider((output, lookupProvider) -> new TagsProvider<>(output, Registries.ITEM, lookupProvider, ID) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                tag(Tags.Items.BUCKETS).add(BUCKET.key());
            }
        }));

        REGISTRATION.addClientProvider(event -> event.createProvider(output -> new ModelProvider(output, ID) {
            @Override
            protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
                blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(
                        BLOCK.value(),
                        BlockModelGenerators.plainVariant(ModelTemplates.PARTICLE_ONLY.create(
                                BLOCK.value(),
                                // source texture from fluid model
                                TextureMapping.particle(new Material(Identifier.withDefaultNamespace("block/water_still"))),
                                blockModels.modelOutput))));

                itemModels.itemModelOutput.accept(
                        BUCKET.value(),
                        new DynamicFluidContainerModel.Unbaked(
                                new DynamicFluidContainerModel.Textures(
                                        Optional.empty(),
                                        Optional.of(new Material(ModelLocationUtils.getModelLocation(Items.BUCKET))),
                                        Optional.of(new Material(Identifier.fromNamespaceAndPath(NeoForgeMod.MOD_ID, "item/mask/bucket_fluid_drip"))),
                                        Optional.empty()),
                                FLUID.value(),
                                false,
                                false,
                                false,
                                false));
            }

            @Override
            protected Stream<? extends Holder<Block>> getKnownBlocks() {
                return Stream.of(BLOCK);
            }

            @Override
            protected Stream<? extends Holder<Item>> getKnownItems() {
                return Stream.of(BUCKET);
            }
        }));
    }
}
