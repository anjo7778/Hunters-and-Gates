package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = HuntersGates.ID)
public final class ManaPerceptionCommands {
    private ManaPerceptionCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntersense")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    var result = ManaPerceptionService.sense(player);
                    player.displayClientMessage(Component.literal(result.message()),true);
                    return result.ok() ? 1 : 0;
                }));
    }
}
