/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Collections;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.obj.ObjModel.Builder;
import net.neoforged.neoforge.client.model.obj.ObjModel.Face;
import net.neoforged.neoforge.client.model.obj.ObjModel.Face.Vertex;

public final class ObjLoader {
    private ObjLoader() {}

    @FunctionalInterface
    public interface ResourceLocator {
        BufferedReader apply(Identifier origin, String name) throws IOException;
    }

    public static ObjModel load(Identifier origin, BufferedReader stream, ResourceLocator locator) throws IOException {
        Builder model;
        try (var reader = new ObjReader(stream)) {
            model = process(reader);
        }

        var materialLibrary = model.materialLibrary();
        if (materialLibrary != null) {
            MaterialLibrary materials;
            try (var reader = new MtlReader(locator.apply(origin, materialLibrary))) {
                materials = process(reader).build();
            }

            return model.build(materials);
        }

        return model.build();
    }

    private static Builder process(ObjReader reader) throws IOException {
        var builder = ObjModel.builder();
        while (reader.hasMoreData()) {
            switch (reader.readCommand()) {
                case MATERIAL_LIBRARY_REFERENCE -> builder.setMaterialLibrary(reader.readString());
                case OBJECT -> builder.beginObject(reader.readString());
                case VERTEX_POSITION -> builder.addVertexPosition(reader.readVertexPosition());
                case VERTEX_NORMAL -> builder.addVertexNormal(reader.readVertexNormal());
                case VERTEX_TEXTURE -> builder.addVertexTextureCoordinate(reader.readTextureCoordinate());
                case MATERIAL_REFERENCE -> builder.setMaterial(reader.readString());
                case SMOOTHING_GROUP -> builder.setSmoothingGroup(reader.readSmoothingGroup());

                case FACE -> {
                    var face = reader.readFace();

                    // Ensure we're only permitting OBJs with triangles or quads.
                    var numberOfVertices = face.vertices().length;
                    var vertices = new ReferenceArrayList<Vertex>(numberOfVertices);
                    for (int i = 0; i < numberOfVertices; i++) {
                        var originalVertex = face.vertices()[i];

                        if (originalVertex.positionIndex() < 0 || originalVertex.positionIndex() > builder.vertexPositionCount())
                            throw new IllegalStateException("Invalid face: vertex index " + i + " references invalid position " + originalVertex.positionIndex());

                        if (originalVertex.normalIndex() != null &&
                                (originalVertex.normalIndex() < 0 || originalVertex.normalIndex() > builder.vertexNormalCount()))

                            throw new IllegalStateException("Invalid face: vertex index " + i + " references invalid normal " + originalVertex.positionIndex());

                        if (originalVertex.textureCoordinateIndex() != null &&
                                (originalVertex.textureCoordinateIndex() < 0 || originalVertex.textureCoordinateIndex() > builder.vertexTextureCoordinateCount()))

                            throw new IllegalStateException("Invalid face: vertex index " + i + " references invalid texture coordinate " + originalVertex.positionIndex());

                        vertices.add(new Vertex(
                                originalVertex.positionIndex(),
                                originalVertex.textureCoordinateIndex(),
                                originalVertex.normalIndex()));
                    }

                    builder.addFace(new Face(Collections.unmodifiableList(vertices)));
                }

                case null -> { /* no-op, likely means we reached EOF */ }
            }
        }

        return builder;
    }

    private static MaterialLibrary.Builder process(MtlReader reader) throws IOException {
        var builder = MaterialLibrary.builder();
        while (reader.hasMoreData()) {
            switch (reader.readCommand()) {
                case NEW_MATERIAL -> builder.addMaterial(reader.readString());
                case AMBIENT_REFLECTIVITY -> builder.setAmbientReflectivity(reader.readColor());
                case DIFFUSE_REFLECTIVITY -> builder.setDiffuseReflectivity(reader.readColor());
                case DISSOLVE -> builder.setDissolve(reader.readFloat());
                case MAPPED_DIFFUSE_REFLECTIVITY -> builder.setDiffuseReflectivityMap(reader.readString());
                case NEOFORGE_TINT_INDEX -> builder.setNeoForgeTintIndex(reader.readInteger());

                case SPECULAR_EXPONENT, OPTICAL_DENSITY, REFLECTION_MAP, BUMP_MAP, DISPLACEMENT_MAP,
                     MAPPED_SPECULAR_EMISSION,
                     MAPPED_SPECULAR_REFLECTIVITY,
                     MAPPED_AMBIENT_REFLECTIVITY,
                     MAPPED_SPECULARITY_EXPONENT,
                     ILLUMINATION_MODEL,
                     SPECULAR_EMISSION,
                     SPECULAR_REFLECTIVITY -> { /* no-op, these are valid commands but are unsupported by NeoForge */ }

                case null -> { /* no-op, likely means we reached EOF */ }
            }
        }

        return builder;
    }
}
