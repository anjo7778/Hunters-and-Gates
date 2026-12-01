package com.huntersandgates.families.dragon.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.dragon.BreathSweepController;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The charged mouth and clipped stream share synchronized production state. */
public final class BreathSweepRenderer extends EntityRenderer<BreathSweepController> {
    public BreathSweepRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(BreathSweepController breath, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        double age = breath.phaseAge()+partial;
        if (age < 12) {
            FamilyGeometry.sprite(pose,buffers,Vec3.ZERO,"flame_01",0xff8b36,.9f,.16f+(float)age*.025f,(float)age*7);
            FamilyRenderAudit.drawn(breath.sourceAbility(),breath.sourceFamily(),"dragon_breath_charge");
            return;
        }
        Vec3 end = breath.beam();
        PowerGeometry.beam(pose,buffers,Vec3.ZERO,end,.18,0xff8b36,.7f);
        PowerGeometry.beam(pose,buffers,Vec3.ZERO,end,.055,0xffedb5,.9f);
        for (int i=0;i<6;i++) {
            double t=(i+(age*.09)%1)/6;
            FamilyGeometry.sprite(pose,buffers,end.scale(t),"flame_01",i%2==0?0xffb14d:0xff7141,.65f,.38f+(float)t*.35f,(float)age*5+i*60);
        }
        FamilyRenderAudit.drawn(breath.sourceAbility(),breath.sourceFamily(),"dragon_breath_firing");
    }
    @Override public ResourceLocation getTextureLocation(BreathSweepController entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
