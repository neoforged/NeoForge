/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import com.google.common.primitives.Ints;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public class ObjReader extends BaseReader {

    // No OBJ command is longer than 32 bytes, so this is a reasonable limit.
    private static final int OBJ_COMMAND_READ_AHEAD_LIMIT = 32;

    private static final int READ_BUFFER_SIZE = Mth.smallestEncompassingPowerOfTwo(Ints.max(OBJ_COMMAND_READ_AHEAD_LIMIT, INTEGER_READ_AHEAD_LIMIT, FLOAT_READ_AHEAD_LIMIT, COMMENT_READ_AHEAD_LIMIT));

    public ObjReader(BufferedReader reader) throws IOException {
        super(reader, READ_BUFFER_SIZE);
    }

    @Nullable
    public ObjCommand readCommand() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();
        // Return early if we've reached the end of the file.
        if (!hasMoreData()) {
            return null;
        }

        reader.mark(OBJ_COMMAND_READ_AHEAD_LIMIT);
        int read = reader.read(readBuffer, 0, OBJ_COMMAND_READ_AHEAD_LIMIT);
        reader.reset();

        if (read < 0) {
            throw new IOException("Couldn't read command");
        }
        read = CharArrayUtilities.findFirstWhitespace(readBuffer, 0, read);
        if (read < 0) {
            throw new IOException("Unable to tokenize command");
        }

        // The read command is now between [0, read)
        ObjCommand cmd = ObjCommand.parse(readBuffer, 0, read);
        reader.skip(read);
        return cmd;
    }

    /// Reads a vertex position in the stream.
    public Vector3fc readVertexPosition() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        float x = readFloat();
        skipWhitespace();
        float y = readFloat();
        skipWhitespace();
        float z = readFloat();
        skipWhitespace();
        // OBJ specifies xyz[w] for the 'v' command, where w defaults to 1.0
        float w = readOptionalFloat(1.0f);
        skipWhitespace();

        if (w != 1.0f) {
            x /= w;
            y /= w;
            z /= w;
        }

        return new Vector3f(x, y, z);
    }

    /// Reads a vertex normal in the stream.
    public Vector3fc readVertexNormal() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        float x = readFloat();
        skipWhitespace();
        float y = readFloat();
        skipWhitespace();
        float z = readFloat();
        skipWhitespace();

        return new Vector3f(x, y, z);
    }

    /// Reads a texture coordinate in the stream.
    public Vector3fc readTextureCoordinate() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        float u = readFloat();
        skipWhitespace();
        // OBJ specifies u[v[w]] for the 'vt' command, where both default to 0
        float v = readOptionalFloat(0.0f);
        skipWhitespace();
        float w = readOptionalFloat(0.0f);
        skipWhitespace();

        return new Vector3f(u, v, w);
    }

    public record Face(Vertex[] vertices) {
        public record Vertex(
                int positionIndex,
                @Nullable Integer textureCoordinateIndex,
                @Nullable Integer normalIndex) {}
    }

    /// Reads a face in the stream.
    public Face readFace() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        ArrayList<Face.Vertex> vertices = new ArrayList<>();
        while (isInteger()) {
            vertices.add(readVertexReference());
            skipWhitespace();
        }

        return new Face(vertices.toArray(Face.Vertex[]::new));
    }

    /// Reads a vertex reference in the stream.
    private Face.Vertex readVertexReference() throws IOException {
        // The position is always present.
        int position = readInteger();

        // No whitespace is permitted as a separator (including comments).

        // e.g. `f 1 2 3`
        if (!readSlash()) {
            return new Face.Vertex(position, null, null);
        }

        // e.g. `f 1//2 2//3`
        if (readSlash()) {
            int normal = readInteger();
            return new Face.Vertex(position, null, normal);
        }

        int texCoord = readInteger();

        // e.g. `f 1/2/3 2/3/4'
        if (readSlash()) {
            int normal = readInteger();
            return new Face.Vertex(position, texCoord, normal);
        }

        // e.g. `f 1/2 3/4`
        return new Face.Vertex(position, texCoord, null);
    }

    public int readSmoothingGroup() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        // If the first character is a digit, then assume it's an integer.
        if (isInteger()) {
            return readInteger();
        }

        // Otherwise, check for 'off'.
        reader.mark(3);
        int read = reader.read(readBuffer, 0, 3);
        reader.reset();

        if (read < 3) {
            throw new IOException("Couldn't read smoothing group");
        }
        if (readBuffer[0] != 'o' || readBuffer[1] != 'f' || readBuffer[2] != 'f') {
            throw new IOException("Invalid smoothing group specification");
        }

        reader.skip(3);
        return 0;
    }
}
