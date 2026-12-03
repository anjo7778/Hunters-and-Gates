package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EquipmentAppearance;
import com.huntersandgates.appearance.EffectMotion;
import com.huntersandgates.appearance.SansEffectTexture;
import com.huntersandgates.appearance.VisualQuality;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Decorative attached masks, not a global item renderer. The caller supplies
 * the exact equipment-local center and surface axes after its own animation.
 * No geometry, skeleton, damage, enchantment glint or item metadata is replaced.
 */
public final class EquipmentVisualRenderer {
    private EquipmentVisualRenderer(){}
    public static final ResourceLocation RUNES=resource("rune_strip"),SOCKET=resource("socket");
    private static ResourceLocation resource(String name){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/appearance/equipment/"+name+".png");
    }
    public record Counts(int core,int extra){public int total(){return core+extra;}}
    private static final Counts EMPTY=new Counts(0,0);

    /**
     * For weapon blades, armor panels or gem sockets: a neutral, explicitly
     * attached flat effect. Width/height are local half-extents.
     * Use real UV emissive masks for arbitrary curved models, not this decal.
     */
    public static Counts render(PoseStack pose,MultiBufferSource buffers,Vec3 center,Vec3 right,Vec3 up,
                                double halfWidth,double halfHeight,double ticks,
                                EquipmentAppearance appearance,VisualQuality quality,int light){
        if(appearance==null||quality==null||!appearance.hasElementalEffect()
                ||!finite(center)||!finite(right)||!finite(up)||!Double.isFinite(halfWidth)||!Double.isFinite(halfHeight)
                ||halfWidth<.01||halfHeight<.01||halfWidth>2||halfHeight>2)return EMPTY;
        Vec3 r=right.normalize(),u=up.subtract(r.scale(up.dot(r))).normalize();
        if(r.lengthSqr()<.5||u.lengthSqr()<.5)return EMPTY;
        ResourceLocation texture=appearance.kind()==EquipmentAppearance.Kind.WEAPON?RUNES:SOCKET;
        int color=appearance.element().argb();
        double pulse=appearance.pulse(ticks);
        int core=mask(pose,buffers,texture,center,r,u,halfWidth,halfHeight,color);
        if(core==0)return EMPTY;
        int extra=0;
        int budget=appearance.optionalLayers(quality);
        if(budget>0)extra+=mask(pose,buffers,SansEffectTexture.AURA.location(),center,r,u,
                halfWidth*1.55,halfHeight*1.22,EffectMotion.opacity(color,pulse*.28));
        if(budget>1)extra+=mask(pose,buffers,SansEffectTexture.SPARK.location(),
                center.add(u.scale(halfHeight*.68)),r,u,halfWidth*.6,halfWidth*.6,
                EffectMotion.opacity(color,pulse*.8));
        if(budget>2)extra+=mask(pose,buffers,SansEffectTexture.SPARK.location(),
                center.subtract(u.scale(halfHeight*.68)),r,u,halfWidth*.6,halfWidth*.6,
                EffectMotion.opacity(color,pulse*.65));
        return new Counts(core,extra);
    }

    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static int mask(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,
                            Vec3 c,Vec3 r,Vec3 u,double w,double h,int color){
        return WorldPowerEffects.billboard(pose,buffers,texture,c,r,u,w,h,color,true,LightTexture.FULL_BRIGHT);
    }
}
