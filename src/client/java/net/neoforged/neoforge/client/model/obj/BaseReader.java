/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import java.io.BufferedReader;
import java.io.IOException;

abstract class BaseReader implements AutoCloseable {
    // Comments are arbitrarily sized, but let's assume most are short for now.
    protected static final int COMMENT_READ_AHEAD_LIMIT = 64;
    // An integer is at most 11 characters (10 digits and the minus sign)
    protected static final int INTEGER_READ_AHEAD_LIMIT = 11;
    // A float is at most 112 characters (112 digits and the minus sign)
    protected static final int FLOAT_READ_AHEAD_LIMIT = 113;

    protected final BufferedReader reader;
    protected final char[] readBuffer;

    protected BaseReader(BufferedReader reader, int readBufferSize) {
        this.reader = reader;
        this.readBuffer = new char[readBufferSize];
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }

    public boolean hasMoreData() throws IOException {
        reader.mark(2);
        var read = reader.read();
        reader.reset();

        return read != -1;
    }

    /// Reads a single `/` in the stream.
    ///
    /// Returns `true` if the next value is a `/` character.
    protected boolean readSlash() throws IOException {
        reader.mark(1);
        var read = reader.read();
        if (read == '/') {
            return true;
        }

        reader.reset();
        return false;
    }

    /// Reads a string in the stream.
    public String readString() throws IOException {
        // Before reading anything, skip any whitespace tokens so we're aligned correctly.
        skipWhitespace();

        return reader.readLine();
    }

    /// Returns true if the next character in the stream is an integer.
    protected boolean isInteger() throws IOException {
        reader.mark(1);
        var read = reader.read();
        reader.reset();

        return (read >= '0' && read <= '9');
    }

    /// Reads a required integer in the stream.
    ///
    /// Throws `NumberFormatException` if there was no valid integer.
    protected int readInteger() throws IOException {
        reader.mark(INTEGER_READ_AHEAD_LIMIT);
        var read = reader.read(readBuffer, 0, INTEGER_READ_AHEAD_LIMIT);
        reader.reset();

        if (read < 0) {
            throw new IOException("Couldn't read a number");
        }
        var firstNonDigit = CharArrayUtilities.findFirstNonInteger(readBuffer, 0, read);
        if (firstNonDigit >= 0) {
            read = firstNonDigit;
        }

        // Unfortunately because Java is stupid we have to allocate a string here.
        var result = Integer.parseInt(String.valueOf(readBuffer, 0, read));
        var _ = reader.skip(read);
        return result;
    }

    /// Reads a required float in the stream.
    ///
    /// Throws `NumberFormatException` if there was no valid number.
    protected float readFloat() throws IOException {
        reader.mark(FLOAT_READ_AHEAD_LIMIT);
        var read = reader.read(readBuffer, 0, FLOAT_READ_AHEAD_LIMIT);
        reader.reset();

        if (read < 0) {
            throw new IOException("Couldn't read a number");
        }
        var firstNonDigit = CharArrayUtilities.findFirstNonFloat(readBuffer, 0, read);
        if (firstNonDigit >= 0) {
            read = firstNonDigit;
        }

        // Unfortunately because Java is stupid we have to allocate a string here.
        var result = Float.parseFloat(String.valueOf(readBuffer, 0, read));
        var _ = reader.skip(read);
        return result;
    }

    /// Reads an optional float in the stream.
    protected float readOptionalFloat(float defaultValue) throws IOException {
        try {
            reader.mark(FLOAT_READ_AHEAD_LIMIT);
            var read = reader.read(readBuffer, 0, FLOAT_READ_AHEAD_LIMIT);
            reader.reset();

            if (read < 0) {
                return defaultValue;
            }
            var firstNonDigit = CharArrayUtilities.findFirstNonFloat(readBuffer, 0, read);
            if (firstNonDigit >= 0) {
                read = firstNonDigit;
            }

            // Unfortunately because Java is stupid we have to allocate a string here.
            var result = Float.parseFloat(String.valueOf(readBuffer, 0, read));
            var _ = reader.skip(read);
            return result;
        } catch (NumberFormatException _) {
            return defaultValue;
        }
    }

    /// Skips whitespace-like content in the stream, including comments.
    protected void skipWhitespace() throws IOException {
        while (true) {
            reader.mark(2);
            var c = reader.read();

            // Skip any regular whitespace
            if (c == '\n' || c == ' ') {
                continue;
            }

            // CRLF are only valid if they're a complete sequence
            else if (c == '\r') {
                var c2 = reader.read();
                if (c2 != '\n') {
                    // If it's not a '\n', we know it's invalid syntax
                    throw new IOException("Invalid line terminator");
                }

                continue;
            }

            // Skip any valid comments
            else if (c == '#') {
                var c2 = reader.read();
                if (c2 == ' ') {
                    skipComment(reader, readBuffer);
                    continue;
                }
            }

            // If it's not any other valid whitespace, put it back and return.
            reader.reset();
            return;
        }
    }

    /// Skips a comment in the stream.
    protected static void skipComment(BufferedReader reader, char[] readBuffer) throws IOException {
        while (true) {
            reader.mark(COMMENT_READ_AHEAD_LIMIT);
            var read = reader.read(readBuffer, 0, COMMENT_READ_AHEAD_LIMIT);
            reader.reset();

            if (read < 0) {
                throw new IOException("Couldn't read a comment");
            }

            // Skip the first character
            for (int i = 0; i < read; i++) {
                if ((i < read - 1) && (readBuffer[i] == '\r') && (readBuffer[i + 1] == '\n')) {
                    var _ = reader.skip(i + 2);
                    return;
                } else if (readBuffer[i] == '\n') {
                    var _ = reader.skip(i + 1);
                    return;
                }
            }

            // If there was no newline, skip forward to read the next block.
            var _ = reader.skip(read);
        }
    }
}
