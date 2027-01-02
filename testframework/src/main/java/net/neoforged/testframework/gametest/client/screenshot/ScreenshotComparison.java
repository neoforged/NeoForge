/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client.screenshot;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Objects;
import java.util.stream.IntStream;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;

/// Image comparison algorithms for screenshot game tests: exact matching, fuzzy matching by mean
/// squared difference, and a sliding-window "contains" search.
///
/// Original code: [FabricMC/fabric-api's TestScreenshotComparisonAlgorithms](https://github.com/FabricMC/fabric-api/blob/26.4.1/fabric-client-gametest-api-v1/src/client/java/net/fabricmc/fabric/impl/client/gametest/screenshot/TestScreenshotComparisonAlgorithms.java)
///
/// All searches treat the first image as the haystack and the second as the needle, and return the
/// position of the first match in row-major order, or {@code null} if the needle does not fit into
/// the haystack or no match exists. Images are read through {@link NativeImage}'s public pixel API;
/// both images must expose RGB pixels - screenshots and templates loaded through
/// {@link NativeImage#read(java.io.InputStream)} are RGBA and fine.
///
/// All comparisons account for the alpha channel: the mean squared difference compares red,
/// green, blue and alpha, and luminance comparisons use alpha-premultiplied luminance, so
/// transparency differences are never silently ignored.
///
/// These methods are pure computation on pixel data and do not touch client state; they can be
/// called from any thread as long as the images are not being rendered into.
public final class ScreenshotComparison {
    private ScreenshotComparison() {}

    /// Extracts the grayscale luminance of every pixel, using stb_image's integer approximation of
    /// the standard luminance formula: {@code (red * 77 + green * 150 + blue * 29) >> 8}.
    ///
    /// The channels are alpha-premultiplied before the formula, so translucent pixels come out
    /// darker exactly as they appear rendered: luminance comparisons therefore compare
    /// transparency too. Fully opaque images are unaffected - premultiplication is the identity
    /// for alpha 255.
    ///
    /// The returned array is indexed by {@code y * image.getWidth() + x}.
    ///
    /// @param image The image to convert
    /// @return The luminance of each pixel
    public static byte[] luminance(NativeImage image) {
        int[] pixels = image.getPixels();
        byte[] result = new byte[pixels.length];

        for (int i = 0; i < result.length; i++) {
            int color = pixels[i];
            int alpha = ARGB.alpha(color);
            int red = ARGB.red(color) * alpha / 255;
            int green = ARGB.green(color) * alpha / 255;
            int blue = ARGB.blue(color) * alpha / 255;
            // https://github.com/nothings/stb/blob/5c205738c191bcb0abc65c4febfa9bd25ff35234/stb_image.h#L1748
            result[i] = (byte) ((red * 77 + green * 150 + blue * 29) >> 8);
        }

        return result;
    }

    /// Searches for a pixel-exact match of the needle in the haystack. This is simpler and faster
    /// than a fuzzy match, but fails on even the slightest inconsistency between the images.
    ///
    /// @param haystack The image to search in
    /// @param needle   The image to search for
    /// @return The position of the first match, or {@code null} if there is no match
    public static @Nullable Vector2i findExact(NativeImage haystack, NativeImage needle) {
        int[] haystackData = haystack.getPixels();
        int[] needleData = needle.getPixels();
        int haystackWidth = haystack.getWidth();
        int needleWidth = needle.getWidth();
        int needleHeight = needle.getHeight();

        return find(haystackWidth, haystack.getHeight(), needleWidth, needleHeight, (needleX, needleY) -> {
            for (int y = 0; y < needleHeight; y++) {
                for (int x = 0; x < needleWidth; x++) {
                    int haystackColor = haystackData[(needleY + y) * haystackWidth + needleX + x];
                    int needleColor = needleData[y * needleWidth + x];

                    if (haystackColor != needleColor) {
                        return false;
                    }
                }
            }

            return true;
        });
    }

    /// Searches for a pixel-exact match of the needle in the haystack, comparing luminance instead
    /// of color. See {@link #luminance(NativeImage)} for the conversion; luminance is
    /// alpha-premultiplied, so transparency is compared too.
    ///
    /// @param haystack The image to search in
    /// @param needle   The image to search for
    /// @return The position of the first match, or {@code null} if there is no match
    public static @Nullable Vector2i findExactGrayscale(NativeImage haystack, NativeImage needle) {
        byte[] haystackData = luminance(haystack);
        byte[] needleData = luminance(needle);
        int haystackWidth = haystack.getWidth();
        int needleWidth = needle.getWidth();
        int needleHeight = needle.getHeight();

        return find(haystackWidth, haystack.getHeight(), needleWidth, needleHeight, (needleX, needleY) -> {
            for (int y = 0; y < needleHeight; y++) {
                for (int x = 0; x < needleWidth; x++) {
                    byte haystackLuminance = haystackData[(needleY + y) * haystackWidth + needleX + x];
                    byte needleLuminance = needleData[y * needleWidth + x];

                    if (haystackLuminance != needleLuminance) {
                        return false;
                    }
                }
            }

            return true;
        });
    }

    /// Searches for a fuzzy match of the needle in the haystack using the mean squared difference
    /// (MSD) algorithm: the mean of the squared per-channel differences between the needle pixels
    /// and the corresponding haystack pixels - red, green, blue and alpha - must be less than the
    /// given threshold.
    ///
    /// The threshold is a fraction in {@code [0, 1]}, where {@code 0} demands an exact match and
    /// {@code 0.005} tolerates a 0.5% mean squared difference. The search stops early at a
    /// position whose accumulated difference already exceeds the threshold.
    ///
    /// @param haystack                 The image to search in
    /// @param needle                   The image to search for
    /// @param maxMeanSquaredDifference The maximum mean squared difference for a match, as a fraction
    /// @return The position of the first match, or {@code null} if there is no match
    public static @Nullable Vector2i findMeanSquaredDifference(NativeImage haystack, NativeImage needle, double maxMeanSquaredDifference) {
        int[] haystackData = haystack.getPixels();
        int[] needleData = needle.getPixels();
        int haystackWidth = haystack.getWidth();
        int needleWidth = needle.getWidth();
        int needleHeight = needle.getHeight();

        // We want mean < maxMeanSquaredDifference
        // sum / (numPixels * 4) < maxMeanSquaredDifference
        // sum < maxMeanSquaredDifference * numPixels * 4
        // But the pixels are stored as integers, not floats.
        // We can avoid floating point conversions in the inner loop by multiplying both sides by 255^2:
        // sumSquaredDifference < maxMeanSquaredDifference * numPixels * 4 * 255^2
        long threshold = (long) (maxMeanSquaredDifference * needleWidth * needleHeight * 4 * 255 * 255);

        return find(haystackWidth, haystack.getHeight(), needleWidth, needleHeight, (needleX, needleY) -> {
            long sumSquaredDifference = 0;

            for (int y = 0; y < needleHeight; y++) {
                for (int x = 0; x < needleWidth; x++) {
                    int haystackColor = haystackData[(needleY + y) * haystackWidth + needleX + x];
                    int needleColor = needleData[y * needleWidth + x];

                    sumSquaredDifference += Mth.square(ARGB.red(haystackColor) - ARGB.red(needleColor))
                            + Mth.square(ARGB.green(haystackColor) - ARGB.green(needleColor))
                            + Mth.square(ARGB.blue(haystackColor) - ARGB.blue(needleColor))
                            + Mth.square(ARGB.alpha(haystackColor) - ARGB.alpha(needleColor));

                    if (sumSquaredDifference >= threshold) {
                        return false;
                    }
                }
            }

            return true;
        });
    }

    /// Searches for a fuzzy match of the needle in the haystack using the mean squared difference
    /// (MSD) algorithm, comparing luminance instead of color. See {@link #luminance(NativeImage)}
    /// for the conversion; luminance is alpha-premultiplied, so transparency is compared too.
    ///
    /// @param haystack                 The image to search in
    /// @param needle                   The image to search for
    /// @param maxMeanSquaredDifference The maximum mean squared difference for a match, as a fraction
    /// @return The position of the first match, or {@code null} if there is no match
    public static @Nullable Vector2i findMeanSquaredDifferenceGrayscale(NativeImage haystack, NativeImage needle, double maxMeanSquaredDifference) {
        byte[] haystackData = luminance(haystack);
        byte[] needleData = luminance(needle);
        int haystackWidth = haystack.getWidth();
        int needleWidth = needle.getWidth();
        int needleHeight = needle.getHeight();

        // We want mean < maxMeanSquaredDifference
        // sum / numPixels < maxMeanSquaredDifference
        // sum < maxMeanSquaredDifference * numPixels
        // But the pixels are stored as integers, not floats.
        // We can avoid floating point conversions in the inner loop by multiplying both sides by 255^2:
        // sumSquaredDifference < maxMeanSquaredDifference * numPixels * 255^2
        long threshold = (long) (maxMeanSquaredDifference * needleWidth * needleHeight * 255 * 255);

        return find(haystackWidth, haystack.getHeight(), needleWidth, needleHeight, (needleX, needleY) -> {
            long sumSquaredDifference = 0;

            for (int y = 0; y < needleHeight; y++) {
                for (int x = 0; x < needleWidth; x++) {
                    int haystackLuminance = haystackData[(needleY + y) * haystackWidth + needleX + x] & 0xff;
                    int needleLuminance = needleData[y * needleWidth + x] & 0xff;

                    sumSquaredDifference += Mth.square(haystackLuminance - needleLuminance);

                    if (sumSquaredDifference >= threshold) {
                        return false;
                    }
                }
            }

            return true;
        });
    }

    /// Computes the mean squared difference between two equally sized color images, as a fraction
    /// in {@code [0, 1]}: {@code 0} means the images are identical, {@code 1} means every channel
    /// - red, green, blue and alpha - differs by the maximum amount. Useful for reporting how far
    ///   apart two screenshots are.
    ///
    /// @param left  The first image
    /// @param right The second image; must have the same dimensions as the first
    /// @return The mean squared difference as a fraction
    /// @throws IllegalArgumentException if the images have different dimensions
    public static double meanSquaredDifference(NativeImage left, NativeImage right) {
        requireSameSize(left, right);
        int[] leftData = left.getPixels();
        int[] rightData = right.getPixels();

        long sumSquaredDifference = 0;

        for (int i = 0; i < leftData.length; i++) {
            int leftColor = leftData[i];
            int rightColor = rightData[i];

            sumSquaredDifference += Mth.square(ARGB.red(leftColor) - ARGB.red(rightColor))
                    + Mth.square(ARGB.green(leftColor) - ARGB.green(rightColor))
                    + Mth.square(ARGB.blue(leftColor) - ARGB.blue(rightColor))
                    + Mth.square(ARGB.alpha(leftColor) - ARGB.alpha(rightColor));
        }

        return (double) sumSquaredDifference / ((long) leftData.length * 4 * 255 * 255);
    }

    /// Computes the mean squared difference between two equally sized images, as a fraction in
    /// {@code [0, 1]}, comparing luminance instead of color. See {@link #luminance(NativeImage)}
    /// for the conversion; luminance is alpha-premultiplied, so transparency is compared too.
    ///
    /// @param left  The first image
    /// @param right The second image; must have the same dimensions as the first
    /// @return The mean squared difference as a fraction
    /// @throws IllegalArgumentException if the images have different dimensions
    public static double meanSquaredDifferenceGrayscale(NativeImage left, NativeImage right) {
        requireSameSize(left, right);
        byte[] leftData = luminance(left);
        byte[] rightData = luminance(right);

        long sumSquaredDifference = 0;

        for (int i = 0; i < leftData.length; i++) {
            sumSquaredDifference += Mth.square((leftData[i] & 0xff) - (rightData[i] & 0xff));
        }

        return (double) sumSquaredDifference / ((long) leftData.length * 255 * 255);
    }

    private static void requireSameSize(NativeImage left, NativeImage right) {
        if (left.getWidth() != right.getWidth() || left.getHeight() != right.getHeight()) {
            throw new IllegalArgumentException("Cannot compare images of different sizes: %dx%d vs %dx%d"
                    .formatted(left.getWidth(), left.getHeight(), right.getWidth(), right.getHeight()));
        }
    }

    /// Sliding-window search: checks every position where the needle fits into the haystack,
    /// row by row, and returns the first position where the predicate matches.
    private static @Nullable Vector2i find(int haystackWidth, int haystackHeight, int needleWidth, int needleHeight, PositionPredicate predicate) {
        if (needleWidth > haystackWidth || needleHeight > haystackHeight) {
            return null;
        }

        return IntStream.rangeClosed(0, haystackHeight - needleHeight)
                .parallel()
                .mapToObj(needleY -> {
                    int maxNeedleX = haystackWidth - needleWidth;

                    for (int needleX = 0; needleX <= maxNeedleX; needleX++) {
                        if (predicate.isAt(needleX, needleY)) {
                            return new Vector2i(needleX, needleY);
                        }
                    }

                    return null;
                })
                .filter(Objects::nonNull)
                // findFirst instead of Fabric's findAny, so repeated runs report the same match
                .findFirst()
                .orElse(null);
    }

    @FunctionalInterface
    private interface PositionPredicate {
        boolean isAt(int needleX, int needleY);
    }
}
