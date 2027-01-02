/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.testframework.gametest.client.screenshot;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gametest.ClientGameTestHooks;
import net.neoforged.neoforgespi.locating.IModFile;
import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/// Screenshot capture and comparison helpers for client game tests.
///
/// All methods are static and must be called on the game test (server) thread; every client access
/// is hopped to the render thread through {@link ClientGameTestHooks#computeOnClient(java.util.concurrent.Callable)},
/// and the capture itself is asynchronous on the render thread, so these methods block the calling
/// thread until the capture finished. Screenshots are saved to the game's {@code screenshots}
/// directory - the same place vanilla F2 screenshots go. Unless the options include toasts, a
/// capture first waits for the toast HUD to settle, so the pixels never depend on transient toast
/// content and stay comparable between runs. A capture also waits for every chunk visible from
/// the player - the chunks within the current render distance - to be loaded client-side and
/// compiled for rendering, so the captured frame never contains missing or half-built terrain
/// around the player.
///
/// Template images are resolved in this order, first hit wins:
/// 1. Every mod's own resources, read straight from its mod file (a directory in development
///    workspaces, a jar for installed mods). Mod containers do not expose their class loaders
///    through the public API, so resources are read from the mod file location instead, which is
///    equivalent for resource lookup and additionally tells us where to write baselines back to.
/// 2. This class's class loader - in development workspaces the test mod and
///    the test framework usually live on the same classpath.
/// 3. The system class loader.
///
/// Comparisons follow the write-once baseline convention: when the template resource does not
/// exist yet, the current screen is captured and offered as the new baseline. The baseline is
/// written into the first mod whose mod file is a directory on disk (so it lands next to the
/// mod's own resources); failing that, into the test framework's own resources directory, which
/// works in development workspaces where everything shares one classpath. If neither is writable
/// (an installed mod shipped as a jar), the test fails and instructs the user to copy the saved
/// screenshot into the mod's resources.
public final class ClientScreenshot {
    private static final Logger LOGGER = LogUtils.getLogger();

    /// How long to wait for an asynchronous screenshot capture to finish, in game ticks (75 s).
    ///
    /// The capture itself may defer while the toast HUD is busy for up to
    /// {@link #TOAST_QUIET_TIMEOUT_MILLIS} of wall time; the game server ticks at 20 ticks per
    /// second regardless of render fps, so that window is at most 1200 ticks and this outer bound
    /// has to outlast it.
    private static final int CAPTURE_TIMEOUT_TICKS = 1500;

    /// How long the capture waits for the toast HUD to settle before giving up, in wall time.
    ///
    /// Toasts display and queue in wall time, so the window has to outlast the toast residue of a
    /// queued chain: toasts queued by a test that just finished (advancement and recipe unlocks
    /// chain several toasts of several seconds each) can still be displaying when the next test
    /// starts capturing. 60 s covers such a chain; the capture still waits for quiet, it just
    /// waits long enough for residue from neighbouring tests to decay.
    private static final long TOAST_QUIET_TIMEOUT_MILLIS = 60_000L;

    private ClientScreenshot() {}

    /// Captures a screenshot of the client window with the given options and saves it to the game's
    /// {@code screenshots} directory as {@code <name>.png}. An existing file with the same name is
    /// overwritten, which keeps repeated test runs reproducible.
    ///
    /// Must be called on the game test (server) thread.
    ///
    /// @param options The screenshot options
    /// @return The path of the saved screenshot
    /// @throws AssertionError if the screenshot could not be captured or written
    public static Path takeScreenshot(ScreenshotOptions options) {
        Objects.requireNonNull(options, "options");

        try (NativeImage screenshot = captureScreen(options.downscaleFactor(), options.includeToasts())) {
            return saveScreenshot(screenshot, sanitizeFileName(options.name()));
        }
    }

    /// Asserts that the current screenshot matches the template image. The template is resolved
    /// from the mod's resources or the classpath (see the class documentation for the resolution
    /// order); when the tolerance is {@code 0} or less, the images must be pixel-identical,
    /// otherwise they must be within the given mean squared difference tolerance.
    ///
    /// On mismatch, the captured screenshot is additionally saved to the {@code screenshots}
    /// directory as {@code <template-basename>.actual.png} so the difference can be inspected, and
    /// an {@link AssertionError} describing the difference is thrown.
    ///
    /// If the template resource does not exist, the current screen (or region) is captured and
    /// offered as the new baseline - written into the mod's resources directory when one is
    /// writable - and the test passes; see {@link #assertScreenshotContains}.
    ///
    /// Must be called on the game test (server) thread.
    ///
    /// @param options The comparison options
    ///                When a region is set, both the screenshot and the template are cropped to it.
    ///
    /// @throws AssertionError if the template is not fully opaque, the screenshot does not match,
    ///                        or a missing baseline could not be written into the mod's resources
    public static void assertScreenshotEquals(ScreenshotComparisonOptions options) {
        Objects.requireNonNull(options, "options");

        NativeImage template = loadTemplate(options.templateResource());
        if (template == null) {
            onTemplateMissing(options);
            return;
        }

        try (NativeImage templateImage = template;
                NativeImage screenshot = captureScreen(1, options.includeToasts());
                NativeImage target = comparisonTarget(screenshot, options.region());
                NativeImage templateTarget = comparisonTarget(templateImage, options.region())) {

            if (target.getWidth() != templateTarget.getWidth() || target.getHeight() != templateTarget.getHeight()) {
                Path actual = saveScreenshot(screenshot, templateBaseName(options.templateResource()) + ".actual");
                throw new AssertionError(("Screenshot is %dx%d but template '%s' is %dx%d; the captured screenshot was saved to %s for inspection")
                        .formatted(target.getWidth(), target.getHeight(), options.templateResource(),
                                templateImage.getWidth(), templateImage.getHeight(), actual));
            }

            if (findMatch(target, templateTarget, options) == null) {
                double difference = options.grayscale()
                        ? ScreenshotComparison.meanSquaredDifferenceGrayscale(target, templateTarget)
                        : ScreenshotComparison.meanSquaredDifference(target, templateTarget);
                Path actual = saveScreenshot(screenshot, templateBaseName(options.templateResource()) + ".actual");
                throw new AssertionError(("Screenshot does not match template '%s': mean squared difference is %.2f%% (tolerance %.2f%%); the captured screenshot was saved to %s for inspection")
                        .formatted(options.templateResource(), difference * 100, options.tolerance(), actual));
            }
        }
    }

    /// Asserts that the current screenshot contains the template image, searching the whole
    /// screenshot or, when a region is given, only that region. The template is resolved from the
    /// mod's resources or the classpath (see the class documentation for the resolution order).
    ///
    /// If the template resource does not exist, the current screen (or region) is captured and
    /// offered as the new baseline - written into the mod's resources directory when one is
    /// writable - and the position of the region's origin is returned as if the template were
    /// contained there; otherwise an {@link AssertionError} is thrown.
    ///
    /// Must be called on the game test (server) thread.
    ///
    /// @param options The comparison options
    /// @return The position of the template in the screenshot, in window coordinates
    /// @throws AssertionError if the template is not fully opaque, is not contained in the
    ///                        screenshot, or a missing baseline could not be written into the mod's resources
    public static Vector2i assertScreenshotContains(ScreenshotComparisonOptions options) {
        Objects.requireNonNull(options, "options");

        NativeImage template = loadTemplate(options.templateResource());
        if (template == null) {
            onTemplateMissing(options);
            ScreenshotComparisonOptions.Region region = options.region();
            return region == null ? new Vector2i() : new Vector2i(region.x(), region.y());
        }

        try (NativeImage templateImage = template;
                NativeImage screenshot = captureScreen(1, options.includeToasts());
                NativeImage target = comparisonTarget(screenshot, options.region())) {

            Vector2i match = findMatch(target, templateImage, options);
            if (match == null) {
                throw new AssertionError("Screenshot does not contain template '" + options.templateResource() + "'");
            }

            ScreenshotComparisonOptions.Region region = options.region();
            if (region != null) {
                match.add(region.x(), region.y());
            }
            return match;
        }
    }

    /// How long a capture waits for visible chunks to settle, in game ticks. Software rendering
    /// on a loaded CI machine can take tens of seconds to converge chunk loads and section
    /// compiles, which the default ten-second budget does not cover.
    private static final int SETTLE_TIMEOUT_TICKS = 45 * 20;

    /// Waits until every chunk that can be visible from the player - the chunks within the
    /// current render distance - is loaded client-side and finished compiling for rendering,
    /// so a capture never grabs a frame with missing or half-built terrain around the player.
    /// The condition is polled on the render thread and passes immediately when there is no
    /// world yet, leaving the degenerate pre-bootstrap case to the capture itself.

    private static void waitForVisibleChunksLoaded() {
        ClientGameTestHooks.waitFor(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            var player = minecraft.player;
            Level level = minecraft.level;
            if (player == null || level == null) {
                return true;
            }
            int radius = minecraft.options.renderDistance().get();
            ChunkPos playerChunk = ChunkPos.containing(player.getOnPos());
            int centerX = playerChunk.x();
            int centerZ = playerChunk.z();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (level.getChunkSource().getChunk(centerX + dx, centerZ + dz, ChunkStatus.FULL, false) == null) {
                        return false;
                    }
                }
            }
            return minecraft.levelRenderer == null || minecraft.levelRenderer.hasRenderedAllSections();
        }, SETTLE_TIMEOUT_TICKS);
    }

    /// Captures the client window on the render thread and waits for the asynchronous capture to
    /// finish. The returned image is owned by the caller and must be closed.
    ///
    /// Unless toasts are included, the HUD is cleared and the capture defers while the toast HUD
    /// is busy - a toast queued for display or on screen - so the captured pixels never depend on
    /// transient HUD content, including toasts that failed to retire from an earlier test. The
    /// clear, the busy check and the capture happen in the same render-thread task; new toasts are
    /// additionally dropped for a short window around the capture, because the framebuffer
    /// readback happens on a later render frame than that task and a toast fired in between would
    /// otherwise leak into the frame.
    ///
    /// Before the capture task is queued, {@link #waitForVisibleChunksLoaded()} waits for the
    /// chunks visible from the player to be loaded and compiled for rendering, so the frame
    /// cannot miss terrain that is still loading or building around the player.
    ///
    /// @param downscaleFactor The downscale factor passed to the screenshot capture
    /// @param includeToasts   Whether the toast HUD is left alone instead of being cleared
    private static NativeImage captureScreen(int downscaleFactor, boolean includeToasts) {
        waitForVisibleChunksLoaded();
        CompletableFuture<NativeImage> future = new CompletableFuture<>();
        ClientGameTestHooks.computeOnClient(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (!includeToasts) {
                // Drop anything queued or on screen before capturing: a toast stuck on screen
                // (a render path that failed to retire it) would otherwise keep the HUD busy
                // for the whole guard window and fail the capture.
                minecraft.gui.toastManager().clear();
                // Drop toasts added after this task too: the readback happens on a later frame.
                minecraft.gui.toastManager().suppressNewToastsFor(TOAST_SUPPRESSION_WINDOW_MILLIS);
            }
            captureWhenHudQuiet(minecraft, downscaleFactor, includeToasts, future, new long[1]);
            return null;
        });

        try {
            ClientGameTestHooks.waitFor(future::isDone, CAPTURE_TIMEOUT_TICKS);
        } catch (IllegalStateException e) {
            throw new AssertionError("Screenshot capture did not finish within " + CAPTURE_TIMEOUT_TICKS + " ticks", e);
        }

        try {
            return future.join();
        } catch (CompletionException e) {
            throw new AssertionError("Failed to capture screenshot", e.getCause());
        }
    }

    /// How long a capture keeps newly added toasts suppressed, in milliseconds. The readback
    /// finishes within a few frames, so this only has to cover the gap between the capture task
    /// and the readback frame.
    private static final long TOAST_SUPPRESSION_WINDOW_MILLIS = 5_000L;

    /// Captures on the render thread once the toast HUD is quiet, or gives up after
    /// {@link #TOAST_QUIET_TIMEOUT_MILLIS} of wall time with a message pointing at the toast opt-out.
    /// Deferring re-queues the capture for the next render pass instead of blocking the render
    /// thread, so a toast displaying for its full duration does not stall the game.
    private static void captureWhenHudQuiet(Minecraft minecraft, int downscaleFactor, boolean includeToasts,
            CompletableFuture<NativeImage> future, long[] firstBusyAt) {
        if (!includeToasts && minecraft.gui.toastManager().isToastHudBusy()) {
            if (firstBusyAt[0] == 0L) {
                firstBusyAt[0] = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - firstBusyAt[0] >= TOAST_QUIET_TIMEOUT_MILLIS) {
                future.completeExceptionally(new IllegalStateException(
                        ("The toast HUD stayed busy for %d seconds; a test is spamming toasts. "
                                + "Capture with toasts included to screenshot them deliberately.")
                                        .formatted(TOAST_QUIET_TIMEOUT_MILLIS / 1000L)));
                return;
            }
            minecraft.execute(() -> captureWhenHudQuiet(minecraft, downscaleFactor, includeToasts, future, firstBusyAt));
            return;
        }
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), downscaleFactor, future::complete);
    }

    /// Loads the template image, or returns {@code null} when no source provides the resource.
    /// Sources are consulted in this order: every mod's mod file (directory or jar), the test
    /// framework's class loader, and the system class loader. The template must be fully opaque;
    /// transparent pixels are not supported.
    private static @Nullable NativeImage loadTemplate(String templateResource) {
        // 1. Mod resources, read straight from each mod's mod file
        for (ModContainer container : modContainers()) {
            try {
                NativeImage image = readFromModFile(modFilePath(container), templateResource);
                if (image != null) {
                    LOGGER.debug("Loaded screenshot template '{}' from mod '{}'", templateResource, container.getModId());
                    return requireOpaque(image, templateResource);
                }
            } catch (IOException | RuntimeException e) {
                LOGGER.debug("Could not read '{}' from mod '{}'", templateResource, container.getModId(), e);
            }
        }

        // 2. The test framework's class loader (development workspaces: one classpath),
        // 3. the system class loader
        for (ClassLoader loader : new ClassLoader[] { ClientScreenshot.class.getClassLoader(), ClassLoader.getSystemClassLoader() }) {
            if (loader == null) {
                continue;
            }
            try (InputStream stream = loader.getResourceAsStream(templateResource)) {
                if (stream != null) {
                    LOGGER.debug("Loaded screenshot template '{}' from class loader {}", templateResource, loader);
                    // NativeImage.read closes the stream itself
                    return requireOpaque(NativeImage.read(stream), templateResource);
                }
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to read template image '" + templateResource + "'", e);
            }
        }

        return null;
    }

    /// Reads the template resource from a mod's mod file: from the directory itself in development
    /// workspaces, or from the jar entry in installed mods. Returns {@code null} when the mod file
    /// is missing or does not contain the resource.
    private static @Nullable NativeImage readFromModFile(@Nullable Path modFile, String templateResource) throws IOException {
        if (modFile == null) {
            return null;
        }

        if (Files.isDirectory(modFile)) {
            Path resolved = modFile.resolve(templateResource);
            return Files.isRegularFile(resolved) ? NativeImage.read(Files.newInputStream(resolved)) : null;
        }

        if (Files.isRegularFile(modFile)) {
            try (JarFile jar = new JarFile(modFile.toFile())) {
                JarEntry entry = jar.getJarEntry(templateResource);
                // Read the entry fully before the jar is closed again
                return entry == null ? null : NativeImage.read(jar.getInputStream(entry).readAllBytes());
            }
        }

        return null;
    }

    /// All mod containers in load order. Returns an empty list when the mod list is not available,
    /// so callers can fall back to plain classpath lookups.
    private static List<ModContainer> modContainers() {
        try {
            return ModList.get().getSortedMods();
        } catch (RuntimeException e) {
            LOGGER.debug("Mod list unavailable; looking templates up on the classpath only", e);
            return List.of();
        }
    }

    /// The file of a mod's mod file, the location its resources are read from and written back to.
    /// Returns {@code null} when it cannot be determined.
    private static @Nullable Path modFilePath(ModContainer container) {
        try {
            IModFile file = container.getModInfo().getOwningFile().getFile();
            return file.getFilePath();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /// Verifies that a loaded template image is fully opaque, closing it and failing with a
    /// descriptive error when it is not. Transparent templates cannot be compared reliably.
    private static NativeImage requireOpaque(NativeImage image, String templateResource) {
        if (!image.computeTransparency().isOpaque()) {
            image.close();
            throw new AssertionError("Template image '" + templateResource + "' is not fully opaque; transparent pixels are not supported");
        }
        return image;
    }

    /// Crops the screenshot to the comparison region, or copies it when no region is given. The
    /// returned image is owned by the caller and must be closed.
    private static NativeImage comparisonTarget(NativeImage screenshot, ScreenshotComparisonOptions.@Nullable Region region) {
        int x = region == null ? 0 : region.x();
        int y = region == null ? 0 : region.y();
        int width = region == null ? screenshot.getWidth() : region.width();
        int height = region == null ? screenshot.getHeight() : region.height();

        if (x + width > screenshot.getWidth() || y + height > screenshot.getHeight()) {
            throw new AssertionError("Screenshot comparison region " + region + " extends outside the "
                    + screenshot.getWidth() + "x" + screenshot.getHeight() + " screenshot");
        }

        NativeImage target = new NativeImage(width, height, false);
        screenshot.resizeSubRectTo(x, y, width, height, target);
        return target;
    }

    /// Chooses the comparison algorithm for the given options: exact matching for a tolerance of
    /// {@code 0} or less, mean squared difference matching otherwise. The tolerance is converted
    /// from percent to a fraction here.
    private static @Nullable Vector2i findMatch(NativeImage haystack, NativeImage needle, ScreenshotComparisonOptions options) {
        if (options.tolerance() <= 0) {
            return options.grayscale()
                    ? ScreenshotComparison.findExactGrayscale(haystack, needle)
                    : ScreenshotComparison.findExact(haystack, needle);
        }

        double tolerance = options.tolerance() / 100.0;
        return options.grayscale()
                ? ScreenshotComparison.findMeanSquaredDifferenceGrayscale(haystack, needle, tolerance)
                : ScreenshotComparison.findMeanSquaredDifference(haystack, needle, tolerance);
    }

    /// Handles a missing template resource: captures the current screen (or region), saves it as
    /// {@code <template-basename>.actual.png} in the screenshots directory, and tries to write it
    /// as the new baseline into the mod's resources directory. When no writable directory could be
    /// located (an installed mod, for example), the test fails with instructions to copy the saved
    /// screenshot into the mod's resources.
    private static void onTemplateMissing(ScreenshotComparisonOptions options) {
        String templateResource = options.templateResource();

        try (NativeImage screenshot = captureScreen(1, options.includeToasts());
                NativeImage target = comparisonTarget(screenshot, options.region())) {

            Path actual = saveScreenshot(target, templateBaseName(templateResource) + ".actual");
            LOGGER.info("Template resource '{}' does not exist; saved the current {} to '{}'",
                    templateResource, options.region() == null ? "screen" : "region " + options.region(), actual);

            Path resourcesDirectory = findBaselineDirectory();
            if (resourcesDirectory == null) {
                throw new AssertionError(("Template image '%s' does not exist. The current screen was saved to %s; copy it into your mod's resources as '%s' so this test compares against it on subsequent runs.")
                        .formatted(templateResource, actual, templateResource));
            }

            Path baseline = resourcesDirectory.resolve(templateResource);
            try {
                Files.createDirectories(baseline.getParent());
                Files.copy(actual, baseline, StandardCopyOption.REPLACE_EXISTING);
                LOGGER.info("Wrote screenshot baseline to '{}'", baseline);
            } catch (IOException e) {
                throw new AssertionError("Failed to write template baseline to " + baseline, e);
            }
        }
    }

    /// Finds the directory a missing baseline should be written to: the source resources directory
    /// ({@code src/main/resources}) of the first mod whose mod file is a development mod project
    /// directory, so the baseline lands in the mod's committed resources instead of a build output.
    /// Returns {@code null} when no mod looks like a dev project or no baseline can be placed
    /// safely - an installed mod shipped as a jar, for example - and the caller then fails the test
    /// with instructions to copy the saved screenshot by hand.
    private static @Nullable Path findBaselineDirectory() {
        for (ModContainer container : modContainers()) {
            Path modFile = modFilePath(container);
            if (modFile == null || !Files.isDirectory(modFile)) {
                continue;
            }
            Path resources = modFile.resolve("src/main/resources");
            if (Files.isDirectory(resources)) {
                LOGGER.debug("Writing template baseline into mod '{}' resources directory '{}'", container.getModId(), resources);
                return resources;
            }
        }

        return null;
    }

    /// Finds the directory backing the classpath entry of the given class, when that entry is a
    /// directory on the file-system classpath. Returns {@code null} when the entry is a jar, a
    /// remote URL, or cannot be resolved.
    private static @Nullable Path directoryCodeSource(Class<?> marker) {
        ProtectionDomain protectionDomain = marker.getProtectionDomain();
        if (protectionDomain == null) {
            return null;
        }

        CodeSource codeSource = protectionDomain.getCodeSource();
        if (codeSource == null) {
            return null;
        }

        URL location = codeSource.getLocation();
        if (!"file".equals(location.getProtocol())) {
            return null;
        }

        try {
            Path path = Path.of(location.toURI());
            return Files.isDirectory(path) ? path : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    /// Saves the image to the game's {@code screenshots} directory under the given file name,
    /// overwriting an existing file.
    private static Path saveScreenshot(NativeImage image, String fileName) {
        Path directory = screenshotDirectory();
        Path file = directory.resolve(fileName + ".png");

        try {
            Files.createDirectories(directory);
            image.writeToFile(file.toFile());
        } catch (IOException e) {
            throw new AssertionError("Failed to write screenshot file " + file, e);
        }

        return file;
    }

    /// The game's {@code screenshots} directory, the same place vanilla F2 screenshots go.
    private static Path screenshotDirectory() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
    }

    /// Replaces every character outside {@code [A-Za-z0-9_.-]} with an underscore.
    private static String sanitizeFileName(String name) {
        return name.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    /// Extracts the file name without extension from a classpath resource path, e.g.
    /// {@code templates/gui.png} yields {@code gui}.
    private static String templateBaseName(String templateResource) {
        String fileName = templateResource.substring(templateResource.lastIndexOf('/') + 1);
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }
}
