/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.server.permission.handler;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.nodes.PermissionDynamicContext;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.jspecify.annotations.Nullable;

public interface IPermissionSetSupplierExtension {
    default PermissionSetSupplier self() {
        return (PermissionSetSupplier) this;
    }

    @Nullable
    default ServerPlayer getPlayer() {
        return null;
    }

    default <T> T getPermission(PermissionNode<T> node, PermissionDynamicContext<?>... context) {
        return PermissionAPI.getPermission(this.self(), node, context);
    }
}
