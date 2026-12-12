package com.huntersandgates.client;
import com.huntersandgates.families.spirit_arsenal.client.PowerArmamentRenderer;
import com.huntersandgates.families.fire.client.PowerFieldRenderer;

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
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)manager->{PowerMeshRenderer.clear();CreatureRenderer.clear();FamilyWingRenderer.clear();FamilyForms.clear();GreenSlimeRigRenderer.clear();LargeMonsterRigRenderer.clear();});
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        com.huntersandgates.client.extensions.FamilyClientModules.register(event);
        event.registerEntityRenderer(com.huntersandgates.families.sans.SansModule.OSTEOFORGE_ANCHOR.get(),
                com.huntersandgates.families.sans.client.OsteoforgeRenderer::new);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.huntersandgates.families.sans.client.OsteoforgeKeys::tick);
        event.registerEntityRenderer(PowerEntities.CONSTRUCT.get(), PowerConstructRenderer::new);
        event.registerEntityRenderer(PowerEntities.FORMATION.get(),PowerFormationRenderer::new);
        event.registerEntityRenderer(PowerEntities.FIELD.get(),PowerFieldRenderer::new);
        event.registerEntityRenderer(PowerEntities.ARMAMENT.get(),PowerArmamentRenderer::new);
        event.registerEntityRenderer(PowerEntities.SUMMON.get(),CreatureRenderer::new);
        event.registerEntityRenderer(PowerEntities.FROST_CONSTRUCT.get(),FrostConstructRenderer::new);
        event.registerEntityRenderer(PowerEntities.EFFECT.get(),PowerEffectRenderer::new);
        event.registerEntityRenderer(PowerEntities.DECOY.get(),PowerDecoyRenderer::new);
        event.registerEntityRenderer(PowerEntities.LAST_JUDGE.get(),com.huntersandgates.families.sans.ranged.client.RangedLastJudgeRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.bestiary.MonsterEntities.GREEN_SLIME.get(), GreenSlimeRigRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.bestiary.MonsterEntities.ORC_WARRIOR.get(), OrcWarriorPreviewRenderer::new);
        event.registerEntityRenderer(com.huntersandgates.bestiary.MonsterEntities.YOUNG_DRAGON.get(), YoungDragonRenderer::new);
        event.registerEntityRenderer(PowerEntities.STRETCHER.get(),MedicalStretcherRenderer::new);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FamilyClientState::tick);
    }
}
