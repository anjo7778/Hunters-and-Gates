package com.huntersandgates.monarch.input;

import com.huntersandgates.HuntersGates;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player-facing entry to the same session-bound settings used by the wheels. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchControlCommands {
    private MonarchControlCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("huntermonarch").then(Commands.literal("controls").executes(context->{
            var player=context.getSource().getPlayerOrException();
            if(MonarchInputHost.openSettings(player))return 1;
            context.getSource().sendFailure(Component.literal("Monarch controls are unavailable. Close other menus and try again."));
            return 0;
        })));
    }
}
