package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.Page;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class SocietyClient {
    private static final AtomicLong REQUESTS = new AtomicLong();
    private SocietyClient() {}
    public static void open(Screen parent) { open(parent, Page.OVERVIEW); }
    public static void open(Screen parent, Page page) {
        SocietyNetwork.setClientReceiver(reply -> {
            if (Minecraft.getInstance().screen instanceof SocietyScreen screen) screen.receive(reply);
        });
        Minecraft.getInstance().setScreen(new SocietyScreen(parent,page));
    }
    static void request(SocietyScreen screen, String verb, String target, String value) {
        long id = REQUESTS.incrementAndGet();
        screen.waiting(id);
        PacketDistributor.sendToServer(new SocietyNetwork.Request(id, screen.revision(), screen.page(), screen.offset(), verb, target, value));
    }
    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) { SocietyNetwork.setClientReceiver(null); }
}
