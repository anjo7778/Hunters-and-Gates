package com.huntersandgates.families.sans.client;

import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.client.*;
import com.huntersandgates.families.sans.SansSpatialFieldController;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Three orthogonal native-drawn rings expose the actual spherical boundary and its one-second charge. */
public final class SansSpatialFieldRenderer extends EntityRenderer<SansSpatialFieldController> {
    private final PowerConstructRenderer constructs;
    private final java.util.Map<SansSpatialFieldController,java.util.List<com.huntersandgates.entity.PowerConstructEntity>> proxies=new java.util.WeakHashMap<>();
    public SansSpatialFieldRenderer(EntityRendererProvider.Context context){super(context);constructs=new PowerConstructRenderer(context);}
    @Override public void render(SansSpatialFieldController field,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!field.renderAdmitted())return;
        var mode=field.mode();float age=field.visualAge()+partial;
        float charge=Math.min(1,age/SansSpatialFieldController.CHARGE),fade=Math.min(1,Math.max(0,(mode.lifetime()-age)/20));
        int color=field.appearance().rgb(SansAppearance.Channel.SOUL);
        float alpha=(age<SansSpatialFieldController.CHARGE?.2f+.3f*charge:.65f)*fade;
        PowerGeometry.ring(pose,buffers,mode.radius,.02,color,alpha,0,Math.PI*2);
        for(int axis=0;axis<2;axis++){
            pose.pushPose();pose.mulPose((axis==0?Axis.XP:Axis.ZP).rotationDegrees(90));
            PowerGeometry.ring(pose,buffers,mode.radius,0,color,alpha*.55f,0,Math.PI*2);pose.popPose();
        }
        if(charge<1)PowerGeometry.ring(pose,buffers,mode.radius*charge,.04,color,alpha,0,Math.PI*2);
        var nodes=field.visualNodes();var instances=proxies.computeIfAbsent(field,k->new java.util.ArrayList<>());
        while(instances.size()<nodes.size())instances.add(new com.huntersandgates.entity.PowerConstructEntity(com.huntersandgates.entity.PowerEntities.CONSTRUCT.get(),field.level()));
        for(int i=0;i<nodes.size();i++){
            var node=nodes.get(i);var proxy=instances.get(i);
            if(node.kind()==com.huntersandgates.entity.PowerConstructEntity.BONE)proxy.presentBoneFieldNode("sans",field.sourceAbility(),node.origin(),node.age(),12,field.appearance());
            else proxy.presentFormationNode("sans",field.sourceAbility(),node.origin(),node.direction(),(float)node.length(),node.age(),12,field.appearance(),java.util.Optional.empty());
            pose.pushPose();var offset=node.origin().subtract(field.position());pose.translate(offset.x,offset.y,offset.z);
            constructs.render(proxy,proxy.getYRot(),partial,pose,buffers,light);pose.popPose();
        }
        FamilyRenderAudit.drawn(field.sourceAbility(),"sans",mode==SansSpatialFieldController.Mode.PRISON?"spatial_prison":mode==SansSpatialFieldController.Mode.LAST_CORRIDOR?"last_corridor":"absolute_dominion");
    }
    @Override public ResourceLocation getTextureLocation(SansSpatialFieldController entity){return TextureAtlas.LOCATION_BLOCKS;}
}
