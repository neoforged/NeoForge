/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.gametest;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.ApiStatus;

/// The game options client game tests need for deterministic rendering: no tutorial step, no clouds,
/// no anisotropy, no chunk section fade-in, no accessibility onboarding, reduced render distance,
/// no music and no chat. Applied once the client resources are ready, before any world is created.
@ApiStatus.Internal
public final class ClientGameTestOptions {
    private ClientGameTestOptions() {}

    /// Applies the deterministic client game test game options. Must be called on the render thread.
    public static void apply(Minecraft minecraft) {
        minecraft.options.tutorialStep = TutorialSteps.NONE;
        minecraft.options.cloudStatus().set(CloudStatus.OFF);
        minecraft.options.textureFiltering().set(TextureFilteringMethod.NONE);
        minecraft.options.chunkSectionFadeInTime().set(0D);
        minecraft.options.onboardAccessibility = false;
        minecraft.options.renderDistance().set(5);
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
        // Chat content is per-run: silence it so screenshots compare like with like.
        ChatComponent chat = minecraft.gui.hud.getChat();
        chat.clearMessages(true);
        chat.setVisibleMessageFilter(message -> false);
    }
}
