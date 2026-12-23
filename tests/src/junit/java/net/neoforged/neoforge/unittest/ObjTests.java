/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.unittest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.obj.ObjLoader;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class ObjTests {
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            object_inside_groups.obj|group1cube1,group1cube2,group2cube
            root_groups.obj|group1cube1,group1cube2,group2cube
            root_objects.obj|group1cube1,group1cube2,group2cube
            object_outside_group.obj|group1cube1,group1cube2,group2cube
            """)
    void testObj(String objFile, String expectedComponentsStr) throws IOException {
        List<String> expectedComponents = List.of(expectedComponentsStr.split(","));

        try (InputStream objStream = ObjTests.class.getResourceAsStream("/obj/" + objFile)) {
            Assertions.assertNotNull(objStream, "failed to find obj resource");
            ObjModel objGeometry = ObjLoader.load(Identifier.fromNamespaceAndPath("neoforge_tests", objFile), new BufferedReader(new InputStreamReader(objStream)), (_, _) -> null);

            List<String> rootComponentNames = objGeometry.objects().stream().map(it -> it.name).sorted(Comparator.naturalOrder()).toList();
            Assertions.assertIterableEquals(expectedComponents, rootComponentNames, "expected root components not found");
        }
    }
}
