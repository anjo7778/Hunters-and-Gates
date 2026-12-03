package com.huntersandgates.client;

import com.huntersandgates.platform.FamilyVisuals;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Layered licensed masks and faceted geometry. No model is selected by arbitrary file input. */
public final class FamilyGeometry {
    private FamilyGeometry() {}
    /** Reference Minecraft's animated fire atlas; no copied texture or placed fire block. */
    public static void animatedFlame(PoseStack pose,MultiBufferSource buffers,Vec3 at,float width,float height,int color){
        var sprite=Minecraft.getInstance().getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)
                .apply(ResourceLocation.withDefaultNamespace("block/fire_0"));
        pose.pushPose();pose.translate(at.x,at.y,at.z);pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        var vertices=buffers.getBuffer(RenderType.entityCutoutNoCull(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS));
        float[][] points={{-width,0,sprite.getU0(),sprite.getV1()},{width,0,sprite.getU1(),sprite.getV1()},
                {width,height,sprite.getU1(),sprite.getV0()},{-width,height,sprite.getU0(),sprite.getV0()}};
        for(var point:points)vertices.addVertex(pose.last().pose(),point[0],point[1],0).setColor(color|0xff000000)
                .setUv(point[2],point[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose.last(),0,0,1);
        pose.popPose();
    }
    public static void sprite(PoseStack pose,MultiBufferSource buffers,Vec3 at,String glyph,int color,float alpha,float scale,float rotation){
        pose.pushPose();pose.translate(at.x,at.y,at.z);pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());pose.mulPose(Axis.ZP.rotationDegrees(rotation));
        var texture=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/particle/kenney_"+glyph+".png");
        var vertices=buffers.getBuffer(RenderType.entityTranslucentEmissive(texture));
        float r=((color>>16)&255)/255f,g=((color>>8)&255)/255f,b=(color&255)/255f;
        float[][] points={{-scale,-scale,0,1},{scale,-scale,1,1},{scale,scale,1,0},{-scale,scale,0,0}};
        for(float[] p:points)vertices.addVertex(pose.last().pose(),p[0],p[1],0).setColor(r,g,b,Math.max(0,Math.min(1,alpha))).setUv(p[2],p[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(0,0,1);
        pose.popPose();
    }
    public static void crystal(PoseStack pose,MultiBufferSource buffers,Vec3 at,double scale,int color,float alpha){
        Vec3 top=at.add(0,scale,0),bottom=at.add(0,-scale,0);
        Vec3[] rim={at.add(scale*.45,0,0),at.add(0,0,scale*.45),at.add(-scale*.45,0,0),at.add(0,0,-scale*.45)};
        var v=buffers.getBuffer(RenderType.debugQuads());
        for(int i=0;i<4;i++){face(v,pose,top,rim[i],rim[(i+1)%4],rim[(i+1)%4],shade(color,.65+i*.1),alpha);face(v,pose,bottom,rim[(i+1)%4],rim[i],rim[i],shade(color,.55+i*.1),alpha);}
    }
    public static int shade(int color,double brightness){return (int)(((color>>16)&255)*brightness)<<16|(int)(((color>>8)&255)*brightness)<<8|(int)((color&255)*brightness);}
    private static void face(VertexConsumer v,PoseStack pose,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        for(var p:new Vec3[]{a,b,c,d})v.addVertex(pose.last().pose(),(float)p.x,(float)p.y,(float)p.z).setColor((color>>16)&255,(color>>8)&255,color&255,(int)(255*alpha));
    }
    public static void orb(PoseStack pose,MultiBufferSource buffers,FamilyVisuals.Theme theme,double age,float size){
        String shape=theme.shape();
        if(shape.equals("flame")){
            sprite(pose,buffers,new Vec3(0,.1,0),"flame_01",theme.secondary(),1,size*1.8f,(float)age*5);
            sprite(pose,buffers,new Vec3(0,.04,.01),"flame_01",theme.primary(),1,size*1.35f,-(float)age*7);
        }
        if(shape.equals("rock")){
            pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees((float)age*13));pose.mulPose(Axis.XP.rotationDegrees(35));pose.scale(size,size,size);pose.translate(-.5,-.5,-.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.COBBLESTONE.defaultBlockState(),pose,buffers,15728880,OverlayTexture.NO_OVERLAY);pose.popPose();
        }else if(shape.equals("metal")){pose.pushPose();pose.scale(size,size,size);pose.mulPose(Axis.XP.rotationDegrees(90));PowerMeshRenderer.render(1,pose,buffers);pose.popPose();}
        else if(shape.equals("crystal")){pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees((float)age*8));crystal(pose,buffers,Vec3.ZERO,size,theme.primary(),.85f);pose.popPose();}
        else if(shape.equals("void")){crystal(pose,buffers,Vec3.ZERO,size*.7,0x171221,.9f);}
        else if(shape.equals("water")||shape.equals("blood")||shape.equals("venom")){crystal(pose,buffers,Vec3.ZERO,size*.6,theme.primary(),.65f);}
        sprite(pose,buffers,Vec3.ZERO,theme.glyph(),theme.primary(),.8f,size*1.2f,(float)age*5);
        sprite(pose,buffers,Vec3.ZERO,"light_01",theme.secondary(),.6f,size*.65f,0);
        for(int i=0;i<4;i++){
            double a=age*.15+i*Math.PI/2;Vec3 at=new Vec3(Math.cos(a)*size*.65,Math.sin(a*1.3)*size*.4,Math.sin(a)*size*.65);
            sprite(pose,buffers,at,shape.equals("flame")?"flame_01":"spark_01",theme.secondary(),.6f,size*.3f,(float)(a*57));
        }
    }
    public static void sigil(PoseStack pose,MultiBufferSource buffers,FamilyVisuals.Theme theme,float radius,double age,float alpha){
        PowerGeometry.ring(pose,buffers,radius,.03,theme.primary(),alpha*.65f,0,Math.PI*2);
        for(int i=0;i<6;i++){
            double angle=age*.025+i*Math.PI/3;
            Vec3 at=new Vec3(Math.cos(angle)*radius,.2+Math.sin(age*.1+i)*.08,Math.sin(angle)*radius);
            sprite(pose,buffers,at,theme.glyph(),theme.primary(),alpha*.5f,Math.min(.45f,radius*.25f),(float)age*2+i*60);
        }
    }
    public static void shrine(PoseStack pose,MultiBufferSource buffers,float radius){
        for(int side:new int[]{-1,1}){
            pose.pushPose();pose.translate(side*.85,0,-.5);pose.scale(.22f,2,.22f);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.STRIPPED_CRIMSON_STEM.defaultBlockState(),pose,buffers,15728880,OverlayTexture.NO_OVERLAY);pose.popPose();
        }
        for(float height:new float[]{1.55f,1.95f}){
            pose.pushPose();pose.translate(-1.1,height,-.55);pose.scale(2.4f,.18f,.35f);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.CRIMSON_PLANKS.defaultBlockState(),pose,buffers,15728880,OverlayTexture.NO_OVERLAY);pose.popPose();
        }
    }
}
