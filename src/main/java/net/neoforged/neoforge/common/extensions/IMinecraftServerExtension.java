/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import com.mojang.authlib.GameProfile;
import java.util.Optional;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.SessionData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CustomClickActionEvent;
import org.jspecify.annotations.Nullable;

/// Extension interface for [MinecraftServer].
public interface IMinecraftServerExtension {
    /// {@return the session attachments of this server}
    ///
    /// Available as soon as the server is constructed.
    ///
    /// @see SessionData
    SessionData getSessionData();

    @SuppressWarnings({ "deprecation", "OptionalUsedAsFieldOrParameterType" })
    default void handleCustomClickAction(Identifier id, Optional<Tag> payload, @Nullable ServerPlayer player, GameProfile profile) {
        if (!NeoForge.EVENT_BUS.post(new CustomClickActionEvent(player, profile, id, payload.orElse(null))).isCanceled()) {
            self().handleCustomClickAction(id, payload);
        }
    }

    private MinecraftServer self() {
        return (MinecraftServer) this;
    }
}
