package com.huntersandgates.families.shrine.client;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.PowerGeometry;
import com.huntersandgates.families.shrine.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Anchored cut apertures show the same finite exposed surfaces used by the server. */
public final class ShrineCutRenderer extends EntityRenderer<ShrineCuts> {
    public ShrineCutRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public void render(ShrineCuts entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var cuts = entity.worldCuts();
        int drawn = 0;
        float phase = (entity.visibleAge() + partial) % 20;
        boolean reading = entity.pattern() == CutLattice.Pattern.READING;
        for (int i = 0; i < cuts.size(); i++) {
            if (!entity.exposed(i)) continue;
            var cut = cuts.get(i);
            var from = cut.from().subtract(entity.position());
            var to = cut.to().subtract(entity.position());
            float alpha = reading ? .55f : phase < 8 ? .16f + phase*.035f : Math.max(.15f, 1-(phase-8)/12);
            PowerGeometry.beam(pose, buffers, from, to, reading ? .008 : phase < 8 ? .008 : .025, reading ? 0xe2bb87 : 0xb6263b, alpha);
            // Separated short notches distinguish the measured cutting plane from a projectile beam.
            var delta = to.subtract(from);
            for (int notch = 0; notch < 4; notch++) {
                var point = from.add(delta.scale((notch+.5)/4));
                PowerGeometry.beam(pose, buffers, point.add(0,-.09,0), point.add(0,.09,0), .008, 0xe2bb87, alpha);
            }
            drawn++;
        }
        if (drawn > 0) FamilyRenderAudit.drawn(entity.sourceAbility(), entity.sourceFamily(), "shrine_surface_cuts");
    }

    @Override public ResourceLocation getTextureLocation(ShrineCuts entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
