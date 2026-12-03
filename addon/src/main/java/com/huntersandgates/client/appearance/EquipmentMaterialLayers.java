package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EquipmentAppearance;
import com.huntersandgates.appearance.EquipmentUvMesh;
import com.huntersandgates.appearance.EffectMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * UV-bound material and emissive layers on explicitly authored geometry.
 * Caller owns the model's animated pose, UV compatibility, and buffer lifetime.
 * Not a global item or armor replacement. Use the material pass only on
 * a neutral, designated surface, and retain all other original model layers.
 */
public final class EquipmentMaterialLayers {
    private EquipmentMaterialLayers(){}
    public static final ResourceLocation PLATE_MATERIAL=resource("plate_material"),PLATE_EMISSION=resource("plate_emission");
    private static ResourceLocation resource(String name){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","textures/appearance/equipment/"+name+".png");
    }
    public record Counts(int material,int emission){}
    public static Counts render(PoseStack pose,MultiBufferSource buffers,EquipmentUvMesh mesh,
                                ResourceLocation material,ResourceLocation emission,
                                EquipmentAppearance appearance,double ticks,int light){
        if(mesh==null||appearance==null||appearance.kind()==EquipmentAppearance.Kind.UNKNOWN)
            return new Counts(0,0);
        int m=0,e=0;
        if(material!=null)m=draw(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(material)),mesh,
                appearance.materialTintArgb(),light,0);
        if(emission!=null&&appearance.hasElementalEffect())
            e=draw(pose,buffers.getBuffer(RenderType.entityTranslucentEmissive(emission,false)),mesh,
                    EffectMotion.opacity(appearance.element().argb(),appearance.pulse(ticks)),
                    LightTexture.FULL_BRIGHT,.002);
        return new Counts(m,e);
    }
    private static int draw(PoseStack pose,VertexConsumer out,EquipmentUvMesh mesh,int color,int light,double offset){
        var transform=pose.last();
        for(var face:mesh.faces()){
            var normal=face.normal();
            for(var vertex:face.vertices()){
                var p=vertex.position().add(normal.scale(offset));
                out.addVertex(transform,(float)p.x(),(float)p.y(),(float)p.z())
                        .setColor(color).setUv(vertex.u(),vertex.v()).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light).setNormal(transform,(float)normal.x(),(float)normal.y(),(float)normal.z());
            }
        }
        return mesh.faces().size();
    }
}
