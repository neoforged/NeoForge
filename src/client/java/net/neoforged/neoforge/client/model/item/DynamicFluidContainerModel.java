/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.model.item;

import com.mojang.math.Transformation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.item.CompositeModel;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import net.neoforged.neoforge.client.color.item.FluidContentsTint;
import net.neoforged.neoforge.client.model.ComposedModelState;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import net.neoforged.neoforge.client.model.UnbakedElementsHelper;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A dynamic fluid container model, capable of re-texturing itself at runtime to match the contained fluid.
 * <p>
 * Composed of a base layer, a fluid layer (applied with a mask) and a cover layer (optionally applied with a mask).
 * The entire model may optionally be flipped if the fluid is gaseous, and the fluid layer may glow if light-emitting.
 */
@SuppressWarnings("deprecation")
public class DynamicFluidContainerModel implements ItemModel {
    // Depth offsets to prevent Z-fighting
    private static final Transformation FLUID_TRANSFORM = new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, 1.002f), new Quaternionf());
    private static final Transformation COVER_TRANSFORM = new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, 1.004f), new Quaternionf());
    private static final ModelDebugName DEBUG_NAME = () -> "DynamicFluidContainerModel";
    private static final ItemRenderTypes RENDER_TYPES_CUTOUT_BLOCK = new ItemRenderTypes(Sheets.cutoutBlockItemSheet(), Sheets.cutoutBlockItemGlintSheet(), Sheets.cutoutBlockItemGlintSpecialSheet());
    private static final ItemRenderTypes RENDER_TYPES_CUTOUT_ITEM = new ItemRenderTypes(Sheets.cutoutItemSheet(), Sheets.cutoutItemGlintSheet(), Sheets.cutoutItemGlintSpecialSheet());
    private static final ItemRenderTypes RENDER_TYPES_TRANSLUCENT_BLOCK = new ItemRenderTypes(Sheets.translucentBlockItemSheet(), Sheets.translucentBlockItemGlintSheet(), Sheets.translucentBlockItemGlintSpecialSheet());
    private static final ItemRenderTypes RENDER_TYPES_TRANSLUCENT_ITEM = new ItemRenderTypes(Sheets.translucentItemSheet(), Sheets.translucentItemGlintSheet(), Sheets.translucentItemGlintSpecialSheet());
    private static final ItemRenderTypes RENDER_TYPES_CUTOUT_UNLIT_BLOCK = new ItemRenderTypes(
            NeoForgeRenderTypes.getItemCutoutUnlit(TextureAtlas.LOCATION_BLOCKS),
            NeoForgeRenderTypes.getItemGlintCutoutUnlit(TextureAtlas.LOCATION_BLOCKS),
            NeoForgeRenderTypes.getItemGlintSpecialCutoutUnlit(TextureAtlas.LOCATION_BLOCKS));
    private static final ItemRenderTypes RENDER_TYPES_CUTOUT_UNLIT_ITEM = new ItemRenderTypes(
            NeoForgeRenderTypes.getItemCutoutUnlit(TextureAtlas.LOCATION_ITEMS),
            NeoForgeRenderTypes.getItemGlintCutoutUnlit(TextureAtlas.LOCATION_ITEMS),
            NeoForgeRenderTypes.getItemGlintSpecialCutoutUnlit(TextureAtlas.LOCATION_ITEMS));
    private static final ItemRenderTypes RENDER_TYPES_TRANSLUCENT_UNLIT_BLOCK = new ItemRenderTypes(
            NeoForgeRenderTypes.getItemTranslucentUnlit(TextureAtlas.LOCATION_BLOCKS),
            NeoForgeRenderTypes.getItemGlintTranslucentUnlit(TextureAtlas.LOCATION_BLOCKS),
            NeoForgeRenderTypes.getItemGlintSpecialTranslucentUnlit(TextureAtlas.LOCATION_BLOCKS));
    private static final ItemRenderTypes RENDER_TYPES_TRANSLUCENT_UNLIT_ITEM = new ItemRenderTypes(
            NeoForgeRenderTypes.getItemTranslucentUnlit(TextureAtlas.LOCATION_ITEMS),
            NeoForgeRenderTypes.getItemGlintTranslucentUnlit(TextureAtlas.LOCATION_ITEMS),
            NeoForgeRenderTypes.getItemGlintSpecialTranslucentUnlit(TextureAtlas.LOCATION_ITEMS));

    private final Unbaked unbakedModel;
    private final BakingContext bakingContext;
    private final Matrix4fc transformation;
    private final ItemTransforms itemTransforms;
    private final Map<Fluid, ItemModel> cache = new IdentityHashMap<>(); // contains all the baked models since they'll never change

    private DynamicFluidContainerModel(Unbaked unbakedModel, BakingContext bakingContext, Matrix4fc transformation) {
        this.unbakedModel = unbakedModel;
        this.bakingContext = bakingContext;
        this.transformation = transformation;
        // Source ItemTransforms from the base item model
        var baseItemModel = bakingContext.blockModelBaker().getModel(Identifier.withDefaultNamespace("item/generated"));
        this.itemTransforms = baseItemModel.getTopTransforms();
    }

    private ItemModel bakeModelForFluid(Fluid fluid) {
        ModelBaker baker = bakingContext.blockModelBaker();
        MaterialBaker materials = baker.materials();
        FluidModel fluidModel = Minecraft.getInstance()
                .getModelManager()
                .getFluidStateModelSet()
                .get(fluid.defaultFluidState());

        Material particleLocation = unbakedModel.textures.particle.orElse(null);
        Material baseLocation = unbakedModel.textures.base.orElse(null);
        Material fluidMaskLocation = unbakedModel.textures.fluid.orElse(null);
        Material coverLocation = unbakedModel.textures.cover.orElse(null);

        Material.Baked baseSprite = baseLocation != null ? materials.get(baseLocation, DEBUG_NAME) : null;
        Material.Baked fluidSprite = fluid != Fluids.EMPTY ? fluidModel.stillMaterial() : null;
        Material.Baked coverSprite = (coverLocation != null && (!unbakedModel.coverIsMask || baseLocation != null)) ? materials.get(coverLocation, DEBUG_NAME) : null;

        Material.Baked particleSprite = particleLocation != null ? materials.get(particleLocation, DEBUG_NAME) : null;

        if (particleSprite == null) particleSprite = fluidSprite;
        if (particleSprite == null) particleSprite = baseSprite;
        if (particleSprite == null && !unbakedModel.coverIsMask) particleSprite = coverSprite;

        // If the fluid is lighter than air, rotate 180deg to turn it upside down
        ModelState state = BlockModelRotation.IDENTITY;
        if (unbakedModel.flipGas && fluid != Fluids.EMPTY && fluid.builtInRegistryHolder().is(Tags.Fluids.LIGHTER_THAN_AIR)) {
            state = new ComposedModelState(state, new Transformation(null, new Quaternionf(0, 0, 1, 0), null, null));
        }

        List<ItemModel> subModels = new ArrayList<>();
        ModelRenderProperties renderProperties = new ModelRenderProperties(false, particleSprite, itemTransforms);

        if (baseLocation != null) {
            // Base texture
            QuadCollection quads = baker.compute(new ItemModelGenerator.ItemLayerKey(baseSprite, state, 0));
            subModels.add(new CuboidItemModelWrapper(List.of(), quads, renderProperties, transformation));
        }

        if (fluidMaskLocation != null && fluidSprite != null) {
            Material.Baked templateSprite = materials.get(fluidMaskLocation, DEBUG_NAME);
            // Fluid layer
            ModelState transformedState = new ComposedModelState(state, FLUID_TRANSFORM);
            boolean opaque = unbakedModel.forceOpaqueFluid;
            boolean emissive = unbakedModel.applyFluidLuminosity && fluid.getLightEmission() > 0;
            ModelBaker.Interner interner = baker.interner();
            ItemRenderTypes renderTypes = computeFluidItemRenderType(fluidSprite, opaque, emissive);
            Direction shadeDir = emissive ? Direction.UP : null;
            BakedQuad.MaterialInfo fluidInfo = interner.materialInfo(new BakedQuad.MaterialInfo(
                    fluidSprite.sprite(), ChunkSectionLayer.SOLID, renderTypes.item, renderTypes.itemGlint, renderTypes.itemGlintSpecial, 0, shadeDir, emissive ? Level.MAX_BRIGHTNESS : 0, !emissive));
            QuadCollection quads = UnbakedElementsHelper.bakeItemMaskQuads(baker, templateSprite, fluidInfo, transformedState, ExtraFaceData.DEFAULT); // Use template as mask

            subModels.add(new CuboidItemModelWrapper(List.of(FluidContentsTint.INSTANCE), quads, renderProperties, transformation));
        }

        if (coverSprite != null) {
            Material.Baked sprite = unbakedModel.coverIsMask ? baseSprite : coverSprite;
            // Cover/overlay
            ModelState transformedState = new ComposedModelState(state, COVER_TRANSFORM);
            QuadCollection quads = UnbakedElementsHelper.bakeItemMaskQuads(baker, 0, coverSprite, sprite, transformedState); // Use cover as mask
            subModels.add(new CuboidItemModelWrapper(List.of(), quads, renderProperties, transformation));
        }

        return new CompositeModel(subModels);
    }

    // Force all fluids into cutout to avoid blending issues with block atlas sprites being rendered in front of item atlas sprites (unless the model opts out of it)
    private static ItemRenderTypes computeFluidItemRenderType(Material.Baked material, boolean forceOpaque, boolean emissive) {
        boolean translucent = !forceOpaque && (material.forceTranslucent() || material.sprite().transparency().hasTranslucent());
        if (material.sprite().atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS)) {
            if (translucent) {
                return emissive ? RENDER_TYPES_TRANSLUCENT_UNLIT_BLOCK : RENDER_TYPES_TRANSLUCENT_BLOCK;
            } else {
                return emissive ? RENDER_TYPES_CUTOUT_UNLIT_BLOCK : RENDER_TYPES_CUTOUT_BLOCK;
            }
        } else {
            if (translucent) {
                return emissive ? RENDER_TYPES_TRANSLUCENT_UNLIT_ITEM : RENDER_TYPES_TRANSLUCENT_ITEM;
            } else {
                return emissive ? RENDER_TYPES_CUTOUT_UNLIT_ITEM : RENDER_TYPES_CUTOUT_ITEM;
            }
        }
    }

    @Override
    public void update(ItemStackRenderState renderState, ItemStack stack, ItemModelResolver modelResolver, ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        var fluidStack = FluidUtil.getFirstStackContained(stack);
        var fluid = fluidStack.isEmpty() ? unbakedModel.fluid : fluidStack.getFluid();

        cache.computeIfAbsent(fluid, this::bakeModelForFluid)
                .update(renderState, stack, modelResolver, displayContext, level, owner, seed);
    }

    private record ItemRenderTypes(RenderType item, RenderType itemGlint, RenderType itemGlintSpecial) {}

    public record Textures(
            Optional<Material> particle,
            Optional<Material> base,
            Optional<Material> fluid,
            Optional<Material> cover) {
        public static final Codec<Textures> CODEC = RecordCodecBuilder.<Textures>create(
                instance -> instance
                        .group(
                                Material.CODEC.optionalFieldOf("particle").forGetter(Textures::particle),
                                Material.CODEC.optionalFieldOf("base").forGetter(Textures::base),
                                Material.CODEC.optionalFieldOf("fluid").forGetter(Textures::fluid),
                                Material.CODEC.optionalFieldOf("cover").forGetter(Textures::cover))
                        .apply(instance, Textures::new))
                .validate(textures -> {
                    if (textures.particle.isPresent() || textures.base.isPresent() || textures.fluid.isPresent() || textures.cover.isPresent()) {
                        return DataResult.success(textures);
                    }
                    return DataResult.error(() -> "Dynamic fluid container model requires at least one particle, base, fluid or cover texture.");
                });
    }

    /// @param forceOpaqueFluid Whether the fluid should always be rendered opaque regardless of its actual translucency. Disabling this may cause issues with translucent fluids
    ///                         on top of a base texture stitched to the item atlas
    public record Unbaked(Textures textures, Fluid fluid, boolean flipGas, boolean coverIsMask, boolean applyFluidLuminosity, boolean forceOpaqueFluid) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(
                instance -> instance
                        .group(
                                Textures.CODEC.fieldOf("textures").forGetter(Unbaked::textures),
                                BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Unbaked::fluid),
                                Codec.BOOL.optionalFieldOf("flip_gas", false).forGetter(Unbaked::flipGas),
                                Codec.BOOL.optionalFieldOf("cover_is_mask", true).forGetter(Unbaked::coverIsMask),
                                Codec.BOOL.optionalFieldOf("apply_fluid_luminosity", true).forGetter(Unbaked::applyFluidLuminosity),
                                Codec.BOOL.optionalFieldOf("force_opaque_fluid", true).forGetter(Unbaked::forceOpaqueFluid))
                        .apply(instance, Unbaked::new));

        public Unbaked(Textures textures, Fluid fluid, boolean flipGas, boolean coverIsMask, boolean applyFluidLuminosity) {
            this(textures, fluid, flipGas, coverIsMask, applyFluidLuminosity, true);
        }

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public ItemModel bake(BakingContext bakingContext, Matrix4fc transformation) {
            return new DynamicFluidContainerModel(this, bakingContext, transformation);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            //No dependencies
        }
    }
}
