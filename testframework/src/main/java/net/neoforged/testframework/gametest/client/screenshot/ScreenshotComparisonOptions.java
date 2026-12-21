/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client.screenshot;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Options for comparing a screenshot against a template image in a client game test.
 * <p>
 * The template is looked up as a classpath resource, e.g. {@code templates/gui.png}, relative to
 * the class loader of the test framework used for the comparison - see {@link ClientScreenshot}
 * for the resolution order. If that resource does not exist, the current screen is captured and
 * offered as a new baseline - see {@link ClientScreenshot} for the write-once baseline behavior.
 * <p>
 * By default, screenshots are compared with a fuzzy match that tolerates a 0.5% mean squared
 * difference from the template. Fuzzy matching is recommended over exact matching unless an exact
 * match is specifically required, because rendered pixels can vary slightly between frames and
 * between GPU/driver versions.
 *
 * @param templateResource Classpath-relative path of the template image, e.g.
 *                         {@code templates/gui.png}. Must resolve to a fully opaque PNG.
 * @param grayscale        Whether to compare luminance instead of color. Grayscale comparison is
 *                         faster but treats colors with different hues and the same brightness as
 *                         equal.
 * @param region           The region of the screenshot to compare, or {@code null} for the whole
 *                         screenshot. With equality assertions, the template must equal this
 *                         region; with containment assertions, the template must be found within
 *                         this region.
 * @param tolerance        The maximum tolerated mean squared difference, in percent. {@code 0.5}
 *                         (the default) tolerates a 0.5% mean squared difference; a tolerance of
 *                         {@code 0} or less selects an exact match.
 * @param includeToasts    Whether toasts on screen are part of the capture. {@code false} (the
 *                         default) waits for the toast HUD to settle first, so the pixels never
 *                         depend on transient toast content; {@code true} captures immediately.
 */
public record ScreenshotComparisonOptions(String templateResource, boolean grayscale, @Nullable Region region, double tolerance, boolean includeToasts) {
    /**
     * The default tolerance: 0.5, i.e. a 0.5% mean squared difference is tolerated, matching
     * Fabric's default screenshot comparison.
     */
    public static final double DEFAULT_TOLERANCE = 0.5;

    public ScreenshotComparisonOptions {
        Objects.requireNonNull(templateResource, "templateResource");
        if (tolerance < 0 || tolerance > 100) {
            throw new IllegalArgumentException("tolerance must be between 0 and 100 (percent), got " + tolerance);
        }
    }

    /**
     * A rectangular region of a screenshot, given by its top-left corner and size.
     *
     * @param x      The minimum X position of the region, in pixels
     * @param y      The minimum Y position of the region, in pixels
     * @param width  The width of the region, in pixels; must be positive
     * @param height The height of the region, in pixels; must be positive
     */
    public record Region(int x, int y, int width, int height) {
        public Region {
            if (x < 0 || y < 0) {
                throw new IllegalArgumentException("Region position cannot be negative: " + x + ", " + y);
            }
            if (width < 1 || height < 1) {
                throw new IllegalArgumentException("Region size must be positive: " + width + ", " + height);
            }
        }
    }

    /**
     * Creates comparison options that compare the whole screenshot in color, with the default
     * tolerance.
     *
     * @param templateResource Classpath-relative path of the template image
     * @return The new options
     */
    public static ScreenshotComparisonOptions of(String templateResource) {
        return new ScreenshotComparisonOptions(templateResource, false, null, DEFAULT_TOLERANCE, false);
    }

    /**
     * Returns options that compare luminance instead of color.
     *
     * @return The new options
     */
    public ScreenshotComparisonOptions withGrayscale() {
        return new ScreenshotComparisonOptions(templateResource, true, region, tolerance, includeToasts);
    }

    /**
     * Returns options that only consider the given region of the screenshot.
     *
     * @param x      The minimum X position of the region, in pixels
     * @param y      The minimum Y position of the region, in pixels
     * @param width  The width of the region, in pixels; must be positive
     * @param height The height of the region, in pixels; must be positive
     * @return The new options
     */
    public ScreenshotComparisonOptions withRegion(int x, int y, int width, int height) {
        return new ScreenshotComparisonOptions(templateResource, grayscale, new Region(x, y, width, height), tolerance, includeToasts);
    }

    /**
     * Returns options with the given mean squared difference tolerance, in percent.
     *
     * @param tolerance The tolerance; {@code 0} or less selects an exact match
     * @return The new options
     */
    public ScreenshotComparisonOptions withTolerance(double tolerance) {
        return new ScreenshotComparisonOptions(templateResource, grayscale, region, tolerance, includeToasts);
    }

    /**
     * Returns options that capture toasts on screen as part of the screenshot, instead of waiting
     * for the toast HUD to settle; use when the test verifies toasts themselves.
     *
     * @return The new options
     */
    public ScreenshotComparisonOptions withIncludeToasts() {
        return new ScreenshotComparisonOptions(templateResource, grayscale, region, tolerance, true);
    }
}
