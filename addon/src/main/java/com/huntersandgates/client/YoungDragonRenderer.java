package com.huntersandgates.client;

import com.huntersandgates.bestiary.LargeMonsterRig;
import com.huntersandgates.bestiary.YoungDragonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Source rig when present; explicitly temporary native cube model otherwise. */
public final class YoungDragonRenderer extends EntityRenderer<YoungDragonEntity>{
    private static final ResourceLocation PREVIEW=ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon.png");
    private final ModelPart body,left,right,head;
    public YoungDragonRenderer(EntityRendererProvider.Context context){
        super(context);shadowRadius=.7F;
        var mesh=new MeshDefinition();
        var torso=mesh.getRoot().addOrReplaceChild("torso",CubeListBuilder.create().texOffs(0,0)
            .addBox(-6,-10,-8,12,10,20).texOffs(0,32).addBox(-3,-7,12,6,5,16),PartPose.ZERO);
        torso.addOrReplaceChild("head",CubeListBuilder.create().texOffs(60,0).addBox(-5,-6,-12,10,8,12),PartPose.offset(0,-6,-8));
        torso.addOrReplaceChild("left",CubeListBuilder.create().texOffs(0,64).addBox(0,-1,-5,22,2,16),PartPose.offset(6,-8,1));
        torso.addOrReplaceChild("right",CubeListBuilder.create().texOffs(0,64).mirror().addBox(-22,-1,-5,22,2,16),PartPose.offset(-6,-8,1));
        body=LayerDefinition.create(mesh,256,256).bakeRoot().getChild("torso");
        left=body.getChild("left");right=body.getChild("right");head=body.getChild("head");
    }
    @Override public void render(YoungDragonEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!LargeMonsterRigRenderer.draw(entity,LargeMonsterRig.DRAGON,true,.72F,-1.60F,yaw,partial,pose,buffers,light)&&!entity.isInvisible()){
            float age=entity.tickCount+partial;
            float flap=(float)Math.sin(age*.38)*.48F;
            left.zRot=flap;right.zRot=-flap;
            long start=entity.attackStartTick();
            float elapsed=start<0?-1:entity.level().getGameTime()-start+partial;
            head.xRot=elapsed>=0&&elapsed<24?(float)Math.sin(elapsed/24*Math.PI)*.55F:0;
            pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(-yaw));pose.scale(1,-1,1);
            body.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(PREVIEW)),light,
                entity.hurtTime>0?OverlayTexture.pack(0,OverlayTexture.v(true)):OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        super.render(entity,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(YoungDragonEntity entity){return PREVIEW;}
}
