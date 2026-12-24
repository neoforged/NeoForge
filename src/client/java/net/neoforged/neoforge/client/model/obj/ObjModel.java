/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceLists;
import java.util.List;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public class ObjModel {
    @Nullable
    public final MaterialLibrary materialLibrary;
    public final List<ModelObject> objects;

    private ObjModel(@Nullable MaterialLibrary materialLibrary, List<ModelObject> objects) {
        this.materialLibrary = materialLibrary;
        this.objects = ReferenceLists.unmodifiable(new ReferenceArrayList<>(objects));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class ModelObject {
        private final List<Vector3fc> vertexPositions;
        private final List<Vector3fc> vertexNormals;
        private final List<Vector3fc> vertexUvs;
        private final List<Face> faces;

        public final String name;
        public final @Nullable String material;
        public final int smoothingGroup;

        private ModelObject(
                String name,
                @Nullable String material,
                int smoothingGroup,
                List<Vector3fc> positions,
                List<Vector3fc> normals,
                List<Vector3fc> uvs,
                List<Face> faces) {
            this.name = name;
            this.material = material;
            this.smoothingGroup = smoothingGroup;

            vertexPositions = positions;
            vertexNormals = normals;
            vertexUvs = uvs;
            this.faces = faces;
        }

        public List<Face> faces() {
            return faces;
        }

        public Vector3fc position(int reference) {
            return vertexPositions.get(reference);
        }

        public Vector3fc normal(int reference) {
            return vertexNormals.get(reference);
        }

        public Vector3fc uv(int reference) {
            return vertexUvs.get(reference);
        }
    }

    public record Face(List<Vertex> vertices) {
        // TODO: This should normalize the references such that there are no negative numbers.
        public record Vertex(
                int positionReference,
                @Nullable Integer textureCoordinateReference,
                @Nullable Integer normalReference) {}

        public Direction computeApproximateDirection(ModelObject object, Vector3f overallNormal) {
            overallNormal.zero();

            for (ObjModel.Face.Vertex vertex : vertices) {
                if (vertex.normalReference() != null) {
                    overallNormal.add(object.normal(vertex.normalReference()));
                }
            }

            overallNormal.div(vertices.size());

            return Direction.getApproximateNearest(overallNormal.x(), overallNormal.y(), overallNormal.z());
        }
    }

    public static class Builder {
        @Nullable
        private String materialLibrary = null;

        private final List<Vector3fc> vertexPositions = new ReferenceArrayList<>();
        private final List<Vector3fc> vertexNormals = new ReferenceArrayList<>();
        private final List<Vector3fc> vertexUvs = new ReferenceArrayList<>();
        private final List<ModelObject> objects = new ReferenceArrayList<>();

        private @Nullable String objectName = null;
        private final List<Face> objectFaces = new ReferenceArrayList<>();
        private @Nullable String material = null;
        private int smoothingGroup;

        private Builder() {}

        public ObjModel build() {
            return build(null);
        }

        public ObjModel build(@Nullable MaterialLibrary materialLibrary) {
            finishLastObject();

            return new ObjModel(materialLibrary, objects);
        }

        private void finishLastObject() {
            if (objectName != null && !objectFaces.isEmpty()) {
                objects.add(
                        new ModelObject(
                                objectName,
                                material,
                                smoothingGroup,
                                vertexPositions,
                                vertexNormals,
                                vertexUvs,
                                objectFaces));
            }
        }

        public Builder setMaterialLibrary(String materialLibrary) {
            this.materialLibrary = materialLibrary;
            return this;
        }

        @Nullable
        public String materialLibrary() {
            return materialLibrary;
        }

        public Builder beginObject(String name) {
            finishLastObject();

            objectName = name;
            objectFaces.clear();
            smoothingGroup = 0;
            return this;
        }

        public Builder addFace(Face face) {
            objectFaces.add(face);
            return this;
        }

        public Builder setMaterial(String material) {
            this.material = material;
            return this;
        }

        public Builder setSmoothingGroup(int group) {
            smoothingGroup = group;
            return this;
        }

        public Builder addVertexPosition(Vector3fc position) {
            vertexPositions.add(position);
            return this;
        }

        public Builder addVertexNormal(Vector3fc normal) {
            vertexNormals.add(normal);
            return this;
        }

        public Builder addVertexTextureCoordinate(Vector3fc texCoord) {
            vertexUvs.add(texCoord);
            return this;
        }

        public int vertexPositionCount() {
            return vertexPositions.size();
        }

        public int vertexNormalCount() {
            return vertexNormals.size();
        }

        public int vertexTextureCoordinateCount() {
            return vertexUvs.size();
        }
    }
}
