/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import it.unimi.dsi.fastutil.chars.Char2ReferenceArrayMap;
import it.unimi.dsi.fastutil.chars.Char2ReferenceMap;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.Arrays;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/// A command within an OBJ file. This is designed for compatibility with OBJ
/// files as exported by Blender. Other programs may use features which are
/// unsupported.
public enum ObjCommand {
    /// A material libary reference (mtllib)
    MATERIAL_LIBRARY_REFERENCE("mtllib"),

    // There appears to be some discrepancies in how various software handles groups:
    // - Some software exports all objects as groups of vertices
    // - Some software only export as top-level objects
    // - Some software treats 'g' as top-level groups of objects
    // - Some software treats 'g' as face groupings
    // To alleviate this, we're going to take the easy way out and translate everything into top-level objects instead.

    /// An object (o)
    OBJECT("o", "g"),

    /// A vertex position (v)
    VERTEX_POSITION("v"),
    /// A vertex normal (vn)
    VERTEX_NORMAL("vn"),
    /// A vertex texture coordinate (vt)
    VERTEX_TEXTURE("vt"),

    /// A face element (f)
    FACE("f"),

    /// A material reference (usemtl)
    MATERIAL_REFERENCE("usemtl"),

    /// A smoothing group (s)
    SMOOTHING_GROUP("s");

    final String[] names;

    ObjCommand(String... names) {
        this.names = names;
    }

    private record CommandKeyValue(char[] key, ObjCommand value) {}

    // A small lookup of commands, based on their first character.
    private static final Char2ReferenceMap<ReferenceArrayList<CommandKeyValue>> COMMAND_LOOKUP = Util.make(() -> {
        // Because the total number of keys is limited, using a linear search is almost certain to be faster.
        Char2ReferenceArrayMap<ReferenceArrayList<CommandKeyValue>> result = new Char2ReferenceArrayMap<>();

        for (ObjCommand command : values()) {
            assert command.names.length > 0;

            for (String name : command.names) {
                assert !name.isEmpty();

                ReferenceArrayList<CommandKeyValue> commands = result.computeIfAbsent(name.charAt(0), (_) -> new ReferenceArrayList<>());
                commands.add(new CommandKeyValue(name.toCharArray(), command));
            }
        }

        return result;
    });

    public static ObjCommand parse(char[] command, int start, int length) {
        ObjCommand parsed = tryParse(command, start, length);
        if (parsed == null) {
            throw new IllegalArgumentException("Unable to parse command '" + String.valueOf(command, start, length) + "'");
        }

        return parsed;
    }

    public static @Nullable ObjCommand tryParse(char[] command, int start, int length) {
        int maxIndex = start + length;
        if (maxIndex >= command.length) {
            throw new IllegalArgumentException("The maximum possible index (" + maxIndex + ") is larger than the length of the array (" + command.length + ")");
        }

        ReferenceArrayList<CommandKeyValue> values = COMMAND_LOOKUP.getOrDefault(command[start], ReferenceArrayList.of());
        for (CommandKeyValue possibleCommand : values) {
            char[] key = possibleCommand.key();
            if (Arrays.equals(key, 0, key.length, command, start, start + length)) {
                return possibleCommand.value();
            }
        }

        return null;
    }
}
