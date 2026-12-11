/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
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
                    .replaceable()
                    .noCollision()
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
            () -> new PotionFluid(Fluid.Properties.of().bucketItem(BUCKET.key())));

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
    }
}
