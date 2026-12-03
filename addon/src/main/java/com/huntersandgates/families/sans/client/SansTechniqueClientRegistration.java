package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.SansTechniqueRegistration;
import com.huntersandgates.families.sans.SansBoneRegistration;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SansTechniqueClientRegistration {
    private SansTechniqueClientRegistration(){}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(SansTechniqueRegistration.SPATIAL.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.SansDimensionalShortcut.TYPE.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.SansCorridorController.TYPE.get(),SansCorridorRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.SansStanceRegistration.STANCE.get(),NoopRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.families.sans.SansGasterRegistration.GASTER.get(),SansGasterRenderer::new);
        event.registerEntityRenderer(SansTechniqueRegistration.BONES.get(),NoopRenderer::new);
        event.registerEntityRenderer(SansTechniqueRegistration.SOUL.get(),NoopRenderer::new);
        event.registerEntityRenderer(SansTechniqueRegistration.ORANGE.get(),SansOrangeRenderer::new);
        event.registerEntityRenderer(SansTechniqueRegistration.FIELDS.get(),SansSpatialFieldRenderer::new);
        event.registerEntityRenderer(SansBoneRegistration.PANEL.get(),SansBonePanelRenderer::new);
    }
}
