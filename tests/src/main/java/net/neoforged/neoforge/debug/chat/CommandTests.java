/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.chat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import java.util.List;
import java.util.Objects;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;

@ForEachTest(groups = "chat.command")
public class CommandTests {
    @GameTest
    @EmptyTemplate
    @TestHolder(description = { "Tests if the command event works", "Redirects /attribute with no arguments to effect" })
    static void commandEvent(final DynamicTest test) {
        test.eventListeners().forge().addListener((final CommandEvent event) -> {
            ParseResults<ParseContext> parseResults = event.getParseResults().getParseResults();
            CommandContextBuilder<ParseContext> context = parseResults.getContext();
            CommandDispatcher<ParseContext> dispatcher = context.getDispatcher();
            List<ParsedCommandNode<ParseContext>> nodes = context.getNodes();

            Commands commands = Objects.requireNonNull(ServerLifecycleHooks.getCurrentServer()).getServerResources().managers().getCommands();
            // test: when the /attribute command is used with no arguments, automatically give effect
            if (nodes.size() == 1 && nodes.getFirst().getNode() == dispatcher.getRoot().getChild("attribute")) {
                event.setParseResults(commands.parseBox().parse("effect give @s minecraft:blindness 10 2", context.getSource()));
                test.pass();
            }
        });

        test.onGameTest(helper -> {
            final ServerPlayer player = helper.makeOpMockPlayer(LevelBasedPermissionSet.GAMEMASTER);
            helper.startSequence()
                    .thenExecute(() -> helper.getLevel().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "/attribute"))
                    .thenExecuteAfter(5, () -> helper.assertLivingEntityHasMobEffect(player, MobEffects.BLINDNESS, 2))
                    .thenSucceed();
        });
    }
}
