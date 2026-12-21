/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client;

import net.neoforged.testframework.gametest.ExtendedSequence;

/**
 * Game test sequence for client game tests: the extended sequence's steps, plus client input
 * steps that hold simulated keys across ticks. Steps run on the server thread like any other
 * sequence step; the held key is dispatched through the same handler entry points real input uses
 * and mirrored into the keyboard state vanilla queries directly, so movement and UI reactions
 * follow just like they would for a real key press.
 */
public class ClientGameTestSequence extends ExtendedSequence {
    private final ClientGameTestHelper helper;

    public ClientGameTestSequence(ClientGameTestHelper helper) {
        super(helper);
        this.helper = helper;
    }

    @Override
    public ClientGameTestSequence thenWaitUntil(Runnable assertion) {
        return (ClientGameTestSequence) super.thenWaitUntil(assertion);
    }

    @Override
    public ClientGameTestSequence thenWaitUntil(long expectedDelay, Runnable assertion) {
        return (ClientGameTestSequence) super.thenWaitUntil(expectedDelay, assertion);
    }

    @Override
    public ClientGameTestSequence thenIdle(int delta) {
        return (ClientGameTestSequence) super.thenIdle(delta);
    }

    @Override
    public ClientGameTestSequence thenExecute(Runnable assertion) {
        return (ClientGameTestSequence) super.thenExecute(assertion);
    }

    @Override
    public ClientGameTestSequence thenExecuteAfter(int delta, Runnable after) {
        return (ClientGameTestSequence) super.thenExecuteAfter(delta, after);
    }

    @Override
    public ClientGameTestSequence thenExecuteFor(int delta, Runnable check) {
        return (ClientGameTestSequence) super.thenExecuteFor(delta, check);
    }

    /**
     * Holds the given SDL scancode down from this step on. The key stays held until
     * {@link #thenReleaseKey(int)} runs; pair it with {@link #thenHoldKeyFor(int, int)} for
     * bounded holds.
     */
    public ClientGameTestSequence thenHoldKey(int keyCode) {
        return thenExecute(() -> helper.getInput().holdKey(keyCode));
    }

    /**
     * Releases the given SDL scancode held down by {@link #thenHoldKey(int)}.
     */
    public ClientGameTestSequence thenReleaseKey(int keyCode) {
        return thenExecute(() -> helper.getInput().releaseKey(keyCode));
    }

    /**
     * Holds the given SDL scancode down for the given number of game ticks: held from this step
     * on, released {@code ticks} ticks later. Movement and UI reactions follow just like they
     * would for a real key press; the movement only reacts on client ticks, so assert on the
     * result in a later step.
     */
    public ClientGameTestSequence thenHoldKeyFor(int keyCode, int ticks) {
        return thenHoldKey(keyCode).thenExecuteAfter(ticks, () -> helper.getInput().releaseKey(keyCode));
    }
}
