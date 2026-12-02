package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ClientChatEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/** No new default conflict: the owner can bind the native Controls entry. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class AppearanceControls {
    private static final KeyMapping OPEN = new KeyMapping("key.huntersgates.appearance",
            InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.huntersgates");

    private AppearanceControls() {}

    @EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) { event.register(OPEN); }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Pre event){
        LocalAvatarSkins.animateFace(Minecraft.getInstance());
    }
    @SubscribeEvent public static void chat(ClientChatEvent event){
        if(!event.isCanceled()&&!event.getMessage().isBlank())LocalAvatarSkins.speak(Minecraft.getInstance(),event.getMessage().length());
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        LocalAvatarSkins.sync(mc);
        while (OPEN.consumeClick()) {
            if (mc.screen == null && LocalAvatarSkins.allowed(mc)) mc.setScreen(new AppearanceScreen(null));
        }
    }
}
