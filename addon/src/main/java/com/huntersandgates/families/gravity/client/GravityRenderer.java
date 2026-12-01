package com.huntersandgates.families.gravity.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.gravity.GravityField;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Actual server anchor axes, finite boundaries and accretion exposure, adapted from the retained draft. */
public final class GravityRenderer extends EntityRenderer<GravityField> {
    private static final int[] AXIS_COLORS = {0x8e6bff, 0xff668d, 0x72dfff, 0xffc46b};
    public GravityRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(GravityField field, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int drawn = 0, active = 0;
        for (var anchor : field.anchors()) {
            drawn++;
            Vec3 offset = anchor.position().subtract(field.position());
            double age = anchor.age() + partial;
            boolean charged = age >= 0;
            if (charged) active++;
            int color = AXIS_COLORS[anchor.axis().ordinal()];
            float alpha = charged ? .65f : .3f;
            double radius = anchor.radius();
            pose.pushPose(); pose.translate(offset.x, offset.y, offset.z);
            PowerGeometry.ring(pose, buffers, radius, -.4, color, alpha, 0, Math.PI * 2);
            for (int ring = 0; ring < 3; ring++) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(ring * 60 + (float) age * .8f));
                pose.mulPose(Axis.XP.rotationDegrees(65));
                PowerGeometry.ring(pose, buffers, Math.min(1.6, radius * .45), 0, color, alpha, 0, Math.PI * 2);
                pose.popPose();
            }
            if (charged) for (int arrow = 0; arrow < 8; arrow++) {
                double angle = arrow * Math.PI / 4 + age * .04;
                double radial = radius * (.3 + .2 * Math.sin(age * .08 + arrow));
                Vec3 start = new Vec3(Math.cos(angle) * radial, Math.sin(angle * 2) * .55, Math.sin(angle) * radial);
                Vec3 direction = switch (anchor.axis()) {
                    case REPEL -> start.normalize().scale(.5);
                    case LIFT -> new Vec3(0, .7, 0);
                    case SLAM -> new Vec3(0, -.7, 0);
                    default -> start.normalize().scale(-.5);
                };
                Vec3 tip = start.add(direction);
                Vec3 wing = direction.cross(new Vec3(1, .2, .1)).normalize().scale(.12);
                PowerGeometry.beam(pose, buffers, start, tip, .014, color, .55f);
                PowerGeometry.beam(pose, buffers, tip, tip.subtract(direction.scale(.3)).add(wing), .012, color, .6f);
                PowerGeometry.beam(pose, buffers, tip, tip.subtract(direction.scale(.3)).subtract(wing), .012, color, .6f);
            }
            if (field.mode().equals("singularity")) {
                FamilyGeometry.crystal(pose, buffers, Vec3.ZERO, .85, 0x080715, 1);
                FamilyGeometry.sprite(pose, buffers, Vec3.ZERO, "twirl_01", 0xe2c5ff, .9f, 2.2f, (float) age * 2);
                for (int ring = 0; ring < 3; ring++) {
                    pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees((float) age * 2 + ring * 60));
                    pose.mulPose(Axis.XP.rotationDegrees(30 + ring * 45));
                    PowerGeometry.ring(pose, buffers, 1.5 + ring * .3, 0, ring == 0 ? 0xe2c5ff : color, .95f, 0, Math.PI * 2);
                    pose.popPose();
                }
                FamilyRenderAudit.drawn(field.sourceAbility(), field.sourceFamily(), "gravity_accretion_lens");
            }
            pose.popPose();
        }
        if (drawn > 0) FamilyRenderAudit.drawn(field.sourceAbility(), field.sourceFamily(), "gravity_anchors_" + drawn);
        if (active > 0) FamilyRenderAudit.drawn(field.sourceAbility(), field.sourceFamily(), "gravity_active_" + active);
        if (field.exchangeActive() && !field.exchangeSource().isEmpty() && field.anchors().size() == 3) {
            var anchors = field.anchors();
            for (int i = 0; i < 3; i++) PowerGeometry.beam(pose, buffers,
                    anchors.get(i).position().subtract(field.position()), anchors.get((i + 1) % 3).position().subtract(field.position()),
                    .05, AXIS_COLORS[anchors.get(i).axis().ordinal()], .85f);
            FamilyRenderAudit.drawn(field.exchangeSource(), field.sourceFamily(), "gravity_axis_exchange");
        }
    }
    @Override public ResourceLocation getTextureLocation(GravityField entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
