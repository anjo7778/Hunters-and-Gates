package com.huntersandgates.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Layered emissive geometry: small fixed tessellation and no per-frame world/entity queries. */
public final class PowerGeometry {
    private PowerGeometry() {}
    public static void beam(PoseStack poses,MultiBufferSource buffers,Vec3 from,Vec3 to,double width,int color,float alpha){
        Vec3 direction=to.subtract(from).normalize();if(direction.lengthSqr()<.1)return;
        Vec3 side=direction.cross(Math.abs(direction.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();Vec3 up=direction.cross(side).normalize();
        VertexConsumer vertices=buffers.getBuffer(RenderType.lightning());Matrix4f matrix=poses.last().pose();
        for(int layer=2;layer>=0;layer--){
            double radius=width*(1+layer*1.5);float opacity=alpha*(layer==0?1:layer==1?.24f:.08f);
            int tint=layer==0?0xffffff:color;
            for(int i=0;i<8;i++){
                double a=i*Math.PI/4,b=(i+1)*Math.PI/4;
                Vec3 sa=side.scale(Math.cos(a)*radius).add(up.scale(Math.sin(a)*radius)),sb=side.scale(Math.cos(b)*radius).add(up.scale(Math.sin(b)*radius));
                quad(vertices,matrix,from.add(sa),from.add(sb),to.add(sb),to.add(sa),tint,opacity);
            }
        }
    }
    public static void arc(PoseStack pose,MultiBufferSource buffers,Vec3 from,Vec3 to,double width,int seed,float alpha){
        Vec3 delta=to.subtract(from);Vec3 previous=from;int segments=Math.max(4,Math.min(20,(int)(delta.length()*2)));
        for(int i=1;i<=segments;i++){
            double t=i/(double)segments,envelope=Math.sin(Math.PI*t)*.2;
            Vec3 next=from.add(delta.scale(t)).add(Math.sin(seed+i*13.3)*envelope,Math.cos(seed+i*8.7)*envelope,Math.sin(seed+i*4.1)*envelope);
            beam(pose,buffers,previous,next,width,0x63cfff,alpha);previous=next;
        }
    }
    public static void ring(PoseStack pose,MultiBufferSource buffers,double radius,double y,int color,float alpha,double heading,double spread){
        VertexConsumer vertices=buffers.getBuffer(RenderType.lightning());Matrix4f matrix=pose.last().pose();
        for(int i=0;i<40;i++){
            double a=heading-spread/2+spread*i/40,b=heading-spread/2+spread*(i+1)/40;
            double inner=Math.max(0,radius-.10),outer=radius+.10;
            quad(vertices,matrix,new Vec3(Math.sin(a)*inner,y,Math.cos(a)*inner),new Vec3(Math.sin(a)*outer,y,Math.cos(a)*outer),new Vec3(Math.sin(b)*outer,y,Math.cos(b)*outer),new Vec3(Math.sin(b)*inner,y,Math.cos(b)*inner),color,alpha);
        }
    }
    private static void quad(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        int r=(color>>16)&255,g=(color>>8)&255,bl=color&255,opacity=(int)(255*Math.max(0,Math.min(1,alpha)));
        for(Vec3 p:new Vec3[]{a,b,c,d})v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,bl,opacity);
    }
}
