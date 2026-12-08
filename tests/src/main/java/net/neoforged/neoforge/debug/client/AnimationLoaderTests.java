/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.client;

import com.google.common.collect.Sets;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.definitions.BreezeAnimation;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.entity.animation.json.AnimationLoader;
import net.neoforged.neoforge.client.entity.animation.json.AnimationParser;
import net.neoforged.neoforge.client.event.ClientResourceLoadFinishedEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

@ForEachTest(side = Dist.CLIENT, groups = "client.animation")
public class AnimationLoaderTests {
    @TestHolder(description = "Tests that data-driven animations are loaded at the correct time", enabledByDefault = true)
    static void animLoaderTest(final DynamicTest test) {
        var entity = test.registrationHelper().entityTypes().registerEntityType("test", TestEntity::new, MobCategory.AMBIENT);
        Identifier itemModelId = Identifier.fromNamespaceAndPath(test.createModId(), "test_item_model");
        Identifier itemModelFile = Identifier.fromNamespaceAndPath(test.createModId(), "test_item");
        test.framework().modEventBus().addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(TestEntityModel.LAYER_LOC, TestEntityModel::createLayer);
        });
        test.registrationHelper().registrar(ClientRegistries.ENTITY_RENDERER)
                .<EntityRendererProvider<TestEntity>>register(entity.key().identifier().getPath(), () -> context -> new TestEntityRenderer(context, test));
        test.registrationHelper().registrar(ClientRegistries.ITEM_MODEL_TYPE)
                .register(itemModelId.getPath(), () -> new TestItemModel(test).codec);
    }

    @TestHolder(description = "Tests that animations survive a serialization roundtrip", enabledByDefault = true)
    static void breezeRoundTripTest(final DynamicTest test) {
        test.eventListeners().forge().addListener((ClientResourceLoadFinishedEvent event) -> {
            if (!event.isInitial()) {
                return;
            }

            AnimationDefinition beforeSerialize = BreezeAnimation.JUMP;
            JsonElement serialized = AnimationParser.CODEC.encodeStart(JsonOps.INSTANCE, beforeSerialize).getOrThrow();
            AnimationDefinition afterDeserialize = AnimationParser.CODEC.parse(JsonOps.INSTANCE, serialized).getOrThrow();
            String mismatch = checkAnimationsMatch(beforeSerialize, afterDeserialize);
            if (mismatch != null) {
                test.fail("Breeze animation did not survive serialization roundtrip: " + mismatch);
            } else {
                test.pass();
            }
        });
    }

    private static @Nullable String checkAnimationsMatch(AnimationDefinition before, AnimationDefinition after) {
        if (before.lengthInSeconds() != after.lengthInSeconds()) {
            return "length";
        }
        if (before.looping() != after.looping()) {
            return "looping";
        }
        if (!Sets.symmetricDifference(before.boneAnimations().keySet(), after.boneAnimations().keySet()).isEmpty()) {
            return "bone count";
        }
        for (Map.Entry<String, List<AnimationChannel>> entry : before.boneAnimations().entrySet()) {
            List<AnimationChannel> channelsBefore = entry.getValue();
            List<AnimationChannel> channelsAfter = before.boneAnimations().get(entry.getKey());
            if (channelsBefore.size() != channelsAfter.size()) {
                return "channel count in bone " + entry.getKey();
            }
            for (int channel = 0; channel < channelsBefore.size(); channel++) {
                AnimationChannel channelBefore = channelsBefore.get(channel);
                AnimationChannel channelAfter = channelsAfter.get(channel);
                if (channelBefore.target() != channelAfter.target()) {
                    return "target in channel " + channel + " in bone " + entry.getKey();
                }
                Keyframe[] keyframesBefore = channelBefore.keyframes();
                Keyframe[] keyframesAfter = channelAfter.keyframes();
                if (keyframesBefore.length != keyframesAfter.length) {
                    return "keyframe count in channel " + channel + " in bone " + entry.getKey();
                }
                for (int keyframe = 0; keyframe < keyframesBefore.length; keyframe++) {
                    if (!keyframesBefore[keyframe].equals(keyframesAfter[keyframe])) {
                        return "keyframe " + keyframe + " in channel " + channel + " in bone " + entry.getKey();
                    }
                }
            }
        }
        return null;
    }

    private static final class TestEntity extends Entity {
        private TestEntity(EntityType<? extends Entity> entityType, Level level) {
            super(entityType, level);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {}

        @Override
        protected void readAdditionalSaveData(ValueInput tag) {}

        @Override
        protected void addAdditionalSaveData(ValueOutput tag) {}

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
            return false;
        }
    }

    private static final class TestEntityModel extends EntityModel<EntityRenderState> {
        private static final ModelLayerLocation LAYER_LOC = new ModelLayerLocation(Identifier.fromNamespaceAndPath("neotests_anim_loader_test", "test"), "main");
        private static final Identifier ANIM_LOC = Identifier.fromNamespaceAndPath("neotests_anim_loader_test", "empty_animation");

        private TestEntityModel(ModelPart modelPart, DynamicTest test) {
            super(modelPart);
            if (AnimationLoader.INSTANCE.getAnimation(ANIM_LOC) != null) {
                test.pass();
            } else {
                test.fail("Test animation not loaded in time");
            }
        }

        private static LayerDefinition createLayer() {
            return LayerDefinition.create(new MeshDefinition(), 0, 0);
        }
    }

    private static final class TestEntityRenderer extends EntityRenderer<TestEntity, EntityRenderState> {
        private TestEntityRenderer(EntityRendererProvider.Context context, DynamicTest test) {
            super(context);
            new TestEntityModel(context.bakeLayer(TestEntityModel.LAYER_LOC), test);
        }

        @Override
        public EntityRenderState createRenderState() {
            return new EntityRenderState();
        }
    }

    private static final class TestItemModel implements ItemModel.Unbaked {
        private final DynamicTest test;
        private final MapCodec<TestItemModel> codec;

        private TestItemModel(DynamicTest test) {
            this.test = test;
            this.codec = MapCodec.unit(this);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            AnimationLoader.PendingAnimations pendingAnimations = context.pendingAnimations();
            if (pendingAnimations.get(TestEntityModel.ANIM_LOC) == null) {
                this.test.fail("Test animation not present in PendingAnimations");
            } else {
                this.test.pass();
            }
            return context.missingItemModel();
        }

        @Override
        public void resolveDependencies(Resolver resolver) {}

        @Override
        public MapCodec<TestItemModel> type() {
            return codec;
        }
    }
}
