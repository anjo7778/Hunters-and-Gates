package com.huntersandgates.families.ki.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.ki.KiWave;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Original finite double helix and needle geometry; uses no donor animation or player rig. */
public final class KiWaveRenderer extends EntityRenderer<KiWave> {
    public KiWaveRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(KiWave wave, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 forward = wave.direction();
        Vec3 side = forward.cross(Math.abs(forward.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(forward).normalize();
        double age = wave.visualAge() + partial, progress = Math.min(1, age / wave.chargeTicks());
        if (age < wave.chargeTicks()) {
            double radius = .5 * (1 - progress) + .08;
            loop(pose, buffers, side, up, forward.scale(.3), radius, age * .2, 0xFFCA58);
            PowerGeometry.beam(pose, buffers, Vec3.ZERO, forward.scale(.4 + progress * .4), .025 + progress * .045, 0xFFE6A0, .8f);
            FamilyRenderAudit.drawn(wave.sourceAbility(), "ki", "ki_charge");
        } else if (!wave.spiral()) {
            PowerGeometry.beam(pose, buffers, Vec3.ZERO, forward.scale(wave.length()), .055, 0xFFE6A0, .85f);
            loop(pose, buffers, side, up, forward.scale(Math.min(wave.length(), .4)), .3, age, 0xFFCA58);
            FamilyRenderAudit.drawn(wave.sourceAbility(), "ki", "ki_lance");
        } else {
            double head = Math.min(wave.length(), (age - wave.chargeTicks()) * .7);
            for (int strand = 0; strand < 2; strand++) {
                Vec3 previous = null;
                for (int i = 0; i <= 12; i++) {
                    double back = i * .18, distance = Math.max(0, head - back);
                    double angle = back * 4 + age * .3 + strand * Math.PI;
                    Vec3 node = forward.scale(distance).add(side.scale(Math.cos(angle) * .45)).add(up.scale(Math.sin(angle) * .45));
                    if (previous != null) PowerGeometry.beam(pose, buffers, previous, node, .025, strand == 0 ? 0xFFCA58 : 0xFFF1BF, .75f);
                    previous = node;
                }
            }
            FamilyRenderAudit.drawn(wave.sourceAbility(), "ki", "ki_spiral");
        }
    }
    private static void loop(PoseStack pose, MultiBufferSource buffers, Vec3 side, Vec3 up, Vec3 center, double radius, double phase, int color) {
        Vec3 previous = center.add(side.scale(Math.cos(phase) * radius)).add(up.scale(Math.sin(phase) * radius));
        for (int i = 1; i <= 16; i++) {
            double angle = phase + i * Math.PI / 8;
            Vec3 next = center.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            PowerGeometry.beam(pose, buffers, previous, next, .012, color, .6f); previous = next;
        }
    }
    @Override public ResourceLocation getTextureLocation(KiWave wave) { return TextureAtlas.LOCATION_BLOCKS; }
}
