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
    @SubscribeEvent public static void reloaders(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event){
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)manager->{PowerMeshRenderer.clear();FamilyWingRenderer.clear();FamilyForms.clear();GreenSlimeRigRenderer.clear();LargeMonsterRigRenderer.clear();});
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PowerEntities.CONSTRUCT.get(), PowerConstructRenderer::new);
        event.registerEntityRenderer(PowerEntities.EFFECT.get(),PowerEffectRenderer::new);
        event.registerEntityRenderer(PowerEntities.DECOY.get(),PowerDecoyRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.bestiary.MonsterEntities.GREEN_SLIME.get(), GreenSlimeRigRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.bestiary.MonsterEntities.ORC_WARRIOR.get(), OrcWarriorPreviewRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.bestiary.MonsterEntities.YOUNG_DRAGON.get(), YoungDragonRenderer::new);
        event.registerEntityRenderer(PowerEntities.STRETCHER.get(),MedicalStretcherRenderer::new);
        event.registerEntityRenderer(PowerEntities.FORGE_HAMMER.get(),ForgeHammerRenderer::new);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FamilyClientState::tick);
    }
}
