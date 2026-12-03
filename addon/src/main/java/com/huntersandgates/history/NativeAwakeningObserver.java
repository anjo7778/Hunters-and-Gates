package com.huntersandgates.history;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Observes native state, independently of addon family assignment. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeAwakeningObserver {
    private static final Map<ServerPlayer, AwakeningHistorySource.Witness> WITNESSES = new WeakHashMap<>();
    private NativeAwakeningObserver() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) ||
                !ModList.get().isLoaded("hunter_society") || player.getServer() == null ||
                !player.getServer().isSameThread()) return;
        var witness = WITNESSES.computeIfAbsent(player, ignored -> new AwakeningHistorySource.Witness());
        if (witness.settled()) return;
        boolean ready = player.isAlive() && !player.isRemoved() && !player.isSpectator() &&
                NativeHunterAccess.isAvailable(player);
        if (witness.sample(player.tickCount, ready, ready && NativeHunterAccess.isAwakened(player)))
            NativeChronicleRuntime.witnessAwakening(player);
    }
}
