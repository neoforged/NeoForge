/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.oldtest.fluid;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

@Mod(NewFluidTest.MODID)
public class NewFluidTest {
    public static final boolean ENABLE = false; // TODO: fix (custom block cannot be fluidlogged)
    public static final String MODID = "new_fluid_test";

    public static final Identifier FLUID_STILL = Identifier.fromNamespaceAndPath("minecraft", "block/brown_mushroom_block");
    public static final Identifier FLUID_FLOWING = Identifier.fromNamespaceAndPath("minecraft", "block/mushroom_stem");
    public static final Identifier FLUID_OVERLAY = Identifier.fromNamespaceAndPath("minecraft", "block/obsidian");

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, MODID);

    private static LiquidBlock getTestFluidBlock() {
        return TEST_FLUID_BLOCK.value();
    }

    private static ResourceKey<Item> getTestFluidBucket() {
        return TEST_FLUID_BUCKET.key();
    }

    public static final DeferredHolder<Fluid, FlowingFluid> TEST_FLUID = FLUIDS.register("test_fluid", () -> new BaseFlowingFluid(Fluid.Properties.of().bucketItem(getTestFluidBucket()), NewFluidTest::getTestFluidBlock));
    public static final DeferredBlock<LiquidBlock> TEST_FLUID_BLOCK = BLOCKS.registerBlock("test_fluid_block", properties -> new LiquidBlock(TEST_FLUID.value(), properties.noCollision().strength(100.0F).noLootTable()));
    public static final DeferredItem<Item> TEST_FLUID_BUCKET = ITEMS.registerItem("test_fluid_bucket", properties -> new BucketItem(TEST_FLUID.value(), properties.craftRemainder(Items.BUCKET).stacksTo(1).dispensed(DispenseBehaviorIds.FILLED_BUCKET)));

    // WARNING: this doesn't allow "any fluid", only the fluid from this test mod!
    public static final DeferredBlock<Block> FLUIDLOGGABLE_BLOCK = BLOCKS.registerBlock("fluidloggable_block", properties -> new FluidloggableBlock(properties.mapColor(MapColor.WOOD).noCollision().strength(100.0F).noLootTable()));
    public static final DeferredItem<BlockItem> FLUID_LOGGABLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(FLUIDLOGGABLE_BLOCK);

    public NewFluidTest(IEventBus modEventBus) {
        if (ENABLE) {
            BLOCKS.register(modEventBus);
            ITEMS.register(modEventBus);
            FLUIDS.register(modEventBus);
            modEventBus.addListener(this::addCreative);

            if (FMLEnvironment.getDist().isClient()) {
                modEventBus.addListener(ClientEvents::onRegisterFluidModels);
            }
        }
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(FLUID_LOGGABLE_BLOCK_ITEM);
            event.accept(TEST_FLUID_BUCKET);
        }
    }

    // WARNING: this doesn't allow "any fluid", only the fluid from this test mod!
    private static class FluidloggableBlock extends Block implements SimpleWaterloggedBlock {
        public static final BooleanProperty FLUIDLOGGED = BooleanProperty.create("fluidlogged");

        public FluidloggableBlock(Properties properties) {
            super(properties);
            registerDefaultState(getStateDefinition().any().setValue(FLUIDLOGGED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FLUIDLOGGED);
        }

        @Override
        public boolean canPlaceLiquid(@Nullable LivingEntity entity, BlockGetter level, BlockPos pos, BlockState state, FluidState fluidIn) {
            return !state.getValue(FLUIDLOGGED) && fluidIn.is(TEST_FLUID);
        }

        @Override
        public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
            if (canPlaceLiquid(null, level, pos, state, fluidState)) {
                if (!level.isClientSide()) {
                    level.setBlockAndUpdate(pos, state.setValue(FLUIDLOGGED, true));
                    level.scheduleTick(pos, fluidState.getType(), fluidState.getType().getTickDelay(level));
                }

                return true;
            } else {
                return false;
            }
        }

        @Override
        public ItemStack pickupBlock(@Nullable LivingEntity entity, LevelAccessor level, BlockPos pos, BlockState state) {
            if (state.getValue(FLUIDLOGGED)) {
                level.setBlockAndUpdate(pos, state.setValue(FLUIDLOGGED, false));
                return new ItemStack(TEST_FLUID_BUCKET.get());
            } else {
                return ItemStack.EMPTY;
            }
        }

        @Override
        public FluidStack pickupFluid(@Nullable LivingEntity user, Level level, BlockPos pos, BlockState blockState) {
            if (blockState.getValue(FLUIDLOGGED)) {
                level.setBlockAndUpdate(pos, blockState.setValue(FLUIDLOGGED, false));
                return new FluidStack(TEST_FLUID, FluidInstance.BUCKET_VOLUME);
            }

            return FluidStack.EMPTY;
        }

        @Override
        public FluidState getFluidState(BlockState state) {
            return state.getValue(FLUIDLOGGED) ? TEST_FLUID.get().defaultFluidState() : Fluids.EMPTY.defaultFluidState();
        }
    }

    private static final class ClientEvents {
        private static void onRegisterFluidModels(RegisterFluidModelsEvent event) {
            event.register(TEST_FLUID.value(), new FluidModel.Unbaked(
                    new Material(FLUID_STILL, true),
                    new Material(FLUID_FLOWING, true),
                    new Material(FLUID_OVERLAY, true),
                    FluidTintSources.constant(0x3F1080FF, -1)));
        }
    }
}
