package com.huntersandgates.families.poison.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.poison.CorrosiveGlob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Original irregular droplet and impact cage; fixed finite geometry. */
public final class CorrosiveGlobRenderer extends EntityRenderer<CorrosiveGlob> {
    public CorrosiveGlobRenderer(EntityRendererProvider.Context context){super(context);}
    public void render(CorrosiveGlob glob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        double age=glob.visualAge()+partial;
        double radius=glob.impacted()?.7:.18;
        for(int axis=0;axis<3;axis++) {
            Vec3 previous=null;
            for(int i=0;i<=12;i++) {
                double angle=i*Math.PI/6;
                double r=radius*(1+.16*Math.sin(angle*3+age*.3));
                double a=Math.cos(angle)*r,b=Math.sin(angle)*r;
                Vec3 point=axis==0?new Vec3(a,b,0):axis==1?new Vec3(a,0,b):new Vec3(0,a,b);
                if(previous!=null)PowerGeometry.beam(pose,buffers,previous,point,.025,axis==1?0xB8ED4D:0x77B83E,.8f);
                previous=point;
            }
        }
        FamilyRenderAudit.drawn(glob.sourceAbility(),"poison",glob.impacted()?"corrosive_impact":"corrosive_glob");
    }
    public ResourceLocation getTextureLocation(CorrosiveGlob glob){return TextureAtlas.LOCATION_BLOCKS;}
}
