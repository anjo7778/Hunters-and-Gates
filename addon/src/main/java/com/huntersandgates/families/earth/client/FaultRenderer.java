package com.huntersandgates.families.earth.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.earth.FaultField;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/** Server-positioned stone terraces rise in sequence. Native stone art is referenced,
 * not copied. Ordinary world lighting is retained; amber warning rings show charge. */
public final class FaultRenderer extends EntityRenderer<FaultField> {
    public FaultRenderer(EntityRendererProvider.Context context){super(context);}
    public void render(FaultField entity,float yaw,float partial,PoseStack poses,MultiBufferSource buffers,int light){
        int drawn=0;
        for(var cell:entity.cells()){
            var delta=cell.position().subtract(entity.position());double phase=cell.phase()+partial;
            poses.pushPose();poses.translate(delta.x,delta.y+.01,delta.z);
            PowerGeometry.ring(poses,buffers,1.7,.02,0xdba34a,phase<0?.55f:.25f,0,Math.PI*2);
            if(phase>=0&&(entity.terraces()||phase<=20)){
                double growth=Math.min(1,phase/5),decay=entity.terraces()?1:Math.max(0,1-(phase-10)/10);
                for(int layer=0;layer<3;layer++){
                    double width=2.1-layer*.42,height=(.35+layer*.25)*growth*decay;
                    poses.pushPose();poses.translate(-width/2,layer*.32*growth*decay,-width/2);
                    poses.scale((float)width,(float)Math.max(.01,height),(float)width);
                    Minecraft.getInstance().getBlockRenderer().renderSingleBlock((layer==0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState(),poses,buffers,light,OverlayTexture.NO_OVERLAY);
                    poses.popPose();
                }
                drawn++;
            }
            poses.popPose();
        }
        if(drawn>0)FamilyRenderAudit.drawn(entity.sourceAbility(),"earth","rising_stone_terraces");
        if(!entity.cells().isEmpty())FamilyRenderAudit.drawn(entity.sourceAbility(),"earth","ground_nodes_"+entity.cells().size());
    }
    public ResourceLocation getTextureLocation(FaultField entity){return TextureAtlas.LOCATION_BLOCKS;}
}
