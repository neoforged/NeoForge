/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import io.netty.channel.ChannelHandlerContext;
import java.util.function.Consumer;
import net.minecraft.network.protocol.BundlerInfo;
import net.minecraft.network.protocol.Packet;

public interface BundlerInfoExtension {
    /// Unwraps and flattens a bundle packet, then sends the packets contained in the bundle, bracketing them in delimiter packets if need be.
    ///
    /// @param bundlePacket The bundle packet to write.
    /// @param packetSender The packet sender.
    /// @param context      The network context.
    /// @implNote This implementation should filter out packets which are not sendable on the current context, however to preserve compatibility the default implementation does not do this.
    @SuppressWarnings("deprecation")
    default void unbundlePacket(Packet<?> bundlePacket, Consumer<Packet<?>> packetSender, ChannelHandlerContext context) {
        self().unbundlePacket(bundlePacket, packetSender);
    }

    private BundlerInfo self() {
        return (BundlerInfo) this;
    }
}
