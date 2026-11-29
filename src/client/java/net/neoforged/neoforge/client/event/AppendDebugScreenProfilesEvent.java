/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.client.event;

import com.google.common.collect.Sets;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/// Event fired during [DebugScreenEntryList] initialization to allow appending modded debug entries
/// to [DebugScreenProfile]s.
///
/// This event is fired on the mod-specific event bus, only on the [logical client][LogicalSide#CLIENT].
public final class AppendDebugScreenProfilesEvent extends Event implements IModBusEvent {
    private final Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> defaultProfile;
    private final Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> performanceProfile;

    @ApiStatus.Internal
    public AppendDebugScreenProfilesEvent(Map<DebugScreenProfile, Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus>> profiles) {
        // These are immutable in vanilla, we make them mutable to allow custom entry inclusion
        this.defaultProfile = new HashMap<>(profiles.get(DebugScreenProfile.DEFAULT));
        this.performanceProfile = new HashMap<>(profiles.get(DebugScreenProfile.PERFORMANCE));
    }

    /// Includes the given entry into the given profile.
    ///
    /// @param id            Registration ID for this entry.
    /// @param profile       Debug profile this entry will be included with.
    /// @param profileStatus Status this entry will be set to when the profile is enabled.
    public void includeInProfile(ResourceKey<DebugScreenEntry> id, DebugScreenProfile profile, DebugScreenEntryStatus profileStatus) {
        if (getProfileMap(profile).putIfAbsent(id, profileStatus) != null) {
            throw new IllegalStateException("Duplicate DebugScreenEntry " + profile.getSerializedName() + "-profile inclusion: " + id);
        }
    }

    /// {@return whether the given entry is included in the given profile}
    public boolean isIncludedInProfile(ResourceKey<DebugScreenEntry> id, DebugScreenProfile profile) {
        return getProfileMap(profile).containsKey(id);
    }

    private Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> getProfileMap(DebugScreenProfile profile) {
        return switch (profile) {
            case DEFAULT -> defaultProfile;
            case PERFORMANCE -> performanceProfile;
        };
    }

    @ApiStatus.Internal
    public Map<DebugScreenProfile, Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus>> validateProfiles() {
        // we delegate validation to its own method to allow people to call 'includeInProfile' before 'register'
        var defaultError = validateProfile(DebugScreenProfile.DEFAULT);
        var performanceError = validateProfile(DebugScreenProfile.PERFORMANCE);

        // we delay throwing the error to allow both profiles to be validated in the same run
        // we should still validate 'performance' if 'default' is invalid
        if (defaultError != null && performanceError != null) {
            var error = new IllegalStateException("Fatal errors occurred while validating DebugScreenProfiles");
            error.addSuppressed(defaultError);
            error.addSuppressed(performanceError);
            throw error;
        } else if (defaultError != null) {
            throw defaultError;
        } else if (performanceError != null) {
            throw performanceError;
        }

        return Map.of(
                // use 'Map.copyOf' to make our now mutable maps immutable again
                DebugScreenProfile.DEFAULT, Map.copyOf(defaultProfile),
                DebugScreenProfile.PERFORMANCE, Map.copyOf(performanceProfile));
    }

    @Nullable
    private IllegalStateException validateProfile(DebugScreenProfile profile) {
        var profileMap = getProfileMap(profile);
        var invalidIds = Sets.difference(profileMap.keySet(), BuiltInClientRegistries.DEBUG_SCREEN_ENTRY.registryKeySet());

        if (!invalidIds.isEmpty()) {
            Logger logger = LogUtils.getLogger();

            logger.error("Found {} unregistered debug entries in profile: {}", invalidIds.size(), profile.getSerializedName());
            logger.error("Unregistered debug entries: {}", invalidIds.stream().map(ResourceKey::identifier).map(Identifier::toString).collect(Collectors.joining(",", "[", "]")));

            // throw in dev to ensure people are correctly registering their entries when including them in profiles
            if (!FMLEnvironment.isProduction()) {
                return new IllegalStateException("Fatal error occurred while validating DebugScreenProfile: " + profile.getSerializedName());
            }
        }

        return null;
    }
}
