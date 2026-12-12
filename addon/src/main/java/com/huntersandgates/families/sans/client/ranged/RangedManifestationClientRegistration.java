package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.RangedManifestationRegistration;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Existing source-bound aura provides the visual; the paid anchor has no skin. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RangedManifestationClientRegistration {
    private RangedManifestationClientRegistration(){}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(RangedManifestationRegistration.TYPE.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.ranged.RangedAuthorityRegistration.TYPE.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.ranged.RangedVerdictRegistration.TYPE.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.ranged.RangedFlightRegistration.TYPE.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.ranged.RangedUtilityRegistration.TYPE.get(),NoopRenderer::new);
    }
}
