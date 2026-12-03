package com.huntersandgates.families.sans.client;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.PowerGeometry;
import com.huntersandgates.families.sans.SansCorridorController;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Four visible edges describe the actual four-by-four aperture, including its authoritative orientation. */
public final class SansCorridorRenderer extends EntityRenderer<SansCorridorController> {
    public SansCorridorRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(SansCorridorController source,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(!source.renderAdmitted())return;
        float alpha=source.visualRemaining()<20?.4f+(float)(Math.sin((source.tickCount+partial)*.8)+1)*.25f:.8f;
        for(var endpoint:source.visualEndpoints()){
            Vec3 bottom=endpoint.feet().subtract(source.position()),side=endpoint.right().scale(2);
            Vec3 a=bottom.subtract(side),b=bottom.add(side),c=b.add(0,4,0),d=a.add(0,4,0);
            PowerGeometry.beam(pose,buffers,a,b,.025,0x65ebff,alpha);PowerGeometry.beam(pose,buffers,b,c,.025,0x65ebff,alpha);
            PowerGeometry.beam(pose,buffers,c,d,.025,0x65ebff,alpha);PowerGeometry.beam(pose,buffers,d,a,.025,0x65ebff,alpha);
            for(int i=0;i<3;i++){
                double y=Math.floorMod(source.tickCount+i*17,60)/15.0;
                PowerGeometry.beam(pose,buffers,a.add(0,y,0),b.add(0,y,0),.008,0x65ebff,alpha*.12f);
            }
        }
        if(!source.visualEndpoints().isEmpty())FamilyRenderAudit.drawn(source.sourceAbility(),"sans","bounded_corridor_apertures");
    }
    @Override public ResourceLocation getTextureLocation(SansCorridorController source){return TextureAtlas.LOCATION_BLOCKS;}
}
