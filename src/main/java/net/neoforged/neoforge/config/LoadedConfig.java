/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import java.nio.file.Path;
import net.neoforged.neoforge.event.ModConfigEvent;
import org.jspecify.annotations.Nullable;

record LoadedConfig(CommentedConfig config, @Nullable Path path, ModConfig modConfig)
        implements ConfigSpec.ILoadedConfig {
    @Override
    public void save() {
        if (path != null) {
            ConfigTracker.writeConfig(path, config);
        }
        modConfig.lock.lock();
        try {
            modConfig.container.acceptEvent(new ModConfigEvent.Reloading(modConfig));
        } finally {
            modConfig.lock.unlock();
        }
    }
}
