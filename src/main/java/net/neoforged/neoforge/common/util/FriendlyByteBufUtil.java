/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.util;

import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * Utility class for working with {@link FriendlyByteBuf}s.
 */
public class FriendlyByteBufUtil {
    private FriendlyByteBufUtil() {
        throw new IllegalStateException("Tried to create utility class!");
    }

    /// Writes custom data to a [RegistryFriendlyByteBuf], then returns the written data as a byte array.
    ///
    /// @param dataWriter     The data writer.
    /// @param registryAccess The registry access used by registry dependent writers on the buffer
    /// @return The written data.
    public static byte[] writeCustomData(Consumer<RegistryFriendlyByteBuf> dataWriter, RegistryAccess registryAccess) {
        return writeCustomData(dataWriter, new RegistryFriendlyByteBuf(Unpooled.buffer(), registryAccess, ConnectionType.NEOFORGE));
    }

    /// Writes custom data to a [FriendlyByteBuf], then returns the written data as a byte array.
    ///
    /// @param dataWriter The data writer
    /// @return The written data.
    public static byte[] writeCustomData(Consumer<FriendlyByteBuf> dataWriter) {
        return writeCustomData(dataWriter, new FriendlyByteBuf(Unpooled.buffer()));
    }

    private static <B extends FriendlyByteBuf> byte[] writeCustomData(Consumer<B> dataWriter, B buf) {
        try {
            dataWriter.accept(buf);
            buf.readerIndex(0);
            final byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return data;
        } finally {
            buf.release();
        }
    }
}
