package com.huntersandgates.families.time.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.time.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Individual pending clocks and actual committed outcomes; the world continues to tick normally. */
public final class TimeRenderer extends EntityRenderer<ChronalWindow> {
    public TimeRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(ChronalWindow field,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var moments=field.moments(); if(moments.isEmpty()) return;
        for(int i=0;i<moments.size();i++) {
            var moment=moments.get(i); Vec3 at=new Vec3((i-(moments.size()-1)/2.0)*1.8,1+(i%2)*.3,0);
            int color=moment.consumed() ? moment.confirmed()?0xa7e1c2:0x6c7283
                    : moment.kind()==TemporalSchedule.Kind.STRIKE?0xf6b765:0x83e9ff;
            double remaining=Math.max(0,Math.min(1,(moment.due()-field.visualAge()-partial)/(double)moment.due()));
            pose.pushPose(); pose.translate(at.x,at.y,at.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation()); pose.mulPose(Axis.XP.rotationDegrees(90));
            PowerGeometry.ring(pose,buffers,.7,0,0x233d4f,.45f,0,Math.PI*2);
            if(!moment.consumed()) PowerGeometry.ring(pose,buffers,.72,.01,color,.9f,-Math.PI/2,-Math.PI/2+Math.PI*2*remaining);
            for(int tick=0;tick<12;tick++) {
                double angle=tick*Math.PI/6; Vec3 a=new Vec3(Math.cos(angle)*.58,0,Math.sin(angle)*.58);
                PowerGeometry.beam(pose,buffers,a,a.scale(1.13),.012,color,.7f);
            }
            Vec3 needle=new Vec3(Math.cos(remaining*Math.PI*2-Math.PI/2)*.48,0,Math.sin(remaining*Math.PI*2-Math.PI/2)*.48);
            if(!moment.consumed()) PowerGeometry.beam(pose,buffers,Vec3.ZERO,needle,.025,color,.9f);
            pose.popPose();
            FamilyGeometry.crystal(pose,buffers,at,.22,color,.8f);
            if(!moment.consumed()) PowerGeometry.beam(pose,buffers,at,moment.lastSeen().subtract(field.position()),.012,color,.25f);
        }
        FamilyRenderAudit.drawn(field.sourceAbility(),field.sourceFamily(),"time_moments_"+moments.size());
        if(moments.stream().anyMatch(moment -> !moment.consumed())) FamilyRenderAudit.drawn(field.sourceAbility(),field.sourceFamily(),"time_pending_window");
        if(moments.stream().anyMatch(ChronalWindow.Moment::consumed)) FamilyRenderAudit.drawn(field.sourceAbility(),field.sourceFamily(),"time_resolved_window");
        if(field.reorderActive()) FamilyRenderAudit.drawn(field.reorderSource(),field.sourceFamily(),"time_reordered_moments");
    }
    @Override public ResourceLocation getTextureLocation(ChronalWindow field) { return TextureAtlas.LOCATION_BLOCKS; }
}
