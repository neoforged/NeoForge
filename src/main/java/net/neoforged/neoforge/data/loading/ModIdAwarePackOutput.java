/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.data.loading;

import java.nio.file.Path;
import net.minecraft.data.PackOutput;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class ModIdAwarePackOutput extends PackOutput {
    private final String modId;

    public ModIdAwarePackOutput(Path outputFolder, String modId) {
        super(outputFolder);
        this.modId = modId;
    }

    @Override
    public String getModId() {
        return modId;
    }

    @Override
    public PackOutput withModId(String modId) {
        if (modId.equals(this.modId)) {
            return this;
        }
        return super.withModId(modId);
    }
}
