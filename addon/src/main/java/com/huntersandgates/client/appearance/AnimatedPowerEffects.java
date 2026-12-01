package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EffectMotion;
import com.huntersandgates.appearance.PowerEffectStyle;
import com.huntersandgates.appearance.SansEffectTexture;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/** Composes the shared renderer and pure animation curves; never advances gameplay time. */
public final class AnimatedPowerEffects {
    private AnimatedPowerEffects() {}

    public static int charge(PoseStack pose,MultiBufferSource buffers,Vec3 position,Vec3 right,Vec3 up,
                             double radius,double progress,double intensity,PowerEffectStyle style,VisualQuality quality) {
        if(!valid(radius,intensity,style,quality))return 0;
        var frame=EffectMotion.charge(style,progress);
        if(frame.scale()==0||frame.opacity()==0)return 0;
        double size=radius*frame.scale();
        int count=0;
        if(quality.glowPlanes()>0)
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.CHARGE.location(),position,right,up,
                    size,size,EffectMotion.opacity(style.glowArgb(),frame.opacity()*intensity*.7),true,LightTexture.FULL_BRIGHT);
        // Core remains present at Low; this is a cosmetic pulse, not the authoritative warning.
        count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.CHARGE.location(),position,right,up,
                size*.45,size*.45,EffectMotion.opacity(style.coreArgb(),Math.max(.18,frame.opacity())),true,LightTexture.FULL_BRIGHT);
        return count;
    }

    public static int impact(PoseStack pose,MultiBufferSource buffers,Vec3 position,Vec3 right,Vec3 up,
                             double maxRadius,double progress,double intensity,PowerEffectStyle style,VisualQuality quality) {
        if(!valid(maxRadius,intensity,style,quality))return 0;
        var frame=EffectMotion.impact(progress);
        if(frame.scale()==0||frame.opacity()==0)return 0;
        int count=0;
        for(int i=0;i<quality.impactLayers();i++) {
            double size=maxRadius*frame.scale()*(1-i*.19);
            int color=i==0?style.impactArgb():style.glowArgb();
            double alpha=frame.opacity()*(i==0?1:intensity*.55/(i+1));
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.IMPACT_RING.location(),
                    position,right,up,size,size,EffectMotion.opacity(color,alpha),true,LightTexture.FULL_BRIGHT);
        }
        return count;
    }

    /** An isolated blink at one endpoint. Never joins a teleport path with geometry. */
    public static int shortcutEndpoint(PoseStack pose,MultiBufferSource buffers,Vec3 center,Vec3 observer,
                                       double radius,double progress,int color,int aura,VisualQuality quality,int packedLight) {
        if(!Double.isFinite(radius)||radius<=0||radius>4||quality==null||observer==null||center==null)return 0;
        var frame=EffectMotion.impact(progress);
        if(frame.scale()==0||frame.opacity()==0)return 0;
        Vec3 facing=observer.subtract(center).normalize();
        if(facing.lengthSqr()<.5)facing=new Vec3(0,0,1);
        Vec3 right=facing.cross(new Vec3(0,1,0)).normalize();
        if(right.lengthSqr()<.5)right=new Vec3(1,0,0);
        Vec3 up=right.cross(facing).normalize();
        double size=radius*frame.scale();
        int count=0;
        if(quality.auraPlanes()>0){
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.AURA.location(),center,right,up,
                    size*1.35,size*1.6,EffectMotion.opacity(aura,frame.opacity()*.55),false,packedLight);
        }
        count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.IMPACT_RING.location(),center,right,up,
                size*.76,size,EffectMotion.opacity(color,frame.opacity()),true,LightTexture.FULL_BRIGHT);
        if(quality.glowPlanes()>0){
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.EYE_FLARE.location(),center,right,up,
                    size*.65,size*.32,EffectMotion.opacity(color,frame.opacity()*.8),true,LightTexture.FULL_BRIGHT);
        }
        return count;
    }

    /**
     * Cosmetic soul echo at an already-authoritative endpoint. Never represents
     * the mechanical blue-soul state, spawns a light or joins the teleport path.
     * Uses the same local camera space and depth-tested mask as other effects.
     */
    public static int soulEcho(PoseStack pose,MultiBufferSource buffers,Vec3 center,Vec3 observer,
                               double radius,double progress,int soul,int aura,VisualQuality quality,int packedLight) {
        if(!Double.isFinite(radius)||radius<=0||radius>4||quality==null
                ||observer==null||center==null||(soul>>>24)==0)return 0;
        var frame=EffectMotion.soulEcho(progress);
        if(frame.scale()==0||frame.opacity()==0)return 0;
        Vec3 facing=observer.subtract(center).normalize();
        if(facing.lengthSqr()<.5)facing=new Vec3(0,0,1);
        Vec3 right=facing.cross(new Vec3(0,1,0)).normalize();
        if(right.lengthSqr()<.5)right=new Vec3(1,0,0);
        Vec3 up=right.cross(facing).normalize();
        double size=radius*frame.scale();
        int count=0;
        if(quality.auraPlanes()>0)
            count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.AURA.location(),center,right,up,
                    size*.95,size*1.15,EffectMotion.opacity(aura,frame.opacity()*.38),false,packedLight);
        // The core is a short-lived echo, not a persistent target or warning icon.
        count+=WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.SOUL.location(),center,right,up,
                size*.42,size*.42,EffectMotion.opacity(soul,frame.opacity()*.82),true,LightTexture.FULL_BRIGHT);
        return count;
    }

    private static boolean valid(double radius,double intensity,PowerEffectStyle style,VisualQuality quality) {
        return Double.isFinite(radius)&&radius>0&&radius<=4&&Double.isFinite(intensity)
                &&intensity>=0&&intensity<=1&&style!=null&&quality!=null;
    }
}
