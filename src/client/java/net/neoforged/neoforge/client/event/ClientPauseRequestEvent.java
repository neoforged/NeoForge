/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.event;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;

/// Fired when the game is about to pause through {@link net.minecraft.client.Minecraft#pauseGame},
/// before the pause menu replaces the current screen.
///
/// This is a request, not a state change: cancelling it prevents the pause entirely, leaving the
/// game clock running and the current screen in place. The pause state change itself is signalled
/// by {@link ClientPauseChangeEvent}, which fires only at the tail of the client tick where the
/// pause state actually changes.
///
/// This event is fired on the {@linkplain NeoForge#EVENT_BUS main Forge event bus},
/// only on the {@linkplain LogicalSide#CLIENT logical client}.
public class ClientPauseRequestEvent extends Event implements ICancellableEvent {
}
