/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.unittest.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(EphemeralTestServerProvider.class)
public class StacksResourceHandlerTest {
    @Test
    void undecodableEntryDoesNotShrinkHandler(MinecraftServer server) {
        var entry = new CompoundTag();
        entry.putString("id", "examplemod:somefluid");
        entry.putInt("amount", 1000);

        var stacks = new ListTag();
        stacks.add(entry);

        assertEquals(1, loadedSize(server, 1, stacks));
    }

    @Test
    void shortListDoesNotShrinkHandler(MinecraftServer server) {
        assertEquals(3, loadedSize(server, 3, new ListTag()));
    }

    private static int loadedSize(MinecraftServer server, int size, ListTag stacks) {
        var tag = new CompoundTag();
        tag.put(FluidStacksResourceHandler.VALUE_IO_KEY, stacks);

        var handler = new FluidStacksResourceHandler(size, 1000);
        handler.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));
        return handler.size();
    }
}
