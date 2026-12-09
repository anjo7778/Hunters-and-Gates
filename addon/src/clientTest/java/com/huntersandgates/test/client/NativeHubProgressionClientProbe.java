package com.huntersandgates.test.client;

import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Development-only proof that the pinned optional renderer and its local captures transform on a real client. */
@EventBusSubscriber(modid = "huntersgates_client_test", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class NativeHubProgressionClientProbe {
    private NativeHubProgressionClientProbe() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (!Boolean.getBoolean("huntersgates.clientSmoke") || !ModList.get().isLoaded("hunter_society")) return;
        event.enqueueWork(() -> {
            try {
                Class.forName("com.nexshey.huntersociety.client.HunterSocietyHubScreen", false,
                        NativeHubProgressionClientProbe.class.getClassLoader());
                var receipt = Minecraft.getInstance().gameDirectory.toPath().resolve("hub-progression-transform.json");
                Files.writeString(receipt, "{\"status\":\"passed\",\"scope\":\"actual client class transformation; visual layout not asserted\"}\n");
                LogUtils.getLogger().info("HG_HUB_PROGRESSION_TRANSFORM passed: actual optional Hub screen and pinned injections loaded");
            } catch (ReflectiveOperationException | java.io.IOException failure) {
                throw new IllegalStateException("Actual optional Hub progression transformation failed", failure);
            }
        });
    }
}
