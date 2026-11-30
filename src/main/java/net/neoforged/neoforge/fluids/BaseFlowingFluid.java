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
    @Nullable
    private final Supplier<? extends LiquidBlock> block;
    private final boolean canConvertToSource;
    private final int slopeFindDistance;
    private final int levelDecreasePerBlock;
    private final int tickRate;

    public BaseFlowingFluid(Fluid.Properties properties, FlowingProperties flowingProperties) {
        super(properties);
        this.block = flowingProperties.block;
        this.canConvertToSource = flowingProperties.canConvertToSource;
        this.slopeFindDistance = flowingProperties.slopeFindDistance;
        this.levelDecreasePerBlock = flowingProperties.levelDecreasePerBlock;
        this.tickRate = flowingProperties.tickRate;
    }

    @Override
    protected boolean canConvertToSource(ServerLevel level) {
        return canConvertToSource;
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        Block.dropResources(state, level, pos, blockEntity);
    }

    @Override
    protected int getSlopeFindDistance(LevelReader worldIn) {
        return slopeFindDistance;
    }

    @Override
    protected int getDropOff(LevelReader worldIn) {
        return levelDecreasePerBlock;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState other, Direction direction) {
        // Based on the water implementation, may need to be overridden for mod fluids that shouldn't behave like water.
        return direction == Direction.DOWN && !other.is(this);
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return tickRate;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        if (block != null) {
            return block.get().defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
        }
        return Blocks.AIR.defaultBlockState();
    }

    public static final class FlowingProperties {
        @Nullable
        private Supplier<? extends LiquidBlock> block;
        private boolean canConvertToSource = false;
        private int slopeFindDistance = 4;
        private int levelDecreasePerBlock = 1;
        private int tickRate = 5;

        public static FlowingProperties of() {
            return new FlowingProperties();
        }

        private FlowingProperties() {}

        public FlowingProperties block(Supplier<? extends LiquidBlock> block) {
            this.block = block;
            return this;
        }

        public FlowingProperties canConvertToSource(boolean canConvertToSource) {
            this.canConvertToSource = canConvertToSource;
            return this;
        }

        public FlowingProperties slopeFindDistance(int slopeFindDistance) {
            this.slopeFindDistance = slopeFindDistance;
            return this;
        }

        public FlowingProperties levelDecreasePerBlock(int levelDecreasePerBlock) {
            this.levelDecreasePerBlock = levelDecreasePerBlock;
            return this;
        }

        public FlowingProperties tickRate(int tickRate) {
            this.tickRate = tickRate;
            return this;
        }
    }
}
