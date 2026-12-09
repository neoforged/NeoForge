/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface CustomPacketPayloadExtension {
    /// {@return the vanilla clientbound packet representation of this payload}
    default ClientboundCustomPayloadPacket toVanillaClientbound() {
        return new ClientboundCustomPayloadPacket(self());
    }

    /// {@return the vanilla serverbound packet representation of this payload}
    default ServerboundCustomPayloadPacket toVanillaServerbound() {
        return new ServerboundCustomPayloadPacket(self());
    }

    private CustomPacketPayload self() {
        return (CustomPacketPayload) this;
    }
}
