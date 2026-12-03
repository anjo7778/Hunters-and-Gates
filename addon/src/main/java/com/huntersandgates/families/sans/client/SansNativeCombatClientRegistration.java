package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.SansNativeCombatRegistration;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SansNativeCombatClientRegistration {
    private SansNativeCombatClientRegistration() {}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(SansNativeCombatRegistration.PHANTOM.get(),NoopRenderer::new);
    }
    @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event){
        event.enqueueWork(SansNativeStaggerClient::install);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SansNativeCombatKeys::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SansNativeCombatKeys::movement);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SansNativeCombatKeys::logout);
    }
    @SubscribeEvent public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event){SansNativeCombatKeys.register(event);}
}
