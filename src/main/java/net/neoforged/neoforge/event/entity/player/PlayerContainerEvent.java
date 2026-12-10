/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.event.entity.player;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

public class PlayerContainerEvent extends PlayerEvent {
    private final AbstractContainerMenu container;

    public PlayerContainerEvent(ServerPlayer player, AbstractContainerMenu container) {
        super(player);
        this.container = container;
    }

    public static class Open extends PlayerContainerEvent {
        public Open(ServerPlayer player, AbstractContainerMenu container) {
            super(player, container);
        }
    }

    public static class Close extends PlayerContainerEvent {
        public Close(ServerPlayer player, AbstractContainerMenu container) {
            super(player, container);
        }
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) this.entity;
    }

    public AbstractContainerMenu getContainer() {
        return container;
    }
}
