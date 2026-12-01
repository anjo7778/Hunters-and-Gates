package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EffectMotion;
import com.huntersandgates.appearance.GateAppearance;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** World-aligned decorative portal. Caller owns bounds, authoritative state and buffer lifetime. */
public final class GateVisualRenderer {
    private GateVisualRenderer(){}
    private static ResourceLocation texture(String name){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/appearance/gate/"+name+".png");
    }
    private static final ResourceLocation SURFACE=texture("surface"),RIM=texture("rim"),
            WARNING=texture("warning"),QUESTION=texture("question");
    public record Counts(int surface,int rim,int rank,int warnings,int extra){
        public int total(){return surface+rim+rank+warnings+extra;}
    }
    private static final Counts EMPTY=new Counts(0,0,0,0,0);

    /**
     * All positions and directions are local to the supplied pose.
     * halfWidth/halfHeight describe visual extent, not an entry or collision box.
     * Warnings and rank pips are independent of optional graphic settings.
     * Integrators must also expose appearance.caption() in their readable gate UI.
     */
    public static Counts render(PoseStack pose,MultiBufferSource buffers,Vec3 center,Vec3 right,Vec3 up,
                                double halfWidth,double halfHeight,double ticks,GateAppearance appearance,
                                VisualQuality quality,int packedLight){
        if(appearance==null||quality==null||!finite(center)||!finite(right)||!finite(up)
                ||!Double.isFinite(halfWidth)||!Double.isFinite(halfHeight)
                ||halfWidth<.2||halfWidth>3||halfHeight<.3||halfHeight>5)return EMPTY;
        Vec3 r=right.normalize();
        Vec3 u=up.subtract(r.scale(up.dot(r))).normalize();
        if(r.lengthSqr()<.5||u.lengthSqr()<.5)return EMPTY;
        var motion=appearance.motion(ticks);
        int surface=0,rim=0,rank=0,warnings=0,extra=0;
        // Main oval stays aligned with the real gate plane. Optional turbulence is internal.
        if(appearance.state().surfaceVisible()){
            double opacity=appearance.state()==GateAppearance.State.UNKNOWN?.42:.93;
            surface+=mask(pose,buffers,SURFACE,center,r,u,halfWidth,halfHeight,
                    EffectMotion.opacity(appearance.kind().coreArgb(),opacity),true,packedLight);
            if(quality.glowPlanes()>0){
                double inner=Math.min(halfWidth,halfHeight)*.72;
                double a=motion.angle(),c=Math.cos(a),s=Math.sin(a);
                Vec3 turnR=r.scale(c).add(u.scale(s)),turnU=u.scale(c).subtract(r.scale(s));
                extra+=mask(pose,buffers,SURFACE,center,turnR,turnU,inner,inner,
                        EffectMotion.opacity(appearance.kind().energyArgb(),motion.pulse()*.44),true,packedLight);
            }
        }
        // The visible rank rim and warnings remain present on Low.
        int rimColor=appearance.state()==GateAppearance.State.CLOSED?0xFF8793A5:appearance.rank().argb();
        rim+=mask(pose,buffers,RIM,center,r,u,halfWidth,halfHeight,rimColor,true,packedLight);
        if(quality.auraPlanes()>0&&appearance.state().surfaceVisible()){
            extra+=mask(pose,buffers,RIM,center,r,u,halfWidth*1.10,halfHeight*1.08,
                    EffectMotion.opacity(appearance.kind().energyArgb(),motion.pulse()*.30),true,packedLight);
        }
        int pips=appearance.rank().pips();
        for(int i=0;i<pips;i++){
            double x=(i-(pips-1)/2.0)*halfWidth*.16;
            Vec3 pos=center.add(r.scale(x)).subtract(u.scale(halfHeight*1.04));
            double size=Math.max(.025,halfWidth*.055);
            rank+=mask(pose,buffers,RIM,pos,r,u,size,size,rimColor,true,packedLight);
        }
        int markers=appearance.state().warningMarkers();
        ResourceLocation icon=appearance.state()==GateAppearance.State.UNKNOWN?QUESTION:WARNING;
        for(int i=0;i<markers;i++){
            double offset=(i-(markers-1)/2.0)*halfWidth*.62;
            Vec3 pos=center.add(r.scale(offset)).add(u.scale(halfHeight*1.10));
            double size=halfWidth*.24;
            warnings+=mask(pose,buffers,icon,pos,r,u,size,size,appearance.state().markerArgb(),true,packedLight);
        }
        return new Counts(surface,rim,rank,warnings,extra);
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static int mask(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,Vec3 center,
                            Vec3 right,Vec3 up,double w,double h,int color,boolean emissive,int light){
        return WorldPowerEffects.billboard(pose,buffers,texture,center,right,up,w,h,color,emissive,
                emissive?LightTexture.FULL_BRIGHT:light);
    }
}
