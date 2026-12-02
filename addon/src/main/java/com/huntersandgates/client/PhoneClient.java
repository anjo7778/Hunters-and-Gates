package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.phone.PhoneNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class PhoneClient {
    private PhoneClient() {}
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        PhoneNetwork.setClientReceiver(feed -> {
            var mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null && mc.player.isAlive() && mc.screen == null)
                mc.setScreen(new PhoneScreen(feed));
        });
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        PhoneNetwork.setClientReceiver(null);
    }
}
