/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.server.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;

/**
 * Utility class for various command-related operations.
 * <p>
 * <strong>For modders and NeoForge to both use.</strong>
 */
public final class CommandUtils {
    private CommandUtils() {}

    public static CompletableFuture<Suggestions> suggestRegistries(
            MinecraftServer server,
            final CommandContext<?> ignoredContext,
            final SuggestionsBuilder builder) {
        return SuggestionContext.suggestResource(server.registryAccess().listRegistryKeys().map(ResourceKey::identifier), builder);
    }

    public static MutableComponent makeTranslatableWithFallback(String key, Object... args) {
        String fallback = Language.getInstance().getOrDefault(key);
        return Component.translatableWithFallback(key, fallback, args);
    }

    public static MutableComponent makeTranslatableWithFallback(String key) {
        String fallback = Language.getInstance().getOrDefault(key);
        return Component.translatableWithFallback(key, fallback);
    }
}
