package com.huntersandgates.client.integration;

import com.huntersandgates.client.PhoneScreen;
import com.huntersandgates.integration.hunterlife.HunterLifeAvailability;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

/** A native app entry from the existing handset; all contact and action authorization stays upstream. */
public final class HunterLifePhoneLink {
    private static boolean failed;
    private HunterLifePhoneLink() {}
    public static boolean available() { return !failed && HunterLifeAvailability.supported(); }
    public static void open() {
        var mc = Minecraft.getInstance();
        if (!available() || mc.player == null || mc.level == null || !(mc.screen instanceof PhoneScreen parent)) return;
        try {
            var request = (CustomPacketPayload) Class.forName("com.hunterbond.net.HelpRequestPayload").getConstructor().newInstance();
            // The reviewed native response opens its CallScreen only from a
            // closed GUI. Its own lock screen and contact authorization follow.
            mc.setScreen(null);
            PacketDistributor.sendToServer(request);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            if (mc.screen == null) mc.setScreen(parent);
            com.mojang.logging.LogUtils.getLogger().warn("Cannot open reviewed native HunterLife contacts", error);
            mc.player.displayClientMessage(Component.literal("Hunter contacts are unavailable."), true);
        }
    }
}
