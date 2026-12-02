package com.huntersandgates.families.poison.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.poison.AdhesiveGlob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A small viscous pellet becomes a grounded ankle lattice on actual contact. */
public final class AdhesiveGlobRenderer extends EntityRenderer<AdhesiveGlob> {
    public AdhesiveGlobRenderer(EntityRendererProvider.Context context){super(context);}
    public void render(AdhesiveGlob glob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        double age=glob.visualAge()+partial;
        if(glob.phase()==1){
            for(int ring=0;ring<2;ring++){
                Vec3 previous=null;
                for(int i=0;i<=16;i++){
                    double angle=i*Math.PI/8,radius=(ring==0?.43:.28)*(1+.08*Math.sin(angle*5+age*.1));
                    Vec3 point=new Vec3(Math.cos(angle)*radius,ring==0?-.06:.25,Math.sin(angle)*radius);
                    if(previous!=null)PowerGeometry.beam(pose,buffers,previous,point,.035,ring==0?0xA5C93C:0xC5EB64,.8f);
                    previous=point;
                }
            }
            for(int i=0;i<8;i++){
                double angle=i*Math.PI/4;
                PowerGeometry.beam(pose,buffers,new Vec3(Math.cos(angle)*.43,-.06,Math.sin(angle)*.43),
                        new Vec3(Math.cos(angle+.3)*.28,.25,Math.sin(angle+.3)*.28),.03,0x91B32B,.8f);
            }
        }else{
            double radius=glob.phase()==0?.17:.35;
            for(int axis=0;axis<3;axis++){
                Vec3 previous=null;
                for(int i=0;i<=12;i++){
                    double angle=i*Math.PI/6,r=radius*(1+.15*Math.sin(angle*3+age*.25));
                    double a=Math.cos(angle)*r,b=Math.sin(angle)*r;
                    Vec3 point=axis==0?new Vec3(a,b,0):axis==1?new Vec3(a,0,b):new Vec3(0,a,b);
                    if(previous!=null)PowerGeometry.beam(pose,buffers,previous,point,.035,0xB1D94F,.8f);
                    previous=point;
                }
            }
        }
        FamilyRenderAudit.drawn(glob.sourceAbility(),"poison",glob.phase()==0?"adhesive_flight":glob.phase()==1?"adhesive_bond":"adhesive_miss");
    }
    public ResourceLocation getTextureLocation(AdhesiveGlob glob){return TextureAtlas.LOCATION_BLOCKS;}
}
