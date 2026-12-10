/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.server.permission.handler;

import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionDynamicContext;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;

/**
 * This is the Heart of the PermissionAPI, it manages {@link PermissionNode}s
 * as well as it handles all permission queries.
 *
 * <p>Note: You do not need to implement a PermissionHandler to query for permissions.</p>
 *
 * @implNote The {@link DefaultPermissionHandler} does forward all permission queries to the PermissionNodes default resolver.
 * @apiNote You can implement your own PermissionHandler using the {@link PermissionGatherEvent.Handler} event.
 */
public interface IPermissionHandler {
    /**
     * {@return an identifier for the PermissionHandler}
     */
    Identifier getIdentifier();

    /**
     * {@return an unmodifiable view of the collection of registered permission nodes}
     */
    Set<PermissionNode<?>> getRegisteredNodes();

    /**
     * <strong>Mods must use {@link PermissionAPI#getPermission(PermissionSetSupplier, PermissionNode, PermissionDynamicContext[])}</strong>
     *
     * <p>Queries a targets's permission for a given node and contexts</p>
     * <p><strong>Warning:</strong> PermissionNodes <strong>must</strong> be registered using the
     * {@link PermissionGatherEvent.Nodes} event before querying.</p>
     *
     * @param target  target for which you want to check permissions
     * @param node    the PermissionNode for which you want to query
     * @param context optional array of PermissionDynamicContext, single entries will be ignored if they weren't
     *                registered to the node
     * @param <T>     type of the queried PermissionNode
     * @return a value of type {@code <T>}, that the combination of Player and PermissionNode map to.
     */
    <T> T getPermission(PermissionSetSupplier target, PermissionNode<T> node, PermissionDynamicContext<?>... context);

    /**
     * See {@link IPermissionHandler#getPermission(PermissionSetSupplier, PermissionNode, PermissionDynamicContext[])}
     *
     * @param player  offline player for which you want to check permissions
     * @param node    the PermissionNode for which you want to query
     * @param context optional array of PermissionDynamicContext, single entries will be ignored if they weren't
     *                registered to the node
     * @param <T>     type of the queried PermissionNode
     * @return a value of type {@code <T>}, that the combination of Player and PermissionNode map to.
     */
    <T> T getOfflinePermission(UUID player, PermissionNode<T> node, PermissionDynamicContext<?>... context);
}
