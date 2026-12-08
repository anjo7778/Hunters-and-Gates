package com.huntersandgates.food;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Explicit owner admission. An inspection creates no owner or delivery. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RegionalFoodSupplyCommands {
    private RegionalFoodSupplyCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!ModList.get().isLoaded("hunter_society")||!ModList.get().isLoaded("automobility"))return;
        var root=Commands.literal("cityregionalsupply").requires(NativeCitySupplyEnrollment::authorized);
        for(String operation:new String[]{"inspect","enroll"}){
            var fare=Commands.argument("maximumFare",LongArgumentType.longArg(0,com.huntersandgates.transport.service.TransportState.MAX_MONEY))
                    .executes(c->run(c,operation,"food"))
                    .then(Commands.argument("commodity",StringArgumentType.string()).executes(c->run(c,operation,StringArgumentType.getString(c,"commodity"))));
            root.then(Commands.literal(operation).then(Commands.argument("shop",StringArgumentType.string())
                    .then(Commands.argument("supplier",StringArgumentType.string())
                    .then(Commands.argument("originParking",StringArgumentType.string())
                    .then(Commands.argument("destinationParking",StringArgumentType.string()).then(fare))))));
        }
        root.then(Commands.literal("cancel").then(Commands.argument("sequence",LongArgumentType.longArg(1)).executes(c->{
            var result=NativeRegionalFoodFreight.cancel(c.getSource(),LongArgumentType.getLong(c,"sequence"));
            if(result.ok())c.getSource().sendSuccess(()->Component.literal(result.message()),false);
            else c.getSource().sendFailure(Component.literal(result.message()));return result.ok()?1:0;
        })));
        event.getDispatcher().register(root);
    }
    private static int run(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c,String operation,String commodity){
        var source=c.getSource();String shop=StringArgumentType.getString(c,"shop"),supplier=StringArgumentType.getString(c,"supplier");
        String origin=StringArgumentType.getString(c,"originParking"),destination=StringArgumentType.getString(c,"destinationParking");
        long fare=LongArgumentType.getLong(c,"maximumFare");
        var result=operation.equals("enroll")?NativeRegionalFoodFreight.enrollGoods(source,shop,supplier,origin,destination,fare,commodity)
                :NativeRegionalFoodFreight.inspectGoods(source,shop,supplier,origin,destination,fare,commodity);
        if(result.ok())source.sendSuccess(()->Component.literal(result.message()),false);
        else source.sendFailure(Component.literal(result.message()));return result.ok()?1:0;
    }
}
