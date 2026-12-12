package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Code-native rod and joint silhouette. Gameplay colors cannot be recolored
 * by the cosmetic eye palette or disappear at Low visual quality. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class RangedBoneRenderer extends EntityRenderer<RangedBoneController> {
    public RangedBoneRenderer(EntityRendererProvider.Context context){super(context);}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(RangedBoneRegistration.TYPE.get(),RangedBoneRenderer::new);
        event.registerEntityRenderer(RangedBoneRegistration.CORE.get(),Core::new);
        event.registerEntityRenderer(RangedGravityRegistration.TYPE.get(),GravityAnchor::new);
        event.registerEntityRenderer(RangedShortcutRegistration.TYPE.get(),ShortcutAnchor::new);
        event.registerEntityRenderer(RangedFlightRegistration.TYPE.get(),net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(RangedEyeRegistration.TYPE.get(),net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(RangedManifestRegistration.TYPE.get(),net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(RangedVerdictRegistration.TYPE.get(),net.minecraft.client.renderer.entity.NoopRenderer::new);
    }
    @Override public void render(RangedBoneController source,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!source.renderAdmitted())return;
        source.frame().ifPresent(frame->{for(var node:frame.nodes()){
            int rgb=switch(node.color()){case WHITE->0xFFFFFF;case BLUE->0x35BBFF;case ORANGE->0xFF9A20;};
            int color=(node.charging()?0x66000000:0xFF000000)|rgb;
            var a=node.base().subtract(source.position());var b=node.tip().subtract(source.position());
            rod(pose,buffers,a,b,node.kind().radius,color);
        }});
    }
    @Override public ResourceLocation getTextureLocation(RangedBoneController source){return TextureAtlas.LOCATION_BLOCKS;}
    private static void rod(PoseStack pose,MultiBufferSource buffers,Vec3 a,Vec3 b,double radius,int color){
        var direction=b.subtract(a);if(direction.lengthSqr()<1e-8)return;direction=direction.normalize();
        var axis=Math.abs(direction.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0);
        var right=direction.cross(axis).normalize().scale(radius*.5);var up=direction.cross(right).normalize().scale(radius*.5);
        prism(pose,buffers,a,b,right,up,color);
        // Paired knobs remain within the actual radius envelope.
        var end=direction.scale(Math.min(radius,b.distanceTo(a)*.15));
        prism(pose,buffers,a,a.add(end),right.scale(1.35),up.scale(1.35),color);
        prism(pose,buffers,b.subtract(end),b,right.scale(1.35),up.scale(1.35),color);
    }
    private static void prism(PoseStack pose,MultiBufferSource buffers,Vec3 a,Vec3 b,Vec3 x,Vec3 y,int color){
        var out=buffers.getBuffer(RenderType.lightning());var p=pose.last().pose();
        Vec3[] v={a.add(x).add(y),a.subtract(x).add(y),a.subtract(x).subtract(y),a.add(x).subtract(y),
                b.add(x).add(y),b.subtract(x).add(y),b.subtract(x).subtract(y),b.add(x).subtract(y)};
        int[][] faces={{0,1,5,4},{1,2,6,5},{2,3,7,6},{3,0,4,7},{3,2,1,0},{4,5,6,7}};
        for(var face:faces)for(int i:face)out.addVertex(p,(float)v[i].x,(float)v[i].y,(float)v[i].z).setColor(color);
    }
    /** The anchor is invisible; actual paid sigil/tether effects are rendered
     * by the original effect renderer. It is never an extra attacking entity. */
    private static final class GravityAnchor extends EntityRenderer<RangedGravityController> {
        GravityAnchor(EntityRendererProvider.Context context){super(context);}
        @Override public ResourceLocation getTextureLocation(RangedGravityController source){return TextureAtlas.LOCATION_BLOCKS;}
    }
    private static final class ShortcutAnchor extends EntityRenderer<RangedShortcutController> {
        ShortcutAnchor(EntityRendererProvider.Context context){super(context);}
        @Override public ResourceLocation getTextureLocation(RangedShortcutController source){return TextureAtlas.LOCATION_BLOCKS;}
    }
    private static final class Core extends EntityRenderer<RangedPrisonCore> {
        Core(EntityRendererProvider.Context context){super(context);}
        @Override public void render(RangedPrisonCore core,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
            if(core.integrity()>0)rod(pose,buffers,new Vec3(0,.1,0),new Vec3(0,.7,0),.3,0xFFFFE8A8);
            super.render(core,yaw,partial,pose,buffers,light);
        }
        @Override public ResourceLocation getTextureLocation(RangedPrisonCore source){return TextureAtlas.LOCATION_BLOCKS;}
    }
}
