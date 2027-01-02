/*
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package net.neoforged.neoforge.debug.chat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.filters.VanillaConnectionNetworkFilter;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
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

            Commands commands = event.getExecutionContext().getServer().getCommands();
            // test: when the /attribute command is used with no arguments, automatically give effect
            if (nodes.size() == 1 && nodes.getFirst().getNode() == dispatcher.getRoot().getChild("attribute") && event.getExecutionContext().isPlayer()) {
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

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests that equal command nodes with different redirects are not mixed up when commands are sent to a client")
    static void equalCommandNodesKeepTheirRedirects(final ExtendedGameTestHelper helper) {
        ServerPlayer player = helper.makeOpMockPlayer(LevelBasedPermissionSet.OWNER);
        ClientboundCommandsPacket packet = helper.getLevel().getServer().getCommands().suggestionBox().toPacket(player);
        assertEqualNodesKeepTheirRedirects(helper, packet, "NeoForge client");

        // Clients without NeoForge receive a filtered copy of the command tree
        EmbeddedChannel channel = new EmbeddedChannel(new VanillaConnectionNetworkFilter(ConnectionType.OTHER));
        channel.writeOutbound(packet);
        ClientboundCommandsPacket filteredPacket = channel.readOutbound();
        channel.finishAndReleaseAll();
        assertEqualNodesKeepTheirRedirects(helper, filteredPacket, "vanilla client");

        helper.succeed();
    }

    private static void assertEqualNodesKeepTheirRedirects(ExtendedGameTestHelper helper, ClientboundCommandsPacket packet, String client) {
        // These two nodes are equal, as CommandNode#equals ignores redirects
        CommandDispatcher<SuggestionContext> dispatcher = new CommandDispatcher<>(packet.getRoot(SuggestionBox.COMMAND_NODE_BUILDER));
        CommandNode<SuggestionContext> forceload = dispatcher.findNode(List.of("forceload", "remove", "all"));
        CommandNode<SuggestionContext> execute = dispatcher.findNode(List.of("execute", "if", "blocks", "start", "end", "destination", "all"));
        helper.assertTrue(forceload.getRedirect() == null, "/forceload remove all must not redirect on a " + client);
        helper.assertTrue(execute.getRedirect() == dispatcher.getRoot().getChild("execute"), "/execute if blocks ... all must redirect to /execute on a " + client);
    }
}
