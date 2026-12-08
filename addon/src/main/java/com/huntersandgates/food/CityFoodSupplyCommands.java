package com.huntersandgates.food;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Owner operations, also available to the dedicated server console. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityFoodSupplyCommands {
    private CityFoodSupplyCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!ModList.get().isLoaded("hunter_society"))return;
        var root=Commands.literal("cityfoodsupply").requires(NativeCitySupplyEnrollment::authorized);
        for(String operation:new String[]{"inspect","enroll"})root.then(Commands.literal(operation)
                .then(Commands.argument("shop",StringArgumentType.string()).suggests((c,b)->
                        SharedSuggestionProvider.suggest(NativeCitySupplyEnrollment.shops(c.getSource()).stream().map(StringArgumentType::escapeIfRequired),b))
                .then(Commands.argument("supplier",StringArgumentType.string()).suggests((c,b)->
                        SharedSuggestionProvider.suggest(NativeCitySupplyEnrollment.suppliers(c.getSource()).stream().map(StringArgumentType::escapeIfRequired),b)).executes(c->{
                    String shop=StringArgumentType.getString(c,"shop"),supplier=StringArgumentType.getString(c,"supplier");
                    var result=operation.equals("inspect")?NativeCitySupplyEnrollment.inspect(c.getSource(),shop,supplier)
                            :NativeCitySupplyEnrollment.enroll(c.getSource(),shop,supplier);
                    return respond(c.getSource(),result);
                }))));
        root.then(Commands.literal("automatic").then(Commands.argument("enabled",com.mojang.brigadier.arguments.BoolArgumentType.bool())
                .executes(c->respond(c.getSource(),NativeCitySupplyEnrollment.automatic(c.getSource(),
                        com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"enabled"))))));
        event.getDispatcher().register(root);
    }
    private static int respond(CommandSourceStack source,NativeCitySupplyEnrollment.Result result){
        if(result.ok())source.sendSuccess(()->Component.literal(result.message()),false);
        else source.sendFailure(Component.literal(result.message()));
        return result.ok()?1:0;
    }
}
