package com.huntersandgates.monster.trial;

import com.huntersandgates.HuntersGates;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Ordinary self-service commands; no permission to consent another player or override the native gate. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class AdaptiveTrialEvents {
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntertrial").requires(source -> source.getEntity() instanceof ServerPlayer)
                .executes(context -> { context.getSource().sendSuccess(() -> Component.literal(
                        AdaptiveTrialRuntime.inspect((ServerPlayer) context.getSource().getEntity())), false); return 1; })
                .then(Commands.literal("inspect").executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal(AdaptiveTrialRuntime.inspect(
                            (ServerPlayer) context.getSource().getEntity())), false); return 1;
                }))
                .then(Commands.literal("consent").executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal(AdaptiveTrialRuntime.consent(
                            (ServerPlayer) context.getSource().getEntity())), false); return 1;
                })));
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { AdaptiveTrialRuntime.tick(event.getServer()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { AdaptiveTrialRuntime.invalidate(event.getServer()); }
    @SubscribeEvent public static void reloaded(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) AdaptiveTrialRuntime.invalidate(event.getPlayerList().getServer());
    }
    private AdaptiveTrialEvents() {}
}
