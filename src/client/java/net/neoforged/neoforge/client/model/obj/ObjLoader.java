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
import net.neoforged.neoforge.client.model.obj.ObjModel.Face;
import net.neoforged.neoforge.client.model.obj.ObjModel.Face.Vertex;

public final class ObjLoader {
    private ObjLoader() {}

    @FunctionalInterface
    public interface ResourceLocator {
        BufferedReader apply(Identifier origin, String name) throws IOException;
    }

    public static ObjModel load(Identifier origin, BufferedReader stream, ResourceLocator locator) throws IOException {
        ObjModel.Builder model;
        try (ObjReader reader = new ObjReader(stream)) {
            model = process(reader);
        }

        String materialLibrary = model.materialLibrary();
        if (materialLibrary != null) {
            MaterialLibrary materials;
            try (MtlReader reader = new MtlReader(locator.apply(origin, materialLibrary))) {
                materials = process(reader).build();
            }

            return model.build(materials);
        }

        return model.build();
    }

    private static ObjModel.Builder process(ObjReader reader) throws IOException {
        ObjModel.Builder builder = ObjModel.builder();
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
                    ObjReader.Face face = reader.readFace();

                    // Ensure we're only permitting OBJs with triangles or quads.
                    int numberOfVertices = face.vertices().length;
                    ReferenceArrayList<Vertex> vertices = new ReferenceArrayList<>(numberOfVertices);
                    for (int i = 0; i < numberOfVertices; i++) {
                        ObjReader.Face.Vertex originalVertex = face.vertices()[i];

                        if (originalVertex.positionIndex() <= 0 || originalVertex.positionIndex() > builder.vertexPositionCount()) {
                            throw new IllegalStateException("Invalid face: vertex index " + i + " references invalid position " + originalVertex.positionIndex());
                        }

                        if (originalVertex.normalIndex() != null && (originalVertex.normalIndex() <= 0 || originalVertex.normalIndex() > builder.vertexNormalCount())) {
                            throw new IllegalStateException("Invalid face: vertex index " + i + " references invalid normal " + originalVertex.positionIndex());
                        }

                        if (originalVertex.textureCoordinateIndex() != null && (originalVertex.textureCoordinateIndex() <= 0 || originalVertex.textureCoordinateIndex() > builder.vertexTextureCoordinateCount())) {
                            throw new IllegalStateException("Invalid face: vertex index " + i + " references invalid texture coordinate " + originalVertex.positionIndex());
                        }

                        // OBJs use 1-indexed references for faces, so we need to translate them to 0-indexed references, if specified.
                        vertices.add(
                                new Vertex(
                                        originalVertex.positionIndex() - 1,
                                        originalVertex.textureCoordinateIndex() == null ? null : originalVertex.textureCoordinateIndex() - 1,
                                        originalVertex.normalIndex() == null ? null : originalVertex.normalIndex() - 1
                                )
                        );
                    }

                    builder.addFace(new Face(Collections.unmodifiableList(vertices)));
                }

                case null -> { /* no-op, likely means we reached EOF */ }
            }
        }

        return builder;
    }

    private static MaterialLibrary.Builder process(MtlReader reader) throws IOException {
        MaterialLibrary.Builder builder = MaterialLibrary.builder();
        while (reader.hasMoreData()) {
            switch (reader.readCommand()) {
                case NEW_MATERIAL -> builder.addMaterial(reader.readString());
                case AMBIENT_REFLECTIVITY -> builder.setAmbientReflectivity(reader.readColor());
                case DIFFUSE_REFLECTIVITY -> builder.setDiffuseReflectivity(reader.readColor());
                case DISSOLVE -> builder.setDissolve(reader.readDissolve());
                case MAPPED_DIFFUSE_REFLECTIVITY -> builder.setDiffuseReflectivityMap(reader.readString());
                case NEOFORGE_TINT_INDEX -> builder.setNeoForgeTintIndex(reader.readTintIndex());

                // These fields are supported for reading, and are still validated, but we do not use their results so they get discarded.
                case SPECULAR_EXPONENT, OPTICAL_DENSITY -> {
                    reader.skipWhitespace();
                    reader.readFloat();
                }
                case SPECULAR_REFLECTIVITY, SPECULAR_EMISSION -> reader.readColor();
                case ILLUMINATION_MODEL -> {
                    reader.skipWhitespace();
                    reader.readInteger();
                }
                case MAPPED_SPECULARITY_EXPONENT, MAPPED_AMBIENT_REFLECTIVITY, REFLECTION_MAP, BUMP_MAP,
                     DISPLACEMENT_MAP, MAPPED_SPECULAR_EMISSION, MAPPED_SPECULAR_REFLECTIVITY -> reader.readString();


                case null -> { /* no-op, likely means we reached EOF */ }
            }
        }

        return builder;
    }
}
