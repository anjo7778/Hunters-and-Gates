package com.huntersandgates.families.sans.client;

import com.huntersandgates.client.*;
import com.huntersandgates.entity.*;
import com.huntersandgates.families.sans.SansOrangeController;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Uses the existing bone model with a source-specific, immutable semantic-orange glow. */
public final class SansOrangeRenderer extends EntityRenderer<SansOrangeController> {
    private final PowerConstructRenderer bones;
    private final Map<SansOrangeController,List<PowerConstructEntity>> proxies=new WeakHashMap<>();
    public SansOrangeRenderer(EntityRendererProvider.Context context){super(context);bones=new PowerConstructRenderer(context);}
    @Override public void render(SansOrangeController field,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!field.renderAdmitted())return;
        var nodes=proxies.computeIfAbsent(field,key->{var result=new ArrayList<PowerConstructEntity>();for(int i=0;i<SansOrangeController.NODES;i++)result.add(new PowerConstructEntity(PowerEntities.CONSTRUCT.get(),field.level()));return result;});
        for(int i=0;i<SansOrangeController.NODES;i++)if((field.visualMask()&(1<<i))!=0){
            var relative=SansOrangeController.offset(i);var bone=nodes.get(i);
            bone.presentBoneFieldNode("sans",field.sourceAbility(),field.position().add(relative),field.visualAge(),SansOrangeController.CHARGE,field.appearance());
            pose.pushPose();pose.translate(relative.x,relative.y,relative.z);pose.scale(1.5f,1.5f,1.5f);
            bones.render(bone,0,partial,pose,buffers,light);pose.popPose();
        }
        PowerGeometry.ring(pose,buffers,4,.08,SansOrangeController.COLOR,field.visualAge()<SansOrangeController.CHARGE?.35f:.8f,0,Math.PI*2);
        FamilyRenderAudit.drawn(field.sourceAbility(),"sans","orange_bone_field");
    }
    @Override public ResourceLocation getTextureLocation(SansOrangeController entity){return TextureAtlas.LOCATION_BLOCKS;}
}
