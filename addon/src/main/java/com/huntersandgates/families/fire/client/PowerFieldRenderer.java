package com.huntersandgates.families.fire.client;

import com.huntersandgates.client.*;

import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.platform.FamilyVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Layered licensed fire masks form actual server-positioned columns, wards and storm corridors. */
public final class PowerFieldRenderer extends EntityRenderer<PowerFieldEntity> {
    public PowerFieldRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(PowerFieldEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var theme=FamilyVisuals.get(entity.family());int drawn=0,active=0;
        for(var cell:entity.cells()){
            if(cell.role()==PowerFieldEntity.SPENT)continue;drawn++;Vec3 center=cell.position().subtract(entity.position());
            boolean safe=cell.role()==3,ward=cell.role()==PowerFieldEntity.WARD;double age=cell.age()+partial;
            int primary=ward?0xffd45e:entity.mode().equals("primordial")?0xffe6a1:theme.primary();
            pose.pushPose();pose.translate(center.x,center.y,center.z);
            PowerGeometry.ring(pose,buffers,cell.radius(),.02,primary,.55f,0,Math.PI*2);
            if(age<0||safe){FamilyGeometry.sigil(pose,buffers,theme,cell.radius(),age,.35f);}
            else{
                active++;int layers=ward?1:3;float height=ward?.8f:cell.height();
                for(int i=0;i<layers;i++){
                    double phase=age*.14+i*2.4;float scale=cell.radius()*(.85f-i/(float)(layers+2));
                    Vec3 at=new Vec3(Math.sin(phase)*.12*scale,height*i/layers,Math.cos(phase)*.12*scale);
                    FamilyGeometry.animatedFlame(pose,buffers,at,scale,height/layers*1.25f,entity.mode().equals("primordial")?0xfff0ca:0xffffff);
                    FamilyGeometry.sprite(pose,buffers,at.add(0,.3,0),"light_01",primary,.35f,scale*1.3f,0);
                }
                FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"animated_native_flame");
            }
            pose.popPose();
        }
        if(drawn>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"field_cells_"+drawn);
        if(active>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"active_field_cells_"+active);
    }
    @Override public ResourceLocation getTextureLocation(PowerFieldEntity entity){return TextureAtlas.LOCATION_BLOCKS;}
}
