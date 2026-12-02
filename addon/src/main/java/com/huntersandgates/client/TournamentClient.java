package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.tournament.network.TournamentNetwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** A limit belongs to one server connection and never survives disconnect. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class TournamentClient {
    private TournamentClient() {}

    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        TournamentNetwork.clearClient(event.getPlayer());
    }
}
