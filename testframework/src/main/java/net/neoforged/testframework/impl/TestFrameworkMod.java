/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.impl;

import com.mojang.serialization.MapCodec;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.testframework.condition.TestEnabledIngredient;
import net.neoforged.testframework.condition.TestEnabledLootCondition;

@Mod("testframework")
public class TestFrameworkMod {
    public static final DeferredRegister<MapCodec<? extends LootItemCondition>> LOOT_CONDITIONS = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, "testframework");
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<? extends LootItemCondition>> TEST_ENABLED = LOOT_CONDITIONS.register("test_enabled", () -> TestEnabledLootCondition.CODEC);

    public static final DeferredRegister<IngredientType<?>> INGREDIENTS = DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, "testframework");
    public static final DeferredHolder<IngredientType<?>, IngredientType<TestEnabledIngredient>> TEST_ENABLED_INGREDIENT = INGREDIENTS.register("test_enabled", () -> new IngredientType<>(TestEnabledIngredient.CODEC));

    public static final DeferredRegister<MapCodec<? extends GameTestInstance>> TEST_INSTANCES = DeferredRegister.create(Registries.TEST_INSTANCE_TYPE, "testframework");
    public static final DeferredHolder<MapCodec<? extends GameTestInstance>, MapCodec<GameTestRegistration.Instance>> DELEGATING_INSTANCE = TEST_INSTANCES.register("delegate_to_test", () -> GameTestRegistration.Instance.CODEC);

    public static final DeferredRegister<SerializableArgument.Type<?>> ARGUMENT_TYPES = DeferredRegister.create(Registries.COMMAND_ARGUMENT_TYPE, "testframework");
    public static final DeferredHolder<SerializableArgument.Type<?>, SerializableArgument.Type<TestResultArgument>> TEST_RESULT_ARGUMENT = ARGUMENT_TYPES.register("test_result", () -> TestResultArgument.TYPE);

    public TestFrameworkMod(IEventBus bus) {
        LOOT_CONDITIONS.register(bus);
        INGREDIENTS.register(bus);
        TEST_INSTANCES.register(bus);
        ARGUMENT_TYPES.register(bus);
    }
}
