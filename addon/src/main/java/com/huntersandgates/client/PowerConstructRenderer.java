package com.huntersandgates.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Licensed standalone meshes and animated constructs, independent of player animation. */
public final class PowerConstructRenderer extends EntityRenderer<PowerConstructEntity> {
    private final SansConstructRenderer sans;
    public PowerConstructRenderer(EntityRendererProvider.Context context) {
        super(context);
        sans=new SansConstructRenderer(context);
    }
    @Override public void render(PowerConstructEntity entity, float yaw, float partialTick,
                                 PoseStack pose, MultiBufferSource buffers, int packedLight) {
        if(entity.kind()==PowerConstructEntity.SPELL||entity.kind()==PowerConstructEntity.SPELL_BEAM){FamilySpellRenderer.construct(entity,partialTick,pose,buffers);return;}
        FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"legacy_construct_"+entity.kind());
        if(entity.kind()!=PowerConstructEntity.SWORD){
            pose.pushPose();
            if(entity.kind()==PowerConstructEntity.BLASTER){
                // Fx's mouth locator is 6.5 model pixels above its origin.
                // Keep that mouth on the authoritative beam ray, at a readable scale.
                pose.translate(0,-6.5/16*.6,0);
                pose.scale(.6f,.6f,.6f);
            }
            sans.render(entity,yaw,partialTick,pose,buffers,15728880);
            pose.popPose();
            if(entity.kind()==PowerConstructEntity.BLASTER&&entity.beamLength()>0)
                PowerGeometry.beam(pose,buffers,net.minecraft.world.phys.Vec3.ZERO,entity.visualDirection().scale(entity.beamLength()),.09,0x75eaff,.9f);
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(entity.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
        PowerMeshRenderer.render(entity.getId(),pose,buffers);
        if(!entity.flying())PowerGeometry.ring(pose,buffers,.3,0,com.huntersandgates.platform.FamilyVisuals.get(entity.family()).primary(),.45f,0,Math.PI*2);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, packedLight);
    }
    @Override public ResourceLocation getTextureLocation(PowerConstructEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
