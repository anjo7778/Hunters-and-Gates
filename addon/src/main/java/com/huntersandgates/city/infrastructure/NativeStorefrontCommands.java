package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Explicit owner operations on already loaded native storefronts. Workshop
 * admission additionally observes existing reachable ground-floor stations. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class NativeStorefrontCommands {
    private NativeStorefrontCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var root=Commands.literal("nativestorefront").requires(NativeStorefrontRegistration::authorized);
        for(String operation:new String[]{"inspect","register","inspect-workshop","register-workshop"})root.then(Commands.literal(operation)
                .then(Commands.argument("chunk_x",IntegerArgumentType.integer(-124_999,124_999))
                .then(Commands.argument("chunk_z",IntegerArgumentType.integer(-124_999,124_999)).executes(c->{
                    int x=IntegerArgumentType.getInteger(c,"chunk_x"),z=IntegerArgumentType.getInteger(c,"chunk_z");
                    var result=switch(operation){
                        case "inspect"->NativeStorefrontRegistration.inspect(c.getSource(),x,z);
                        case "register"->NativeStorefrontRegistration.register(c.getSource(),x,z);
                        case "inspect-workshop"->NativeStorefrontRegistration.inspectWorkshop(c.getSource(),x,z);
                        default->NativeStorefrontRegistration.registerWorkshop(c.getSource(),x,z);
                    };
                    return respond(c.getSource(),result);
                }))));
        event.getDispatcher().register(root);
        var buildings=Commands.literal("nativebuilding").requires(NativeStorefrontRegistration::authorized);
        for(String operation:new String[]{"inspect-home","register-home","inspect-police","register-police"})buildings.then(Commands.literal(operation)
                .then(Commands.argument("chunk_x",IntegerArgumentType.integer(-124_999,124_999))
                .then(Commands.argument("chunk_z",IntegerArgumentType.integer(-124_999,124_999)).executes(c->{
                    int x=IntegerArgumentType.getInteger(c,"chunk_x"),z=IntegerArgumentType.getInteger(c,"chunk_z");
                    var result=switch(operation){
                        case "inspect-home"->NativeStorefrontRegistration.inspectHome(c.getSource(),x,z);
                        case "register-home"->NativeStorefrontRegistration.registerHome(c.getSource(),x,z);
                        case "inspect-police"->NativeStorefrontRegistration.inspectPolice(c.getSource(),x,z);
                        default->NativeStorefrontRegistration.registerPolice(c.getSource(),x,z);
                    };
                    return respond(c.getSource(),result);
                }))));
        event.getDispatcher().register(buildings);
    }
    private static int respond(CommandSourceStack source,NativeStorefrontRegistration.Result result){
        if(result.ok())source.sendSuccess(()->Component.literal(result.message()),false);
        else source.sendFailure(Component.literal(result.message()));return result.ok()?1:0;
    }
}
