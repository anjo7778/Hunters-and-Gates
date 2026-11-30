package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = HuntersGates.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PowerClient {
    private PowerClient() {}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PowerEntities.CONSTRUCT.get(), PowerConstructRenderer::new);
    }
}
