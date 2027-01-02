/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.gametest;

import net.minecraft.util.Util;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.gamerules.GameRules;

/// Deterministic game rules for game test worlds: mob spawning and weather cycling are disabled,
/// the same conditions the vanilla game test server applies to its own world. Shared by the game
/// test server and the client game test runner, so both run against identical world rules.
/// Modders can adjust them through
/// {@link net.neoforged.neoforge.event.GameTestRulesSetupEvent} before the world loads.
public final class GameTestRules {
    private static final FeatureFlagSet TEST_FEATURE_FLAGS = FeatureFlags.REGISTRY
            .allFlags()
            .subtract(FeatureFlagSet.of(FeatureFlags.REDSTONE_EXPERIMENTS, FeatureFlags.MINECART_IMPROVEMENTS));

    private GameTestRules() {}

    /// @return new {@link GameRules} with the deterministic test rules applied
    public static GameRules create() {
        return Util.make(new GameRules(TEST_FEATURE_FLAGS), GameTestRules::apply);
    }

    /// Applies the deterministic test rules to the given rules.
    public static void apply(GameRules rules) {
        rules.set(GameRules.SPAWN_MOBS, false, null);
        rules.set(GameRules.ADVANCE_WEATHER, false, null);
    }
}
