/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj;

import it.unimi.dsi.fastutil.objects.Object2ReferenceMap;
import it.unimi.dsi.fastutil.objects.Object2ReferenceMaps;
import it.unimi.dsi.fastutil.objects.Object2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import java.util.List;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public class MaterialLibrary {
    private final Object2ReferenceMap<String, Material> materialMap;

    private MaterialLibrary(Object2ReferenceMap<String, Material> materials) {
        materialMap = Object2ReferenceMaps.unmodifiable(materials);
    }

    public static Builder builder() {
        return new Builder();
    }

    public @Nullable Material getMaterial(String name) {
        return materialMap.getOrDefault(name, null);
    }

    public record Material(
            String name,

            @Nullable Vector3fc ambientReflectivity,
            @Nullable Vector3fc diffuseReflectivity,
            float dissolve,

            @Nullable String diffuseReflectivityMap,

            @Nullable Integer tintIndex) {}

    public static class Builder {
        private final List<Material> materials = new ReferenceArrayList<>();

        private @Nullable String materialName;
        @Nullable
        private Vector3fc ambientReflectivity;
        @Nullable
        private Vector3fc diffuseReflectivity;
        private float dissolve;

        @Nullable
        private String diffuseReflectivityMap;

        @Nullable
        private Integer tintIndex;

        private Builder() {}

        private void finishLastMaterial() {
            if (materialName != null) {
                materials.add(
                        new Material(
                                materialName,

                                ambientReflectivity,
                                diffuseReflectivity,
                                dissolve,

                                diffuseReflectivityMap,

                                tintIndex));

                materialName = null;
            }
        }

        public MaterialLibrary build() {
            finishLastMaterial();

            Object2ReferenceOpenHashMap<String, Material> materials = new Object2ReferenceOpenHashMap<>();
            for (Material material : this.materials) {
                materials.put(material.name(), material);
            }

            this.materials.clear();
            return new MaterialLibrary(materials);
        }

        public Builder addMaterial(final String name) {
            finishLastMaterial();
            materialName = name;

            ambientReflectivity = null;
            diffuseReflectivity = null;
            dissolve = 1;

            diffuseReflectivityMap = null;

            tintIndex = null;

            return this;
        }

        public Builder setAmbientReflectivity(final Vector3fc ambient) {
            ambientReflectivity = ambient;
            return this;
        }

        public Builder setDiffuseReflectivity(final Vector3fc diffuse) {
            diffuseReflectivity = diffuse;
            return this;
        }

        public Builder setDissolve(final float dissolve) {
            this.dissolve = dissolve;
            return this;
        }

        public Builder setDiffuseReflectivityMap(final String map) {
            diffuseReflectivityMap = map;
            return this;
        }

        public Builder setNeoForgeTintIndex(final int index) {
            tintIndex = index;
            return this;
        }
    }
}
