package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player-facing roadside entry point; every confirmation repeats native owner,
 * proximity, generation, destination, fare and completed-road validation. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class VehicleRecoveryCommands {
    private VehicleRecoveryCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntertransport").requires(source -> source.getEntity() instanceof ServerPlayer)
                .then(Commands.literal("recover").executes(VehicleRecoveryCommands::nearby)
                        .then(Commands.literal("vehicle").then(Commands.argument("vehicle", UuidArgument.uuid()).executes(VehicleRecoveryCommands::quotes)))
                        .then(Commands.literal("confirm").then(Commands.argument("vehicle", UuidArgument.uuid())
                                .then(Commands.argument("destination", StringArgumentType.string())
                                        .then(Commands.argument("fare", LongArgumentType.longArg(1, TransportState.MAX_MONEY)).executes(VehicleRecoveryCommands::confirm)))))
                        .then(Commands.literal("status").executes(VehicleRecoveryCommands::status))));
    }
    private static int nearby(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = context.getSource().getPlayerOrException(); var vehicles = VehicleRecoveryService.nearby(player);
        if (vehicles.isEmpty()) {
            send(player, Component.literal("No managed idle vehicle is loaded within sixteen blocks. Stop beside your car and let every passenger leave."));
            send(player, button("[Recovery status]", "/huntertransport recover status")); return 0;
        }
        send(player, Component.literal("Roadside recovery — choose the stopped vehicle to see its authorized destinations and exact fare."));
        for (var vehicle : vehicles) send(player, button("[" + vehicle.model() + " · " + vehicle.id().toString().substring(0, 8) + "]",
                "/huntertransport recover vehicle " + vehicle.id()));
        return vehicles.size();
    }
    private static int quotes(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = context.getSource().getPlayerOrException(); UUID id = UuidArgument.getUuid(context, "vehicle");
        int offered = 0; String reason = "No completed authorized garage is within roadside service range.";
        for (var destination : VehicleRecoveryService.destinations(player, id)) {
            var quote = VehicleRecoveryService.quote(player, id, destination.id());
            if (!quote.available()) { reason = quote.message(); continue; }
            send(player, Component.literal(destination.kind().label() + " · " + destination.address() + " · " + quote.fare() + " gold · about " + quote.seconds() + " seconds ")
                    .append(button("[Confirm recovery]", "/huntertransport recover confirm " + id + " " + StringArgumentType.escapeIfRequired(destination.id()) + " " + quote.fare())));
            offered++;
        }
        if (offered == 0) send(player, Component.literal(reason));
        return offered;
    }
    private static int confirm(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var result = VehicleRecoveryService.request(player, UuidArgument.getUuid(context, "vehicle"), StringArgumentType.getString(context, "destination"), LongArgumentType.getLong(context, "fare"));
        send(player, Component.literal(result.message()).withStyle(result.ok() ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (result.ok()) send(player, button("[Recovery status]", "/huntertransport recover status"));
        return result.ok() ? 1 : 0;
    }
    private static int status(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = context.getSource().getPlayerOrException(); var vehicles = VehicleRecoveryService.recoveries(player);
        if (vehicles.isEmpty()) send(player, Component.literal("No recovery is pending for a vehicle you manage."));
        for (var vehicle : vehicles) {
            var status = VehicleRecoveryService.status(player, vehicle.id());
            send(player, Component.literal(vehicle.model() + " · " + status.elapsed() + "/" + status.duration() + " seconds · " + status.message() + " Destination: " + status.destination()));
        }
        return vehicles.size();
    }
    private static Component button(String label, String command) {
        return Component.literal(label).withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }
    private static void send(ServerPlayer player, Component text) { player.sendSystemMessage(text); }
}
