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
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.neoforged.neoforge.client.model.AbstractUnbakedModel;
import net.neoforged.neoforge.client.model.ExtendedUnbakedGeometry;
import net.neoforged.neoforge.client.model.NeoForgeModelProperties;
import net.neoforged.neoforge.client.model.StandardModelParameters;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;
import net.neoforged.neoforge.client.model.obj.MaterialLibrary;
import net.neoforged.neoforge.client.model.obj.ObjLoader;
import net.neoforged.neoforge.client.model.obj.ObjModel;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.MutableQuad;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public class ObjModelLoader implements UnbakedModelLoader<ObjModelLoader.Unbaked> {
    private ObjModelLoader() {};

    public static ObjModelLoader INSTANCE = new ObjModelLoader();

    @Override
    public Unbaked read(final JsonObject jsonObject, final JsonDeserializationContext deserializationContext) throws JsonParseException {
        if (!jsonObject.has("model")) {
            throw new JsonParseException("OBJ Loader requires a 'model' key that points to a valid .OBJ model.");
        }

        ObjLoader.ResourceLocator resourceMapper = getResourceMapper();
        Identifier origin = Identifier.parse(jsonObject.get("model").getAsString());
        boolean flipV = GsonHelper.getAsBoolean(jsonObject, "flip_v", true);
        boolean shadeQuads = GsonHelper.getAsBoolean(jsonObject, "shade_quads", true);

        StandardModelParameters modelParameters = StandardModelParameters.parse(jsonObject, deserializationContext);
        try {
            // TODO: a geometry cache may be necessary here
            ObjModel geometry = ObjLoader.load(origin, resourceMapper.apply(origin, origin.getPath()), resourceMapper);

            return new Unbaked(modelParameters, geometry, flipV, shadeQuads);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static ObjLoader.ResourceLocator getResourceMapper() {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        return (origin, name) -> {
            // Assume it's a resource location with an absolute location if possible.
            if (name.indexOf(Identifier.NAMESPACE_SEPARATOR) > 0) {
                return manager.getResourceOrThrow(Identifier.parse(name)).openAsReader();
            }

            // Otherwise, attempt to load it as if it were a relative path
            Identifier loc = origin.withPath(path -> path.substring(0, path.lastIndexOf('/') + 1) + name);
            Resource resource = manager.getResource(loc).orElse(null);
            if (resource == null) {
                // If that fails, attempt to load it as if it were an absolute path.
                loc = origin.withPath(name);
                resource = manager.getResourceOrThrow(loc);
            }

            return resource.openAsReader();
        };
    }

    public static class Unbaked extends AbstractUnbakedModel {
        private final Geometry geometry;

        private Unbaked(StandardModelParameters parameters, ObjModel geometry, boolean flipV, boolean shadeQuads) {
            super(parameters);
            this.geometry = new Geometry(geometry, flipV, shadeQuads);
        }

        @Override
        public @Nullable UnbakedGeometry geometry() {
            return geometry;
        }
    }

    public static class Geometry implements ExtendedUnbakedGeometry {
        private final ObjModel rawModel;
        private final boolean flipV;
        private final boolean shadeQuads;

        private final MutableQuad scratchQuad = new MutableQuad();
        private final Vector3f overallNormal = new Vector3f();
        private final Vector3f centroid = new Vector3f();
        private final Vector3f transformedUv = new Vector3f();
        private final Matrix4f overallTransform = new Matrix4f();

        private Geometry(ObjModel rawModel, boolean flipV, boolean shadeQuads) {
            this.rawModel = rawModel;
            this.flipV = flipV;
            this.shadeQuads = shadeQuads;
        }

        @Override
        public QuadCollection bake(
                TextureSlots textureSlots,
                ModelBaker baker,
                ModelState state,
                ModelDebugName debugName,
                ContextMap additionalProperties) {
            QuadCollection.Builder result = new QuadCollection.Builder();
            Map<String, Boolean> visibilityMap = additionalProperties.getOrDefault(NeoForgeModelProperties.PART_VISIBILITY, Map.of());
            Transformation transform = additionalProperties.getOrDefault(NeoForgeModelProperties.TRANSFORM, Transformation.IDENTITY);
            transform = state.transformation().compose(transform).blockCenterToCorner();

            for (ObjModel.ModelObject object : rawModel.objects) {
                if (!visibilityMap.getOrDefault(object.name, true)) {
                    continue;
                }

                for (ObjModel.Face face : object.faces()) {
                    bakeFace(result, object, face, textureSlots, baker, state, debugName, transform);
                }
            }

            return result.build();
        }

        /// Gets the raw OBJ model as it was parsed.
        /// 
        /// @return The parsed {@link ObjModel OBJ}.
        public ObjModel objModel() {
            return this.rawModel;
        }

        private void bakeFace(
                QuadCollection.Builder result,
                ObjModel.ModelObject object,
                ObjModel.Face face,
                TextureSlots slots,
                ModelBaker baker,
                ModelState state,
                ModelDebugName debugName,
                Transformation transform) {
            int numberOfVertices = face.vertices().size();
            if (numberOfVertices != 3 && numberOfVertices != 4) {
                throw new IllegalStateException("Only triangles and quads are permitted");
            }

            Material.Baked material = null;

            String materialName = object.material;
            if (materialName == null) {
                materialName = object.name;
            }

            if (rawModel.materialLibrary != null) {
                // If the OBJ has an associated material library, apply its properties.
                MaterialLibrary.Material mtlMaterial = rawModel.materialLibrary.getMaterial(materialName);
                if (mtlMaterial != null) {
                    String diffuseMap = mtlMaterial.diffuseReflectivityMap();
                    if (diffuseMap != null) {
                        material = baker.materials().resolveSlot(slots, diffuseMap, debugName);
                    }

                    if (mtlMaterial.tintIndex() != null) {
                        scratchQuad.setTintIndex(mtlMaterial.tintIndex());
                    }

                    if (mtlMaterial.ambientReflectivity() != null) {
                        float avgLight = (mtlMaterial.ambientReflectivity().x() + mtlMaterial.ambientReflectivity().y() + mtlMaterial.ambientReflectivity().z()) / 3;
                        scratchQuad.setLightEmission((int) (avgLight * 15));
                    }

                    float r = 1;
                    float g = 1;
                    float b = 1;
                    float a = mtlMaterial.dissolve();
                    if (mtlMaterial.diffuseReflectivity() != null) {
                        r *= mtlMaterial.diffuseReflectivity().x();
                        g *= mtlMaterial.diffuseReflectivity().y();
                        b *= mtlMaterial.diffuseReflectivity().z();
                    }

                    scratchQuad.setColor(BakedColors.of(ARGB.colorFromFloat(a, r, g, b)));
                }
            }

            // If no material was specified in the material library, default to the name of the material specified in the OBJ.
            // This will allow the common case of being able to specify a simple texture without needing a material library.
            if (material == null) {
                material = baker.materials().resolveSlot(slots, materialName, debugName);
            }

            scratchQuad.setSprite(material);

            if (!shadeQuads) {
                scratchQuad.setShadeOverride(Direction.UP);
            }

            Direction direction = face.computeApproximateDirection(object, overallNormal);
            scratchQuad.setDirection(direction);

            for (int i = 0; i < 4; i++) {
                // If this face only forms a triangle, emit a copy of the last vertex in order to create a degenerate quad.
                int vertexIndex = i;
                if (numberOfVertices == 3 && i == 3) {
                    vertexIndex--;
                }

                ObjModel.Face.Vertex vertex = face.vertices().get(vertexIndex);
                Vector3fc position = object.position(vertex.positionReference());
                scratchQuad.setPosition(i, position);

                if (vertex.normalReference() != null) {
                    scratchQuad.setNormal(i, object.normal(vertex.normalReference()));
                }

                if (vertex.textureCoordinateReference() != null) {
                    // Models exported by the likes of Blender often have an inverted Y axis for UV coordinates, so we invert it here.
                    Vector3fc uv = object.uv(vertex.textureCoordinateReference());
                    float u = uv.x();
                    float v = flipV ? (1 - uv.y()) : uv.y();

                    // Apply UV transformations in order to support uvlock
                    Matrix4fc uvTransform = state.inverseFaceTransformation(direction);
                    if (!MatrixUtil.isIdentity(uvTransform)) {
                        transformedUv.set(u - 0.5f, v - 0.5f, 0.0f);
                        uvTransform.transformPosition(transformedUv);
                        scratchQuad.setUvFromSprite(i, transformedUv.x() + 0.5f, transformedUv.y() + 0.5f);
                    } else {
                        scratchQuad.setUvFromSprite(i, u, v);
                    }
                }
            }

            // Apply the model transform from the model state.
            if (!transform.isIdentity()) {
                overallTransform.set(transform.getMatrix());
                scratchQuad.transform(overallTransform);
            }

            // If the face is practically touching the block boundary, it can typically be culled.
            Direction cullFace = estimateCullFace(scratchQuad, direction);
            if (cullFace != null) {
                result.addCulledFace(direction, scratchQuad.toBakedQuad());
            } else {
                result.addUnculledFace(scratchQuad.toBakedQuad());
            }
        }

        private @Nullable Direction estimateCullFace(MutableQuad quad, Direction facing) {
            Vector3fc centroid = computeCentroid(quad, this.centroid);

            // Block bounds are between 0 and 1 in object space.
            float positionOfFace = switch (facing.getAxisDirection()) {
                case POSITIVE -> 1.0f;
                case NEGATIVE -> 0.0f;
            };

            // If the centroid is close to the target face, assume the entire quad is.
            // Technically, this will mark some extreme geometry as being close to the face,
            // but we're going to assume that the average model won't have geometry like that.
            boolean isCloseToFace = switch (facing.getAxis()) {
                case X -> Mth.equal(centroid.x(), positionOfFace);
                case Y -> Mth.equal(centroid.y(), positionOfFace);
                case Z -> Mth.equal(centroid.z(), positionOfFace);
            };

            return isCloseToFace ? facing : null;
        }

        private static Vector3f computeCentroid(MutableQuad quad, Vector3f output) {
            output.set(0, 0, 0);
            for (int vertex = 0; vertex < 4; vertex++) {
                output.add(quad.x(vertex), quad.y(vertex), quad.z(vertex));
            }

            output.div(4);
            return output;
        }
    }
}
