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

/// A command within an MTL file. This is designed for compatibility with MTL
/// files as exported by Blender. Other programs may use features which are
/// unsupported.
public enum MtlCommand {
    /// A new material command (newmtl)
    NEW_MATERIAL("newmtl"),

    /// A specularity exponent command (Ns)
    SPECULAR_EXPONENT("Ns"),
    /// An optical density command (Ni)
    OPTICAL_DENSITY("Ni"),

    /// An ambient reflectivity command (Ka)
    AMBIENT_REFLECTIVITY("Ka"),
    /// A diffuse reflectivity command (Kd)
    DIFFUSE_REFLECTIVITY("Kd"),
    /// A specular reflectivity command (Ks)
    SPECULAR_REFLECTIVITY("Ks"),
    /// A specular emission command (Ke)
    /// This is not part of the MTL/OBJ specification, but is supported as an
    /// extension by many importers/exporters, so we support it here.
    SPECULAR_EMISSION("Ke"),

    /// A transmittance filter command (Tf)
    TRANSMITTANCE_FILTER("Tf"),

    /// A dissolve command (d)
    DISSOLVE("d"),

    /// An illumination model command (illum)
    ILLUMINATION_MODEL("illum"),

    /// A texture-mapped specularity exponent command (map_Ns)
    MAPPED_SPECULARITY_EXPONENT("map_Ns"),

    /// A texture-mapped ambient reflectivity command (map_Ka)
    MAPPED_AMBIENT_REFLECTIVITY("map_Ka"),
    /// A texture-mapped diffuse reflectivity command (map_Kd)
    MAPPED_DIFFUSE_REFLECTIVITY("map_Kd"),
    /// A texture-mapped specular reflectivity command (map_Ks)
    MAPPED_SPECULAR_REFLECTIVITY("map_Ks"),

    /// A texture-mapped specular emission (map_Ke)
    /// This is not part of the MTL/OBJ specification, but is supported as an
    /// extension by Blender, so we support it here.
    MAPPED_SPECULAR_EMISSION("map_Ke"),

    /// A displacement map command (disp)
    DISPLACEMENT_MAP("disp"),
    /// A bump map command (bump)
    /// Note that Blender incorrectly generates 'map_Bump' for this value, so
    /// in our command parser we make these equivalent.
    BUMP_MAP("bump", "map_Bump"),
    /// A reflection map command (refl)
    REFLECTION_MAP("refl"),

    // NEOFORGE EXTENSIONS:

    /// A tint index command (neoforge_TintIndex)
    /// For backwards-compatibility, 'forge_TintIndex' is also supported.
    NEOFORGE_TINT_INDEX("neoforge_TintIndex", "forge_TintIndex");

    final String[] names;

    MtlCommand(String... names) {
        this.names = names;
    }

    private record CommandKeyValue(char[] key, MtlCommand value) {}

    // A small lookup of commands, based on their first character.
    private static final Char2ReferenceMap<ReferenceArrayList<CommandKeyValue>> COMMAND_LOOKUP = Util.make(() -> {
        // Because the total number of keys is limited, using a linear search is almost certain to be faster.
        Char2ReferenceArrayMap<ReferenceArrayList<CommandKeyValue>> result = new Char2ReferenceArrayMap<>();

        for (MtlCommand command : values()) {
            assert command.names.length > 0;

            for (String name : command.names) {
                assert !name.isEmpty();

                ReferenceArrayList<CommandKeyValue> commands = result.computeIfAbsent(name.charAt(0), (_) -> new ReferenceArrayList<>());
                commands.add(new CommandKeyValue(name.toCharArray(), command));
            }
        }

        return result;
    });

    public static MtlCommand parse(char[] command, int start, int length) {
        MtlCommand parsed = tryParse(command, start, length);
        if (parsed == null) {
            throw new IllegalArgumentException("Unable to parse command '" + String.valueOf(command, start, length) + "'");
        }

        return parsed;
    }

    public static @Nullable MtlCommand tryParse(char[] command, int start, int length) {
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
