/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.DripstoneDripInfo;
import net.neoforged.neoforge.fluids.ExtendedFluidProperties;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

public interface IFluidExtension {
    private Fluid self() {
        return (Fluid) this;
    }

    /// Returns whether the fluid can push an entity.
    ///
    /// @param entity the entity in the fluid
    /// @return `true` if the entity can be pushed by the fluid, `false` otherwise
    default boolean canPushEntity(Entity entity) {
        return getExtendedProperties().canPushEntity();
    }

    /// Returns whether the entity can drown in the fluid.
    ///
    /// @param entity the entity in the fluid
    /// @return `true` if the entity can drown in the fluid, `false` otherwise
    default boolean canDrownIn(LivingEntity entity) {
        return getExtendedProperties().canDrown();
    }

    /// Returns whether the boat can be used on the fluid.
    ///
    /// @param boat The boat trying to be used on the fluid
    /// @return `true` if the boat can be used, `false` otherwise
    default boolean supportsBoating(AbstractBoat boat) {
        return getExtendedProperties().supportsBoating();
    }

    /// Performs how an entity moves when within the fluid. If using custom
    /// movement logic, the method should return `true`. Otherwise, the
    /// movement logic will default to water if [#getIsWaterLike()] returns
    /// `true` or no movement if it returns `false`.
    ///
    /// @param entity         The entity moving within the fluid
    /// @param movementVector The velocity of how the entity wants to move
    /// @param gravity        The gravity to apply to the entity
    /// @return `true` if custom movement logic is performed, `false` otherwise
    default boolean move(LivingEntity entity, Vec3 movementVector, double gravity) {
        return false;
    }

    /// Performs what to do when an item is in a fluid.
    ///
    /// @param entity the item in the fluid
    default void setItemMovement(ItemEntity entity) {
        if (self() == Fluids.EMPTY) {
            if (!entity.isNoGravity()) {
                entity.setDeltaMovement(entity.getDeltaMovement().add(0.0D, -0.04D, 0.0D));
            }
        } else {
            entity.setFluidMovement(getExtendedProperties().getItemMovementMultiplier());
        }
    }

    /// Returns the light level emitted by the fluid.
    ///
    /// Note: This must be a value between `[0,15]`. If not specified, the
    /// light level is `0` as most fluids do not emit light.
    ///
    /// Implementation: This is used by the bucket model to determine whether the fluid
    /// should render full-bright when `applyFluidLuminosity` is `true`.
    ///
    /// @return the light level emitted by the fluid
    default int getLightEmission() {
        return getExtendedProperties().getLightEmission();
    }

    /// Returns the light level emitted by the fluid.
    ///
    /// Note: This must be a value between `[0,15]`. If not specified, the
    /// light level is `0` as most fluids do not emit light.
    ///
    /// @param state  the state of the fluid
    /// @param getter the getter which can get the fluid
    /// @param pos    the position of the fluid
    /// @return the light level emitted by the fluid
    default int getLightEmission(FluidState state, BlockAndLightGetter getter, BlockPos pos) {
        return this.getLightEmission();
    }

    /// {@return the rarity of the fluid}
    ///
    /// Note: If not specified, the rarity of the fluid is [Rarity#COMMON].
    default Rarity getRarity() {
        return getExtendedProperties().getRarity();
    }

    /// Determines if this fluid should be vaporized when placed into a level.
    ///
    /// Note: Fluids that can turn lava into obsidian should vaporize within
    /// the nether to preserve the intentions of vanilla.
    ///
    /// @param level The level the fluid is being placed in
    /// @param pos   The position to place the fluid at
    /// @param stack The stack holding the fluid being placed
    /// @return `true` if this fluid should be vaporized on placement, `false` otherwise
    ///
    /// @see BucketItem#emptyContents(LivingEntity, Level, BlockPos, BlockHitResult, ItemStack)
    default boolean isVaporizedOnPlacement(Level level, BlockPos pos, FluidStack stack) {
        return false;
    }

    /// Performs an action when a fluid can be vaporized when placed into a level.
    ///
    /// Note: The fluid will already have been drained from the stack.
    ///
    /// @param entity The player placing the fluid, may be `null` for blocks like dispensers
    /// @param level  The level the fluid is vaporized in
    /// @param pos    The position the fluid is vaporized at
    /// @param stack  The stack holding the fluid being vaporized
    ///
    /// @see BucketItem#emptyContents(LivingEntity, Level, BlockPos, BlockHitResult, ItemStack)
    default void onVaporize(@Nullable LivingEntity entity, Level level, BlockPos pos, FluidStack stack) {
        SoundEvent sound = this.getSound(SoundActions.FLUID_VAPORIZE);
        level.playSound(entity, pos, sound != null ? sound : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F + (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.8F);

        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX(), pos.getY(), pos.getZ(), 8, 1.0, 1.0, 1.0, 0.0, ClientboundLevelParticlesPacket.RandomizationType.ALTERNATIVE);
        }
    }

    /// {@return the pointed dripstone drip information of the fluid}
    default @Nullable DripstoneDripInfo getDripInfo() {
        return getExtendedProperties().getDripInfo();
    }

    /// Returns whether a fluid above a pointed dripstone block can successfully fill a cauldron below.
    ///
    /// If this returns `true`, this method will also do 3 things:
    ///
    /// - Set the cauldron below to the proper filled state as defined by the FluidType's [DripstoneDripInfo]
    /// - Send the BLOCK\_CHANGE [GameEvent]
    /// - Play a sound as defined by the FluidType's [DripstoneDripInfo]
    ///
    /// @param fluid       the fluid that is dripping from a stalactite
    /// @param level       the level the fluid is being placed in
    /// @param cauldronPos the position of the cauldron this fluid is dripping into
    /// @return `true` if a cauldron is successfully filled, `false` otherwise
    default boolean handleCauldronDrip(Fluid fluid, Level level, BlockPos cauldronPos) {
        if (fluid instanceof FlowingFluid flowing && fluid.isSource(flowing.getSource()) && getDripInfo() != null) {
            BlockState cauldronBlock = getDripInfo().filledCauldron().get().defaultBlockState();
            level.setBlockAndUpdate(cauldronPos, cauldronBlock);
            level.gameEvent(GameEvent.BLOCK_CHANGE, cauldronPos, GameEvent.Context.of(cauldronBlock));
            SoundEvent dripSound = getSound(SoundActions.CAULDRON_DRIP);
            if (dripSound != null) {
                level.playSound(null, cauldronPos, dripSound, SoundSource.BLOCKS, 2.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
            }
            return true;
        }
        return false;
    }

    /// Gets the path type of this fluid when an entity is pathfinding. When
    /// `null`, uses vanilla behavior.
    ///
    /// @param state       the state of the fluid
    /// @param level       the level which contains this fluid
    /// @param pos         the position of the fluid
    /// @param mob         the mob currently pathfinding, may be `null`
    /// @param canFluidLog `true` if the path is being applied for fluids that can log blocks,
    ///                    should be checked against if the fluid can log a block
    /// @return the path type of this fluid
    @Nullable
    default PathType getBlockPathType(FluidState state, BlockGetter level, BlockPos pos, @Nullable Mob mob, boolean canFluidLog) {
        if (self() == Fluids.WATER && !canFluidLog) {
            return null;
        }
        return getExtendedProperties().getBlockPathType();
    }

    /// Gets the path type of the adjacent fluid to a pathfinding entity.
    /// Path types with a negative malus are not traversable for the entity.
    /// Pathfinding entities will favor paths consisting of a lower malus.
    /// When `null`, uses vanilla behavior.
    ///
    /// @param state        the state of the fluid
    /// @param level        the level which contains this fluid
    /// @param pos          the position of the fluid
    /// @param mob          the mob currently pathfinding, may be `null`
    /// @param originalType the path type of the source the entity is on
    /// @return the path type of this fluid
    @Nullable
    default PathType getAdjacentBlockPathType(FluidState state, BlockGetter level, BlockPos pos, @Nullable Mob mob, PathType originalType) {
        return getExtendedProperties().getAdjacentBlockPathType();
    }

    /// Returns whether the entity can be hydrated by this fluid.
    ///
    /// Hydration is an arbitrary word which depends on the entity.
    ///
    /// @param entity the entity in the fluid
    /// @return `true` if the entity can be hydrated, `false`
    ///         otherwise
    default boolean canHydrate(Entity entity) {
        return getExtendedProperties().canHydrate();
    }

    /// Returns whether the block can be hydrated by a fluid.
    ///
    /// Hydration is an arbitrary word which depends on the block.
    ///
    /// - A farmland has moisture
    /// - A sponge can soak up the liquid
    /// - A coral can live
    ///
    /// @param state     the state of the fluid
    /// @param getter    the getter which can get the fluid
    /// @param source    the state of the block being hydrated
    /// @param sourcePos the position of the block being hydrated
    /// @return `true` if the block can be hydrated, `false` otherwise
    default boolean canHydrate(FluidState state, BlockGetter getter, BlockState source, BlockPos sourcePos) {
        return getExtendedProperties().canHydrate();
    }

    /// Returns whether the entity can be extinguished by this fluid.
    ///
    /// @param entity the entity in the fluid
    /// @return `true` if the entity can be extinguished, `false` otherwise
    default boolean canExtinguish(Entity entity) {
        return getExtendedProperties().canExtinguish();
    }

    /// Returns whether the block can be extinguished by this fluid.
    ///
    /// @param state  the state of the fluid
    /// @param getter the getter which can get the fluid
    /// @param pos    the position of the fluid
    /// @return `true` if the block can be extinguished, `false` otherwise
    default boolean canExtinguish(FluidState state, BlockGetter getter, BlockPos pos) {
        return getExtendedProperties().canExtinguish();
    }

    /// {@return whether this fluid reduces the mining speed when the player is submerged in it}
    ///
    /// @param player The player attempting to mine in this fluid
    @SuppressWarnings("deprecation")
    default boolean isReducedMiningSpeed(Player player) {
        return self().builtInRegistryHolder().is(FluidTags.WATER);
    }

    /// {@return the bucket containing this fluid}
    ///
    /// @param fluidStack The stack holding this fluid
    /// @see #getFluidStackFromItemStack(ItemStack) For the inverse
    default ItemStack getBucket(FluidStack fluidStack) {
        return new ItemStack(BuiltInRegistries.ITEM.getOrThrow(self().getBucket()).value());
    }

    /// {@return the bucket containing this fluid}
    ///
    /// @param level      The level this fluid is placed in
    /// @param pos        The position this fluid is placed at
    /// @param fluidState The fluid state being picked up
    default ItemStack getBucket(BlockGetter level, BlockPos pos, FluidState fluidState) {
        return new ItemStack(BuiltInRegistries.ITEM.getOrThrow(self().getBucket()).value());
    }

    /// Returns the [FluidState] when a [FluidStack] is trying to
    /// place it.
    ///
    /// @param getter the getter which can get the level data
    /// @param pos    the position of where the fluid is being placed
    /// @param stack  the stack holding the fluid
    /// @return the [FluidState] being placed
    default FluidState getStateForPlacement(BlockAndLightGetter getter, BlockPos pos, FluidStack stack) {
        return self().defaultFluidState();
    }

    /// Adds additional tooltip components for the given [FluidStack].
    ///
    /// This method is invoked when building the fluid's tooltip and allows
    /// fluids to contribute custom informational lines (for example temperature,
    /// effects, or mod-specific data).
    ///
    /// Implementations should emit tooltip components via the provided
    /// `builder` consumer.
    ///
    /// @param fluidStack  the fluid stack being rendered
    /// @param context     the tooltip context
    /// @param display     controls which tooltip elements should be displayed
    /// @param builder     consumer used to append tooltip components
    /// @param tooltipFlag controls tooltip verbosity and advanced information
    default void appendHoverText(FluidStack fluidStack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag tooltipFlag) {}

    /// Returns a sound to play when a certain action is performed. If no
    /// sound is present, then the sound will be `null`.
    ///
    /// @param action the action being performed
    /// @return the sound to play when performing the action
    ///
    /// @see Fluid#getPickupSound()
    @Nullable
    default SoundEvent getSound(SoundAction action) {
        return getExtendedProperties().getSound(action);
    }

    /// Returns the component representing the name of the fluid.
    ///
    /// @param stack the stack holding the fluid
    /// @return the component representing the name of the fluid
    default Component getDescription(FluidStack stack) {
        return Component.translatable(this.getDescriptionId(stack));
    }

    /// Returns the component representing the name of the fluid.
    ///
    /// @return the component representing the name of the fluid
    default Component getDescription() {
        return Component.translatable(getDescriptionId());
    }

    /// Returns the identifier representing the name of the fluid.
    /// If no identifier was specified, then the identifier will be defaulted
    /// to `fluid.<modid>.<registry_name>`.
    ///
    /// @param stack the stack holding the fluid
    /// @return the identifier representing the name of the fluid
    default String getDescriptionId(FluidStack stack) {
        return this.getDescriptionId();
    }

    /// Returns the identifier representing the name of the fluid type.
    /// If no identifier was specified, then the identifier will be defaulted
    /// to `fluid.<modid>.<registry_name>`.
    ///
    /// @return the identifier representing the name of the fluid type
    default String getDescriptionId() {
        return getExtendedProperties().getDescriptionId();
    }

    /// Called to allow fluids to react to item based placements
    ///
    /// @param level      Level containing this fluid
    /// @param pos        Position of this fluid
    /// @param fluidState This fluids current state
    /// @param stack      Fluid stack this fluid was placed from
    @ApiStatus.OverrideOnly
    default void onPlace(LevelAccessor level, BlockPos pos, FluidState fluidState, FluidStack stack) {}

    /// Returns a [FluidResource] containing the current state of this fluid in world
    ///
    /// @param level      Level containing this fluid
    /// @param pos        Position of this fluid
    /// @param fluidState This fluids current state
    /// @return [FluidResource] containing the current state of this fluid in world
    @ApiStatus.OverrideOnly
    default FluidResource getFluidTypeFromLevel(BlockGetter level, BlockPos pos, FluidState fluidState) {
        if (fluidState.isEmpty()) {
            return FluidResource.EMPTY;
        }

        return FluidResource.of(fluidState.getType());
    }

    /// Converts the given [ItemStack] to a [FluidStack]
    ///
    /// This is commonly used with Bucket <-> Fluid conversions but may also by other means
    ///
    /// The amount returned by default is [FluidInstance#BUCKET_VOLUME] this should not be assumed to always be true.
    /// If you need a specific amount it is recommended to call [FluidStack#copyWithAmount(int)] on the returned result
    ///
    /// @param stack Item stack to be converted to fluid stack
    /// @return [FluidStack] variant of the given [ItemStack]
    /// @see #getBucket(FluidStack) for the inverse
    default FluidStack getFluidStackFromItemStack(ItemStack stack) {
        return new FluidStack(self(), FluidInstance.BUCKET_VOLUME);
    }

    @ApiStatus.Internal
    ExtendedFluidProperties getExtendedProperties();
}
