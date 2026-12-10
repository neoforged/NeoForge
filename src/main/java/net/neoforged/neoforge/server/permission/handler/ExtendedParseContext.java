/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.server.permission.handler;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.storage.loot.Validatable;
import org.jspecify.annotations.Nullable;

public record ExtendedParseContext(ParseContext original, Optional<ServerPlayer> player) implements ParseContext {
    @Override
    public HolderGetter.Provider holderGetters() {
        return this.original.holderGetters();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return this.original.enabledFeatures();
    }

    @Override
    public <T extends Validatable> ValidationWrapper<T> getOrCreateValidationWrapper(Holder<T> element, ContextKeySet contextKeySet) throws CommandSyntaxException {
        return this.original.getOrCreateValidationWrapper(element, contextKeySet);
    }

    @Override
    public PermissionSet permissions() {
        return this.original.permissions();
    }

    @Override
    public boolean allowsSelectors() {
        return this.original.allowsSelectors();
    }

    @Override
    public @Nullable ServerPlayer getPlayer() {
        return this.player.orElse(null);
    }
}
