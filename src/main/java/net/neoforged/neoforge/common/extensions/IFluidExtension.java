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
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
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
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

public interface IFluidExtension {
    private Fluid self() {
        return (Fluid) this;
    }

    /// Returns the explosion resistance of the fluid.
    ///
    /// @param state     the state of the fluid
    /// @param level     the level the fluid is in
    /// @param pos       the position of the fluid
    /// @param explosion the explosion the fluid is absorbing
    /// @return the amount of the explosion the fluid can absorb
    @SuppressWarnings("deprecation")
    default float getExplosionResistance(FluidState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return state.getExplosionResistance();
    }

    /// Returns whether the fluid can create a source.
    ///
    /// @param state the state of the fluid
    /// @param level the level that can get the fluid
    /// @param pos   the location of the fluid
    /// @return `true` if the fluid can create a source, `false` otherwise
    default boolean canConvertToSource(FluidState state, ServerLevel level, BlockPos pos) {
        return false;
    }

    /// Returns whether the entity can swim in the fluid.
    ///
    /// @param entity the entity in the fluid
    /// @return `true` if the entity can swim in the fluid, `false` otherwise
    @SuppressWarnings("deprecation")
    default boolean canSwim(Entity entity) {
        return self().builtInRegistryHolder().is(FluidTags.SWIMMABLE);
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

    /// Returns whether the entity can ride in this vehicle under the fluid.
    ///
    /// @param vehicle the vehicle being ridden in
    /// @param rider   the entity riding the vehicle
    /// @return `true` if the vehicle can be ridden in under this fluid,
    ///         `false` otherwise
    @SuppressWarnings("deprecation")
    default boolean canRideVehicleUnder(Entity vehicle, Entity rider) {
        return self() != Fluids.WATER || !vehicle.dismountsUnderwater();
    }

    /// Returns whether the boat can be used on the fluid.
    ///
    /// @param state The state of the fluid
    /// @param boat  The boat trying to be used on the fluid
    /// @return `true` if the boat can be used, `false` otherwise
    default boolean supportsBoating(FluidState state, AbstractBoat boat) {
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
    default int getLightLevel() {
        return getExtendedProperties().getLightLevel();
    }

    /// Returns the light level emitted by the fluid.
    ///
    /// Note: This must be a value between `[0,15]`. If not specified, the
    /// light level is `0` as most fluids do not emit light.
    ///
    /// @param stack the stack holding the fluid
    /// @return the light level emitted by the fluid
    default int getLightLevel(FluidStack stack) {
        return this.getLightLevel();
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
    default int getLightLevel(FluidState state, BlockAndLightGetter getter, BlockPos pos) {
        return this.getLightLevel();
    }

    /// Returns the density of the fluid.
    ///
    /// Note: This is an arbitrary number. Negative or zero values indicate
    /// that the fluid is lighter than air. If not specified, the density is
    /// approximately equivalent to the real-life density of water in `kg/m^3`.
    ///
    /// @return the density of the fluid
    default int getDensity() {
        return getExtendedProperties().getDensity();
    }

    /// Returns the density of the fluid.
    ///
    /// Note: This is an arbitrary number. Negative or zero values indicate
    /// that the fluid is lighter than air. If not specified, the density is
    /// approximately equivalent to the real-life density of water in `kg/m^3`.
    ///
    /// @param stack the stack holding the fluid
    /// @return the density of the fluid
    default int getDensity(FluidStack stack) {
        return this.getDensity();
    }

    /// Returns the density of the fluid.
    ///
    /// Note: This is an arbitrary number. Negative or zero values indicate
    /// that the fluid is lighter than air. If not specified, the density is
    /// approximately equivalent to the real-life density of water in `kg/m^3`.
    ///
    /// @param state  the state of the fluid
    /// @param getter the getter which can get the fluid
    /// @param pos    the position of the fluid
    /// @return the density of the fluid
    default int getDensity(FluidState state, BlockAndLightGetter getter, BlockPos pos) {
        return this.getDensity();
    }

    /// Returns the temperature of the fluid.
    ///
    /// Note: This is an arbitrary number. Higher temperature values indicate
    /// that the fluid is hotter. If not specified, the temperature is approximately
    /// equivalent to the real-life room temperature of water in `Kelvin`.
    ///
    /// @return the temperature of the fluid
    default int getTemperature() {
        return getExtendedProperties().getTemperature();
    }

    /// Returns the temperature of the fluid.
    ///
    /// Note: This is an arbitrary number. Higher temperature values indicate
    /// that the fluid is hotter. If not specified, the temperature is approximately
    /// equivalent to the real-life room temperature of water in `Kelvin`.
    ///
    /// @param stack the stack holding the fluid
    /// @return the temperature of the fluid
    default int getTemperature(FluidStack stack) {
        return this.getTemperature();
    }

    /// Returns the temperature of the fluid.
    ///
    /// Note: This is an arbitrary number. Higher temperature values indicate
    /// that the fluid is hotter. If not specified, the temperature is approximately
    /// equivalent to the real-life room temperature of water in `Kelvin`.
    ///
    /// @param state  the state of the fluid
    /// @param getter the getter which can get the fluid
    /// @param pos    the position of the fluid
    /// @return the temperature of the fluid
    default int getTemperature(FluidState state, BlockAndLightGetter getter, BlockPos pos) {
        return this.getTemperature();
    }

    /// Returns the viscosity, or thickness, of the fluid.
    ///
    /// Note: This is an arbitrary number. The value should never be negative.
    /// Higher viscosity values indicate that the fluid flows more slowly. If not
    /// specified, the viscosity is approximately equivalent to the real-life
    /// viscosity of water in `m/s^2`.
    ///
    /// @return the viscosity of the fluid
    default int getViscosity() {
        return getExtendedProperties().getViscosity();
    }

    /// Returns the viscosity, or thickness, of the fluid.
    ///
    /// Note: This is an arbitrary number. The value should never be negative.
    /// Higher viscosity values indicate that the fluid flows more slowly. If not
    /// specified, the viscosity is approximately equivalent to the real-life
    /// viscosity of water in `m/s^2`.
    ///
    /// @param stack the stack holding the fluid
    /// @return the viscosity of the fluid
    default int getViscosity(FluidStack stack) {
        return this.getViscosity();
    }

    /// Returns the viscosity, or thickness, of the fluid.
    ///
    /// Note: This is an arbitrary number. The value should never be negative.
    /// Higher viscosity values indicate that the fluid flows more slowly. If not
    /// specified, the viscosity is approximately equivalent to the real-life
    /// viscosity of water in `m/s^2`.
    ///
    /// @param state  the state of the fluid
    /// @param getter the getter which can get the fluid
    /// @param pos    the position of the fluid
    /// @return the viscosity of the fluid
    default int getViscosity(FluidState state, BlockAndLightGetter getter, BlockPos pos) {
        return this.getViscosity();
    }

    /// Returns whether a fluid is lighter than air. If the fluid's density
    /// is lower than or equal `0`, the fluid is considered lighter than air.
    ///
    /// Tip: `0` is the "canonical" density of air within NeoForge.
    ///
    /// Note: Fluids lighter than air will have their bucket model rotated
    /// upside-down.
    ///
    /// @return `true` if the fluid is lighter than air, `false` otherwise
    default boolean isLighterThanAir() {
        return this.getDensity() <= 0;
    }

    /// {@return the rarity of the fluid}
    ///
    /// Note: If not specified, the rarity of the fluid is [Rarity#COMMON].
    default Rarity getRarity() {
        return getExtendedProperties().getRarity();
    }

    default double getFlowScale(Entity entity) {
        return self().getFlowScale(entity.level());
    }

    default float getFallDistanceMultiplier(Entity entity) {
        return self().getFallDistanceMultiplier();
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
        SoundEvent sound = this.getSound(entity, level, pos, SoundActions.FLUID_VAPORIZE);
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
    ///   - Set the cauldron below to the proper filled state as defined by the FluidType's [DripstoneDripInfo]
    ///   - Send the BLOCK\_CHANGE [GameEvent]
    ///   - Play a sound as defined by the FluidType's [DripstoneDripInfo]
    ///
    /// @param fluid       the fluid that is dripping from a stalactite
    /// @param level       the level the fluid is being placed in
    /// @param cauldronPos the position of the cauldron this fluid is dripping into
    /// @return `true` if a cauldron is successfully filled, `false` otherwise
    default boolean handleCauldronDrip(Fluid fluid, Level level, BlockPos cauldronPos) {
        if (fluid instanceof FlowingFluid flowing && fluid.isSource(flowing.getSource()) && getDripInfo() != null) {
            BlockState cauldronBlock = getDripInfo().filledCauldron().defaultBlockState();
            level.setBlockAndUpdate(cauldronPos, cauldronBlock);
            level.gameEvent(GameEvent.BLOCK_CHANGE, cauldronPos, GameEvent.Context.of(cauldronBlock));
            SoundEvent dripSound = getSound(null, level, cauldronPos, SoundActions.CAULDRON_DRIP);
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
    /// @param canFluidLog`true` if the path is being applied for fluids that can log blocks,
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

    /// Returns whether the fluid can hydrate.
    ///
    /// Hydration is an arbitrary word which depends on the implementation.
    ///
    /// @param stack the stack holding the fluid
    /// @return `true` if the fluid can hydrate, `false` otherwise
    default boolean canHydrate(FluidStack stack) {
        return getExtendedProperties().canHydrate();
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
    ///   - A farmland has moisture
    ///   - A sponge can soak up the liquid
    ///   - A coral can live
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

    /// {@return the bucket containing this fluid}
    ///
    /// @param fluidStack The stack holding this fluid
    default ItemStack getBucket(FluidStack fluidStack) {
        return new ItemStack(BuiltInRegistries.ITEM.getOrThrow(self().getBucket()).value());
    }

    /// Returns the associated [BlockState] for a [FluidState].
    ///
    /// @param getter the getter which can get the level data
    /// @param pos    the position of where the fluid would be
    /// @param state  the state of the fluid
    /// @return the [BlockState] of a fluid
    default BlockState getBlockForFluidState(BlockAndLightGetter getter, BlockPos pos, FluidState state) {
        return state.createLegacyBlock();
    }

    /// Returns the [FluidState] when a [FluidStack] is trying to
    /// place it.
    ///
    /// @param getter the getter which can get the level data
    /// @param pos    the position of where the fluid is being placed
    /// @param stack  the stack holding the fluid
    /// @return the [FluidState] being placed
    default FluidState getStateForPlacement(BlockAndLightGetter getter, BlockPos pos, FluidStack stack) {
        return stack.getFluid().defaultFluidState();
    }

    /// Returns whether the fluid can be placed in the level.
    ///
    /// @param getter the getter which can get the level data
    /// @param pos    the position of where the fluid is being placed
    /// @param state  the state of the fluid being placed
    /// @return `true` if the fluid can be placed, `false` otherwise
    @ApiStatus.NonExtendable
    default boolean canBePlacedInLevel(BlockAndLightGetter getter, BlockPos pos, FluidState state) {
        return !this.getBlockForFluidState(getter, pos, state).isAir();
    }

    /// Returns whether the fluid can be placed in the level.
    ///
    /// @param getter the getter which can get the level data
    /// @param pos    the position of where the fluid is being placed
    /// @param stack  the stack holding the fluid
    /// @return `true` if the fluid can be placed, `false` otherwise
    @ApiStatus.NonExtendable
    default boolean canBePlacedInLevel(BlockAndLightGetter getter, BlockPos pos, FluidStack stack) {
        return this.canBePlacedInLevel(getter, pos, this.getStateForPlacement(getter, pos, stack));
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
    @Nullable
    default SoundEvent getSound(SoundAction action) {
        return getExtendedProperties().getSound(action);
    }

    /// Returns a sound to play when a certain action is performed. If no
    /// sound is present, then the sound will be `null`.
    ///
    /// @param stack  the stack holding the fluid
    /// @param action the action being performed
    /// @return the sound to play when performing the action
    @Nullable
    default SoundEvent getSound(FluidStack stack, SoundAction action) {
        return getSound(action);
    }

    /// Returns a sound to play when a certain action is performed by the
    /// entity in the fluid. If no sound is present, then the sound will be
    /// `null`.
    ///
    /// @param entity the entity in the fluid
    /// @param action the action being performed
    /// @return the sound to play when performing the action
    @Nullable
    default SoundEvent getSound(Entity entity, SoundAction action) {
        return getSound(action);
    }

    /// Returns a sound to play when a certain action is performed at a
    /// position. If no sound is present, then the sound will be `null`.
    ///
    /// @param entity The entity listening to the sound
    /// @param level  The level which contains the fluid
    /// @param pos    The position of the fluid
    /// @param action The action being performed
    /// @return the sound to play when performing the action
    @Nullable
    default SoundEvent getSound(@Nullable LivingEntity entity, BlockGetter level, BlockPos pos, SoundAction action) {
        return getSound(action);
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

    @ApiStatus.Internal
    ExtendedFluidProperties getExtendedProperties();
}
