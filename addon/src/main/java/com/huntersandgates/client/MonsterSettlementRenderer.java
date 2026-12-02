package com.huntersandgates.client;

import java.util.EnumMap;
import com.huntersandgates.monster.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** A colony's saved living core appears inside its original species nest or warhold geometry. */
public final class MonsterSettlementRenderer extends EntityRenderer<MonsterSettlementEntity>{
    private static final ResourceLocation NEST=ResourceLocation.withDefaultNamespace("textures/block/coarse_dirt.png");
    private final EnumMap<MonsterSocietyState.Species,MonsterSpeciesModels.Rig> rigs=new EnumMap<>(MonsterSocietyState.Species.class);
    private final EnumMap<MonsterSocietyState.Species,ModelPart> nests=new EnumMap<>(MonsterSocietyState.Species.class);
    public MonsterSettlementRenderer(EntityRendererProvider.Context context){
        super(context);shadowRadius=1.4F;
        for(var species:MonsterSocietyState.Species.values()){rigs.put(species,MonsterSpeciesModels.guard(species));nests.put(species,MonsterSpeciesModels.nest(species));}
    }
    @Override public void render(MonsterSettlementEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!entity.isInvisible()){
            pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(180-yaw));pose.scale(-1,-1,1);
            int overlay=OverlayTexture.pack(0,OverlayTexture.v(entity.hurtTime>0));
            nests.get(entity.species()).render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(NEST)),light,overlay);
            var rig=rigs.get(entity.species());rig.pose(0,0,entity.tickCount+partial,false,0);
            pose.translate(0,-.2F,0);
            float scale=switch(entity.species()){case GOBLIN,INSECTOID,BEAST->1.25F;case DEMON,ORC->.95F;default->1F;};
            pose.scale(scale,scale,scale);
            rig.root().render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(MonsterGuardRenderer.TEXTURE)),light,overlay,MonsterSpeciesModels.color(entity.species()));
            MonsterRenderAudit.record(entity.getUUID(),entity.species(),true);
            pose.popPose();
        }
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(MonsterSettlementEntity entity){return NEST;}
}
