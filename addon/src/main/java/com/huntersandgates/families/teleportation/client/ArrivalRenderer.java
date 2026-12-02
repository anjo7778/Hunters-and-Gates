package com.huntersandgates.families.teleportation.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.teleportation.ArrivalFrames;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Solid return volumes and saved facing guides; no proxy actors or collision changes. */
public final class ArrivalRenderer extends EntityRenderer<ArrivalFrames> {
    public ArrivalRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(ArrivalFrames book,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var frames=book.frames();
        for(int i=0;i<frames.size();i++) {
            var frame=frames.get(i); var base=frame.feet().subtract(book.position());
            int color=frame.state()==0?0x7bcde3:frame.state()==1?0xa6dbc0:0x707888;
            pose.pushPose(); pose.translate(base.x,base.y,base.z);
            PowerGeometry.ring(pose,buffers,.7,.03,color,.7f,0,Math.PI*2); pose.popPose();
            double half=book.bodyWidth()/2.+.05;
            for(int side=0;side<4;side++) {
                var corner=base.add(side<2?-half:half,0,side%2==0?-half:half);
                PowerGeometry.beam(pose,buffers,corner,corner.add(0,book.bodyHeight(),0),.012,color,frame.state()==0?.55f:.2f);
            }
            double angle=Math.toRadians(frame.yaw());
            var end=base.add(-Math.sin(angle)*1.2,.12,Math.cos(angle)*1.2);
            PowerGeometry.beam(pose,buffers,base.add(0,.12,0),end,.04,color,.85f);
            FamilyGeometry.crystal(pose,buffers,base.add(0,book.bodyHeight()+.2,0),.16,color,.7f);
            if(i>0) PowerGeometry.beam(pose,buffers,frames.get(i-1).feet().subtract(book.position()).add(0,.08,0),base.add(0,.08,0),.012,color,.3f);
        }
        if(!frames.isEmpty()) FamilyRenderAudit.drawn(book.sourceAbility(),book.sourceFamily(),"teleportation_arrival_frames_"+frames.size());
        if(book.arrivalActive()) FamilyRenderAudit.drawn(book.arrivalSource(),book.sourceFamily(),"teleportation_confirmed_arrival");
    }
    @Override public ResourceLocation getTextureLocation(ArrivalFrames book) { return TextureAtlas.LOCATION_BLOCKS; }
}
