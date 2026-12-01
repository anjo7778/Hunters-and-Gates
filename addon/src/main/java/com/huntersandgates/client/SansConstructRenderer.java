package com.huntersandgates.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.EffectMotion;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import software.bernie.geckolib.util.Color;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/** MIT FxUndertale art, animated by the already-pinned GeckoLib; no donor mod or item. */
public final class SansConstructRenderer extends GeoEntityRenderer<PowerConstructEntity>{
    private static ResourceLocation resource(String path){return ResourceLocation.fromNamespaceAndPath("huntersgates",path);}
    public SansConstructRenderer(EntityRendererProvider.Context context){
        super(context,new GeoModel<>(){
            private String name(PowerConstructEntity e){return e.kind()==PowerConstructEntity.BLASTER?"gaster_blaster":"bone";}
            @Override public ResourceLocation getModelResource(PowerConstructEntity e){return resource("geo/sans/"+name(e)+".geo.json");}
            @Override public ResourceLocation getTextureResource(PowerConstructEntity e){return resource("textures/entity/sans/"+name(e)+".png");}
            @Override public ResourceLocation getAnimationResource(PowerConstructEntity e){return resource("animations/sans/"+name(e)+".animation.json");}
        });
        addRenderLayer(new GeoRenderLayer<>(this){
            @Override public void render(PoseStack pose,PowerConstructEntity e,BakedGeoModel model,RenderType type,MultiBufferSource buffers,VertexConsumer vertices,float partial,int light,int overlay){
                if(e.kind()==PowerConstructEntity.BONE){
                    // Same animated model/UVs, independent translucent emission.
                    // Keep the base dark material visible and omit only this optional layer on Low.
                    if(ClientVisualSettings.quality().glowPlanes()>0){
                        RenderType glow=RenderType.entityTranslucentEmissive(resource("textures/entity/sans/bone.png"),false);
                        int tint=EffectMotion.opacity(e.visualAppearance().glowArgb(SansAppearance.Channel.BONE_GLOW),.35);
                        getRenderer().reRender(model,pose,buffers,e,glow,buffers.getBuffer(glow),partial,15728880,overlay,tint);
                    }
                    return;
                }
                if(e.kind()!=PowerConstructEntity.BLASTER)return;
                RenderType eyes=RenderType.eyes(resource("textures/entity/sans/gaster_blaster_eyes.png"));
                getRenderer().reRender(model,pose,buffers,e,eyes,buffers.getBuffer(eyes),partial,15728880,overlay,e.visualAppearance().glowArgb(SansAppearance.Channel.EYE));
            }
        });
    }
    @Override public Color getRenderColor(PowerConstructEntity e,float partialTick,int packedLight){
        var channel=e.kind()==PowerConstructEntity.BLASTER?SansAppearance.Channel.SKULL:SansAppearance.Channel.BONE;
        return new Color(e.visualAppearance().opaqueArgb(channel));
    }
    @Override protected void applyRotations(PowerConstructEntity e,PoseStack pose,float age,float yaw,float partial){
        if(e.kind()==PowerConstructEntity.BLASTER){
            // Entity.face uses atan2(+x,z), unlike Minecraft body yaw. Rotate
            // the skull's -Z muzzle from the exact synchronized beam ray.
            var direction=e.visualDirection();
            var rotation=com.huntersandgates.families.sans.SansAim.rotation(direction.x,direction.y,direction.z);
            var before=SansAimAudit.before(pose);
            pose.mulPose(Axis.YP.rotationDegrees(rotation.yawDegrees()));
            pose.mulPose(Axis.XP.rotationDegrees(rotation.pitchDegrees()));
            SansAimAudit.drawn(e,pose,before);
        }else{
            pose.mulPose(Axis.YP.rotationDegrees(180-e.getYRot()));pose.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
        }
    }
}
