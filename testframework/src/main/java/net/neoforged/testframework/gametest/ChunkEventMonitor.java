/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.mojang.datafixers.DataFixer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.entity.ChunkStatusUpdateListener;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;

/// Collects events for one chunk and unregisters its listener when the game test ends.
public final class ChunkEventMonitor<E extends ChunkEvent<?>> {
    private final ExtendedGameTestHelper helper;
    private final ChunkPos pos;
    private final Class<E> eventType;
    private final boolean processUnloads;
    private final List<E> events = new CopyOnWriteArrayList<>();

    ChunkEventMonitor(ExtendedGameTestHelper helper, ChunkPos pos, Class<E> eventType, boolean processUnloads) {
        this.helper = helper;
        this.pos = pos;
        this.eventType = eventType;
        this.processUnloads = processUnloads;
        ServerLevel level = helper.getLevel();
        Consumer<E> listener = event -> {
            if (event.getLevel() == level && event.getChunk().getPos().equals(pos)) {
                events.add(event);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, eventType, listener);
        helper.addEndListener(passed -> NeoForge.EVENT_BUS.unregister(listener));
    }

    /// {@return a snapshot of the events observed since the monitor was created}
    public List<E> events() {
        return List.copyOf(events);
    }

    /// Blocks until at least one event has been observed.
    public void await() {
        await(1);
    }

    /// Blocks until at least `count` events have been observed, including events seen before this call.
    ///
    /// The chunk must already have the appropriate load or unload scheduled. This does not advance
    /// ticket expiry, so an unload must first become eligible through normal server ticks.
    /// Waiting for an unload also processes pending unloads, saves, and POI work for other chunks.
    /// Call from the server thread, not from a chunk event listener. A load event can be observed
    /// before the chunk is fully loaded and ready for level interactions.
    public void await(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("Expected event count must be positive");
        }
        ServerLevel level = helper.getLevel();
        var chunkSource = level.getChunkSource();
        // ChunkMap.tick is protected, but it is the entry point that processes the unload queue.
        Method tickChunkMap = processUnloads
                ? helper.catchException(() -> ObfuscationReflectionHelper.findMethod(ChunkMap.class, "tick", BooleanSupplier.class))
                : null;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        level.getServer().managedBlock(() -> {
            if (events.size() >= count || System.nanoTime() > deadline) {
                return true;
            }
            chunkSource.pollTask();
            if (tickChunkMap != null) {
                // managedBlock does not run normal server ticks, and game tests may have no tick time left
                // for queued unloads. This processes the chunk map's pending work for all chunks, not just
                // the monitored one. Ticking the chunk source instead would also age all expiring tickets
                // on every iteration, potentially expiring unrelated tickets prematurely.
                helper.catchException(() -> tickChunkMap.invoke(chunkSource.chunkMap, (BooleanSupplier) () -> true));
            }
            return events.size() >= count || System.nanoTime() > deadline;
        });
        helper.assertTrue(events.size() >= count, "Timed out waiting for " + count + " " + eventType.getSimpleName() + " event(s) for chunk " + pos);
    }
}
