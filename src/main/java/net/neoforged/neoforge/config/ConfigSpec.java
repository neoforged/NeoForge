/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.Nullable;

/// A configuration specification, responsible for interpreting raw [CommentedConfig]s.
///
/// Most mods should use [ModConfigSpec].
public interface ConfigSpec {
    /// {@return if this spec is empty} Registering an empty spec will cause an warning to be issued.
    boolean isEmpty();

    // TODO: validate vs correct

    /// Validate a given config based on this spec. Invalid configs should be rejected by this method by throwing an
    /// appropriate exception, such as [IllegalArgumentException].
    ///
    /// @param config the config to validate
    /// @throws RuntimeException if this config is invalid
    void validateSpec(ModConfig config);

    /// {@return if the given config is correct based on this spec}
    boolean isCorrect(UnmodifiableCommentedConfig config);

    void correct(CommentedConfig config);

    /**
     * Updates the spec's data to a config.
     * This is called on loading and on reloading.
     * The config is guaranteed to be valid according to {@link #isCorrect}.
     */
    void acceptConfig(@Nullable ILoadedConfig config);

    sealed interface ILoadedConfig permits LoadedConfig {
        /**
         * Accesses the current config.
         *
         * <p>The config locks internally, and is therefore safe to
         * read/write across multiple threads without additional synchronization.
         */
        CommentedConfig config();

        /**
         * Saves the current value of the {@link #config} and dispatches a config reloading event.
         */
        void save();
    }
}
