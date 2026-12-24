/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import com.google.common.primitives.Ints;
import java.io.BufferedReader;
import java.io.IOException;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public class MtlReader extends BaseReader {
    // No MTL command is longer than 32 bytes, so this is a reasonable limit.
    private static final int MTL_COMMAND_READ_AHEAD_LIMIT = 32;

    private static final int READ_BUFFER_SIZE = Mth.smallestEncompassingPowerOfTwo(Ints.max(MTL_COMMAND_READ_AHEAD_LIMIT, INTEGER_READ_AHEAD_LIMIT, FLOAT_READ_AHEAD_LIMIT, COMMENT_READ_AHEAD_LIMIT));

    public MtlReader(BufferedReader reader) throws IOException {
        super(reader, READ_BUFFER_SIZE);
    }

    @Nullable
    public MtlCommand readCommand() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();
        // Return early if we've reached the end of the file.
        if (!hasMoreData()) return null;

        reader.mark(MTL_COMMAND_READ_AHEAD_LIMIT);
        int read = reader.read(readBuffer, 0, MTL_COMMAND_READ_AHEAD_LIMIT);
        reader.reset();

        if (read < 0) throw new IOException("Couldn't read command");
        read = CharArrayUtilities.findFirstWhitespace(readBuffer, 0, read);
        if (read < 0) throw new IOException("Unable to tokenize command");

        // The read command is now between [0, read)
        MtlCommand cmd = MtlCommand.parse(readBuffer, 0, read);
        reader.skip(read);
        return cmd;
    }

    public Vector3fc readColor() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        float r = readFloat();
        skipWhitespace();
        float g = readFloat();
        skipWhitespace();
        float b = readFloat();
        skipWhitespace();

        return new Vector3f(r, g, b);
    }

    public int readTintIndex() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        return readInteger();
    }

    public float readDissolve() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        return readFloat();
    }
}
