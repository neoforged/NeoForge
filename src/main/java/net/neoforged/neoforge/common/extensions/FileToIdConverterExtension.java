/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public interface FileToIdConverterExtension {
    /// List all resources under the given namespace which match this converter
    ///
    /// @param manager   The resource manager to collect the resources from
    /// @param namespace The namespace to search under
    /// @return All resources from the given namespace which match this converter
    default Map<Identifier, Resource> listMatchingResourcesFromNamespace(ResourceManager manager, String namespace) {
        return manager.listResources(self().prefix(), path -> path.getNamespace().equals(namespace) && self().extensionMatches(path));
    }

    /// List all resource stacks under the given namespace which match this converter
    ///
    /// @param manager   The resource manager to collect the resources from
    /// @param namespace The namespace to search under
    /// @return All resource stacks from the given namespace which match this converter
    default Map<Identifier, List<Resource>> listMatchingResourceStacksFromNamespace(ResourceManager manager, String namespace) {
        return manager.listResourceStacks(self().prefix(), path -> path.getNamespace().equals(namespace) && self().extensionMatches(path));
    }

    private FileToIdConverter self() {
        return (FileToIdConverter) this;
    }
}
