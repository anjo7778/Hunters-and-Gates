package com.huntersandgates.story;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Convenience access to the same private journal as the tablet. No operator completion command. */
public final class StoryCommands {
    private StoryCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        // Public incident stories already own /hunterstory. A distinct child
        // keeps both command trees intact regardless of registration order.
        var campaign = Commands.literal("campaign").executes(c -> open(c.getSource()))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("leave").executes(c -> leave(c.getSource())));
        for (var action : StoryNetwork.Action.values()) {
            if (action == StoryNetwork.Action.READ) continue;
            campaign.then(Commands.literal(action.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(c -> act(c.getSource(), action)));
        }
        event.getDispatcher().register(Commands.literal("hunterstory")
                .requires(source -> source.getEntity() instanceof net.minecraft.server.level.ServerPlayer)
                .then(campaign)
                // Retain the direct escape even when journal state is unreadable.
                .then(Commands.literal("leave").executes(c -> leave(c.getSource()))));
    }
    private static int open(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!player.isAlive() || player.isSpectator()) return 0;
        PacketDistributor.sendToPlayer(player, new StoryNetwork.Reply(0, true, "Private journal", StoryJournal.view(player)));
        return 1;
    }
    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var view = StoryJournal.view(source.getPlayerOrException());
        source.sendSuccess(() -> Component.literal(view.chapter() + ": " + view.objective()), false);
        source.sendSuccess(() -> Component.literal(view.route()), false);
        if (!view.gate().isBlank()) source.sendSuccess(() -> Component.literal(view.gate()), false);
        return view.healthy() ? 1 : 0;
    }
    private static int act(CommandSourceStack source, StoryNetwork.Action action) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var state = StoryJournal.read(player);
        if (state.isEmpty()) { source.sendFailure(Component.literal("Your saved journal could not be read; it has been retained.")); return 0; }
        var reply = StoryJournal.handle(player, new StoryNetwork.Request(0, state.get().revision(), action));
        if (reply.accepted()) source.sendSuccess(() -> Component.literal(reply.message()), false);
        else source.sendFailure(Component.literal(reply.message()));
        return reply.accepted() ? 1 : 0;
    }
    private static int leave(CommandSourceStack source) throws CommandSyntaxException {
        var result = com.huntersandgates.story.quest.CampaignQuestService.act(source.getPlayerOrException(), 0, "LEAVE");
        if (result.ok()) source.sendSuccess(() -> Component.literal(result.message()), false);
        else source.sendFailure(Component.literal(result.message()));
        return result.ok() ? 1 : 0;
    }
}
