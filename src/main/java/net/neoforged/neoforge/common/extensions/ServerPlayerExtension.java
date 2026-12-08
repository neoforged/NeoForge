/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.common.extensions;

import net.minecraft.network.chat.Component;

public interface ServerPlayerExtension {
    Component getTabListHeader();

    Component getTabListFooter();

    /// Set the tab list header while preserving the footer.
    ///
    /// @param header the new header, or [Component#empty()] to clear
    default void setTabListHeader(Component header) {
        setTabListHeaderFooter(header, getTabListFooter());
    }

    /// Set the tab list footer while preserving the header.
    ///
    /// @param footer the new footer, or [Component#empty()] to clear
    default void setTabListFooter(Component footer) {
        setTabListHeaderFooter(getTabListHeader(), footer);
    }

    void setTabListHeaderFooter(final Component header, final Component footer);
}
