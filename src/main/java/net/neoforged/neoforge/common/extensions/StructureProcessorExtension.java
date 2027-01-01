/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.jspecify.annotations.Nullable;

public interface StructureProcessorExtension {
    /// Overload of [StructureProcessor#processBlock(LevelReader, BlockPos, BlockPos, BlockPos, StructureBlockInfo, StructurePlaceSettings)] with template context
    @SuppressWarnings("deprecation")
    default StructureTemplate.@Nullable StructureBlockInfo processBlock(
            LevelReader level,
            BlockPos targetPosition,
            BlockPos referencePos,
            StructureTemplate.StructureBlockInfo originalBlockInfo,
            StructureTemplate.StructureBlockInfo processedBlockInfo,
            StructurePlaceSettings settings,
            @Nullable StructureTemplate template) {
        return self().processBlock(level, targetPosition, referencePos, originalBlockInfo.pos(), processedBlockInfo, settings);
    }

    /// Process structure entities
    ///
    /// Use this method to process entities from a structure in much the same way as
    /// blocks, parameters are analogous.
    ///
    /// @see #processBlock(LevelReader, BlockPos, BlockPos, StructureTemplate.StructureBlockInfo, StructureTemplate.StructureBlockInfo, StructurePlaceSettings, StructureTemplate)
    default StructureTemplate.@Nullable StructureEntityInfo processEntity(
            LevelReader level,
            BlockPos seedPos,
            StructureTemplate.StructureEntityInfo originalEntityInfo,
            StructureTemplate.StructureEntityInfo processedEntityInfo,
            StructurePlaceSettings settings,
            StructureTemplate template) {
        return processedEntityInfo;
    }

    private StructureProcessor self() {
        return (StructureProcessor) this;
    }
}
