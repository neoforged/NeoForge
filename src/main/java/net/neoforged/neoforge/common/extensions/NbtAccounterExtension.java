/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.nbt.NbtAccounter;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.Nullable;

public interface NbtAccounterExtension {
    /// UTF8 is not a simple encoding system, each character can be either
    /// 1, 2, or 3 bytes depending on where its numerical value falls.
    /// We have to count up each character individually to see the true
    /// length of the data.
    ///
    /// Basic concept is that it uses the MSB of each byte as a 'read more' signal.
    /// So it has to shift each 7-bit segment.
    ///
    /// This will accurately count the correct byte length to encode this string, plus the 2 bytes for its length prefix.
    @Nullable
    @Contract("!null->!null")
    default String readUTF(@Nullable String data) {
        self().accountBytes(2); // Header length
        if (data == null) {
            return null;
        }

        int len = data.length();
        int utflen = 0;
        for (int i = 0; i < len; i++) {
            int c = data.charAt(i);
            if ((c >= 0x0001) && (c <= 0x007F)) {
                utflen += 1;
            } else if (c > 0x07FF) {
                utflen += 3;
            } else {
                utflen += 2;
            }
        }
        self().accountBytes(utflen);

        return data;
    }

    private NbtAccounter self() {
        return (NbtAccounter) this;
    }
}
