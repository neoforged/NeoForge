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

    /// Default chaining not supported. Use [#wrappedAnd] instead
    @Deprecated
    @Override
    public Predicate<T> and(Predicate<? super T> other) {
        throw new UnsupportedOperationException("Unsupported predicate chaining. Use #wrappedAnd");
    }

    public Predicate<T> wrappedAnd(Predicate<PermissionSetSupplier> other) {
        return new NeoPermissionProviderCheck<>(this.check().and(other));
    }

    @Override
    public Predicate<T> negate() {
        return new NeoPermissionProviderCheck<>(this.check.negate());
    }

    /// Default chaining not supported. Use [#wrappedOr] instead
    @Deprecated
    @Override
    public Predicate<T> or(Predicate<? super T> other) {
        throw new UnsupportedOperationException("Unsupported predicate chaining. Use #wrappedOr");
    }

    public Predicate<T> wrappedOr(Predicate<PermissionSetSupplier> other) {
        return new NeoPermissionProviderCheck<>(this.check().or(other));
    }

    @SuppressWarnings("unchecked")
    public <S extends PermissionSetSupplier> NeoPermissionProviderCheck<S> cast() {
        return (NeoPermissionProviderCheck<S>) this;
    }
}
