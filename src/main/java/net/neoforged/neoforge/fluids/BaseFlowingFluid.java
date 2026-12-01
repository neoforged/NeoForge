/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.fluids;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/// Base implementation of a [FlowingFluid] for mods to use.
public class BaseFlowingFluid extends FlowingFluid {
    public static final int DEFAULT_SLOPE_FIND_DISTANCE = 4;
    public static final int DEFAULT_DROP_OFF = 1;
    public static final int DEFAULT_TICK_DELAY = 5;

    @Nullable
    private final Supplier<? extends LiquidBlock> block;

    public BaseFlowingFluid(Fluid.Properties properties, @Nullable Supplier<? extends LiquidBlock> block) {
        super(properties);
        this.block = block;
    }

    @Override
    protected boolean canConvertToSource(ServerLevel level) {
        return false;
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        Block.dropResources(state, level, pos, blockEntity);
    }

    @Override
    protected int getSlopeFindDistance(LevelReader worldIn) {
        return DEFAULT_SLOPE_FIND_DISTANCE;
    }

    @Override
    protected int getDropOff(LevelReader worldIn) {
        return DEFAULT_DROP_OFF;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState other, Direction direction) {
        // Based on the water implementation, may need to be overridden for mod fluids that shouldn't behave like water.
        return direction == Direction.DOWN && !other.is(this);
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return DEFAULT_TICK_DELAY;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        if (block != null) {
            return block.get().defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
        }
        return Blocks.AIR.defaultBlockState();
    }
}
