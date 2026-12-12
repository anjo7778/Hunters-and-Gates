package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.appearance.EffectMesh;
import com.huntersandgates.appearance.EffectMesh.Point;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.SansEffectTexture;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** The approved 1/4-block attack envelope stays readable even at Low quality.
 * Original EffectMesh and licensed beam texture; optional glow is cosmetic.
 * Caller supplies actual server-clipped endpoints. No client hit decisions. */
public final class RangedBeamPresentation {
    private RangedBeamPresentation(){}
    private static Point point(Vec3 v){return new Point(v.x,v.y,v.z);}
    public static int draw(PoseStack pose,MultiBufferSource buffers,Vec3 from,Vec3 to,Vec3 camera,
                           double width,SansAppearance palette,VisualQuality quality){
        if(from==null||to==null||camera==null||palette==null||quality==null||!(width==1||width==4)
                ||!Double.isFinite(from.lengthSqr())||!Double.isFinite(to.lengthSqr())||!Double.isFinite(camera.lengthSqr())
                ||from.distanceToSqr(to)>128.001*128.001)return 0;
        Point a=point(from),b=point(to),eye=point(camera);double radius=width*.5;int submitted=0;
        if(quality.auraPlanes()>0)submitted+=submit(pose,buffers,EffectMesh.beam(a,b,eye,radius*1.35,quality.auraPlanes()),
                alpha(palette.opaqueArgb(SansAppearance.Channel.AURA),.24),0,1);
        if(quality.glowPlanes()>0)submitted+=submit(pose,buffers,EffectMesh.beam(a,b,eye,radius*1.1,quality.glowPlanes()),
                alpha(palette.glowArgb(SansAppearance.Channel.BEAM_GLOW),.6),0,1);
        // Core radius is the actual attack radius, rather than the legacy
        // generic effect's .34 multiplier. Low keeps both native core planes.
        // Original texture outer rows fade all the way to zero alpha. Use its
        // bright middle strip on the full-width core so Low cannot hide a
        // damaging outer edge; optional glow keeps the original full profile.
        submitted+=submit(pose,buffers,EffectMesh.beam(a,b,eye,radius,quality.corePlanes()),palette.readableBeamCoreArgb(),.375f,.625f);
        return submitted;
    }
    private static int alpha(int color,double factor){return ((int)Math.round((color>>>24)*factor)<<24)|(color&0xFFFFFF);}
    private static int submit(PoseStack pose,MultiBufferSource buffers,java.util.List<EffectMesh.Quad> quads,int color,float lowV,float highV){
        if(quads.isEmpty()||(color>>>24)==0)return 0;
        var vertices=buffers.getBuffer(RenderType.entityTranslucentEmissive(SansEffectTexture.BEAM_PROFILE.location(),false));
        var transform=pose.last();
        for(var quad:quads){
            vertex(vertices,transform,quad.a(),quad.normal(),0,lowV,color);vertex(vertices,transform,quad.b(),quad.normal(),1,lowV,color);
            vertex(vertices,transform,quad.c(),quad.normal(),1,highV,color);vertex(vertices,transform,quad.d(),quad.normal(),0,highV,color);
        }
        return quads.size();
    }
    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer out,PoseStack.Pose pose,Point p,Point normal,
                               float u,float v,int color){
        out.addVertex(pose.pose(),(float)p.x(),(float)p.y(),(float)p.z()).setColor(color).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose,(float)normal.x(),(float)normal.y(),(float)normal.z());
    }
}
