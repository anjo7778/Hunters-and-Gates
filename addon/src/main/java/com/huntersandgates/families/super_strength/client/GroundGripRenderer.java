package com.huntersandgates.families.super_strength.client;
import com.huntersandgates.client.*;
import com.huntersandgates.families.super_strength.GroundGrip;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
/** Original contact-brace geometry around actual actor bodies; native animations stay in control. */
public final class GroundGripRenderer extends EntityRenderer<GroundGrip> {
    public GroundGripRenderer(EntityRendererProvider.Context context){super(context);}
    public void render(GroundGrip grip,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var owner=grip.ownerEntity();var target=grip.targetEntity();if(owner==null||target==null)return;
        Vec3 start=owner.getEyePosition(partial).add(0,-.45,0).subtract(grip.position());
        Vec3 end=target.getBoundingBox().getCenter().subtract(grip.position());
        Vec3 side=end.subtract(start).cross(new Vec3(0,1,0)).normalize().scale(.22);
        for(int sign:new int[]{-1,1}){
            Vec3 hand=start.add(side.scale(sign)),contact=end.add(side.scale(sign*1.6));
            PowerGeometry.beam(pose,buffers,hand,contact,.025,0xE89B58,.8f);
            PowerGeometry.beam(pose,buffers,contact.add(0,-.24,0),contact.add(0,.24,0),.04,0xFFE1B5,.8f);
        }
        FamilyRenderAudit.drawn(grip.sourceAbility(),"super_strength","ground_grip");
    }
    public ResourceLocation getTextureLocation(GroundGrip grip){return TextureAtlas.LOCATION_BLOCKS;}
}
