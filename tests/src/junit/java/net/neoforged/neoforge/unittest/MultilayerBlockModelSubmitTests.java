/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.unittest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.submit.ExtendedBlockModelFeatureRenderer;
import net.neoforged.neoforge.client.submit.RenderPhaseKeys;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MultilayerBlockModelSubmitTests {
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void mixedLayersAreSubmittedToTheirOwnPhases(boolean improvedTransparency) {
        var solid = quad(ChunkSectionLayer.SOLID);
        var cutout = quad(ChunkSectionLayer.CUTOUT);
        var translucentCulled = quad(ChunkSectionLayer.TRANSLUCENT);
        var translucentUnculled = quad(ChunkSectionLayer.TRANSLUCENT);
        var solidUnculled = quad(ChunkSectionLayer.SOLID);
        var cutoutUnculled = quad(ChunkSectionLayer.CUTOUT);
        var collection = submit(
                improvedTransparency,
                true,
                modelPart(List.of(solid, cutout, translucentCulled), List.of(translucentUnculled)),
                modelPart(List.of(), List.of(solidUnculled, cutoutUnculled)));

        assertThat(collectQuads(RenderPhaseKeys.SOLID.resolve(collection)))
                .containsExactlyInAnyOrder(solid, cutout, solidUnculled, cutoutUnculled);
        assertThat(collectQuads(RenderPhaseKeys.TRANSLUCENT_BLOCKS_AND_ITEMS.resolve(collection)))
                .containsExactlyInAnyOrder(translucentCulled, translucentUnculled);
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void unculledQuadsCanRequireASolidSubmission(boolean improvedTransparency) {
        var solid = quad(ChunkSectionLayer.SOLID);
        var translucent = quad(ChunkSectionLayer.TRANSLUCENT);
        var collection = submit(improvedTransparency, true, modelPart(List.of(translucent), List.of(solid)));

        assertThat(collectQuads(RenderPhaseKeys.SOLID.resolve(collection))).containsExactly(solid);
        assertThat(collectQuads(RenderPhaseKeys.TRANSLUCENT_BLOCKS_AND_ITEMS.resolve(collection))).containsExactly(translucent);
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void cutoutOnlyOpaqueQuadsCanRequireASolidSubmission(boolean improvedTransparency) {
        var cutout = quad(ChunkSectionLayer.CUTOUT);
        var translucent = quad(ChunkSectionLayer.TRANSLUCENT);
        var collection = submit(
                improvedTransparency,
                true,
                modelPart(List.of(translucent), List.of()),
                modelPart(List.of(), List.of(cutout)));

        assertThat(collectQuads(RenderPhaseKeys.SOLID.resolve(collection))).containsExactly(cutout);
        assertThat(collectQuads(RenderPhaseKeys.TRANSLUCENT_BLOCKS_AND_ITEMS.resolve(collection))).containsExactly(translucent);
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void opaqueAndCutoutModelsDoNotEnterTheTranslucentPhase(boolean improvedTransparency) {
        var solid = quad(ChunkSectionLayer.SOLID);
        var cutout = quad(ChunkSectionLayer.CUTOUT);
        var collection = submit(improvedTransparency, false, modelPart(List.of(solid), List.of(cutout)));

        assertThat(collectQuads(RenderPhaseKeys.SOLID.resolve(collection))).containsExactlyInAnyOrder(solid, cutout);
        assertThat(RenderPhaseKeys.TRANSLUCENT_BLOCKS_AND_ITEMS.resolve(collection).isEmpty()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void fullyTranslucentModelsDoNotNeedAnEmptySolidSubmission(boolean improvedTransparency) {
        var translucentCulled = quad(ChunkSectionLayer.TRANSLUCENT);
        var translucentUnculled = quad(ChunkSectionLayer.TRANSLUCENT);
        var collection = submit(improvedTransparency, true, modelPart(List.of(translucentCulled), List.of(translucentUnculled)));

        assertThat(RenderPhaseKeys.SOLID.resolve(collection).isEmpty()).isTrue();
        assertThat(collectQuads(RenderPhaseKeys.TRANSLUCENT_BLOCKS_AND_ITEMS.resolve(collection)))
                .containsExactlyInAnyOrder(translucentCulled, translucentUnculled);
    }

    private static SubmitNodeCollection submit(boolean improvedTransparency, boolean translucent, BlockStateModelPart... parts) {
        var collection = new SubmitNodeCollection(improvedTransparency, new TranslucentFeatureRenderPhase());
        collection.submitMultiLayerBlockModel(new PoseStack(), List.of(parts), translucent, new int[0], 0, 0, 0);
        return collection;
    }

    private static List<BakedQuad> collectQuads(FeatureRenderPhase<?> phase) {
        List<BakedQuad> quads = new ArrayList<>();
        phase.sortInto((node, strictlyOrdered) -> {
            assertThat(node).isInstanceOf(ExtendedBlockModelFeatureRenderer.Submit.class);
            ((ExtendedBlockModelFeatureRenderer.Submit) node).forEachQuad(quads::add);
        });
        return quads;
    }

    private static BlockStateModelPart modelPart(List<BakedQuad> culled, List<BakedQuad> unculled) {
        var part = mock(BlockStateModelPart.class);
        when(part.getQuads(nullable(Direction.class))).thenReturn(List.of());
        when(part.getQuads(Direction.NORTH)).thenReturn(culled);
        when(part.getQuads(null)).thenReturn(unculled);
        return part;
    }

    private static BakedQuad quad(ChunkSectionLayer layer) {
        var quad = mock(BakedQuad.class);
        var material = mock(BakedQuad.MaterialInfo.class);
        when(material.layer()).thenReturn(layer);
        when(quad.materialInfo()).thenReturn(material);
        return quad;
    }
}
