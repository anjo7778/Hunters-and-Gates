package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ColossusRegistration;
import com.huntersandgates.families.sans.SansModule;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ColossusClientRegistration {
    private ColossusClientRegistration(){}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(ColossusRegistration.BODY.get(),ColossusRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.JudgmentRegistration.BOSS.get(),ColossusRenderer::new);
        event.registerEntityRenderer(SansModule.COLOSSUS_ANCHOR.get(),NoopRenderer::new);
    }
}
