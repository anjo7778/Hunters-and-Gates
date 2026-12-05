package com.huntersandgates.city.ui;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.service.NativeVehicleAcquisition;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The ordinary terminal has no item-review lease. This explicit command
 * consumes only the authenticated player's current original offhand item. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityVehicleRegistrationCommands {
    private CityVehicleRegistrationCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntertransport")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .then(Commands.literal("registerOriginal")
                        .then(Commands.argument("dealership", StringArgumentType.string())
                                .then(Commands.argument("garage", StringArgumentType.string())
                                        .executes(CityVehicleRegistrationCommands::registerOriginal)))));
    }

    static String review(ServerPlayer player,String dealership,String garage,String expectedModel) {
        String model=NativeVehicleAcquisition.model(player.getOffhandItem());
        if(model==null||!model.equals(expectedModel)||!NativeVehicleAcquisition.mayRegister(player,dealership,garage)
                ||NativeVehicleAcquisition.snapshot(player,player.getOffhandItem()).isEmpty())
            return "The original vehicle or dealership access changed. Hold one original in your off hand and refresh.";
        String command="/huntertransport registerOriginal "+StringArgumentType.escapeIfRequired(dealership)
                +" "+StringArgumentType.escapeIfRequired(garage);
        var name=RoadVehicleCatalog.display(model).name();
        player.sendSystemMessage(Component.literal("Register your original "+name+" from your off hand to personal garage storage. ")
                .append(Component.literal("[Prepare registration command]").withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,command)))));
        return "The registration command is in chat. Send it to register the one original vehicle in your off hand.";
    }

    private static int registerOriginal(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player=context.getSource().getPlayerOrException();
        if(!ModernWorldServer.enabled(player.serverLevel())) {
            player.sendSystemMessage(Component.literal("Original registration requires an active city dealership."));
            return 0;
        }
        String original=NativeVehicleAcquisition.snapshot(player,player.getOffhandItem());
        var result=NativeVehicleAcquisition.register(player,StringArgumentType.getString(context,"dealership"),
                StringArgumentType.getString(context,"garage"),original);
        player.sendSystemMessage(Component.literal(result.message()).withStyle(result.ok()?ChatFormatting.GREEN:ChatFormatting.RED));
        return result.ok()?1:0;
    }
}
