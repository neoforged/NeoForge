/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.Collections;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.neoforged.neoforge.registries.RegistryManager;

public interface FlowerPotBlockExtension {
    FlowerPotBlock getEmptyPot();

    /// {@return an unmodifiable view of the map of plant blocks to their associated full pot block}
    ///
    /// @throws IllegalStateException if this is called on a non-empty pot
    default Map<Block, Block> getFullPots() {
        if (isFullPot()) {
            throw new IllegalStateException("Full pots can only be queried from the empty pot");
        }
        return Collections.unmodifiableMap(RegistryManager.getFlowerPotBlockTable().row(self()));
    }

    /// {@return the full pot associated with the given plant block, or [Blocks#AIR] if there is no associated full pot}
    ///
    /// @param plant the plant block
    /// @throws IllegalStateException if this is called on a non-empty pot
    default Block getFullPot(Block plant) {
        if (isFullPot()) {
            throw new IllegalStateException("Full pots can only be queried from the empty pot");
        }
        return RegistryManager.getFlowerPotBlockTable().row(self()).getOrDefault(plant, Blocks.AIR);
    }

    private boolean isFullPot() {
        return this != getEmptyPot();
    }

    private FlowerPotBlock self() {
        return (FlowerPotBlock) this;
    }
}
