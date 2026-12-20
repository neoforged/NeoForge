/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import net.neoforged.neoforge.gametest.client.ClientGameTestHooks;

/**
 * Client-side assertion surface for game tests: hops between the server thread, where game test
 * logic runs, and the render thread, where client state (screens, rendering, input) lives.
 * <p>
 * Use it from game tests marked with {@link net.neoforged.testframework.gametest.GameTest#clientOnly()};
 * those only run in a client game test run against the integrated world.
 */
public final class ClientGameTestContext {
    private ClientGameTestContext() {
    }

    /**
     * Runs the given runnable on the render thread, blocking the calling thread until it completed.
     */
    public static void runOnClient(Runnable runnable) {
        ClientGameTestHooks.runOnClient(runnable);
    }

    /**
     * Runs the given callable on the render thread and blocks the calling thread until it returned.
     */
    public static <T> T computeOnClient(Callable<T> action) {
        return ClientGameTestHooks.computeOnClient(action);
    }

    /**
     * Waits until the condition holds - checked on the render thread - or fails after the timeout.
     *
     * @param timeoutTicks how many game ticks (at 20 ticks per second) to wait for the condition
     */
    public static void waitFor(BooleanSupplier condition, int timeoutTicks) {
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
}
