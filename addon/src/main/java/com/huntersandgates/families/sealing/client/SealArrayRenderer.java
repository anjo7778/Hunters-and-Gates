package com.huntersandgates.families.sealing.client;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.PowerGeometry;
import com.huntersandgates.families.sealing.SealArrayController;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The actual dependency graph is visible, including broken prerequisites and spent glyphs. */
public final class SealArrayRenderer extends EntityRenderer<SealArrayController> {
    public SealArrayRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(SealArrayController array, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var nodes = array.nodes();
        for (int i = 0; i < nodes.size(); i++) {
            boolean active = (array.activeMask() & 1 << i) != 0;
            boolean spent = (array.spentMask() & 1 << i) != 0;
            var point = nodes.get(i).subtract(array.position());
            int color = !active ? 0xa72b38 : spent ? 0x79608f : array.mode().equals("living") ? 0xd087ff : 0xffc580;
            float alpha = active ? .75f : .22f;
            pose.pushPose(); pose.translate(point.x, point.y, point.z);
            PowerGeometry.ring(pose, buffers, i == 0 ? .55 : .32, .01, color, alpha, 0, active ? Math.PI * 2 : Math.PI * 1.45);
            if (active) {
                for (int edge = 0; edge < 3; edge++) {
                    double a = Math.PI * 2 * edge / 3, b = a + Math.PI * 2 / 3;
                    PowerGeometry.beam(pose, buffers, new Vec3(Math.cos(a) * .22, .025, Math.sin(a) * .22),
                            new Vec3(Math.cos(b) * .22, .025, Math.sin(b) * .22), .012, color, alpha);
                }
                double height = spent ? .07 : .16 + Math.sin((array.tickCount + partial + i * 4) * .12) * .06;
                PowerGeometry.beam(pose, buffers, Vec3.ZERO, new Vec3(0, height, 0), .018, color, alpha);
            }
            pose.popPose();
            if (i > 0) PowerGeometry.beam(pose, buffers, nodes.get((i - 1) / 2).subtract(array.position()).add(0, .03, 0),
                    point.add(0, .03, 0), .012, color, alpha * .65f);
        }
        if (nodes.size() >= 3) FamilyRenderAudit.drawn(array.sourceAbility(), array.sourceFamily(), "seal_script_" + array.mode());
    }
    @Override public ResourceLocation getTextureLocation(SealArrayController entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
