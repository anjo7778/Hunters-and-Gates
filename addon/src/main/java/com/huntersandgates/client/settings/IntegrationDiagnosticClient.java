package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.IntegrationDiagnosticsNetwork;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Replies are bound to both the receiving player object and the current screen request. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class IntegrationDiagnosticClient {
    private static final AtomicLong REQUESTS = new AtomicLong();
    private IntegrationDiagnosticClient() {}
    @SubscribeEvent public static void joined(ClientPlayerNetworkEvent.LoggingIn event) {
        IntegrationDiagnosticsNetwork.setClientReceiver(IntegrationDiagnosticClient::receive);
    }
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        IntegrationDiagnosticsNetwork.setClientReceiver(null);
    }
    private static void receive(IntegrationDiagnosticsNetwork.Received received) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || received.player() != mc.player) return;
        var reply = received.reply();
        if (reply.opening()) mc.setScreen(new IntegrationDiagnosticScreen(mc.screen, reply.snapshot()));
        else if (mc.screen instanceof IntegrationDiagnosticScreen screen) screen.receive(reply);
    }
    static void refresh(IntegrationDiagnosticScreen screen) {
        var mc = Minecraft.getInstance();
        if (mc.screen != screen || !screen.sameConnection()) return;
        long request = REQUESTS.incrementAndGet();
        if (request < 1) throw new IllegalStateException("Diagnostic request identity exhausted");
        screen.waiting(request);
        PacketDistributor.sendToServer(new IntegrationDiagnosticsNetwork.Read(request));
    }
}
