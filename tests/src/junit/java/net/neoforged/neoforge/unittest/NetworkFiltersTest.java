/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.unittest;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.local.LocalChannel;
import java.util.concurrent.CountDownLatch;
import net.minecraft.network.Connection;
import net.minecraft.network.HandlerNames;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.filters.NetworkFilters;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import org.junit.jupiter.api.Test;

class NetworkFiltersTest {
    private static final String VANILLA_FILTER = "neoforge:vanilla_filter";

    /// The server injects the filters from the event loop when it changes the outbound protocol, and right after that from the server thread.
    @Test
    void filtersInjectedFromAnotherThreadWaitForTheEventLoop() throws Exception {
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new LocalChannel();
        channel.pipeline()
                .addLast(HandlerNames.ENCODER, new ChannelOutboundHandlerAdapter())
                .addLast(HandlerNames.PACKET_HANDLER, connection);
        EventLoopGroupHolder.local().eventLoopGroup().register(channel).sync();
        var eventLoop = channel.eventLoop();
        var release = new CountDownLatch(1);
        try {
            eventLoop.submit(() -> channel.pipeline().fireChannelActive()).sync();
            ChannelAttributes.setPayloadSetup(connection, NetworkPayloadSetup.empty());
            ChannelAttributes.setConnectionType(connection, ConnectionType.OTHER);

            // Keep the event loop busy, so that this thread gets to inject the filters before the event loop does
            eventLoop.submit(() -> release.await(5, SECONDS));
            var injection = eventLoop.submit(() -> NetworkFilters.injectIfNecessary(connection));
            NetworkFilters.injectIfNecessary(connection);
            assertThat(channel.pipeline().names()).doesNotContain(VANILLA_FILTER);

            release.countDown();
            injection.sync();
            eventLoop.submit(() -> {}).sync();
            assertThat(channel.pipeline().names()).containsOnlyOnce(VANILLA_FILTER);
        } finally {
            release.countDown();
            channel.close().sync();
        }
    }
}
