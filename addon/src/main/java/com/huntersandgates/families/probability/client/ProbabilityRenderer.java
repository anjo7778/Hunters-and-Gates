package com.huntersandgates.families.probability.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.probability.FateLedger;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Actual pending, failed and consumed alternatives. A coin's state never invents a damage receipt. */
public final class ProbabilityRenderer extends EntityRenderer<FateLedger> {
    private static final int[] COLORS={0x66616b,0xffd76b,0xe36a85,0x8ce2bf,0x928ca8,0x7996bd};
    public ProbabilityRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(FateLedger field,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var slots=field.slots(); if(slots.isEmpty()) return;
        double age=field.tickCount+partial;
        for(int i=0;i<slots.size();i++) {
            var slot=slots.get(i); double angle=i*Math.PI*2/slots.size()+age*.025;
            Vec3 at=new Vec3(Math.cos(angle)*1.1,Math.sin(age*.06+i)*.12,Math.sin(angle)*1.1);
            int color=COLORS[slot.state()]; float alpha=slot.state()==0 || slot.state()==4?.25f:.85f;
            pose.pushPose(); pose.translate(at.x,at.y,at.z); pose.mulPose(Axis.YP.rotationDegrees((float)age*2+i*120));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            PowerGeometry.ring(pose,buffers,.42,0,color,alpha,0,Math.PI*2);
            PowerGeometry.ring(pose,buffers,.32,0,color,alpha*.65f,0,Math.PI*2);
            pose.popPose();
            FamilyGeometry.crystal(pose,buffers,at,.3,color,alpha);
            if(slot.state()==1) {
                Vec3 end=slot.lastSeen().subtract(field.position());
                PowerGeometry.beam(pose,buffers,at,end,.012,color,.3f);
                FamilyGeometry.sprite(pose,buffers,end,"star_01",color,.65f,.28f,(float)age*2);
            } else if(slot.state()==2 || slot.state()==5) {
                PowerGeometry.beam(pose,buffers,at.add(-.3,-.3,0),at.add(.3,.3,0),.035,color,.8f);
                PowerGeometry.beam(pose,buffers,at.add(-.3,.3,0),at.add(.3,-.3,0),.035,color,.8f);
            }
        }
        FamilyRenderAudit.drawn(field.sourceAbility(),field.sourceFamily(),"probability_slots_"+slots.size());
        if(field.charged()) FamilyRenderAudit.drawn(field.sourceAbility(),field.sourceFamily(),"probability_charged_window");
        if(slots.stream().anyMatch(slot -> slot.state()==2 || slot.state()==3 || slot.state()==5))
            FamilyRenderAudit.drawn(field.sourceAbility(),field.sourceFamily(),"probability_settled_window");
        if(field.resolveActive()) FamilyRenderAudit.drawn(field.resolveSource(),field.sourceFamily(),"probability_resolved_outcome");
    }
    @Override public ResourceLocation getTextureLocation(FateLedger field) { return TextureAtlas.LOCATION_BLOCKS; }
}
