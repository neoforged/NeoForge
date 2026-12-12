/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.server.permission.handler;

import java.util.function.Predicate;
import net.minecraft.server.permissions.PermissionSetSupplier;

public record NeoPermissionProviderCheck<T extends PermissionSetSupplier>(Predicate<PermissionSetSupplier> check) implements Predicate<T> {
    @Override
    public boolean test(T t) {
        return this.check.test(t);
    }

    @Override
    public Predicate<T> negate() {
        return new NeoPermissionProviderCheck<>(this.check.negate());
    }

    @SuppressWarnings("unchecked")
    public <S extends PermissionSetSupplier> NeoPermissionProviderCheck<S> cast() {
        return (NeoPermissionProviderCheck<S>) this;
    }
}
