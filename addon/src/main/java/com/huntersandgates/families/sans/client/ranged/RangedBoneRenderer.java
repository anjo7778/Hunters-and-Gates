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
        event.registerEntityRenderer(RangedGateRegistration.TYPE.get(),Gate::new);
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
    private static final class Gate extends EntityRenderer<RangedGateController> {
        private final RangedBlasterPresentation blasters;
        Gate(EntityRendererProvider.Context ctx){super(ctx);blasters=new RangedBlasterPresentation(ctx);}
        @Override public ResourceLocation getTextureLocation(RangedGateController gate){return TextureAtlas.LOCATION_BLOCKS;}
        @Override public void render(RangedGateController gate,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
            if(!gate.renderAdmitted())return;
            var origin=gate.position();
            gate.skulls().ifPresent(frame->{
                blasters.draw(gate,gate.sourceAbility(),frame,gate.appearance(),java.util.Optional.empty(),partial,pose,buffers,light);
                for(var n:frame.nodes()){
                    var forward=n.end().subtract(n.origin()).normalize();
                    if(forward.lengthSqr()<.9)continue;
                    var right=forward.cross(Math.abs(forward.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
                    var up=right.cross(forward).normalize();
                    double r=n.kind().radius(frame.fullSize())*(.85+.15*Math.min(1,(n.age()+partial)/8.));
                    var center=n.origin().subtract(origin).subtract(forward.scale(.15));
                    // Shutter arcs turn around the actual paid muzzle. Each
                    // gate flashes independently just before its own pulse.
                    double turn=(n.age()+partial)*.075;
                    double flare=Math.max(0,1-Math.abs(n.charge()-n.age()-partial)/5.);
                    for(int i=0;i<8;i++){
                        double a=turn+i*Math.PI/4,b=a+.52;
                        double outer=r*(1.12+.12*flare);
                        var edge=right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                        var start=center.add(edge.scale(outer));
                        var end=center.add(right.scale(outer*Math.cos(b))).add(up.scale(outer*Math.sin(b)));
                        prism(pose,buffers,start,end,edge.scale(.038),forward.scale(.025),flare>.5?0xFFFFFFFF:0xDF59CCFF);
                    }
                    var prev=center.add(right.scale(r));
                    for(int i=1;i<=16;i++){
                        double theta=i*Math.PI/8;
                        var next=center.add(right.scale(r*Math.cos(theta))).add(up.scale(r*Math.sin(theta)));
                        rod(pose,buffers,prev,next,.028,i%4==0?0xFFF5FAFF:0xBF54DAFF);prev=next;
                    }
                }
            });
            gate.rods().ifPresent(frame->{for(var n:frame.nodes())
                rod(pose,buffers,n.base().subtract(origin),n.tip().subtract(origin),n.kind().radius,n.charging()?0x66FFFFFF:0xFFFFFFFF);
            });
        }
    }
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
