/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

final class PotionBucketItem extends BucketItem {
    PotionBucketItem(Properties properties) {
        super(PotionFluidSetup.FLUID.value(), properties);
    }

    @Override
    public boolean emptyContents(@Nullable LivingEntity user, Level level, BlockPos pos, @Nullable BlockHitResult hitResult, @Nullable ItemStack containerItem) {
        boolean success = super.emptyContents(user, level, pos, hitResult, containerItem);

        if (success && containerItem != null && level.getBlockEntity(pos) instanceof PotionLiquidBlockEntity blockEntity) {
            blockEntity.setPotionContents(containerItem.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY));
        }

        return success;
    }

    @Override
    public Component getName(ItemStack stack) {
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);

        if (potion == null) {
            return super.getName(stack);
        }

        return potion.getName(getDescriptionId() + ".effect.");
    }
}
