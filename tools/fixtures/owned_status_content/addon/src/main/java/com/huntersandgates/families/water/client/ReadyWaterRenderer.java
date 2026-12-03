package com.huntersandgates.families.water.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.water.ReadyWaterCells;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Synthetic API proof using existing first-party procedural geometry, not final Water art. */
public final class ReadyWaterRenderer extends EntityRenderer<ReadyWaterCells> {
    public ReadyWaterRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(ReadyWaterCells entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        int drawn=0;
        for(var node:entity.nodes()){
            var offset=node.subtract(entity.position());pose.pushPose();pose.translate(offset.x,offset.y,offset.z);
            PowerGeometry.ring(pose,buffers,.2,.02,0x4fdfff,.8f,0,Math.PI*2);
            PowerGeometry.beam(pose,buffers,new net.minecraft.world.phys.Vec3(0,-.2,0),new net.minecraft.world.phys.Vec3(0,.2,0),.035,0x4fdfff,.8f);
            pose.popPose();drawn++;
        }
        if(drawn==9)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.sourceFamily(),"ready_nine_cells");
    }
    @Override public ResourceLocation getTextureLocation(ReadyWaterCells entity){return TextureAtlas.LOCATION_BLOCKS;}
}
