/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.unittest;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import net.minecraft.network.PacketBundleUnpacker;
import net.minecraft.network.protocol.BundlerInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundleDelimiterPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.GamePacketTypes;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import org.junit.jupiter.api.Test;

class BundlePacketFilteringTest {
    private record UnknownPayload() implements CustomPacketPayload {
        static final Type<UnknownPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("neotests", "unknown_payload"));

        @Override
        public Type<UnknownPayload> type() {
            return TYPE;
        }
    }

    @Test
    void bundleWithOnlyFilteredPacketsIsSentAsEmptyBundle() {
        var bundlerInfo = BundlerInfo.createForPacket(GamePacketTypes.CLIENTBOUND_BUNDLE, ClientboundBundlePacket::new, new ClientboundBundleDelimiterPacket());
        var channel = new EmbeddedChannel(new PacketBundleUnpacker(bundlerInfo));
        // The connection has not negotiated the payload's channel, so the payload gets filtered out of the bundle
        channel.attr(ChannelAttributes.PAYLOAD_SETUP).set(NetworkPayloadSetup.empty());

        try {
            channel.writeOutbound(new ClientboundBundlePacket(List.<Packet<? super ClientGamePacketListener>>of(new ClientboundCustomPayloadPacket(new UnknownPayload()))));

            assertThat(channel.outboundMessages())
                    .hasSize(2)
                    .allMatch(ClientboundBundleDelimiterPacket.class::isInstance);
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
