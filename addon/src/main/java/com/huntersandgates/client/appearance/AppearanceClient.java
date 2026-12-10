package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.AppearanceNetwork;
import com.huntersandgates.appearance.SansAppearance;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Bridges the common payload dispatcher to client-only screens. */
@EventBusSubscriber(modid = HuntersGates.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AppearanceClient {
    private AppearanceClient() {}

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            AppearanceNetwork.installClientReceiver(AppearanceClient::receive);
            com.huntersandgates.appearance.SansEyeStateNetwork.installClientReceiver(ClientEyeCues::receive);
            com.huntersandgates.appearance.SansEyeStateNetwork.installExtendedClientReceiver(ClientEyeCues::receiveExtended);
            EpicFightEyeBridge.register();
        });
    }

    private static void receive(AppearanceNetwork.State state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        if (state.open()) {
            SansAppearance.decode(state.encoded()).ifPresent(profile ->
                    minecraft.setScreen(new PowerAppearanceScreen(profile, state.message())));
        } else if (minecraft.screen instanceof PowerAppearanceScreen screen) {
            screen.receive(state);
        }
    }
}
