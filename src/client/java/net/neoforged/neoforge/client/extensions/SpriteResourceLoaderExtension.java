/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;
import org.jspecify.annotations.Nullable;

public interface SpriteResourceLoaderExtension {
    /// Add support for custom [SpriteContents] implementations
    @Nullable
    SpriteContents loadSprite(Identifier spriteLocation, Resource resource, SpriteContentsConstructor constructor);
}
