package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monster.MonsterEntities;
import com.huntersandgates.monster.MonsterGuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Explicit placeholder for native integration tests; species art belongs to the content lane. */
@EventBusSubscriber(modid = HuntersGates.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MonsterGuardRenderer extends MobRenderer<MonsterGuardEntity, HumanoidModel<MonsterGuardEntity>> {
    public MonsterGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), .5f);
    }
    @Override public ResourceLocation getTextureLocation(MonsterGuardEntity entity) {
        return ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MonsterEntities.GUARD.get(), MonsterGuardRenderer::new);
    }
}
