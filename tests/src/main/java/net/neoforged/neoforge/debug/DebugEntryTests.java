/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.components.debug.DebugEntryCategory;
import net.minecraft.client.gui.components.debug.DebugEntryNoop;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.AppendDebugScreenProfilesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.Test;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import org.jspecify.annotations.Nullable;

@ForEachTest(groups = "debug_entry_tests", side = Dist.CLIENT)
public interface DebugEntryTests {
    @TestHolder(description = "Registers a new custom DebugScreenEntry", enabledByDefault = true)
    static void testCustomEntry(DynamicTest test) {
        var modBus = test.eventListeners().mod();

        DeferredRegister<DebugScreenEntry> entries = test.registrationHelper().registrar(ClientRegistries.DEBUG_SCREEN_ENTRY);
        Holder<DebugScreenEntry> testEntry = entries.register("debug_screen_entry", TestDebugEntry::new);

        DeferredRegister<DebugScreenEntry> entriesDummy0 = DeferredRegister.create(ClientRegistries.DEBUG_SCREEN_ENTRY, "dummy0");
        entriesDummy0.register(test.framework().modEventBus());
        DeferredRegister<DebugScreenEntry> entriesDummy1 = DeferredRegister.create(ClientRegistries.DEBUG_SCREEN_ENTRY, "dummy1");
        entriesDummy1.register(test.framework().modEventBus());
        // register a bunch of dummy entries to test sorting
        // notice the order of these entries (paths)
        // 'b' is registered before 'a'
        // but due to sorting in game 'a' should come first
        entries.register("dummy_entry_b", CustomCategoryNoop::new);
        entries.register("dummy_entry_a", CustomCategoryNoop::new);
        entriesDummy0.register("dummy_entry_b", CustomCategoryNoop::new);
        entriesDummy0.register("dummy_entry_a", CustomCategoryNoop::new);
        entriesDummy1.register("dummy_entry_b", () -> new DebugEntryNoop());
        entriesDummy1.register("dummy_entry_a", () -> new DebugEntryNoop());

        modBus.addListener((AppendDebugScreenProfilesEvent event) -> {
            event.includeInProfile(testEntry.key(), DebugScreenProfile.DEFAULT, DebugScreenEntryStatus.ALWAYS_ON);
            test.pass();
        });

        modBus.addListener((FMLLoadCompleteEvent _) -> {
            if (test.status() != Test.Status.PASSED)
                test.fail("Game loaded but RegisterDebugEntriesEvent was never received!");
        });
    }

    final class TestDebugEntry implements DebugScreenEntry {
        @Override
        public void display(DebugScreenDisplayer displayer, @Nullable Level serverOrClientLevel, @Nullable LevelChunk clientChunk, @Nullable LevelChunk serverChunk) {
            displayer.addPriorityLine("Test Debug Screen Entry!!!!");
        }
    }

    final class CustomCategoryNoop extends DebugEntryNoop {
        // SCREEN_TEXT -> 1
        // RENDERER -> 2
        // we use 1.5 to be sorted between 'SCREEN_TEXT' and 'RENDERER'
        private static final DebugEntryCategory CUSTOM_CATEGORY = new DebugEntryCategory(Component.literal("Custom Category"), 1.5F);

        @Override
        public DebugEntryCategory category() {
            return CUSTOM_CATEGORY;
        }
    }
}
