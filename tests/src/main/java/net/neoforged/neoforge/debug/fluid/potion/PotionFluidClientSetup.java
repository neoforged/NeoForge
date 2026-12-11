/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;

@Mod(value = "neotests", dist = Dist.CLIENT)
public final class PotionFluidClientSetup {
    public PotionFluidClientSetup(IEventBus modBus) {
        modBus.addListener(RegisterColorHandlersEvent.BlockTintSources.class, event -> event.register(
                List.of(blockTint()),
                PotionFluidSetup.BLOCK.value()));

        modBus.addListener(RegisterFluidModelsEvent.class, event -> event.register(
                PotionFluidSetup.FLUID,
                new FluidModel.Unbaked(
                        new Material(Identifier.withDefaultNamespace("block/water_still")),
                        new Material(Identifier.withDefaultNamespace("block/water_flow")),
                        new Material(Identifier.withDefaultNamespace("block/water_overlay")),
                        fluidTint())));

        modBus.addListener(RegisterClientExtensionsEvent.class, event -> event.registerFluid(
                new IClientFluidExtensions() {
                    @Override
                    public Identifier getRenderOverlayTexture(Minecraft minecraft) {
                        return ScreenEffectRenderer.UNDERWATER_LOCATION;
                    }
                },
                PotionFluidSetup.FLUID));
    }

    private static BlockTintSource blockTint() {
        return new BlockTintSource() {
            @Override
            public int color(BlockState blockState) {
                return PotionContents.BASE_POTION_COLOR;
            }

            @Override
            public int colorInWorld(BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
                var potionContents = level.getModelData(pos).get(PotionLiquidBlockEntity.MODEL_PROPERTY);
                return potionContents == null ? color(blockState) : potionContents.getColor();
            }
        };
    }

    private static FluidTintSource fluidTint() {
        return new FluidTintSource() {
            @Override
            public int color(FluidState fluidState) {
                return PotionContents.BASE_POTION_COLOR;
            }

            @Override
            public int colorInWorld(FluidState fluidState, BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
                var potionContents = level.getModelData(pos).get(PotionLiquidBlockEntity.MODEL_PROPERTY);
                return potionContents == null ? color(blockState) : potionContents.getColor();
            }

            @Override
            public int colorAsStack(FluidStack stack) {
                return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor();
            }
        };
    }
}
