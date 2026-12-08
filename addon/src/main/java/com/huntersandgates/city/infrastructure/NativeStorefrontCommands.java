package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Explicit owner operations on already loaded native shop chunks. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class NativeStorefrontCommands {
    private NativeStorefrontCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var root=Commands.literal("nativestorefront").requires(NativeStorefrontRegistration::authorized);
        for(String operation:new String[]{"inspect","register"})root.then(Commands.literal(operation)
                .then(Commands.argument("chunk_x",IntegerArgumentType.integer(-124_999,124_999))
                .then(Commands.argument("chunk_z",IntegerArgumentType.integer(-124_999,124_999)).executes(c->{
                    int x=IntegerArgumentType.getInteger(c,"chunk_x"),z=IntegerArgumentType.getInteger(c,"chunk_z");
                    var result=operation.equals("inspect")?NativeStorefrontRegistration.inspect(c.getSource(),x,z)
                            :NativeStorefrontRegistration.register(c.getSource(),x,z);
                    return respond(c.getSource(),result);
                }))));
        event.getDispatcher().register(root);
    }
    private static int respond(CommandSourceStack source,NativeStorefrontRegistration.Result result){
        if(result.ok())source.sendSuccess(()->Component.literal(result.message()),false);
        else source.sendFailure(Component.literal(result.message()));return result.ok()?1:0;
    }
}
