package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EffectMesh;
import com.huntersandgates.appearance.EffectMesh.Point;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.SansEffectTexture;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Reusable textured 3D effect rendering; no entity ownership, packet, hitbox,
 * cast timing, or collision logic. The caller must supply authoritative clipped
 * start/end coordinates expressed in the same local space as the PoseStack.
 * Uses ordinary depth-tested Minecraft render types, no required shader pack.
 * The caller owns buffer flushing; no global render color or blend mutations.
 */
public final class WorldPowerEffects {
    private WorldPowerEffects() {}

    public record Counts(int core,int glow,int aura) {
        public int total() { return core+glow+aura; }
        public Counts plus(Counts other) {
            return new Counts(core+other.core,glow+other.glow,aura+other.aura);
        }
    }

    public static Counts sansBeam(PoseStack pose,MultiBufferSource buffers,
                                  Vec3 start,Vec3 end,Vec3 observer,double radius,
                                  SansAppearance palette,VisualQuality quality,int packedLight) {
        if(start==null||end==null||observer==null||!Double.isFinite(start.distanceToSqr(end))||start.distanceToSqr(end)>1024*1024+.01)
            return new Counts(0,0,0);
        double length=start.distanceTo(end);
        if(length>256){
            // The finite mesh builder deliberately caps a single primitive at
            // 256 blocks. Expanded Sans ranges retain that bound per primitive
            // while drawing the complete server-clipped ray at both endpoints.
            int parts=(int)Math.ceil(length/256);Counts total=new Counts(0,0,0);
            for(int i=0;i<parts;i++)total=total.plus(sansBeam(pose,buffers,start.lerp(end,i/(double)parts),
                    start.lerp(end,(i+1)/(double)parts),observer,radius,palette,quality,packedLight));
            return total;
        }
        return beam(pose,buffers,SansEffectTexture.BEAM_PROFILE.location(),start,end,observer,radius,
                palette.readableBeamCoreArgb(),palette.glowArgb(SansAppearance.Channel.BEAM_GLOW),
                palette.opaqueArgb(SansAppearance.Channel.AURA),quality,packedLight);
    }

    /**
     * Generic mask-based beam. Optional layers reduce with local quality;
     * the minimum visible opaque core is always emitted for valid geometry.
     * Radius is visual only, not an attack radius. Maximum input length 256
     * blocks and radius 3.5 blocks; longer effects need clipped segments.
     */
    public static Counts beam(PoseStack pose,MultiBufferSource buffers,ResourceLocation mask,
                              Vec3 start,Vec3 end,Vec3 observer,double radius,
                              int coreArgb,int glowArgb,int auraArgb,VisualQuality quality,int packedLight) {
        if (!Double.isFinite(radius)||radius<=0||radius>3.5||quality==null)
            return new Counts(0,0,0);
        Point a=point(start),b=point(end),eye=point(observer);
        var core=EffectMesh.beam(a,b,eye,Math.max(.025,radius*.34),quality.corePlanes());
        if (core.isEmpty()) return new Counts(0,0,0);
        int aura=0,glow=0;
        if(quality.auraPlanes()>0) {
            var quads=EffectMesh.beam(a,b,eye,radius*2.1,quality.auraPlanes());
            aura=submit(pose,buffers,mask,quads,alpha(auraArgb,.40),false,packedLight);
        }
        if(quality.glowPlanes()>0) {
            var quads=EffectMesh.beam(a,b,eye,radius,quality.glowPlanes());
            glow=submit(pose,buffers,mask,quads,alpha(glowArgb,.72),true,LightTexture.FULL_BRIGHT);
        }
        int count=submit(pose,buffers,mask,core,readableCore(coreArgb),true,LightTexture.FULL_BRIGHT);
        return new Counts(count,glow,aura);
    }

    /** Textured aura, charge, soul, impact, eye or other billboard; basis provided by caller. */
    public static int billboard(PoseStack pose,MultiBufferSource buffers,ResourceLocation mask,
                                Vec3 center,Vec3 right,Vec3 up,double halfWidth,double halfHeight,
                                int argb,boolean emissive,int packedLight) {
        return submit(pose,buffers,mask,EffectMesh.billboard(point(center),point(right),point(up),
                halfWidth,halfHeight),argb,emissive,packedLight);
    }

    /**
     * Continuous UV ribbon with per-vertex fading; samples must be local-space,
     * oldest-to-newest and explicitly broken at teleport/obstruction boundaries.
     * No hidden world history or retained GPU allocations.
     */
    public static int trail(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,
                            java.util.List<com.huntersandgates.appearance.TrailMesh.Sample> samples,
                            Vec3 observer,double radius,double lifetime,int argb,VisualQuality quality) {
        var segments=com.huntersandgates.appearance.TrailMesh.build(samples,point(observer),radius,lifetime,quality);
        if(segments.isEmpty()||(argb>>>24)==0)return 0;
        VertexConsumer out=buffers.getBuffer(RenderType.entityTranslucentEmissive(texture,false));
        PoseStack.Pose transform=pose.last();
        for(var segment:segments) {
            var q=segment.quad();
            int oldColor=com.huntersandgates.appearance.EffectMotion.opacity(argb,segment.opacityOld());
            int newColor=com.huntersandgates.appearance.EffectMotion.opacity(argb,segment.opacityNew());
            vertex(out,transform,q.a(),q.normal(),segment.uOld(),0,oldColor,LightTexture.FULL_BRIGHT);
            vertex(out,transform,q.b(),q.normal(),segment.uNew(),0,newColor,LightTexture.FULL_BRIGHT);
            vertex(out,transform,q.c(),q.normal(),segment.uNew(),1,newColor,LightTexture.FULL_BRIGHT);
            vertex(out,transform,q.d(),q.normal(),segment.uOld(),1,oldColor,LightTexture.FULL_BRIGHT);
        }
        return segments.size();
    }

    /** Draw a cosmetic blade sweep only from explicitly supplied sampled weapon poses. */
    public static int weaponSweep(PoseStack pose,MultiBufferSource buffers,
                                  java.util.List<com.huntersandgates.appearance.WeaponSweepMesh.Sample> samples,
                                  double lifetime,com.huntersandgates.appearance.EquipmentAppearance appearance,
                                  VisualQuality quality){
        if(appearance==null||appearance.kind()!=com.huntersandgates.appearance.EquipmentAppearance.Kind.WEAPON
                ||!appearance.hasElementalEffect())return 0;
        var segments=com.huntersandgates.appearance.WeaponSweepMesh.build(samples,lifetime,quality);
        if(segments.isEmpty())return 0;
        VertexConsumer out=buffers.getBuffer(RenderType.entityTranslucentEmissive(SansEffectTexture.BEAM_PROFILE.location(),false));
        var transform=pose.last();
        int color=appearance.element().argb();
        for(var segment:segments){
            var q=segment.quad();
            int oldColor=com.huntersandgates.appearance.EffectMotion.opacity(color,segment.opacityOld());
            int newColor=com.huntersandgates.appearance.EffectMotion.opacity(color,segment.opacityNew());
            vertex(out,transform,q.a(),q.normal(),segment.uOld(),0,oldColor,LightTexture.FULL_BRIGHT);
            vertex(out,transform,q.b(),q.normal(),segment.uNew(),0,newColor,LightTexture.FULL_BRIGHT);
            vertex(out,transform,q.c(),q.normal(),segment.uNew(),1,newColor,LightTexture.FULL_BRIGHT);
            vertex(out,transform,q.d(),q.normal(),segment.uOld(),1,oldColor,LightTexture.FULL_BRIGHT);
        }
        return segments.size();
    }

    /** Generic core contrast fallback, independent of optional bloom and intensity. */
    private static int readableCore(int argb) {
        int r=argb>>16&255,g=argb>>8&255,b=argb&255;
        double luma=.2126*r+.7152*g+.0722*b;
        double mix=luma>=145?0:(145-luma)/(255-luma);
        int rr=(int)Math.ceil(r+(255-r)*mix),gg=(int)Math.ceil(g+(255-g)*mix),bb=(int)Math.ceil(b+(255-b)*mix);
        return 0xFF000000|rr<<16|gg<<8|bb;
    }

    private static Point point(Vec3 p) { return p==null?null:new Point(p.x,p.y,p.z); }
    private static int alpha(int argb,double factor) {
        return (int)Math.round((argb>>>24)*factor)<<24 | (argb&0xFFFFFF);
    }

    private static int submit(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,
                              java.util.List<EffectMesh.Quad> quads,int argb,boolean emissive,int packedLight) {
        if(quads.isEmpty()||(argb>>>24)==0)return 0;
        RenderType type=emissive?RenderType.entityTranslucentEmissive(texture,false)
                :RenderType.entityTranslucent(texture,false);
        VertexConsumer out=buffers.getBuffer(type);
        PoseStack.Pose transform=pose.last();
        for(var quad:quads) {
            vertex(out,transform,quad.a(),quad.normal(),0,0,argb,packedLight);
            vertex(out,transform,quad.b(),quad.normal(),1,0,argb,packedLight);
            vertex(out,transform,quad.c(),quad.normal(),1,1,argb,packedLight);
            vertex(out,transform,quad.d(),quad.normal(),0,1,argb,packedLight);
        }
        return quads.size();
    }

    private static void vertex(VertexConsumer out,PoseStack.Pose pose,Point p,Point n,
                               float u,float v,int color,int light) {
        out.addVertex(pose,(float)p.x(),(float)p.y(),(float)p.z())
                .setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose,(float)n.x(),(float)n.y(),(float)n.z());
    }
}
