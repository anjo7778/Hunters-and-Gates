package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class PowerLightingCommands {
    private PowerLightingCommands(){}
    @SubscribeEvent public static void register(RegisterClientCommandsEvent event){
        var root=Commands.literal("hunterlighting").executes(ctx->feedback(ClientPowerLights.status()));
        root.then(Commands.literal("on").executes(ctx->feedback(ClientPowerLights.set(true))));
        root.then(Commands.literal("off").executes(ctx->feedback(ClientPowerLights.set(false))));
        event.getDispatcher().register(root);
    }
    private static int feedback(String message){
        var player=Minecraft.getInstance().player;
        if(player!=null)player.displayClientMessage(Component.literal(message),false);
        return 1;
    }
}
