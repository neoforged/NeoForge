/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.loading;

import com.mojang.text2speech.Narrator;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.NativeModuleLister;
import net.minecraft.world.level.DataPackConfig;
import net.neoforged.fml.Logging;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingException;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.ModWorkManager;
import net.neoforged.fml.i18n.FMLTranslations;
import net.neoforged.fml.loading.EarlyLoadingScreenController;
import net.neoforged.fml.startup.FatalErrorReporting;
import net.neoforged.neoforge.client.config.NeoForgeClientConfig;
import net.neoforged.neoforge.client.gui.LoadingErrorScreen;
import net.neoforged.neoforge.client.network.registration.ClientNetworkRegistry;
import net.neoforged.neoforge.client.registries.ClientRegistryManager;
import net.neoforged.neoforge.common.VersionChecker;
import net.neoforged.neoforge.internal.CommonModLoader;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import net.neoforged.neoforge.server.LanguageHook;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

@ApiStatus.Internal
public class ClientModLoader extends CommonModLoader {
    private static final Logger LOGGER = LogManager.getLogger();
    @Nullable
    private static EarlyLoadingScreenController earlyLoadingScreen;

    public static void begin() {
        // force log4j to shutdown logging in a shutdown hook. This is because we disable default shutdown hook so the server properly logs it's shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(LogManager::shutdown));
        earlyLoadingScreen = EarlyLoadingScreenController.current();
        if (earlyLoadingScreen != null) {
            earlyLoadingScreen.updateProgress("Loading mods");
        }
        LanguageHook.loadBuiltinLanguages();

        Runnable periodicTick = earlyLoadingScreen != null ? earlyLoadingScreen::periodicTick : () -> {};
        beginClient(periodicTick, false);
    }

    static void beginClient(Runnable periodicTask, boolean datagen) {
        begin(periodicTask, ClientRegistryManager.INSTANCE, datagen);
    }

    public static void setupModResourcePacks(PackRepository repository) {
        ResourcePackLoader.populatePackRepository(repository, PackType.CLIENT_RESOURCES, false);
        DataPackConfig.DEFAULT.addModPacks(ResourcePackLoader.getPackNames(PackType.SERVER_DATA));
    }

    public static void finish() {
        Runnable periodicTick = earlyLoadingScreen != null ? earlyLoadingScreen::periodicTick : () -> {};
        try {
            load(periodicTick);
            ModLoader.runInitTask("Client network registry lock", ModWorkManager.syncExecutor(), periodicTick, ClientNetworkRegistry::setup);
        } catch (ModLoadingException e) {
            Minecraft minecraft = Minecraft.getInstance();
            File gameDir = minecraft.gameDirectory;
            CrashReport report = CrashReport.forThrowable(e, "stage");
            CrashReportCategory category = report.addCategory("Finish mod loading");
            NativeModuleLister.addCrashSection(category);
            minecraft.fillReport(report);
            Minecraft.saveReport(gameDir, report);
            if (minecraft.options.onboardAccessibility && minecraft.getNarrator().isActive()) {
                try {
                    // The fatal dialog is displayed by FML and does not run Minecraft screen narration.
                    Narrator.getNarrator().say(FMLTranslations.parseMessage("fml.fatalerror.onboarding.narration"), true,
                            minecraft.options.getFinalSoundSourceVolume(SoundSource.VOICE));
                } catch (RuntimeException | LinkageError narrationError) {
                    LOGGER.warn("Could not narrate the fatal mod loading error", narrationError);
                }
            }
            reportFatalError(e, gameDir.toPath(), report);
        }
        if (earlyLoadingScreen != null) {
            earlyLoadingScreen.close();
        }
    }

    public static VersionChecker.@Nullable Status checkForUpdates() {
        boolean anyOutdated = ModList.get().getMods().stream()
                .map(VersionChecker::getResult)
                .filter(Objects::nonNull)
                .map(VersionChecker.CheckResult::status)
                .anyMatch(status -> status == VersionChecker.Status.OUTDATED || status == VersionChecker.Status.BETA_OUTDATED);
        return anyOutdated ? VersionChecker.Status.OUTDATED : null;
    }

    public static void addLoadingWarningScreen(List<Function<Runnable, Screen>> screens) {
        List<ModLoadingIssue> warnings = ModLoader.getLoadingIssues();
        if (!warnings.isEmpty()) {
            // Always log these warnings.
            // If the warning screen is shown then it provides a link to latest.log, and they should be found there.
            LOGGER.warn(Logging.LOADING, "Mods loaded with {} warning(s)", warnings.size());
            for (var warning : warnings) {
                LOGGER.warn(Logging.LOADING, FMLTranslations.translateIssueEnglish(warning));
            }

            if (NeoForgeClientConfig.INSTANCE.showLoadWarnings.get()) {
                screens.add(next -> new LoadingErrorScreen(warnings, null, next));
            }
        }
    }

    public static void reportFatalError(Throwable error, Path gameDir, CrashReport report) {
        Path logFile = gameDir.resolve("logs", "latest.log");
        FatalErrorReporting.reportFatalError(error, gameDir, logFile, report.getSaveFile());
    }
}
