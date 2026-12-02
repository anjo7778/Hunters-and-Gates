package com.huntersandgates.client;

import com.huntersandgates.entity.MedicalStretcherEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Original wheeled patient-loading frame, using the existing city palette. */
public final class MedicalStretcherRenderer extends EntityRenderer<MedicalStretcherEntity>{
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/entity/automobile/city_palette.png");
    private final ModelPart body;
    public MedicalStretcherRenderer(EntityRendererProvider.Context context){
        super(context);shadowRadius=.55f;
        MeshDefinition mesh=new MeshDefinition();var root=mesh.getRoot();
        // Full-length mattress supports the actual reclined vanilla player rig.
        box(root,"frame",7,-8,-7,-17,16,2,34);
        box(root,"mattress",8,-7,-10,-16,14,3,32);
        box(root,"headrest",0,-7,-12,-16,14,2,6);
        for(int side:new int[]{-1,1}){
            int x=side<0?-8:7;
            box(root,"rail_"+side,7,x,-14,-12,1,5,24);
            box(root,"leg_a_"+side,7,x,-5,-12,1,5,1);
            box(root,"leg_b_"+side,7,x,-5,11,1,5,1);
            wheel(root,"wheel_a_"+side,x+.5f,-1.5f,-11.5f);
            wheel(root,"wheel_b_"+side,x+.5f,-1.5f,11.5f);
        }
        // Positive model Z is behind the rendered heading.
        box(root,"push_handle",7,-6,-13,16,12,1,2);
        box(root,"handle_support_l",7,-6,-13,16,1,6,1);
        box(root,"handle_support_r",7,5,-13,16,1,6,1);
        box(root,"medical_bag",11,-4,-5,1,8,3,7);
        box(root,"medical_bag_strap",1,-1,-5.2f,1,2,.3f,7);
        box(root,"medical_bag_mark_v",8,3.9f,-4.8f,3,0.3f,2.5f,1);
        box(root,"medical_bag_mark_h",8,3.9f,-4.1f,2,0.3f,1,3);
        box(root,"folded_blanket",3,-5,-11,8,10,1,6);
        body=LayerDefinition.create(mesh,256,2048).bakeRoot();
    }
    private static void box(PartDefinition root,String name,int color,float x,float y,float z,float w,float h,float d){
        root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(0,color*128).addBox(x,y,z,w,h,d),PartPose.ZERO);
    }
    private static void wheel(PartDefinition root,String name,float x,float y,float z){
        // Local wheel pivot and octagonal silhouette, without changing physics.
        var geometry=CubeListBuilder.create().texOffs(0,128)
                .addBox(-1.1f,-1.4f,-1.0f,2.2f,2.8f,2f)
                .addBox(-1.1f,-1.0f,-1.4f,2.2f,2f,2.8f);
        root.addOrReplaceChild(name,geometry,PartPose.offset(x,y,z));
    }
    @Override public void render(MedicalStretcherEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        float roll=entity.wheelTravel()/(1.4f/16f);
        for(int side:new int[]{-1,1}){
            body.getChild("wheel_a_"+side).xRot=roll;
            body.getChild("wheel_b_"+side).xRot=roll;
        }
        pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(180-yaw));pose.scale(-1,-1,1);
        body.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),light,OverlayTexture.NO_OVERLAY);
        pose.popPose();super.render(entity,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(MedicalStretcherEntity entity){return TEXTURE;}
}
