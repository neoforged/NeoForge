/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.network.payload;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.ApiStatus;

/// A custom payload that allows for opening screens with additional data.
///
/// @param windowId       The window ID to use for the screen.
/// @param menuType       The menu type to open.
/// @param name           The name of the screen.
/// @param additionalData The additional data to pass to the screen.
/// @apiNote Extended version of [ClientboundOpenScreenPacket]
@ApiStatus.Internal
public record AdvancedOpenScreenPayload(int windowId, MenuType<?> menuType, Component name, byte[] additionalData) implements CustomPacketPayload {
    public static final Type<AdvancedOpenScreenPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(NeoForgeMod.MOD_ID, "advanced_open_screen"));
    /// @implNote Based on [ClientboundOpenScreenPacket#STREAM_CODEC]
    public static final StreamCodec<RegistryFriendlyByteBuf, AdvancedOpenScreenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.CONTAINER_ID, AdvancedOpenScreenPayload::windowId,
            ByteBufCodecs.registry(Registries.MENU), AdvancedOpenScreenPayload::menuType,
            ComponentSerialization.TRUSTED_STREAM_CODEC, AdvancedOpenScreenPayload::name,
            ByteBufCodecs.BYTE_ARRAY, AdvancedOpenScreenPayload::additionalData,
            AdvancedOpenScreenPayload::new);

    @Override
    public Type<AdvancedOpenScreenPayload> type() {
        return TYPE;
    }
}
