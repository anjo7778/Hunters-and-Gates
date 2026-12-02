package com.huntersandgates.families.mind_manipulation.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.mind_manipulation.CognitionLinks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class CognitionRenderer extends EntityRenderer<CognitionLinks> {
    public CognitionRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(CognitionLinks entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        int drawn=0;
        for (int slot=0;slot<3;slot++) {
            if (!entity.active(slot) || !(entity.target(slot) instanceof LivingEntity target)) continue;
            var end=target.getEyePosition().subtract(entity.position()).add(0,.25,0);
            var start=new Vec3(0,1.4,0);
            Vec3 previous=start;
            for (int segment=1;segment<=6;segment++) {
                double t=segment/6.;
                var point=start.lerp(end,t).add(Math.sin(t*Math.PI*4+entity.tickCount*.07)*.12,Math.sin(t*Math.PI)*.3,0);
                PowerGeometry.beam(pose,buffers,previous,point,.008,entity.reading()?0xd6bf79:0xb36be5,.6f);
                previous=point;
            }
            for(int corner=0;corner<4;corner++) {
                double side=corner<2?-1:1;
                var from=end.add(side*.22,(corner%2==0?-.12:.12),0);
                PowerGeometry.beam(pose,buffers,from,from.add(-side*.12,0,0),.01,0xe3c18c,.9f);
            }
            drawn++;
        }
        if(drawn>0) FamilyRenderAudit.drawn(entity.sourceAbility(),entity.sourceFamily(),"cognition_attention_knots");
    }
    @Override public ResourceLocation getTextureLocation(CognitionLinks entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
