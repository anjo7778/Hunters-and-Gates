package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.history.HistoryArchiveNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Keeps all graphical code out of dedicated-server class loading. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class HistoryArchiveClient {
    private HistoryArchiveClient() {}

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        HistoryArchiveNetwork.setClientReceiver(reply -> {
            var client = Minecraft.getInstance();
            client.execute(() -> {
                if (client.player == null || client.level == null || !client.player.isAlive()) return;
                if (reply.open()) {
                    if (client.screen instanceof HistoryArchiveScreen archive) {
                        archive.replace(reply.view());
                    } else if (client.screen == null || client.screen instanceof ChatScreen ||
                            client.screen.getClass().getName().startsWith("com.huntersandgates.")) {
                        var parent = client.screen instanceof ChatScreen ? null : client.screen;
                        client.setScreen(new HistoryArchiveScreen(reply.view(), parent));
                    }
                } else if (client.screen instanceof HistoryArchiveScreen archive) {
                    archive.receive(reply);
                }
            });
        });
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        HistoryArchiveNetwork.setClientReceiver(null);
    }
}
