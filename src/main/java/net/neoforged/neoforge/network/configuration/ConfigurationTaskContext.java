/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.network.configuration;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.server.MinecraftServer;

public enum ConfigurationTaskContext implements Function<ServerConfigurationPacketListener, Executor> {
    /**
     * The configuration task should run on the server thread.
     */
    SERVER {
        @Override
        public Executor apply(ServerConfigurationPacketListener listener) {
            MinecraftServer server = listener.getMinecraftServer();
            return task -> {
                try {
                    // TODO: is it better to use this one, or that one?
                    // listener.getPacketProcessor().scheduleIfPossible(task);
                    server.executeIfPossible(task);
                } catch (RejectedExecutionException e) {
                    throw SHUTTING_DOWN;
                }
            };
        }
    },
    /**
     * The configuration task should run on the network thread.
     */
    NETWORK {
        @Override
        public Executor apply(ServerConfigurationPacketListener listener) {
            // Neo: W(channel) -> transition to configuration -> start task, R(channel)
            // Neo: Netty constraints: channel is never null-ed, event loop is never null-ed
            // Neo: Minecraft constraints: channel is never deregistered and reregistered
            // Neo: Reconsider implementation when above assumptions are broken
            return listener.getConnection().channel().eventLoop();
        }
    };

    public static final RejectedExecutionException SHUTTING_DOWN = new RejectedExecutionException("Server already shutting down");

    /**
     * Get the {@code Executor} the configuration task should run on.
     * 
     * @param listener the {@link ServerConfigurationPacketListener} the task belongs to
     * @return the {@link Executor} the configuration task should run on.
     */
    @Override
    public abstract Executor apply(ServerConfigurationPacketListener listener);
}
