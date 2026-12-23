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
        private final List<Material> _materials = new ReferenceArrayList<>();

        private @Nullable String _materialName;
        @Nullable
        private Vector3fc _ambientReflectivity;
        @Nullable
        private Vector3fc _diffuseReflectivity;
        private float _dissolve;

        @Nullable
        private String _diffuseReflectivityMap;

        @Nullable
        private Integer _tintIndex;

        private Builder() {}

        private void finishLastMaterial() {
            if (_materialName != null) {
                _materials.add(
                        new Material(
                                _materialName,

                                _ambientReflectivity,
                                _diffuseReflectivity,
                                _dissolve,

                                _diffuseReflectivityMap,

                                _tintIndex));

                _materialName = null;
            }
        }

        public MaterialLibrary build() {
            finishLastMaterial();

            var materials = new Object2ReferenceOpenHashMap<String, Material>();
            for (var material : _materials) {
                materials.put(material.name(), material);
            }

            _materials.clear();
            return new MaterialLibrary(materials);
        }

        public Builder addMaterial(final String name) {
            finishLastMaterial();
            _materialName = name;

            _ambientReflectivity = null;
            _diffuseReflectivity = null;
            _dissolve = 1;

            _diffuseReflectivityMap = null;

            _tintIndex = null;

            return this;
        }

        public Builder setAmbientReflectivity(final Vector3fc ambient) {
            _ambientReflectivity = ambient;
            return this;
        }

        public Builder setDiffuseReflectivity(final Vector3fc diffuse) {
            _diffuseReflectivity = diffuse;
            return this;
        }

        public Builder setDissolve(final float dissolve) {
            _dissolve = dissolve;
            return this;
        }

        public Builder setDiffuseReflectivityMap(final String map) {
            _diffuseReflectivityMap = map;
            return this;
        }

        public Builder setNeoForgeTintIndex(final int index) {
            _tintIndex = index;
            return this;
        }
    }
}
