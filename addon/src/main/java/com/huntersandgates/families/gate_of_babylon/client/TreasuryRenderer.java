package com.huntersandgates.families.gate_of_babylon.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.gate_of_babylon.*;
import com.mojang.blaze3d.vertex.*;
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
    private static final float[] CIRCLE=new float[66];
    static{for(int i=0;i<=32;i++){CIRCLE[i*2]=(float)Math.cos(i*Math.PI/16);CIRCLE[i*2+1]=(float)Math.sin(i*Math.PI/16);}}
    public TreasuryRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(TreasuryController entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        int visible=0,portals=0,flying=0;
        for(var node:entity.nodes()){
            if(node.role()==RETIRED)continue;visible++;
            Vec3 direction=node.direction().normalize();
            if(node.role()==READY||node.role()==SHUTTER){
                portals++;pose.pushPose();Vec3 origin=node.aperture().subtract(entity.position());pose.translate(origin.x,origin.y,origin.z);
                pose.mulPose(Axis.YP.rotationDegrees((float)(Mth.atan2(direction.x,direction.z)*180/Math.PI)));
                pose.mulPose(Axis.XP.rotationDegrees((float)(-Mth.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z))*180/Math.PI)));
                portal(pose,buffers,node.role()==SHUTTER?.65:.48,node.role()==SHUTTER,entity.tickCount+partial);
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
    /** Opaque two-sided bronze/gold stays visible from behind without additive white clipping. */
    private static void portal(PoseStack pose,MultiBufferSource buffers,double radius,boolean shutter,double age){
        var vertices=buffers.getBuffer(RenderType.debugQuads());pose.pushPose();pose.scale((float)radius,(float)radius,1);
        for(int i=0;i<32;i++){
            float ax=CIRCLE[i*2],ay=CIRCLE[i*2+1],bx=CIRCLE[(i+1)*2],by=CIRCLE[(i+1)*2+1];
            face(vertices,pose,ax*.73f,ay*.73f,ax,ay,bx,by,bx*.73f,by*.73f,0,i%4==0?0xffe39a:0xdca329);
            face(vertices,pose,0,0,ax*.73f,ay*.73f,bx*.73f,by*.73f,0,0,-.01f,shutter?0x583014:0x351d0b);
        }
        for(int i=0;i<8;i++){
            double angle=i*Math.PI/4+age*.012;
            float x=(float)Math.cos(angle)*.85f,y=(float)Math.sin(angle)*.85f,w=.045f;
            face(vertices,pose,x-w,y-.12f,x+w,y-.12f,x+w,y+.12f,x-w,y+.12f,.012f,0xffefbc);
        }
        if(shutter)for(int i=-1;i<=1;i++){
            float x=i*.38f,w=.055f,h=.61f;
            face(vertices,pose,x-w,-h,x+w,-h,x+w,h,x-w,h,.02f,0xe8b74b);
        }
        pose.popPose();
    }
    private static void face(VertexConsumer v,PoseStack p,float ax,float ay,float bx,float by,float cx,float cy,float dx,float dy,float z,int color){
        point(v,p,ax,ay,z,color);point(v,p,bx,by,z,color);point(v,p,cx,cy,z,color);point(v,p,dx,dy,z,color);
        point(v,p,dx,dy,z,color);point(v,p,cx,cy,z,color);point(v,p,bx,by,z,color);point(v,p,ax,ay,z,color);
    }
    private static void point(VertexConsumer v,PoseStack p,float x,float y,float z,int color){v.addVertex(p.last().pose(),x,y,z).setColor(color|0xff000000);}
    @Override public ResourceLocation getTextureLocation(TreasuryController entity){return TextureAtlas.LOCATION_BLOCKS;}
}
