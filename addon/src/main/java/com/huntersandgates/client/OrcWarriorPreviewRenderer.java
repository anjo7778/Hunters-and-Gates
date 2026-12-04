package com.huntersandgates.client;

import com.huntersandgates.bestiary.OrcWarriorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Temporary native humanoid geometry. Original licensed Orc rig is staged offline only. */
public final class OrcWarriorPreviewRenderer extends MobRenderer<OrcWarriorEntity,HumanoidModel<OrcWarriorEntity>> {
    private static final ResourceLocation TEXTURE=ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");
    public OrcWarriorPreviewRenderer(EntityRendererProvider.Context context){
        super(context,new PreviewModel(context.bakeLayer(ModelLayers.ZOMBIE)),.5F);
    }
    @Override public void render(OrcWarriorEntity entity,float yaw,float partial,PoseStack pose,
                                 net.minecraft.client.renderer.MultiBufferSource buffers,int light){
        if(!LargeMonsterRigRenderer.draw(entity,com.huntersandgates.bestiary.LargeMonsterRig.ORC,
                                        false,.75F,0,yaw,partial,pose,buffers,light)){
            super.render(entity,yaw,partial,pose,buffers,light);
        }
    }
    @Override protected void scale(OrcWarriorEntity entity,PoseStack pose,float partial){
        pose.scale(1.25F,1.25F,1.25F);
    }
    @Override public ResourceLocation getTextureLocation(OrcWarriorEntity entity){return TEXTURE;}

    private static final class PreviewModel extends HumanoidModel<OrcWarriorEntity> {
        PreviewModel(ModelPart root){super(root);}
        @Override public void setupAnim(OrcWarriorEntity entity,float limbSwing,float limbSwingAmount,
                                        float age,float headYaw,float headPitch){
            super.setupAnim(entity,limbSwing,limbSwingAmount,age,headYaw,headPitch);
            long start=entity.attackStartTick();
            float elapsed=start<0?-1:entity.level().getGameTime()-start+(age-entity.tickCount);
            if(elapsed>=0 && elapsed<18){
                // Preview gesture aligned to the server's provisional impact tick.
                float angle=elapsed<=8 ? elapsed/8F : Math.max(0,(18-elapsed)/10F);
                rightArm.xRot=-2.15F*angle;
                rightArm.zRot=.2F*angle;
            }
        }
    }
}
