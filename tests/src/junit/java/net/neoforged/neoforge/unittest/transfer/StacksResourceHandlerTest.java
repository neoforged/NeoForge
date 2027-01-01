/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.unittest.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(EphemeralTestServerProvider.class)
public class StacksResourceHandlerTest {
    private static final String FLUID_ID = "examplemod:examplefluid";

    @Test
    void undecodableEntryDoesNotShrinkHandler(MinecraftServer server) {
        var entry = new CompoundTag();
        entry.putString("id", FLUID_ID);
        entry.putInt("amount", 1000);

        var stacks = new ListTag();
        stacks.add(entry);

        assertEquals(1, loadedSize(server, 1, stacks));
    }

    @Test
    void shortListDoesNotShrinkHandler(MinecraftServer server) {
        assertEquals(3, loadedSize(server, 3, new ListTag()));
    }

    @Test
    void undecodableEntryDoesNotShiftOtherSlots(MinecraftServer server) {
        var stacks = new ListTag();
        for (var id : new String[] { "minecraft:water", FLUID_ID, "minecraft:lava" }) {
            var entry = new CompoundTag();
            entry.putString("id", id);
            entry.putInt("amount", 1000);
            stacks.add(entry);
        }

        var tag = new CompoundTag();
        tag.put(FluidStacksResourceHandler.VALUE_IO_KEY, stacks);
        var handler = new FluidStacksResourceHandler(3, 1000);
        handler.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));

        assertEquals(Fluids.WATER, handler.getResource(0).getFluid());
        assertTrue(handler.getResource(1).isEmpty());
        assertEquals(Fluids.LAVA, handler.getResource(2).getFluid());
    }

    private static int loadedSize(MinecraftServer server, int size, ListTag stacks) {
        var tag = new CompoundTag();
        tag.put(FluidStacksResourceHandler.VALUE_IO_KEY, stacks);

        var handler = new FluidStacksResourceHandler(size, 1000);
        handler.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));
        return handler.size();
    }
}
