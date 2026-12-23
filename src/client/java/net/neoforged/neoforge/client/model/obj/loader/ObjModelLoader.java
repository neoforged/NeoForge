/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.obj.loader;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.math.MatrixUtil;
import com.mojang.math.Transformation;
import java.io.IOException;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.QuadCollection.Builder;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.Material.Baked;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.neoforged.neoforge.client.model.AbstractUnbakedModel;
import net.neoforged.neoforge.client.model.NeoForgeModelProperties;
import net.neoforged.neoforge.client.model.StandardModelParameters;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;
import net.neoforged.neoforge.client.model.obj.ObjLoader;
import net.neoforged.neoforge.client.model.obj.ObjLoader.ResourceLocator;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import net.neoforged.neoforge.client.model.obj.ObjModel.Face;
import net.neoforged.neoforge.client.model.obj.ObjModel.Object;
import net.neoforged.neoforge.client.model.obj.loader.ObjModelLoader.Unbaked;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public class ObjModelLoader implements UnbakedModelLoader<Unbaked> {
    private ObjModelLoader() {};

    public static ObjModelLoader INSTANCE = new ObjModelLoader();

    @Override
    public Unbaked read(final JsonObject jsonObject, final JsonDeserializationContext deserializationContext) throws JsonParseException {
        if (!jsonObject.has("model"))
            throw new JsonParseException("OBJ Loader requires a 'model' key that points to a valid .OBJ model.");

        var resourceMapper = getResourceMapper();
        var origin = Identifier.parse(jsonObject.get("model").getAsString());
        var flipV = GsonHelper.getAsBoolean(jsonObject, "flip_v", true);

        // TODO: a geometry cache may be necessary here
        return new Unbaked(
                StandardModelParameters.parse(jsonObject, deserializationContext),
                () -> {
                    var resource = resourceMapper.apply(origin, origin.getPath());
                    return ObjLoader.load(origin, resource, resourceMapper);
                },
                flipV);
    }

    private static ResourceLocator getResourceMapper() {
        var manager = Minecraft.getInstance().getResourceManager();
        return (origin, name) -> {
            // Assume it's a resource location with an absolute location if possible.
            if (name.indexOf(Identifier.NAMESPACE_SEPARATOR) > 0) {
                return manager.getResourceOrThrow(Identifier.parse(name)).openAsReader();
            }

            // Otherwise, attempt to load it as if it were a relative path
            var loc = origin.withPath(path -> path.substring(0, path.lastIndexOf('/') + 1) + name);
            var resource = manager.getResource(loc).orElse(null);
            if (resource == null) {
                // If that fails, attempt to load it as if it were an absolute path.
                loc = origin.withPath(name);
                resource = manager.getResourceOrThrow(loc);
            }

            return resource.openAsReader();
        };
    }

    @FunctionalInterface
    private interface ObjModelSupplier {
        ObjModel apply() throws IOException;
    }

    public static class Unbaked extends AbstractUnbakedModel {
        private final ObjModelSupplier _geometry;
        private final boolean _flipV;

        private @Nullable Geometry _loadedModel;

        private Unbaked(final StandardModelParameters parameters, ObjModelSupplier geometry, final boolean flipV) {
            super(parameters);
            _geometry = geometry;
            _loadedModel = null;
            _flipV = flipV;
        }

        @Override
        public @Nullable UnbakedGeometry geometry() {
            if (_loadedModel == null) {
                try {
                    _loadedModel = new Geometry(_geometry.apply(), _flipV);
                } catch (IOException e) {
                    throw new RuntimeException("Failed to load geometry", e);
                }
            }

            return _loadedModel;
        }
    }

    public static class Geometry implements UnbakedGeometry {
        private final ObjModel _rawModel;
        private final boolean _flipV;

        private final MutableQuad _scratchQuad = new MutableQuad();
        private final Vector3f _overallNormal = new Vector3f();
        private final Vector3f _centroid = new Vector3f();
        private final Vector3f _transformedUv = new Vector3f();
        private final Matrix4f _overallTransform = new Matrix4f();

        private Geometry(final ObjModel rawModel, final boolean flipV) {
            _rawModel = rawModel;
            _flipV = flipV;
        }

        @Override
        public QuadCollection bake(
                final TextureSlots textureSlots,
                final ModelBaker modelBaker,
                final ModelState modelState,
                final ModelDebugName modelDebugName) {
            return bake(textureSlots, modelBaker, modelState, modelDebugName, ContextMap.EMPTY);
        }

        @Override
        public QuadCollection bake(
                final TextureSlots textureSlots,
                final ModelBaker baker,
                final ModelState state,
                final ModelDebugName debugName,
                final ContextMap additionalProperties) {
            var result = new Builder();
            var visibilityMap = additionalProperties.getOrDefault(NeoForgeModelProperties.PART_VISIBILITY, Map.of());
            var transform = additionalProperties.getOrDefault(NeoForgeModelProperties.TRANSFORM, Transformation.IDENTITY);
            transform = state.transformation().compose(transform).blockCenterToCorner();

            for (var object : _rawModel.objects()) {
                bakeObject(result, object, textureSlots, baker, state, debugName, visibilityMap, transform);
            }

            return result.build();
        }

        private void bakeObject(
                Builder result,
                Object object,
                TextureSlots slots,
                ModelBaker baker,
                ModelState state,
                ModelDebugName debugName,
                Map<String, Boolean> visibilityMap,
                Transformation transform) {
            if (!visibilityMap.getOrDefault(object.name, true)) return;

            for (var face : object.faces()) {
                bakeFace(result, object, face, slots, baker, state, debugName, transform);
            }
        }

        private void bakeFace(
                Builder result,
                Object object,
                Face face,
                TextureSlots slots,
                ModelBaker baker,
                ModelState state,
                ModelDebugName debugName,
                Transformation transform) {
            var numberOfVertices = face.vertices().size();
            if (numberOfVertices != 3 && numberOfVertices != 4)
                throw new IllegalStateException("Only triangles and quads are permitted");

            Baked material = null;

            var materialName = object.material;
            if (materialName == null) materialName = object.name;

            if (_rawModel.materialLibrary != null) {
                // If the OBJ has an associated material library, apply its properties.
                var mtlMaterial = _rawModel.materialLibrary.getMaterial(materialName);
                if (mtlMaterial != null) {
                    var diffuseMap = mtlMaterial.diffuseReflectivityMap();
                    if (diffuseMap != null) {
                        material = baker.materials().resolveSlot(slots, diffuseMap, debugName);
                    }

                    if (mtlMaterial.tintIndex() != null) {
                        _scratchQuad.setTintIndex(mtlMaterial.tintIndex());
                    }

                    if (mtlMaterial.ambientReflectivity() != null) {
                        var avgLight = (mtlMaterial.ambientReflectivity().x() + mtlMaterial.ambientReflectivity().y() + mtlMaterial.ambientReflectivity().z()) / 3;
                        _scratchQuad.setLightEmission((int) (avgLight * 15));
                    }

                    float r = 1, g = 1, b = 1, a = mtlMaterial.dissolve();
                    if (mtlMaterial.diffuseReflectivity() != null) {
                        r *= mtlMaterial.diffuseReflectivity().x();
                        g *= mtlMaterial.diffuseReflectivity().y();
                        b *= mtlMaterial.diffuseReflectivity().z();
                    }

                    _scratchQuad.setColor(BakedColors.of(ARGB.colorFromFloat(a, r, g, b)));
                }
            }

            // If no material was specified in the material library, default to the name of the material specified in the OBJ.
            // This will allow the common case of being able to specify a simple texture without needing a material library.
            if (material == null) {
                material = baker.materials().resolveSlot(slots, materialName, debugName);
            }

            _scratchQuad.setSprite(material);
            var direction = face.computeApproximateDirection(object, _overallNormal);
            _scratchQuad.setDirection(direction);

            for (int i = 0; i < 4; i++) {
                // If this face only forms a triangle, emit a copy of the last vertex in order to create a degenerate quad.
                var vertexIndex = i;
                if (numberOfVertices == 3 && i == 3) vertexIndex--;

                var vertex = face.vertices().get(vertexIndex);
                var position = object.position(vertex.positionReference());
                _scratchQuad.setPosition(i, position);

                if (vertex.normalReference() != null) {
                    _scratchQuad.setNormal(i, object.normal(vertex.normalReference()));
                }

                if (vertex.textureCoordinateReference() != null) {
                    // Models exported by the likes of Blender often have an inverted Y axis for UV coordinates, so we invert it here.
                    var uv = object.uv(vertex.textureCoordinateReference());
                    var u = uv.x();
                    var v = _flipV ? (1 - uv.y()) : uv.y();

                    // Apply UV transformations in order to support uvlock
                    var uvTransform = state.inverseFaceTransformation(direction);
                    if (!MatrixUtil.isIdentity(uvTransform)) {
                        _transformedUv.set(u - 0.5f, v - 0.5f, 0.0f);
                        uvTransform.transformPosition(_transformedUv);
                        _scratchQuad.setUvFromSprite(i, _transformedUv.x() + 0.5f, _transformedUv.y() + 0.5f);
                    } else {
                        _scratchQuad.setUvFromSprite(i, u, v);
                    }
                }
            }

            // Apply the model transform from the model state.
            if (!transform.isIdentity()) {
                _overallTransform.set(transform.getMatrix());
                _scratchQuad.transform(_overallTransform);
            }

            // If the face is practically touching the block boundary, it can typically be culled.
            var cullFace = estimateCullFace(_scratchQuad, direction);
            if (cullFace != null)
                result.addCulledFace(direction, _scratchQuad.toBakedQuad());
            else
                result.addUnculledFace(_scratchQuad.toBakedQuad());
        }

        private @Nullable Direction estimateCullFace(MutableQuad quad, Direction facing) {
            var centroid = computeCentroid(quad, _centroid);

            // Block bounds are between 0 and 1 in object space.
            var positionOfFace = switch (facing.getAxisDirection()) {
                case POSITIVE -> 1.0;
                case NEGATIVE -> 0.0;
            };

            // If the centroid is close to the target face, assume the entire quad is.
            // Technically, this will mark some extreme geometry as being close to the face,
            // but we're going to assume that the average model won't have geometry like that.
            var isCloseToFace = switch (facing.getAxis()) {
                case X -> Mth.equal(centroid.x(), positionOfFace);
                case Y -> Mth.equal(centroid.y(), positionOfFace);
                case Z -> Mth.equal(centroid.z(), positionOfFace);
            };

            return isCloseToFace ? facing : null;
        }

        private static Vector3f computeCentroid(MutableQuad quad, Vector3f output) {
            output.set(0, 0, 0);
            for (int vertex = 0; vertex < 4; vertex++)
                output.add(quad.x(vertex), quad.y(vertex), quad.z(vertex));

            output.div(4);
            return output;
        }
    }
}
