package com.huntersandgates.families.sans;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Recovery of an already owed item; no activation or weapon grant command. */
public final class OsteoforgeRecoveryCommands {
    private OsteoforgeRecoveryCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hunterosteoforge").then(Commands.literal("recover").executes(c->{
            var source=c.getSource();
            var outcome=OsteoforgeEquipmentEscrow.recover(source.getPlayerOrException());
            return switch(outcome){
                case RETURNED->{source.sendSuccess(()->Component.literal("Osteoforge: original equipment recovered."),false);yield 1;}
                case NONE->{source.sendSuccess(()->Component.literal("Osteoforge: no original equipment is owed."),false);yield 0;}
                case WAIT_FOR_SPACE->{source.sendFailure(Component.literal("Osteoforge: make one inventory slot empty, then retry recovery. Original item retained."));yield 0;}
                case QUARANTINED->{source.sendFailure(Component.literal("Osteoforge: unrecognized recovery data preserved; no item granted."));yield 0;}
            };
        })));
    }
}
