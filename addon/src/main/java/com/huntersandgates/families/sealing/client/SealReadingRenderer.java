package com.huntersandgates.families.sealing.client;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.PowerGeometry;
import com.huntersandgates.families.sealing.SealReadingController;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Reveals the actual load-bearing root instead of placing a test-only target marker. */
public final class SealReadingRenderer extends EntityRenderer<SealReadingController> {
    public SealReadingRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(SealReadingController read, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!read.hasRoot()) return;
        Vec3 end = read.root().subtract(read.position()).add(0, .07, 0);
        PowerGeometry.beam(pose, buffers, Vec3.ZERO, end, .018, 0xffe3bc, .65f);
        pose.pushPose(); pose.translate(end.x, end.y, end.z);
        PowerGeometry.ring(pose, buffers, .68, .02, 0xffe3bc, .9f, 0, Math.PI * 2);
        double angle = (read.tickCount + partial) * .04;
        PowerGeometry.ring(pose, buffers, .85, .025, 0xd087ff, .7f, angle, Math.PI * 1.6);
        PowerGeometry.beam(pose, buffers, Vec3.ZERO, new Vec3(0, .5, 0), .025, 0xffe3bc, .8f);
        pose.popPose();
        FamilyRenderAudit.drawn(read.sourceAbility(), read.sourceFamily(), "seal_reading");
    }
    @Override public ResourceLocation getTextureLocation(SealReadingController entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
