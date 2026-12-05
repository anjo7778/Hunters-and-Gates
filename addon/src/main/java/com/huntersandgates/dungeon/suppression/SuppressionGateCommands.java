package com.huntersandgates.dungeon.suppression;

import com.huntersandgates.HuntersGates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Merges only new branches; original gate commands and native return remain authoritative. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SuppressionGateCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntergates")
                .then(Commands.literal("suppression").requires(SuppressionGateSettings::canEdit)
                        .then(Commands.literal("status").executes(c -> status(c.getSource())))
                        .then(Commands.literal("enable").executes(c -> edit(c.getSource(), true)))
                        .then(Commands.literal("disable").executes(c -> edit(c.getSource(), false))))
                .then(Commands.literal("rules").executes(c -> {
                    var player = c.getSource().getPlayerOrException();
                    var current = SuppressionGateRuntime.occupancy(player);
                    c.getSource().sendSuccess(() -> Component.literal(current == null
                            ? "You are not inside a current Ashglass native room. Inspect an Ashglass Gate with the original Magic Reader before entry."
                            : SuppressionGateRule.DESCRIPTION + (current.malformedRoom() ? " Original room metadata is unavailable; emergency escape remains available." : "")), false);
                    return current == null ? 0 : 1;
                }))
                .then(Commands.literal("escape").executes(c -> {
                    if (SuppressionGateRuntime.escape(c.getSource().getPlayerOrException())) return 1;
                    c.getSource().sendFailure(Component.literal("No authenticated current Ashglass participant can use this escape. Original dungeon return controls are unchanged."));
                    return 0;
                })));
    }
    private static int status(CommandSourceStack source) {
        var state = SuppressionGateSettings.status(source.getServer());
        source.sendSuccess(() -> Component.literal("Suppression Gates revision " + state.revision() + ": " + state.message()
                + " " + SuppressionGateRule.DESCRIPTION), false); return state.healthy() ? 1 : 0;
    }
    private static int edit(CommandSourceStack source, boolean enabled) {
        try { var state = SuppressionGateSettings.change(source, enabled);
            source.sendSuccess(() -> Component.literal(state.message()), false); return state.healthy() ? 1 : 0;
        } catch (IllegalArgumentException | IllegalStateException denied) {
            source.sendFailure(Component.literal(denied.getMessage())); return 0;
        }
    }
    private SuppressionGateCommands() {}
}
