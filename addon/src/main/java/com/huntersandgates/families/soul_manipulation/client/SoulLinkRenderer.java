package com.huntersandgates.families.soul_manipulation.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.soul_manipulation.SoulLinks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class SoulLinkRenderer extends EntityRenderer<SoulLinks> {
    public SoulLinkRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(SoulLinks links,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        boolean drawn=false,hollowDrawn=false;
        for(int i=0;i<3;i++)if(links.active(i)) {
            var start=links.point(i,0).subtract(links.position());var end=links.point(i,1).subtract(links.position());
            int color=links.hollow(i)?0xf7c56b:links.pinned(i)?0xebbcff:0x54f2de;
            if(links.mode().equals("trace"))PowerGeometry.beam(pose,buffers,start,end,.014,color,.65f);
            if(links.subject(i)!=null) {
                var center=links.subject(i).getBoundingBox().getCenter().subtract(links.position());
                Vec3 previous=center.add(0,.35,0);
                for(int j=1;j<=16;j++) {
                    double angle=j*Math.PI/8;
                    var next=center.add(Math.sin(angle)*.23,Math.cos(angle)*.35,Math.sin(angle*2)*.09);
                    if(!links.hollow(i)||j%2==0)PowerGeometry.beam(pose,buffers,previous,next,.009,color,.85f);
                    previous=next;
                }
                drawn=true;hollowDrawn|=links.hollow(i);
                if(links.pinned(i))PowerGeometry.beam(pose,buffers,start,center,.008,0xebbcff,.7f);
            }
        }
        if(drawn)FamilyRenderAudit.drawn(links.sourceAbility(),links.sourceFamily(),"soul_identity_links");
        if(hollowDrawn)FamilyRenderAudit.drawn(links.sourceAbility(),links.sourceFamily(),"soul_hollow_image");
    }
    @Override public ResourceLocation getTextureLocation(SoulLinks entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
