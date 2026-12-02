package com.huntersandgates.client;

import java.util.EnumMap;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.monster.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Species-specific original native geometry. Vanilla block texture is referenced, not bundled. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class MonsterGuardRenderer extends EntityRenderer<MonsterGuardEntity> {
    static final ResourceLocation TEXTURE=ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private final EnumMap<MonsterSocietyState.Species,MonsterSpeciesModels.Rig> rigs=new EnumMap<>(MonsterSocietyState.Species.class);
    private final ModelPart crown;
    public MonsterGuardRenderer(EntityRendererProvider.Context context) {
        super(context);shadowRadius=.6F;
        for(var species:MonsterSocietyState.Species.values())rigs.put(species,MonsterSpeciesModels.guard(species));
        var mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("crown",CubeListBuilder.create().texOffs(0,0)
                .addBox(-5,-2,-4,10,2,8).addBox(-5,-6,-4,2,4,2).addBox(3,-6,-4,2,4,2)
                .addBox(-1,-7,-4,2,5,2).addBox(-5,-5,2,2,3,2).addBox(3,-5,2,2,3,2),PartPose.ZERO);
        crown=LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    @Override public void render(MonsterGuardEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!entity.isInvisible()){
            var rig=rigs.get(entity.species());
            rig.pose(entity.walkAnimation.position(partial),Math.min(1,entity.walkAnimation.speed(partial)),entity.tickCount+partial,
                    entity.retreating(),entity.getAttackAnim(partial));
            pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(180-yaw));pose.scale(-1,-1,1);
            if(entity.role()==MonsterPresences.Role.EXCEPTIONAL)pose.scale(1.2F,1.2F,1.2F);
            int tint=MonsterSpeciesModels.color(entity.species());
            rig.root().render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),light,
                    OverlayTexture.pack(0,OverlayTexture.v(entity.hurtTime>0)),tint);
            if(entity.role()==MonsterPresences.Role.EXCEPTIONAL){
                pose.pushPose();pose.translate(0,-entity.getBbHeight()/1.2F,0);
                crown.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),light,OverlayTexture.NO_OVERLAY,0xffe3c15b);
                pose.popPose();
            }
            MonsterRenderAudit.record(entity.getUUID(),entity.species(),false);
            pose.popPose();
        }
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(MonsterGuardEntity entity){return TEXTURE;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(MonsterEntities.GUARD.get(),MonsterGuardRenderer::new);
        event.registerEntityRenderer(MonsterEntities.CORE.get(),MonsterSettlementRenderer::new);
    }
}
