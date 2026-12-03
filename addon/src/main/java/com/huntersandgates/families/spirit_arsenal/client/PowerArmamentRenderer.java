package com.huntersandgates.families.spirit_arsenal.client;

import com.huntersandgates.client.*;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.FamilyVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Cached, originally licensed weapon geometry follows the server's conserved blade positions. */
public final class PowerArmamentRenderer extends EntityRenderer<PowerArmamentEntity> {
    public PowerArmamentRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public void render(PowerArmamentEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var theme=FamilyVisuals.get(entity.family());int visible=0,flying=0,guards=0;
        var blades=entity.blades();float blend=entity.interpolation(partial);
        for(int index=0;index<blades.size();index++){
            var blade=blades.get(index);
            if(blade.role()==PowerArmamentEntity.SPENT)continue;visible++;
            boolean moving=blade.role()==PowerArmamentEntity.FLYING||blade.role()==PowerArmamentEntity.RETURNING;
            if(blade.role()==PowerArmamentEntity.FLYING)flying++;
            if(blade.role()==PowerArmamentEntity.GUARD)guards++;
            var previous=entity.previousBlade(index);
            Vec3 origin=previous.position().lerp(blade.position(),blend).subtract(entity.position());
            Vec3 direction=previous.direction().lerp(blade.direction(),blend).normalize();
            pose.pushPose();pose.translate(origin.x,origin.y,origin.z);
            if(moving)PowerGeometry.beam(pose,buffers,Vec3.ZERO,direction.scale(-1.25),.035,theme.secondary(),.7f);
            pose.mulPose(Axis.YP.rotationDegrees((float)(Mth.atan2(direction.x,direction.z)*180/Math.PI)));
            pose.mulPose(Axis.XP.rotationDegrees((float)(-Mth.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z))*180/Math.PI)));
            PowerMeshRenderer.renderSolid(blade.variant(),pose,buffers);
            if(!moving){
                pose.mulPose(Axis.XP.rotationDegrees(90));
                PowerGeometry.ring(pose,buffers,blade.role()==PowerArmamentEntity.GUARD?.45:.3,0,theme.primary(),.6f,0,Math.PI*2);
                if(entity.visualAge()<entity.chargeTicks())FamilyGeometry.sprite(pose,buffers,Vec3.ZERO,"spark_01",theme.secondary(),.8f,.25f,entity.visualAge()*7);
            }
            pose.popPose();
        }
        if(visible>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"armament_blades_"+visible);
        if(flying>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"armament_flying_"+flying);
        if(guards>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"armament_guards_"+guards);
    }
    @Override public ResourceLocation getTextureLocation(PowerArmamentEntity entity){return TextureAtlas.LOCATION_BLOCKS;}
}
