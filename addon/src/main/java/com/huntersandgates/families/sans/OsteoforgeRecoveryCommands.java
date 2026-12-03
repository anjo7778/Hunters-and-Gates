package com.huntersandgates.families.sans;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Recovery of an already owed item; no activation or weapon grant command. */
public final class OsteoforgeRecoveryCommands {
    private OsteoforgeRecoveryCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var command=Commands.literal("hunterosteoforge");
        for(String action:new String[]{"cycle","dismiss"}){
            command.then(Commands.literal(action)
                .then(Commands.argument("source",net.minecraft.commands.arguments.UuidArgument.uuid())
                    .then(Commands.argument("generation",com.mojang.brigadier.arguments.LongArgumentType.longArg(1))
                        .executes(c->{
                            var player=c.getSource().getPlayerOrException();
                            var source=net.minecraft.commands.arguments.UuidArgument.getUuid(c,"source");
                            long generation=com.mojang.brigadier.arguments.LongArgumentType.getLong(c,"generation");
                            boolean accepted=OsteoforgeManifestation.current(player).map(value->action.equals("cycle")
                                    ?value.cycle(player,source,generation):value.dismiss(player,source,generation)).orElse(false);
                            if(!accepted)c.getSource().sendFailure(Component.literal("Osteoforge: no matching paid source or safe native switch window."));
                            return accepted?1:0;
                        }))));
        }
        event.getDispatcher().register(command.then(Commands.literal("recover").executes(c->{
            var source=c.getSource();
            var player=source.getPlayerOrException();
            if(OsteoforgeManifestation.current(player).isPresent()){
                source.sendFailure(Component.literal("Dismiss the current Osteoforge weapon in a safe native action window first."));return 0;
            }
            var outcome=OsteoforgeEquipmentEscrow.recover(player);
            return switch(outcome){
                case RETURNED->{source.sendSuccess(()->Component.literal("Osteoforge: original equipment recovered."),false);yield 1;}
                case NONE->{source.sendSuccess(()->Component.literal("Osteoforge: no original equipment is owed."),false);yield 0;}
                case WAIT_FOR_SPACE->{source.sendFailure(Component.literal("Osteoforge: make one inventory slot empty, then retry recovery. Original item retained."));yield 0;}
                case QUARANTINED->{source.sendFailure(Component.literal("Osteoforge: unrecognized recovery data preserved; no item granted."));yield 0;}
            };
        })));
    }
}
