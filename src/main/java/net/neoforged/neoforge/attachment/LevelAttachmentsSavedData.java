/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.VisibleForTesting;

/// Level Attachment data, saved through [ServerLevel#getDataStorage()].
@ApiStatus.Internal
public final class LevelAttachmentsSavedData {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(NeoForgeMod.MOD_ID, "data_attachments");

    private final ServerLevel level;
    private final SavedDataType<Storage> savedDataType;

    @VisibleForTesting
    public LevelAttachmentsSavedData(ServerLevel level) {
        this.level = level;
        this.savedDataType = new SavedDataType<>(ID, Storage::new, makeCodec());
    }

    /// Creates the holder and loads it from the level's data storage, which then keeps it registered for saving.
    public static void create(ServerLevel level) {
        // This is called once during level creation, so creating a new instance and always returning it is fine.
        LevelAttachmentsSavedData data = new LevelAttachmentsSavedData(level);
        level.getDataStorage().computeIfAbsent(data.savedDataType);
    }

    public SavedDataType<? extends SavedData> savedDataType() {
        return this.savedDataType;
    }

    private Codec<Storage> makeCodec() {
        return CompoundTag.CODEC.flatXmap(tag -> {
            ProblemReporter.Collector reporter = new ProblemReporter.Collector();
            // Note: Side effect here, keep an eye on this
            this.level.deserializeAttachments(TagValueInput.create(reporter, this.level.registryAccess(), tag));
            return reporter.hasAnyProblems()
                    ? DataResult.error(() -> "Deserialisation error in level attachments: " + reporter.getReport())
                    : DataResult.success(new Storage());
        }, _ -> {
            ProblemReporter.Collector reporter = new ProblemReporter.Collector();
            var tag = TagValueOutput.createWithContext(reporter, this.level.registryAccess());
            this.level.serializeAttachments(tag);
            return reporter.hasAnyProblems()
                    ? DataResult.error(() -> "Serialisation error in level attachments: " + reporter.getReport())
                    : DataResult.success(tag.buildResult());
        });
    }

    private static final class Storage extends SavedData {
        @Override
        public boolean isDirty() {
            // Always re-save
            return true;
        }
    }
}
