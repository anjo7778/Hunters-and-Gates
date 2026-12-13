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
                           double width,double mouth,SansAppearance palette,VisualQuality quality){
        if(from==null||to==null||camera==null||palette==null||quality==null||!(width==1||width==4)||!(mouth>0&&mouth<width*.5)
                ||!Double.isFinite(from.lengthSqr())||!Double.isFinite(to.lengthSqr())||!Double.isFinite(camera.lengthSqr())
                ||from.distanceToSqr(to)>128.001*128.001)return 0;
        Point a=point(from),b=point(to),eye=point(camera);double radius=width*.5;int submitted=0;
        // Show the entire original damage envelope even on Low. Keep the
        // translucent outer field separate from the luminous jet at the jaw.
        int core=palette.readableBeamCoreArgb();
        submitted+=submit(pose,buffers,EffectMesh.beam(a,b,eye,radius,quality.corePlanes()),alpha(core,.27),.375f,.625f);
        double length=from.distanceTo(to);
        if(quality.auraPlanes()>0)submitted+=jet(pose,buffers,a,b,eye,mouth,radius,length,quality.auraPlanes(),
                alpha(palette.opaqueArgb(SansAppearance.Channel.AURA),.24),0,1);
        if(quality.glowPlanes()>0)submitted+=jet(pose,buffers,a,b,eye,mouth,radius*.85,length,quality.glowPlanes(),
                alpha(palette.glowArgb(SansAppearance.Channel.BEAM_GLOW),.6),0,1);
        submitted+=jet(pose,buffers,a,b,eye,mouth,radius*.58,length,quality.corePlanes(),core,.375f,.625f);
        return submitted;
    }
    private static int jet(PoseStack pose,MultiBufferSource buffers,Point a,Point b,Point eye,double mouth,
                           double radius,double length,int planes,int tint,float lowV,float highV){
        // Reuse each camera-facing plane's axis for both sections. Clipped
        // beams end within the flare and never extend beyond the paid ray.
        double flare=Math.min(mouth*18,Math.max(1.5,radius*3.3));
        double t=Math.min(1,length/flare);
        Point join=a.add(b.sub(a).scale(Math.min(1,flare/Math.max(length,1e-8))));
        var strips=new java.util.ArrayList<EffectMesh.Quad>(planes*2);
        for(var q:EffectMesh.beam(a,b,eye,radius,planes)){
            Point offset=q.d().sub(a),lip=offset.scale(mouth/radius);
            Point edge=lip.add(offset.sub(lip).scale(t));
            strips.add(new EffectMesh.Quad(a.sub(lip),join.sub(edge),join.add(edge),a.add(lip),q.normal()));
            if(length>flare)strips.add(new EffectMesh.Quad(join.sub(edge),q.b(),q.c(),join.add(edge),q.normal()));
        }
        return submit(pose,buffers,strips,tint,lowV,highV);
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
