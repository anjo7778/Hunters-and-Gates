package com.huntersandgates.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.PowerEffectStyle;
import com.huntersandgates.client.appearance.AnimatedPowerEffects;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import com.huntersandgates.client.appearance.WorldPowerEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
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
        if(!entity.renderAdmitted())return;
        if(entity.kind()==PowerConstructEntity.SPELL||entity.kind()==PowerConstructEntity.SPELL_BEAM){FamilySpellRenderer.construct(entity,partialTick,pose,buffers);return;}
        FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"legacy_construct_"+entity.kind());
        if(entity.kind()!=PowerConstructEntity.SWORD){
            pose.pushPose();
            Vec3 muzzleOffset=entity.muzzlePosition().subtract(entity.position());
            pose.translate(muzzleOffset.x,muzzleOffset.y,muzzleOffset.z);
            pose.pushPose();
            if(entity.kind()==PowerConstructEntity.BONE){float scale=entity.boneScale();pose.scale(scale,scale,scale);}
            if(entity.kind()==PowerConstructEntity.BLASTER){
                // Fx's mouth locator is 6.5 model pixels above its origin.
                // Keep that mouth on the authoritative beam ray, at a readable scale.
                var profile=entity.blasterProfile();
                float x=profile==com.huntersandgates.families.sans.SansBlasterProfiles.Profile.PHANTOM?.45f:profile==com.huntersandgates.families.sans.SansBlasterProfiles.Profile.TITAN?.9f:.6f;
                float y=profile==com.huntersandgates.families.sans.SansBlasterProfiles.Profile.PHANTOM?.45f:profile==com.huntersandgates.families.sans.SansBlasterProfiles.Profile.TITAN?.75f:.6f;
                float z=profile==com.huntersandgates.families.sans.SansBlasterProfiles.Profile.PHANTOM?.72f:profile==com.huntersandgates.families.sans.SansBlasterProfiles.Profile.TITAN?.8f:.6f;
                pose.translate(0,-6.5/16*y,0);pose.scale(x,y,z);
            }
            sans.render(entity,yaw,partialTick,pose,buffers,15728880);
            com.huntersandgates.families.sans.client.SansRemoteCuesClient.observeSubmittedHead(entity);
            pose.popPose();
            if(entity.kind()==PowerConstructEntity.BLASTER){
                // The original alignment and server-clipped ray are unchanged.
                // No client collision, range, duration, or damage decisions.
                var palette=entity.visualAppearance();
                var quality=ClientVisualSettings.quality();
                Vec3 observer=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                        .subtract(entity.getPosition(partialTick).add(muzzleOffset));
                if(entity.beamLength()>0){
                    var geometry=WorldPowerEffects.sansBeam(pose,buffers,Vec3.ZERO,
                            entity.visualDirection().scale(entity.beamLength()),observer,.27*entity.blasterWidth(),
                            palette,quality,packedLight);
                    com.huntersandgates.families.sans.client.SansRemoteCuesClient.observeSubmittedFirstRay(entity,geometry.total());
                    if(entity.beamLength()>256&&geometry.total()>0)FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),"long_beam_geometry");
                    for(var ray:entity.visualCorridorRays())WorldPowerEffects.sansBeam(pose,buffers,ray.start().subtract(entity.muzzlePosition()),
                            ray.end().subtract(entity.muzzlePosition()),observer,.27*entity.blasterWidth(),palette,quality,packedLight);
                }else if(entity.visualAge()<entity.visualChargeTicks()){
                    Vec3 facing=observer.normalize();
                    Vec3 right=facing.cross(new Vec3(0,1,0)).normalize();
                    if(right.lengthSqr()<.5)right=new Vec3(1,0,0);
                    Vec3 up=right.cross(facing).normalize();
                    double progress=Math.min(1,(entity.visualAge()+partialTick)/(double)entity.visualChargeTicks());
                    AnimatedPowerEffects.charge(pose,buffers,Vec3.ZERO,right,up,.28*entity.blasterWidth(),progress,
                            palette.intensity(),PowerEffectStyle.sans(palette),quality);
                }
            }
            pose.popPose();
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
