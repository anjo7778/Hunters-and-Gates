package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EffectMotion;
import com.huntersandgates.appearance.GateAppearance;
import com.huntersandgates.appearance.SansEffectTexture;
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
            WARNING=texture("warning"),QUESTION=texture("question"),
            ECLIPSE=texture("eclipse"),OMEGA=texture("omega");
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
        boolean omega=appearance.rank().omega();
        // Main oval stays aligned with the real gate plane. Optional turbulence is internal.
        if(appearance.state().surfaceVisible()){
            double opacity=appearance.state()==GateAppearance.State.UNKNOWN?.42:.93;
            if(omega){
                surface+=mask(pose,buffers,ECLIPSE,center,r,u,halfWidth,halfHeight,
                        EffectMotion.opacity(0xFF100A22,opacity),true,packedLight);
                // Retain the independent gate-type identity on every quality preset.
                surface+=mask(pose,buffers,RIM,center,r,u,halfWidth*.77,halfHeight*.77,
                        EffectMotion.opacity(appearance.kind().energyArgb(),opacity*.94),true,packedLight);
            }else{
                surface+=mask(pose,buffers,SURFACE,center,r,u,halfWidth,halfHeight,
                        EffectMotion.opacity(appearance.kind().coreArgb(),opacity),true,packedLight);
            }
            if(quality.glowPlanes()>0){
                double inner=Math.min(halfWidth,halfHeight)*.72;
                double a=motion.angle(),c=Math.cos(a),s=Math.sin(a);
                Vec3 turnR=r.scale(c).add(u.scale(s)),turnU=u.scale(c).subtract(r.scale(s));
                extra+=mask(pose,buffers,SURFACE,center,turnR,turnU,inner,inner,
                        EffectMotion.opacity(appearance.kind().energyArgb(),motion.pulse()*(omega?.25:.44)),true,packedLight);
            }
        }
        // The visible rank rim and warnings remain present on Low.
        int rimColor=appearance.state()==GateAppearance.State.CLOSED?0xFF8793A5:appearance.rank().argb();
        rim+=mask(pose,buffers,RIM,center,r,u,halfWidth,halfHeight,rimColor,true,packedLight);
        if(quality.auraPlanes()>0&&appearance.state().surfaceVisible()){
            extra+=mask(pose,buffers,RIM,center,r,u,halfWidth*1.10,halfHeight*1.08,
                    EffectMotion.opacity(appearance.kind().energyArgb(),motion.pulse()*.30),true,packedLight);
        }
        if(omega){
            double size=Math.max(.10,halfWidth*.28);
            Vec3 label=center.subtract(u.scale(halfHeight*1.16));
            rank+=mask(pose,buffers,OMEGA,label,r,u,size,size,rimColor,true,packedLight);
            if(appearance.state().surfaceVisible()&&quality.auraPlanes()>0){
                int count=quality==VisualQuality.CINEMATIC?8:4;
                for(int i=0;i<count;i++){
                    double angle=motion.angle()+(Math.PI*2*i/count);
                    Vec3 pos=center.add(r.scale(Math.cos(angle)*halfWidth*1.06))
                            .add(u.scale(Math.sin(angle)*halfHeight*.94));
                    double spark=Math.max(.035,halfWidth*.085);
                    extra+=mask(pose,buffers,SansEffectTexture.SPARK.location(),pos,r,u,spark,spark,
                            EffectMotion.opacity(appearance.rank().argb(),.60*motion.pulse()),true,packedLight);
                }
            }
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
    /**
     * Additive rim fitted to the actual visible native model and texture.
     * Rank, state, animation, collision, entry and native surface remain native.
     */
    public static int nativePortalHalo(PoseStack pose,MultiBufferSource buffers,Vec3 center,Vec3 right,Vec3 up,
                                    double halfWidth,double halfHeight,double ticks,VisualQuality quality,int light,int color){
        int budget=com.huntersandgates.appearance.NativeGateWorldPolicy.haloQuads(quality);
        if(budget==0||!finite(center)||!finite(right)||!finite(up)||!Double.isFinite(ticks)
                ||!Double.isFinite(halfWidth)||!Double.isFinite(halfHeight)
                ||halfWidth<.3||halfWidth>7.9||halfHeight<.4||halfHeight>7.9
                ||(color>>>24)!=255)return 0;
        Vec3 r=right.normalize(),u=up.subtract(r.scale(up.dot(r))).normalize();
        if(r.lengthSqr()<.5||u.lengthSqr()<.5)return 0;
        double phase=((ticks%120)+120)%120/120.0*Math.PI*2;
        double opacity=.88+.09*Math.sin(phase);
        // Keep the sampled native hue while lifting the narrow rim core
        // toward white, so the decorative edge is distinguishable.
        int bright=brightenPortalColor(color,.18);
        int count=mask(pose,buffers,RIM,center,r,u,halfWidth,halfHeight,
                EffectMotion.opacity(bright,opacity),true,light);
        int sparks=budget-1;
        for(int i=0;i<sparks;i++){
            double angle=phase+Math.PI*2*i/sparks;
            double radius=.86+.025*Math.sin(phase*2+i);
            Vec3 point=center.add(r.scale(Math.cos(angle)*halfWidth*radius))
                    .add(u.scale(Math.sin(angle)*halfHeight*radius));
            double size=Math.max(.075,Math.min(.34,halfWidth*.075));
            count+=mask(pose,buffers,SansEffectTexture.SPARK.location(),point,r,u,size,size,
                    brightenPortalColor(color,.36),true,light);
        }
        return count;
    }

    private static int brightenPortalColor(int color,double amount){
        int r=(color>>16)&255,g=(color>>8)&255,b=color&255;
        r=(int)Math.round(r+(255-r)*amount);
        g=(int)Math.round(g+(255-g)*amount);
        b=(int)Math.round(b+(255-b)*amount);
        return 0xFF000000|r<<16|g<<8|b;
    }

    /** Explicit cosmetic transition. Does not certify a gate safe. */
    public static int stabilization(PoseStack pose,MultiBufferSource buffers,Vec3 center,Vec3 right,Vec3 up,
                                    double halfWidth,double halfHeight,double progress,GateAppearance appearance,int light){
        if(appearance==null||!appearance.state().surfaceVisible()||!finite(center)||!finite(right)||!finite(up)
                ||!Double.isFinite(halfWidth)||!Double.isFinite(halfHeight)
                ||halfWidth<.2||halfWidth>3||halfHeight<.3||halfHeight>5)return 0;
        var frame=GateAppearance.stabilization(progress);
        if(frame.opacity()<=0)return 0;
        return mask(pose,buffers,RIM,center,right,up,halfWidth*frame.radiusMultiplier(),
                halfHeight*frame.radiusMultiplier(),EffectMotion.opacity(0xFF91E8DF,frame.opacity()),true,light);
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static int mask(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,Vec3 center,
                            Vec3 right,Vec3 up,double w,double h,int color,boolean emissive,int light){
        return WorldPowerEffects.billboard(pose,buffers,texture,center,right,up,w,h,color,emissive,
                emissive?LightTexture.FULL_BRIGHT:light);
    }
}
