/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityWithBoundingBoxRenderer;
import net.minecraft.client.renderer.blockentity.BrushableBlockRenderer;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.ConduitRenderer;
import net.minecraft.client.renderer.blockentity.CopperGolemStatueBlockRenderer;
import net.minecraft.client.renderer.blockentity.DecoratedPotRenderer;
import net.minecraft.client.renderer.blockentity.EnchantTableRenderer;
import net.minecraft.client.renderer.blockentity.LecternRenderer;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.client.renderer.blockentity.ShulkerBoxRenderer;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.blockentity.SpawnerRenderer;
import net.minecraft.client.renderer.blockentity.TheEndGatewayRenderer;
import net.minecraft.client.renderer.blockentity.TrialSpawnerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.phys.AABB;

public interface IBlockEntityRendererExtension<T extends BlockEntity> {
    /**
     * Return an {@link AABB} that controls the visible scope of this {@link BlockEntityRenderer}.
     * Defaults to the unit cube at the given position. {@link AABB#INFINITE} can be used to declare the BER
     * should be visible everywhere.
     *
     * @return an appropriately sized {@link AABB} for the {@link BlockEntityRenderer}
     */
    default AABB getRenderBoundingBox(T blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return switch (this) {
            case AbstractSignRenderer<?> _ when blockEntity.getBlockState().getBlock() instanceof StandingSignBlock -> new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1.125, pos.getZ() + 1);
            case BannerRenderer _ -> AABB.encapsulatingFullBlocks(pos, blockEntity.getBlockState().getBlock() instanceof BannerBlock ? pos.above() : pos.below());
            case BeaconRenderer<?> _ -> new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, BeaconRenderer.MAX_RENDER_Y, pos.getZ() + 1);
            case BlockEntityWithBoundingBoxRenderer<?> _,PistonHeadRenderer _ -> AABB.INFINITE;
            case BrushableBlockRenderer _ -> new AABB(pos.getX() - 0.25, pos.getY() - 0.25, pos.getZ() - 0.25, pos.getX() + 1.25, pos.getY() + 1.25, pos.getZ() + 1.25);
            case ChestRenderer<?> _ -> AABB.encapsulatingFullBlocks(pos.offset(-1, 0, -1), pos.offset(1, 1, 1));
            case ConduitRenderer _ -> new AABB(pos.getX(), pos.getY() - 0.25, pos.getZ(), pos.getX() + 1, pos.getY() + 1.25, pos.getZ() + 1);
            case CopperGolemStatueBlockRenderer _,EnchantTableRenderer _,LecternRenderer _ -> new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1.5, pos.getZ() + 1);
            case DecoratedPotRenderer _ -> new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1.3, pos.getZ() + 1);
            case ShulkerBoxRenderer _ -> new AABB(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5, pos.getX() + 1.5, pos.getY() + 1.5, pos.getZ() + 1.5);
            case SkullBlockRenderer _ when ((AbstractSkullBlock) blockEntity.getBlockState().getBlock()).getType() == SkullBlock.Types.DRAGON -> new AABB(pos.getX() - 0.75, pos.getY() - 0.35, pos.getZ() - 0.75, pos.getX() + 1.75, pos.getY() + 1, pos.getZ() + 1.75);
            case SpawnerRenderer _,TrialSpawnerRenderer _ -> new AABB(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 2, pos.getY() + 2, pos.getZ() + 2);
            case TheEndGatewayRenderer _ when blockEntity instanceof TheEndGatewayBlockEntity be && (be.isSpawning() || be.isCoolingDown()) -> AABB.INFINITE;
            default -> new AABB(pos);
        };
    }
}
