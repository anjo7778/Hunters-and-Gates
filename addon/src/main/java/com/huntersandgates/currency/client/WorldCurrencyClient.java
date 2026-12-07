package com.huntersandgates.currency.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.currency.WorldCurrencyNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Client-only registration and connection reset, separate from the pure presentation cache. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class WorldCurrencyClient {
    private WorldCurrencyClient() {}
    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        CurrencyClientLabels.reset();
        // Creation handoff must survive Minecraft's disconnect-before-integrated-server startup.
    }
    @EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}
        @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> WorldCurrencyNetwork.installClientReceiver(value -> {
                var client = Minecraft.getInstance();
                if (client.getConnection() != null && client.player != null) CurrencyClientLabels.acceptServerUnit(value);
            }));
        }
    }
}
