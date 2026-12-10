/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.extensions;

import java.util.function.Function;
import net.minecraft.client.gui.components.Button;

public interface ButtonBuilderExtension<B extends Button.Builder<B>> {
    /// Overload for building custom [Button]s with subclasses of this builder
    default Button build(Function<? super B, Button> builder) {
        return builder.apply(self());
    }

    private B self() {
        return (B) this;
    }
}
