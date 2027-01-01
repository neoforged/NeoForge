/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.attachment;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.LevelAttachmentsSavedData;
import net.neoforged.neoforge.attachment.ServerSessionData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.registration.RegistrationHelper;

@ForEachTest(groups = "attachment")
public class AttachmentTests {
    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Ensures that chunk attachments can capture a reference to the containing LevelChunk.")
    static void chunkAttachmentReferenceTest(DynamicTest test, RegistrationHelper reg) {
        class ChunkMutableInt implements ValueIOSerializable {
            private final LevelChunk chunk;
            private int value;

            public ChunkMutableInt(LevelChunk chunk, int value) {
                this.chunk = chunk;
                this.value = value;
            }

            public int getValue() {
                return value;
            }

            public void setValue(int value) {
                this.value = value;
                chunk.markUnsaved();
            }

            @Override
            public void serialize(ValueOutput output) {
                output.putInt("value", value);
            }

            @Override
            public void deserialize(ValueInput input) {
                this.value = input.getIntOr("value", 0);
            }
        }

        var attachmentType = reg.registrar(NeoForgeRegistries.Keys.ATTACHMENT_TYPES)
                .register("chunk_mutable_int", () -> AttachmentType.serializable(chunk -> new ChunkMutableInt((LevelChunk) chunk, 0)).build());

        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> {
            event.getDispatcher()
                    .register(literal(test.id())
                            .then(literal("print_and_increment")
                                    .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
                                    .executes(ctx -> {
                                        var chunk = ctx.getSource().getLevel().getChunkAt(BlockPos.containing(ctx.getSource().getPosition()));
                                        var attachment = chunk.getData(attachmentType);
                                        attachment.setValue(attachment.getValue() + 1);
                                        ctx.getSource().sendSuccess(() -> Component.literal("New attachment value: " + attachment.getValue()), false);
                                        return Command.SINGLE_SUCCESS;
                                    })));
        });

        test.onGameTest(helper -> {
            var player = helper.makeOpMockPlayer(LevelBasedPermissionSet.OWNER);
            var pos = helper.absolutePos(BlockPos.ZERO);
            player.setPos(Vec3.atCenterOf(pos));

            helper.getLevel().getChunk(pos).removeData(attachmentType); // remove data to ensure that the test can run multiple times

            helper.getLevel().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), test.id() + " print_and_increment");
            helper.assertTrue(((LevelChunk) helper.getLevel().getChunk(pos)).getData(attachmentType).getValue() == 1,
                    "Chunk attachment value should have been 1");

            helper.getLevel().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), test.id() + " print_and_increment");
            helper.assertTrue(((LevelChunk) helper.getLevel().getChunk(pos)).getData(attachmentType).getValue() == 2,
                    "Chunk attachment value should have been 2");

            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Ensures that player attachments are copied on respawn when appropriate.")
    static void playerAttachmentCopyOnRespawn(DynamicTest test, RegistrationHelper reg) {
        var lostOnDeathBoolean = reg.attachments()
                .register("lost_on_death_boolean", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("value")).build());
        var keptOnDeathBoolean = reg.attachments()
                .register("kept_on_death_boolean", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("value")).copyOnDeath().build());

        test.onGameTest(helper -> {
            var player = helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL);
            player.setData(lostOnDeathBoolean, true);
            player.setData(keptOnDeathBoolean, true);

            var returningPlayer = player.level().getServer().getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);

            helper.assertTrue(returningPlayer.getData(lostOnDeathBoolean), "Lost-on-death attachment should have remained after end portal respawning.");
            helper.assertTrue(returningPlayer.getData(keptOnDeathBoolean), "Kept-on-death attachment should have remained after end portal respawning.");

            var respawnedPlayer = player.level().getServer().getPlayerList().respawn(returningPlayer, false, Entity.RemovalReason.KILLED);

            helper.assertFalse(respawnedPlayer.getData(lostOnDeathBoolean), "Lost-on-death attachment should not have remained after respawning.");
            helper.assertTrue(respawnedPlayer.getData(keptOnDeathBoolean), "Kept-on-death attachment should have remained after respawning.");

            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests that attachments with dynamic data are de/serialized well")
    static void dynamicDataContentSerialization(DynamicTest test, RegistrationHelper reg) {
        var stackType = reg.attachments()
                .register("stack", () -> AttachmentType.builder(() -> new ItemStack(Items.IRON_AXE)).serialize(ItemStack.CODEC.fieldOf("stack")).build());
        test.onGameTest(helper -> {
            var player = helper.makeMockPlayer();
            var stack = new ItemStack(Items.IRON_SWORD);
            var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            enchantments.set(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
            stack.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
            player.setData(stackType, stack);
            helper.catchException(() -> {
                var reporter = new ProblemReporter.Collector();
                var tag = TagValueOutput.createWithContext(reporter, helper.getLevel().registryAccess());
                player.serializeAttachments(tag); // This will throw if it fails
                helper.assertTrue(!reporter.hasAnyProblems(), "expected no serialisation problems");
            });
            helper.succeed();
        });
    }

    @TestHolder(description = "Regression test for neoforged/Neoforge#2728", enabledByDefault = true)
    static void pseudoEmptyAttachmentSerialization(DynamicTest test, RegistrationHelper reg) {
        record EmptyObject(int value) {}

        class TestAttachmentHolder extends AttachmentHolder {
            public void deserialize(ValueInput input) {
                // Deserialize is protected final, so we need a wrapper method
                this.deserializeAttachments(input);
            }
        }

        var nullableAttachment = reg.attachments()
                .register("nullable_attachment", () -> AttachmentType.builder(() -> new EmptyObject(1))
                        .serialize(RecordCodecBuilder.mapCodec(
                                instance -> instance.group(
                                        Codec.INT.optionalFieldOf("value", 0).forGetter(EmptyObject::value)).apply(instance, EmptyObject::new)))
                        .build());

        test.framework().modEventBus().addListener((FMLLoadCompleteEvent event) -> event.enqueueWork(() -> {
            // Serialize and deserialize object
            var lookup = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

            var originalHolder = new TestAttachmentHolder();
            originalHolder.setData(nullableAttachment, new EmptyObject(0));

            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, lookup);
            originalHolder.serializeAttachments(output);

            var anotherHolder = new TestAttachmentHolder();
            try {
                // Try to deserialize
                anotherHolder.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, lookup, output.buildResult()));
            } catch (Exception e) {
                // If an exception is thrown
                test.fail(e.getMessage());
            }

            // Check if deserialized successfully
            if (!anotherHolder.hasData(nullableAttachment)) {
                test.fail("Unable to find nullable attachment data after deserialiation.");
            }

            // Check if data matches original
            if (!Objects.equals(
                    originalHolder.getData(nullableAttachment).value,
                    anotherHolder.getData(nullableAttachment).value)) {
                test.fail("Data from holder does not match after serialization loop.");
            }

            test.pass();
        }));
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Ensures that serializable session attachments are written to the server's saved data and can be read back.")
    static void sessionAttachmentPersistence(DynamicTest test, RegistrationHelper reg) {
        var persisted = reg.attachments()
                .register("session_persisted", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("value")).build());

        test.onGameTest(helper -> {
            var server = helper.getLevel().getServer();
            var session = server.getSessionData();
            int value = 1234;
            session.setData(persisted, value);
            server.getDataStorage().saveAndJoin();

            // Decode the saved file through the codec of a fresh holder, as the next server start would
            var file = server.getWorldPath(LevelResource.DATA).resolve("neoforge/session_attachments.dat");
            CompoundTag data;
            try {
                data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data");
            } catch (IOException exception) {
                throw new RuntimeException("Failed to read " + file, exception);
            }
            var fresh = new ServerSessionData(server);
            var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            fresh.savedDataType().codec().parse(ops, data).getOrThrow();
            helper.assertTrue(Integer.valueOf(value).equals(fresh.getExistingDataOrNull(persisted)), "Expected the session attachment value to be read back from the saved data");

            session.removeData(persisted);
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Ensures that serializable session attachments are written to the server's saved data and can be read back.")
    static void levelAttachmentPersistence(DynamicTest test, RegistrationHelper reg) {
        var persisted = reg.attachments()
                .register("level", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("value")).build());

        test.onGameTest(helper -> {
            ServerLevel level = helper.getLevel();
            MinecraftServer server = level.getServer();
            int value = 1234;
            level.setData(persisted, value);
            level.getDataStorage().saveAndJoin();
            // Remove data to ensure the read-back adds it back
            level.removeData(persisted);

            LevelAttachmentsSavedData fresh = new LevelAttachmentsSavedData(level);
            LevelStorageSource.LevelStorageAccess storageAccess = ObfuscationReflectionHelper.getPrivateValue(MinecraftServer.class, server, "storageSource");
            Path dataFolder = storageAccess.getDimensionPath(level.dimension()).resolve("data");
            // Decode the saved file through the codec of a fresh holder, as the next server start would
            Path file = fresh.savedDataType().id().withSuffix(".dat").resolveAgainst(dataFolder);
            if (!file.toAbsolutePath().startsWith(dataFolder.toAbsolutePath())) {
                throw new IllegalArgumentException("SavedDataStorage attempted file access outside of data directory: {}" + file);
            }
            CompoundTag data;
            try {
                data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data");
            } catch (IOException exception) {
                throw new RuntimeException("Failed to read " + file, exception);
            }
            RegistryOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            fresh.savedDataType().codec().parse(ops, data).getOrThrow();
            helper.assertTrue(Integer.valueOf(value).equals(level.getExistingDataOrNull(persisted)), "Expected the session attachment value to be read back from the saved data");

            level.removeData(persisted);
            helper.succeed();
        });
    }
}
