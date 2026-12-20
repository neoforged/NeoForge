/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client.screenshot;

import java.util.Objects;

/**
 * Options for taking a screenshot from a client game test.
 * <p>
 * Use {@link #of(String)} for the common case of a full-resolution screenshot. Screenshots are saved
 * to the game's {@code screenshots} directory - the same place vanilla F2 screenshots go - as
 * {@code <name>.png}; an existing file with the same name is overwritten, which keeps test runs
 * reproducible.
 *
 * @param name            The base name of the screenshot. Characters outside {@code [A-Za-z0-9_.-]}
 *                        are replaced with underscores before the name is used as a file name.
 * @param downscaleFactor The factor by which the window is downscaled; the window size must be
 *                        divisible by this factor, otherwise the capture fails. {@code 1} captures
 *                        the full window resolution.
 */
public record ScreenshotOptions(String name, int downscaleFactor) {
    public ScreenshotOptions {
        Objects.requireNonNull(name, "name");
        if (downscaleFactor < 1) {
            throw new IllegalArgumentException("downscaleFactor must be at least 1, got " + downscaleFactor);
        }
    }

    /**
     * Creates options that capture the screenshot at the full window resolution.
     *
     * @param name The base name of the screenshot
     * @return The new options
     */
    public static ScreenshotOptions of(String name) {
        return new ScreenshotOptions(name, 1);
    }

    /**
     * Creates options that capture the screenshot downscaled by the given factor.
     *
     * @param name            The base name of the screenshot
     * @param downscaleFactor The downscale factor; the window size must be divisible by it
     * @return The new options
     */
    public static ScreenshotOptions of(String name, int downscaleFactor) {
        return new ScreenshotOptions(name, downscaleFactor);
    }
}
