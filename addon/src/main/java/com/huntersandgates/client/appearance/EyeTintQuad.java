package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EffectMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Bounded head-local two-color mask. Uses native depth testing and the original mask UVs. */
final class EyeTintQuad {
    private EyeTintQuad(){}
    static int draw(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,Vec3 center,
                    double halfWidth,double halfHeight,int first,int second){
        if((first>>>24)==0&&(second>>>24)==0)return 0;
        var quads=EffectMesh.billboard(new EffectMesh.Point(center.x,center.y,center.z),
                new EffectMesh.Point(1,0,0),new EffectMesh.Point(0,-1,0),halfWidth,halfHeight);
        var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(texture,false));
        var transform=pose.last();
        for(var q:quads){
            vertex(out,transform,q.a(),q.normal(),0,0,first);
            vertex(out,transform,q.b(),q.normal(),1,0,second);
            vertex(out,transform,q.c(),q.normal(),1,1,second);
            vertex(out,transform,q.d(),q.normal(),0,1,first);
        }
        return quads.size();
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose pose,EffectMesh.Point point,EffectMesh.Point normal,
                               float u,float v,int color){
        out.addVertex(pose,(float)point.x(),(float)point.y(),(float)point.z()).setColor(color).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose,(float)normal.x(),(float)normal.y(),(float)normal.z());
    }
}
