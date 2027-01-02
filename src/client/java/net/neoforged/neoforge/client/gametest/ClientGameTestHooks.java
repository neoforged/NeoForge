/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.gametest;

import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.ApiStatus;
import org.slf4j.Logger;

/// Cross-thread hops for client game tests. Game test logic runs on the server thread, while client
/// state (screens, rendering, input) lives on the render thread. The integrated server keeps ticking
/// on its own thread, so blocking the server thread does not freeze client rendering.
@ApiStatus.Internal
public final class ClientGameTestHooks {
    private static final long TIMEOUT_SECONDS = 30;
    private static final int DEFAULT_TIMEOUT_TICKS = 10 * 20;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean clientGameTestRunning;

    // SDL scancodes held down by client game tests. Vanilla queries the raw SDL keyboard state
    // directly in a few places (e.g. Minecraft#hasShiftDown), so while a run is active
    // InputConstants#isKeyDown consults this set instead: the tests' synthetic input has no real
    // SDL events behind it.
    private static final Set<Integer> TEST_KEYS_DOWN = ConcurrentHashMap.newKeySet();

    private ClientGameTestHooks() {}

    /// Whether a client game test run is in progress. While it is, vanilla must not close screens
    /// on its own: focus changes and other UI heuristics (e.g. grabbing the mouse) would close
    /// screens tests opened and break screen and screenshot assertions.
    public static boolean isClientGameTestRunning() {
        return clientGameTestRunning;
    }

    /// Marks the start or end of a client game test run; used to keep vanilla UI heuristics from
    /// interfering with tests.
    public static void setClientGameTestRunning(boolean running) {
        clientGameTestRunning = running;
    }

    /// Marks the given SDL scancode as held down by a client game test; only consulted while a run is
    /// active. Called from the render thread, where vanilla reads the keyboard state.
    public static void markKeyDown(int keyCode) {
        TEST_KEYS_DOWN.add(keyCode);
    }

    /// Marks the given SDL scancode as released by a client game test.
    public static void markKeyUp(int keyCode) {
        TEST_KEYS_DOWN.remove(keyCode);
    }

    /// Whether a client game test currently holds the given SDL scancode down.
    public static boolean isTestKeyDown(int keyCode) {
        return TEST_KEYS_DOWN.contains(keyCode);
    }

    /// Forgets every key a client game test held down, so state cannot leak between runs.
    public static void clearTestKeys() {
        TEST_KEYS_DOWN.clear();
    }

    /// Runs the given runnable on the render thread, blocking the calling thread until it completed.
    public static void runOnClient(Runnable runnable) {
        computeOnClient(() -> {
            runnable.run();
            return null;
        });
    }

    /// Runs the given callable on the render thread and blocks the calling thread until it returned,
    /// failing with the action's failure if it threw. Calls made while already on the render thread
    /// run the action inline instead of queueing it.
    ///
    /// @throws IllegalStateException if the action did not finish within the timeout or the wait was
    ///                               interrupted; the exception's cause is the action's failure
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

    /// Waits until the condition holds - checked on the render thread - or fails after the default
    /// timeout.
    public static void waitFor(BooleanSupplier condition) {
        waitFor(condition, DEFAULT_TIMEOUT_TICKS);
    }

    /// Waits until the condition holds - checked on the render thread - or fails after the timeout.
    /// The calling thread blocks between polls, so this must run on a thread other than the render
    /// thread: game tests run on the server thread, which is what this is written for.
    ///
    /// @param timeoutTicks how many game ticks (at 20 ticks per second) to wait for the condition
    /// @throws IllegalStateException when called on the render thread, when the wait is interrupted,
    ///                               or when the condition was not met within the timeout
    public static void waitFor(BooleanSupplier condition, int timeoutTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.isSameThread()) {
            throw new IllegalStateException("waitFor must not be called on the render thread: the poll loop sleeps the calling thread, which on the render thread stalls the rendering that the condition's own check runs on");
        }
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(50L * timeoutTicks);
        while (true) {
            if (computeOnClient(condition::getAsBoolean)) {
                return;
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("Condition was not met within " + timeoutTicks + " ticks");
            }
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for the condition", e);
            }
        }
    }

    /// Waits until the integrated world has advanced by the given number of game ticks.
    public static void waitTicks(int ticks) {
        long start = computeOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                throw new IllegalStateException("No world is loaded, cannot wait for ticks");
            }
            return minecraft.level.getGameTime();
        });
        waitFor(() -> Minecraft.getInstance().level.getGameTime() >= start + ticks, ticks + DEFAULT_TIMEOUT_TICKS);
    }
}
