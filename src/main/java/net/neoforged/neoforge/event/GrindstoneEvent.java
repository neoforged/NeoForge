/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.event;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

public abstract class GrindstoneEvent extends Event {
    private final ItemStack top;
    private final ItemStack bottom;
    private int xp;

    protected GrindstoneEvent(ItemStack top, ItemStack bottom, int xp) {
        this.top = top;
        this.bottom = bottom;
        this.xp = xp;
    }

    /// {@return the item in the top input grindstone slot}
    public ItemStack getTopItem() {
        return top;
    }

    /// {@return the item in the bottom input grindstone slot}
    public ItemStack getBottomItem() {
        return bottom;
    }

    /// {@return the experience amount given to the player}
    public int getXp() {
        return xp;
    }

    /// Sets the experience amount given to the player. Negative amounts are treated as `0`.
    ///
    /// @param xp the experience amount
    public void setXp(int xp) {
        this.xp = Math.max(0, xp);
    }

    /// Fired when the inputs to a grindstone are changed.
    ///
    /// If the event is [cancelled][ICancellableEvent], vanilla behavior will not run, and the output will be [empty][ItemStack#EMPTY].
    ///
    /// If the event is not cancelled, the [output][#getOutput()] determines what happens:
    /// - If it is empty, the output and the experience amount will be determined by vanilla.
    /// - If it is not empty, it will be used instead of the vanilla output. The experience amount will be the one passed to [#setXp(int)],
    ///   or determined by vanilla if none was set or [#useVanillaXp()] was called afterwards.
    public static class OnPlaceItem extends GrindstoneEvent implements ICancellableEvent {
        private ItemStack output;

        public OnPlaceItem(ItemStack top, ItemStack bottom, int xp) {
            super(top, bottom, xp);
            this.output = ItemStack.EMPTY;
        }

        /// {@return the experience amount set by the event, or `-1` if it will be determined by vanilla}
        @Override
        public int getXp() {
            return super.getXp();
        }

        /// Lets vanilla determine the experience amount from the inputs, discarding any amount passed to [#setXp(int)].
        /// This is the default.
        public void useVanillaXp() {
            super.xp = -1;
        }

        /// This is the output as determined by the event, not by the vanilla behavior between these two items.
        /// If you are the first receiver of this event, it is guaranteed to be empty.
        /// It will only be non-empty if changed by an event handler.
        /// If this event is cancelled, this output stack is discarded.
        ///
        /// @return the item to set in the output grindstone slot
        public ItemStack getOutput() {
            return output;
        }

        /// Sets the output slot to a specific itemstack.
        ///
        /// @param output the stack to change the output to
        public void setOutput(ItemStack output) {
            this.output = output;
        }
    }

    /// Fired after the output of a grindstone has been taken.
    ///
    /// If the event is [cancelled][ICancellableEvent], the inputs will not be consumed, the grindstone sound will not play,
    /// and no experience will be given. The player keeps the output either way.
    public static class OnTakeItem extends GrindstoneEvent implements ICancellableEvent {
        private ItemStack newTop = ItemStack.EMPTY;
        private ItemStack newBottom = ItemStack.EMPTY;

        private final ContainerLevelAccess access;
        private final Player player;

        public OnTakeItem(ContainerLevelAccess access, Player player, ItemStack top, ItemStack bottom, int xp) {
            super(top, bottom, xp);
            this.access = access;
            this.player = player;
        }

        /// {@return the item that will be in the top input grindstone slot after the event}
        public ItemStack getNewTopItem() {
            return newTop;
        }

        /// {@return the item that will be in the bottom input grindstone slot after the event}
        public ItemStack getNewBottomItem() {
            return newBottom;
        }

        /// Sets the itemstack in the top slot.
        ///
        /// @param newTop the item to put in the top input grindstone slot after the event
        public void setNewTopItem(ItemStack newTop) {
            this.newTop = newTop;
        }

        /// Sets the itemstack in the bottom slot.
        ///
        /// @param newBottom the item to put in the bottom input grindstone slot after the event
        public void setNewBottomItem(ItemStack newBottom) {
            this.newBottom = newBottom;
        }

        /// This is initially the amount set in [OnPlaceItem], or the amount determined by vanilla if no custom amount applies.
        ///
        /// @return the experience amount given to the player
        @Override
        public int getXp() {
            return super.getXp();
        }

        /// {@return an accessor for the grindstone's level and position}
        public ContainerLevelAccess getContainerAccess() {
            return this.access;
        }

        /// {@return the player currently using the grindstone}
        public Player getPlayer() {
            return this.player;
        }
    }
}
