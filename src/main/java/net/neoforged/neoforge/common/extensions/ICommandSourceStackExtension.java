/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import com.mojang.authlib.GameProfile;
import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.server.permission.handler.IPermissionSetSupplierExtension;
import org.jspecify.annotations.Nullable;

/**
 * Additional methods for {@link CommandSourceStack} so that commands and arguments can access various things without directly referencing using server specific classes
 */
public interface ICommandSourceStackExtension extends IPermissionSetSupplierExtension {
    private CommandSourceStack self() {
        return (CommandSourceStack) this;
    }

    /**
     * @return the scoreboard
     */
    default Scoreboard getScoreboard() {
        return self().getServer().getScoreboard();
    }

    /**
     * @return the advancement from the id
     */
    @Nullable
    default AdvancementHolder getAdvancement(Identifier id) {
        return self().getServer().getAdvancements().get(id);
    }

    /**
     * @return the level but without being specifically the server side level
     */
    default Level getUnsidedLevel() {
        return self().getLevel();
    }

    /// {@return the game profile of the command source, if available}
    default Optional<GameProfile> getSourceProfile() {
        return self().source.getGameProfile();
    }

    @Override
    default @Nullable ServerPlayer player() {
        return this.self().getPlayer();
    }
}
