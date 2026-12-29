/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.event;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/// Fired while a game test world is being set up, before its level is loaded: the deterministic
/// game rules - mob spawning and weather cycling off - that the game test server and the client
/// game test runner apply to their world. Modders can adjust the game rules to fit their own
/// tests; the feature flags of the test world are fixed at construction and stay deterministic.
///
/// Fires on the Mod bus, see {@link IModBusEvent}.
public class GameTestRulesSetupEvent extends Event implements IModBusEvent {
    private final GameRules rules;
    private final MinecraftServer server;
    private final boolean clientGameTestRun;

    public GameTestRulesSetupEvent(GameRules rules, MinecraftServer server, boolean clientGameTestRun) {
        this.rules = rules;
        this.server = server;
        this.clientGameTestRun = clientGameTestRun;
    }

    /// @return the game rules being set up; change them to configure the game test world
    public GameRules getRules() {
        return rules;
    }

    /// @return the server whose game test world is being set up
    public MinecraftServer getServer() {
        return server;
    }

    /// @return whether this is a client game test run against the integrated server, rather than a
    ///         dedicated game test server run
    public boolean isClientGameTestRun() {
        return clientGameTestRun;
    }
}
