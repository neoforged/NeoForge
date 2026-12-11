/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.fluid.potion;

import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.PotionIds;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.debug.fluid.FluidTests;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.testframework.TestFramework;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.OnInit;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

@ForEachTest(groups = FluidTests.GROUP + ".entity")
public interface PotionFluidTests {
    @OnInit
    static void register(TestFramework framework) {
        PotionFluidSetup.register(framework);
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests to see if potion fluid runs through resource handlers correctly", enabledByDefault = true)
    static void potionFluidHandlerIO(ExtendedGameTestHelper helper) {
        FluidStacksResourceHandler fluidHandler = new FluidStacksResourceHandler(1, FluidInstance.BUCKET_VOLUME);
        FluidResource potionResource = FluidResource.of(PotionFluidSetup.FLUID)
                .with(DataComponents.POTION_CONTENTS, createPotionContents(helper, PotionIds.FIRE_RESISTANCE));

        helper.startSequence()
                // insert
                .thenExecute(() -> {
                    try (Transaction transaction = Transaction.openRoot()) {
                        int inserted = fluidHandler.insert(0, potionResource, FluidInstance.BUCKET_VOLUME, transaction);
                        helper.assertValueEqual(inserted, FluidInstance.BUCKET_VOLUME, "Failed to insert potion fluid (" + FluidInstance.BUCKET_VOLUME + ')');
                        transaction.commit();
                    }
                })
                // validate right content is stored
                .thenExecute(() -> helper.assertValueEqual(
                        fluidHandler.getResource(0),
                        potionResource,
                        "Potion resource does not match expected: " + potionResource))
                // extract
                .thenExecute(() -> {
                    try (Transaction transaction = Transaction.openRoot()) {
                        int extracted = fluidHandler.extract(0, potionResource, FluidInstance.BUCKET_VOLUME, transaction);
                        helper.assertValueEqual(extracted, FluidInstance.BUCKET_VOLUME, "Failed to extract potion fluid (" + FluidInstance.BUCKET_VOLUME + ')');
                        transaction.commit();
                    }
                })
                // validate empty is now stored
                .thenExecute(() -> helper.assertValueEqual(
                        fluidHandler.getResource(0),
                        FluidResource.EMPTY,
                        "Potion resource does not match expected: " + potionResource))
                .thenSucceed();
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests to see if potion fluid can be placed correctly via vanilla means", enabledByDefault = true)
    static void placePickupPotionFluidVanilla(ExtendedGameTestHelper helper) {
        PotionContents potionContents = createPotionContents(helper, PotionIds.POISON);
        BlockPos pos = new BlockPos(0, 0, 0);

        ItemStackTemplate bucket = new ItemStackTemplate(
                PotionFluidSetup.BUCKET.value(),
                DataComponentPatch.builder()
                        .set(DataComponents.POTION_CONTENTS, potionContents)
                        .build());

        // 1. Place fluid in world
        // 2. Validate block entity exists and contains the correct potion contents
        // 3. Wait for fluid to flow
        // 4. Validate surrounding fluid also contains the correct potion contents
        // 5. Pickup fluid and validate we got the right bucket

        helper.startSequence()
                .thenMap(() -> {
                    GameTestPlayer player = helper.makeTickingMockServerPlayerInCorner(GameType.SURVIVAL);
                    player.setPermanentlyInvulnerable(true);
                    player.setItemInHand(InteractionHand.MAIN_HAND, bucket.create());
                    return player;
                })
                .thenExecute(player -> useItemOnBlock(helper, player, PotionFluidSetup.BUCKET.value(), pos))
                .thenExecute(player -> helper.assertPlayerHasItem(player, Items.BUCKET))
                .thenExecute(() -> assertIsPotionFluid(helper, pos, potionContents, false))
                .thenIdle(SharedConstants.TICKS_PER_SECOND)
                .thenExecute(() -> {
                    for (Direction direction : LiquidBlock.POSSIBLE_FLOW_DIRECTIONS) {
                        BlockPos otherPos = pos.relative(direction);
                        assertIsPotionFluid(helper, otherPos, potionContents, true);
                    }
                })
                .thenExecute(player -> useItemOnBlock(helper, player, Items.BUCKET, pos))
                .thenExecute(player -> helper.assertPlayerHasItem(player, PotionFluidSetup.BUCKET.value()))
                .thenExecute(player -> {
                    ItemStack stack = player.getMainHandItem();

                    helper.assertTrue(
                            ItemStack.isSameItemSameComponents(stack, bucket),
                            "Expected '" + bucket + "' but got '" + stack + "'");
                })
                .thenSucceed();
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests to see if potion fluid can be placed correctly via modded means", enabledByDefault = true)
    static void placePickupPotionFluidModded(ExtendedGameTestHelper helper) {
        PotionContents potionContents = createPotionContents(helper, PotionIds.POISON);
        BlockPos pos = new BlockPos(0, 0, 0);

        ItemStackTemplate bucket = new ItemStackTemplate(
                PotionFluidSetup.BUCKET.value(),
                DataComponentPatch.builder()
                        .set(DataComponents.POTION_CONTENTS, potionContents)
                        .build());

        FluidResource resource = FluidResource.of(PotionFluidSetup.FLUID)
                .with(DataComponents.POTION_CONTENTS, potionContents);

        // 1. Place fluid in world
        // 2. Validate block entity exists and contains the correct potion contents
        // 3. Wait for fluid to flow
        // 4. Validate surrounding fluid also contains the correct potion contents
        // 5. Pickup fluid and validate we got the right bucket

        helper.startSequence()
                .thenMap(() -> {
                    Player player = helper.makeMockPlayer();
                    player.setPermanentlyInvulnerable(true);
                    player.setItemInHand(InteractionHand.MAIN_HAND, bucket.create());
                    return player;
                })
                .thenExecute(player -> helper.assertTrue(
                        FluidUtil.tryPlaceFluid(
                                resource,
                                player,
                                helper.getLevel(),
                                helper.absolutePos(pos),
                                true),
                        "Expected fluid placement to succeed"))
                .thenExecute(() -> assertIsPotionFluid(helper, pos, potionContents, false))
                .thenIdle(SharedConstants.TICKS_PER_SECOND)
                .thenExecute(() -> {
                    for (Direction direction : LiquidBlock.POSSIBLE_FLOW_DIRECTIONS) {
                        BlockPos otherPos = pos.relative(direction);
                        assertIsPotionFluid(helper, otherPos, potionContents, true);
                    }
                })
                .thenMap(player -> {
                    FluidStacksResourceHandler handler = new FluidStacksResourceHandler(1, FluidInstance.BUCKET_VOLUME);

                    return FluidUtil.tryPickupFluid(
                            handler,
                            player,
                            helper.getLevel(),
                            helper.absolutePos(pos),
                            null);
                })
                .thenExecute(stack -> helper.assertTrue(
                        FluidStack.isSameFluidSameComponents(stack, resource.toStack(FluidInstance.BUCKET_VOLUME)),
                        "Expected '" + resource + "' but got '" + stack + "'"))
                .thenExecute(() -> helper.setBlock(pos, Blocks.AIR.defaultBlockState()))
                .thenSucceed();
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests to see if potion fluid can be placed correctly from dispensers", enabledByDefault = true)
    static void placePickupPotionFluidDispenser(ExtendedGameTestHelper helper) {
        BlockPos dispenserPos = new BlockPos(1, 1, 1);
        Direction dispenserFacing = Direction.NORTH;
        BlockPos redstonePos = dispenserPos.relative(dispenserFacing.getClockWise());
        BlockPos fluidPos = dispenserPos.relative(dispenserFacing);

        PotionContents potionContents = createPotionContents(helper, PotionIds.POISON);
        ItemStackTemplate bucket = new ItemStackTemplate(
                PotionFluidSetup.BUCKET.value(),
                DataComponentPatch.builder()
                        .set(DataComponents.POTION_CONTENTS, potionContents)
                        .build());

        helper.startSequence()
                // place dispenser with potion bucket inside
                .thenExecute(() -> {
                    helper.setBlock(dispenserPos, Blocks.DISPENSER);
                    helper.assertBlockPresent(Blocks.DISPENSER, dispenserPos);
                    DispenserBlockEntity blockEntity = helper.getBlockEntity(dispenserPos, DispenserBlockEntity.class);
                    blockEntity.setItem(0, bucket.create());

                    helper.assertContainerContains(dispenserPos, PotionFluidSetup.BUCKET.value());

                    helper.assertTrue(
                            ItemStack.isSameItemSameComponents(blockEntity.getItem(0), bucket),
                            "Expected '" + bucket + "' but got '" + blockEntity.getItem(0) + "'");
                })
                // activate the dispenser (place fluid)
                .thenExecute(() -> {
                    helper.setBlock(redstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState());
                    helper.assertBlockPresent(Blocks.REDSTONE_BLOCK, redstonePos);
                })
                // wait for dispenser to activate
                .thenIdle(SharedConstants.TICKS_PER_SECOND)
                // remove redstone block and validate empty bucket inside
                .thenExecute(() -> {
                    helper.destroyBlock(redstonePos);
                    helper.assertBlockNotPresent(Blocks.REDSTONE_BLOCK, redstonePos);

                    helper.assertContainerContains(dispenserPos, Items.BUCKET);
                })
                // validate fluid exists
                .thenExecute(() -> assertIsPotionFluid(helper, fluidPos, potionContents, false))
                // wait for fluid to flow
                .thenIdle(SharedConstants.TICKS_PER_SECOND)
                // validate flowed fluid has correct data
                .thenExecute(() -> {
                    for (Direction direction : LiquidBlock.POSSIBLE_FLOW_DIRECTIONS) {
                        BlockPos otherPos = fluidPos.relative(direction);
                        assertIsPotionFluid(helper, otherPos, potionContents, true);
                    }
                })
                // activate dispenser (pickup fluid)
                .thenExecute(() -> {
                    helper.setBlock(redstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState());
                    helper.assertBlockPresent(Blocks.REDSTONE_BLOCK, redstonePos);
                })
                // wait for dispenser to activate
                .thenIdle(SharedConstants.TICKS_PER_SECOND)
                // remove redstone block and validate potion bucket inside
                .thenExecute(() -> {
                    helper.destroyBlock(redstonePos);
                    helper.assertBlockNotPresent(Blocks.REDSTONE_BLOCK, redstonePos);

                    DispenserBlockEntity blockEntity = helper.getBlockEntity(dispenserPos, DispenserBlockEntity.class);
                    helper.assertContainerContains(dispenserPos, PotionFluidSetup.BUCKET.value());

                    helper.assertTrue(
                            ItemStack.isSameItemSameComponents(blockEntity.getItem(0), bucket),
                            "Expected '" + bucket + "' but got '" + blockEntity.getItem(0) + "'");
                })
                .thenSucceed();
    }

    private static void useItemOnBlock(ExtendedGameTestHelper helper, Player player, Item item, BlockPos relativePos) {
        // does not update the players inventory or return to interaction result
        // helper.useItemOnBlock(player, item, relativePos);

        // run `useItemOnBlock` manually
        Vec3 playerStandPos = helper.absoluteVec(Vec3.atBottomCenterOf(relativePos));
        Vec3 playerLookPos = helper.absoluteVec(Vec3.atCenterOf(relativePos));
        player.setPos(playerStandPos.x, playerStandPos.y, playerStandPos.z);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, playerLookPos);
        InteractionResult result = item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        // assert success and pass item along to the player
        helper.assertTrue(result instanceof InteractionResult.Success, "Expected `use` to succeed");
        ItemStack filledBucket = ((InteractionResult.Success) result).heldItemTransformedTo();
        helper.assertNotNull(filledBucket, "Expected non-null ItemStack");
        player.setItemInHand(InteractionHand.MAIN_HAND, filledBucket);
    }

    private static void assertIsPotionFluid(ExtendedGameTestHelper helper, BlockPos relativePos, PotionContents potionContents, boolean allowEmpty) {
        FluidState fluidState = helper.getLevel().getFluidState(helper.absolutePos(relativePos));

        if (allowEmpty && fluidState.isEmpty()) {
            return;
        }

        PotionLiquidBlockEntity blockEntity = helper.getBlockEntity(relativePos, PotionLiquidBlockEntity.class);

        helper.assertBlockPresent(PotionFluidSetup.BLOCK.value(), relativePos);

        helper.assertValueEqual(
                fluidState.getType(),
                PotionFluidSetup.FLUID.value(),
                "Expected '" + PotionFluidSetup.FLUID.key() + "' but got '" + fluidState.typeHolder().key() + "'");

        helper.assertValueEqual(blockEntity.getPotionContents(), potionContents, "Expected '" + potionContents + "' but got '" + blockEntity.getPotionContents() + "'");
    }

    private static PotionContents createPotionContents(GameTestHelper helper, ResourceKey<Potion> potion) {
        RegistryAccess registryAccess = helper.getLevel().registryAccess();
        Holder.Reference<Potion> holder = registryAccess.lookupOrThrow(Registries.POTION).getOrThrow(potion);
        return new PotionContents(holder);
    }
}
