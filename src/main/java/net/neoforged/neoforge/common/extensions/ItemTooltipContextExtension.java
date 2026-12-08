/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public interface ItemTooltipContextExtension {
    /// {@return the level, if available}
    @Nullable
    default Level level() {
        return null;
    }

    /// {@return the player for whom tooltips are being generated, if known}
    @Nullable
    default Player player() {
        return null;
    }
}
