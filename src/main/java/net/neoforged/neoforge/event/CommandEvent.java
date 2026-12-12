/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.event;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseBox;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/// CommandEvent is fired after a command is parsed, but before it is executed.
/// This event is fired during the invocation of [Commands#performCommand(CommandSourceStack, ParseBox.Result, String)].
///
/// This event is [cancellable][ICancellableEvent].
/// If the event is canceled, the command will not be executed.
///
/// This event is fired on the [main game event bus][NeoForge#EVENT_BUS],
/// only on the [logical server][LogicalSide#SERVER].
public class CommandEvent extends Event implements ICancellableEvent {
    private final CommandSourceStack source;
    private ParseBox.Result parse;
    @Nullable
    private Throwable exception;

    public CommandEvent(CommandSourceStack source, ParseBox.Result parse) {
        this.source = source;
        this.parse = parse;
    }

    /// {@return the command source stack executing the command}
    public CommandSourceStack getSource() {
        return this.source;
    }

    /// {@return the parsed command results}
    public ParseBox.Result getParseResults() {
        return this.parse;
    }

    public void setParseResults(ParseBox.Result parse) {
        this.parse = parse;
    }

    /// {@return an exception to be thrown when performing the command, starts null}
    @Nullable
    public Throwable getException() {
        return this.exception;
    }

    public void setException(@Nullable Throwable exception) {
        this.exception = exception;
    }
}
