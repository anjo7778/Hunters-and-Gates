package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.StoryJournal;
import com.huntersandgates.story.StoryNetwork;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual production registrars and private native transport; no replacement command tree. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryCommandRoutesGameTests {
    private StoryCommandRoutesGameTests() {}

    @GameTest(template = "formation_arena", timeoutTicks = 60)
    public static void campaignAndPublicStoryCommandsCoexistInEitherRegistrationOrder(GameTestHelper helper)
            throws CommandSyntaxException {
        for (boolean campaignFirst : new boolean[] {false, true}) {
            var dispatcher = new CommandDispatcher<CommandSourceStack>();
            var event = new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL,
                    CommandBuildContext.simple(helper.getLevel().registryAccess(), FeatureFlags.DEFAULT_FLAGS));
            if (campaignFirst) {
                com.huntersandgates.story.StoryCommands.register(event);
                com.huntersandgates.command.StoryCommands.register(event);
            } else {
                com.huntersandgates.command.StoryCommands.register(event);
                com.huntersandgates.story.StoryCommands.register(event);
            }
            String order = campaignFirst ? "campaign first" : "public incidents first";
            var root = dispatcher.getRoot().getChild("hunterstory");
            helper.assertTrue(root != null, "Shared story root must exist: " + order);
            var campaign = root.getChild("campaign");
            helper.assertTrue(campaign != null && campaign.getCommand() != null,
                    "Dedicated campaign route must open its journal: " + order);
            for (var action : StoryNetwork.Action.values()) {
                if (action == StoryNetwork.Action.READ) continue;
                var node = campaign.getChild(action.name().toLowerCase(java.util.Locale.ROOT));
                helper.assertTrue(node != null && node.getCommand() != null,
                        "Campaign action remains below its own route: " + action + " / " + order);
            }
            helper.assertTrue(root.getChild("leave") != null && root.getChild("leave").getCommand() != null
                            && campaign.getChild("leave") != null && campaign.getChild("leave").getCommand() != null,
                    "Direct and nested expedition escapes remain available: " + order);
            helper.assertTrue(root.getChild("track") == null && root.getChild("continue_temple") == null,
                    "New journal actions must not occupy public incident action names: " + order);

            try (var fixture = TestHunters.unawakened(helper)) {
                var player = fixture.player;
                var source = player.createCommandSourceStack();
                var before = StoryJournal.read(player).orElseThrow();
                double level = fixture.state().Level, xp = fixture.state().Xp, mana = fixture.state().Mana;
                fixture.drainOutboundPackets();
                if (ModList.get().isLoaded("hunter_society")) {
                    for (String child : List.of("list", "journal", "city", "field", "case", "accept", "abandon"))
                        helper.assertTrue(root.getChild(child) != null,
                                "Existing public incident command is retained: " + child + " / " + order);
                    var accept = root.getChild("accept");
                    helper.assertTrue(accept.getCommand() == null && accept.getChild("incident") != null
                                    && accept.getChild("incident").getChild("episode") != null,
                            "Public accept retains its required incident and episode arguments: " + order);
                    helper.assertTrue(dispatcher.execute("hunterstory", source) == 1,
                            "Bare story root still executes public incident offers: " + order);
                    var publicPackets = fixture.drainOutboundPackets();
                    helper.assertTrue(replies(publicPackets).isEmpty()
                                    && publicPackets.stream().anyMatch(packet -> packet instanceof ClientboundSystemChatPacket chat
                                    && chat.content().getString().equals("Optional Hunter stories | public incident objectives")),
                            "Bare root must retain the actual public response, not open the campaign: " + order);
                } else {
                    helper.assertTrue(root.getCommand() == null && root.getChild("accept") == null,
                            "An absent optional public owner must not be imitated by campaign commands: " + order);
                }
                helper.assertTrue(dispatcher.execute("hunterstory campaign", source) == 1,
                        "Dedicated campaign command succeeds: " + order);
                var privateReplies = replies(fixture.drainOutboundPackets());
                helper.assertTrue(privateReplies.size() == 1 && privateReplies.getFirst().accepted()
                                && privateReplies.getFirst().requestId() == 0 && privateReplies.getFirst().view().healthy(),
                        "Actual private transport receives one healthy campaign projection: " + order);
                var after = StoryJournal.read(player).orElseThrow();
                helper.assertTrue(!before.started() && !after.started() && !NativeHunterAccess.isAwakened(player)
                                && !NativeHunterAccess.isSystemPlayer(player) && fixture.state().Level == level
                                && fixture.state().Xp == xp && fixture.state().Mana == mana,
                        "Opening either journal does not start a campaign or grant native progression: " + order);
            }
        }
        helper.succeed();
    }

    private static List<StoryNetwork.Reply> replies(List<Packet<?>> packets) {
        return packets.stream().filter(packet -> packet instanceof ClientboundCustomPayloadPacket payload
                        && payload.payload() instanceof StoryNetwork.Reply)
                .map(packet -> (StoryNetwork.Reply) ((ClientboundCustomPayloadPacket) packet).payload()).toList();
    }
}
