/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.gametest.client;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.jetbrains.annotations.ApiStatus;

/**
 * Cross-thread hops for client game tests. Game test logic runs on the server thread, while client
 * state (screens, rendering, input) lives on the render thread. The integrated server keeps ticking
 * on its own thread, so blocking the server thread does not freeze client rendering.
 */
@ApiStatus.Internal
public final class ClientGameTestHooks {
    private static final long TIMEOUT_SECONDS = 30;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean clientGameTestRunning;

    /**
     * Whether a client game test run is in progress. While it is, vanilla must not close screens
     * on its own: focus changes and other UI heuristics (e.g. grabbing the mouse) would close
     * screens tests opened and break screen and screenshot assertions.
     */
    public static boolean isClientGameTestRunning() {
        return clientGameTestRunning;
    }

    /**
     * Marks the start or end of a client game test run; used to keep vanilla UI heuristics from
     * interfering with tests.
     */
    public static void setClientGameTestRunning(boolean running) {
        clientGameTestRunning = running;
    }

    private ClientGameTestHooks() {
    }

    /**
     * Runs the given runnable on the render thread, blocking the calling thread until it completed.
     */
    public static void runOnClient(Runnable runnable) {
        computeOnClient(() -> {
            runnable.run();
            return null;
        });
    }

    /**
     * Runs the given callable on the render thread and blocks the calling thread until it returned,
     * failing with the action's failure if it threw. Calls made while already on the render thread
     * run the action inline instead of queueing it.
     *
     * @throws IllegalStateException if the action did not finish within the timeout or the wait was
     * interrupted; the exception's cause is the action's failure
     */
    public static <T> T computeOnClient(Callable<T> action) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            throw new IllegalStateException("Not in a client run; no client to hop to");
        }
        // Already on the render thread: run inline. Queueing instead would deadlock when the action
        // hops again, because the drain loop is parked inside the outer task until it returns.
        if (minecraft.isSameThread()) {
            try {
                return action.call();
            } catch (Throwable thrown) {
                throw new IllegalStateException("Client game test action failed", thrown);
            }
        }
        CompletableFuture<T> future = new CompletableFuture<>();
        minecraft.execute(() -> {
            try {
                future.complete(action.call());
            } catch (Throwable thrown) {
                future.completeExceptionally(thrown);
            }
        });
        try {
            return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            // A hop that never finishes usually means the render thread is parked on something that
            // waits for the calling thread. Dump both stacks so the deadlock is visible in the log.
            StringBuilder dump = new StringBuilder();
            Thread.getAllStackTraces().forEach((thread, stack) -> {
                if (thread.getName().contains("Render thread") || thread == Thread.currentThread()) {
                    dump.append(thread.getName()).append('\n');
                    for (StackTraceElement element : stack) {
                        dump.append("\tat ").append(element).append('\n');
                    }
                }
            });
            LOGGER.error("Client game test action did not finish; thread dump of the waiting and render threads", e);
            LOGGER.error("{}", dump);
            throw new IllegalStateException("Client game test action did not finish within " + TIMEOUT_SECONDS + " seconds", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the client game test action", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Client game test action failed", e.getCause());
        }
    }
}
