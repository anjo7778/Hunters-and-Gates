package com.huntersandgates.evolution.time;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Explicit bounded rest requests share the existing owner-only native wait controller. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeRestCommands {
    private NativeRestCommands() {}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterclock").then(Commands.literal("rest")
                .requires(source -> source.getEntity() instanceof ServerPlayer && !source.getServer().isDedicatedServer()
                        && LivingTimeServer.canEdit(source))
                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, ManualWaitState.MAX_MINUTES)).executes(context -> {
                    var source = context.getSource();
                    var result = ManualWaitServer.rest(source.getPlayerOrException(), IntegerArgumentType.getInteger(context, "minutes"));
                    if (!result.accepted()) { source.sendFailure(Component.literal(result.message())); return 0; }
                    source.sendSuccess(() -> Component.literal(result.message()), false); return 1;
                }))));
    }
}
