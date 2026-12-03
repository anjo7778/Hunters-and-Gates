package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansCorridorCommands {
    private SansCorridorCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var corridor=Commands.literal("corridor");
        for(int index=0;index<4;index++){
            final int slot=index;String name=switch(index){case 0->"entrance";case 1->"exit";case 2->"second_entrance";default->"second_exit";};
            var endpoint=Commands.literal(name);
            endpoint.executes(c->select(c,slot,false));endpoint.then(Commands.literal("here").executes(c->select(c,slot,true)));corridor.then(endpoint);
        }
        corridor.then(Commands.literal("clear").executes(c->{SansCorridorController.clearSelection(c.getSource().getPlayerOrException());return 1;}));
        corridor.then(Commands.literal("close").executes(c->SansCorridorController.close(c.getSource().getPlayerOrException())));
        corridor.then(Commands.literal("use").executes(c->{
            boolean used=SansCorridorController.useClosest(c.getSource().getPlayerOrException());
            if(!used)c.getSource().sendFailure(Component.literal("Stand beside an active permitted aperture with a safe destination and a free native action."));return used?1:0;
        }));
        var consent=Commands.literal("consent");for(boolean enabled:new boolean[]{true,false})consent.then(Commands.literal(enabled?"on":"off").executes(c->{
            boolean saved=SansCorridorController.consent(c.getSource().getPlayerOrException(),enabled);
            if(saved)c.getSource().sendSuccess(()->Component.literal("Travel through allied Corridors "+(enabled?"enabled":"disabled")+"."),false);return saved?1:0;
        }));corridor.then(consent);
        event.getDispatcher().register(Commands.literal("huntersans").then(corridor));
    }
    private static int select(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c,int slot,boolean here)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        boolean selected=SansCorridorController.select(c.getSource().getPlayerOrException(),slot,here);
        if(selected)c.getSource().sendSuccess(()->Component.literal("Corridor endpoint selected. Select its partner, then cast Infinite Corridor to pay for the pair."),false);
        else c.getSource().sendFailure(Component.literal("Infinite Corridor needs true Authority and an observed loaded safe floor within your endpoint range. A second pair requires native God qualification."));return selected?1:0;
    }
}
