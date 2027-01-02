/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.network.payload;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public record SyncAttachmentsPayload(
        Target target,
        List<AttachmentType<?>> types,
        byte[] syncPayload)
        implements CustomPacketPayload {
    public static final Type<SyncAttachmentsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(NeoForgeMod.MOD_ID, "sync_attachments"));;
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncAttachmentsPayload> STREAM_CODEC = StreamCodec.composite(
            Target.STREAM_CODEC, SyncAttachmentsPayload::target,
            ByteBufCodecs.registry(AttachmentSync.SYNCED_ATTACHMENT_TYPES.key()).apply(ByteBufCodecs.list()), SyncAttachmentsPayload::types,
            ByteBufCodecs.BYTE_ARRAY, SyncAttachmentsPayload::syncPayload,
            SyncAttachmentsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public sealed interface Target {
        StreamCodec<RegistryFriendlyByteBuf, Target> STREAM_CODEC = StreamCodec.of(
                (buf, target) -> {
                    switch (target) {
                        case BlockEntityTarget(BlockPos pos) -> {
                            buf.writeByte(0);
                            buf.writeBlockPos(pos);
                        }
                        case ChunkTarget(ChunkPos pos) -> {
                            buf.writeByte(1);
                            buf.writeChunkPos(pos);
                        }
                        case EntityTarget(int entityId) -> {
                            buf.writeByte(2);
                            buf.writeVarInt(entityId);
                        }
                        case LevelTarget() -> buf.writeByte(3);
                        case SessionTarget() -> buf.writeByte(4);
                    }
                },
                buf -> {
                    int type = buf.readByte();
                    return switch (type) {
                        case 0 -> new BlockEntityTarget(buf.readBlockPos());
                        case 1 -> new ChunkTarget(buf.readChunkPos());
                        case 2 -> new EntityTarget(buf.readVarInt());
                        case 3 -> new LevelTarget();
                        case 4 -> new SessionTarget();
                        default -> throw new IllegalArgumentException("Unknown target type: " + type);
                    };
                });
    }

    public record BlockEntityTarget(BlockPos pos) implements Target {}

    public record ChunkTarget(ChunkPos pos) implements Target {}

    public record EntityTarget(int entity) implements Target {}

    public record LevelTarget() implements Target {}

    public record SessionTarget() implements Target {}
}
