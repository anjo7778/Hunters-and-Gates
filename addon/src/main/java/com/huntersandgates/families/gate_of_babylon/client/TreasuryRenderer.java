package com.huntersandgates.families.gate_of_babylon.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.gate_of_babylon.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static com.huntersandgates.families.gate_of_babylon.TreasuryAllocation.Role.*;

/** Approved CC0 weapon meshes; portal shutters are finite server-owned apertures. */
public final class TreasuryRenderer extends EntityRenderer<TreasuryController> {
    public TreasuryRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(TreasuryController entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        int visible=0,portals=0,flying=0;
        for(var node:entity.nodes()){
            if(node.role()==RETIRED)continue;visible++;
            Vec3 direction=node.direction().normalize();
            if(node.role()==READY||node.role()==SHUTTER){
                portals++;pose.pushPose();Vec3 origin=node.aperture().subtract(entity.position());pose.translate(origin.x,origin.y,origin.z);
                pose.mulPose(Axis.YP.rotationDegrees((float)(Mth.atan2(direction.x,direction.z)*180/Math.PI)));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                double radius=node.role()==SHUTTER?.65:.42;
                PowerGeometry.ring(pose,buffers,radius,0,0xffc53b,.9f,0,Math.PI*2);
                PowerGeometry.ring(pose,buffers,radius*.78,.01,0xffec93,.65f,entity.tickCount*.03,Math.PI*2+entity.tickCount*.03);
                if(node.role()==SHUTTER)for(int i=0;i<3;i++){
                    double x=(i-1)*.18;PowerGeometry.beam(pose,buffers,new Vec3(x,0,-.45),new Vec3(x,0,.45),.045,0xffd05c,.8f);
                }
                pose.popPose();
            }
            if(node.role()==SHUTTER)continue;
            pose.pushPose();var point=node.weapon().subtract(entity.position());pose.translate(point.x,point.y,point.z);
            if(node.role()==FLIGHT||node.role()==RETURNING){flying++;PowerGeometry.beam(pose,buffers,Vec3.ZERO,direction.scale(-1.1),.04,0xffd05c,.65f);}
            pose.mulPose(Axis.YP.rotationDegrees((float)(Mth.atan2(direction.x,direction.z)*180/Math.PI)));
            pose.mulPose(Axis.XP.rotationDegrees((float)(-Mth.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z))*180/Math.PI)));
            PowerMeshRenderer.renderSolid(node.pattern(),pose,buffers);pose.popPose();
        }
        if(visible>0)FamilyRenderAudit.drawn(entity.sourceAbility(),"gate_of_babylon","treasury_channels_"+visible);
        if(portals>0)FamilyRenderAudit.drawn(entity.sourceAbility(),"gate_of_babylon","treasury_apertures_"+portals);
        if(flying>0)FamilyRenderAudit.drawn(entity.sourceAbility(),"gate_of_babylon","treasury_flying_"+flying);
    }
    @Override public ResourceLocation getTextureLocation(TreasuryController entity){return TextureAtlas.LOCATION_BLOCKS;}
}
