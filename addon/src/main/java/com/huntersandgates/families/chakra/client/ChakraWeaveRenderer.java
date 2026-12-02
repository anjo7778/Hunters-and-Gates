package com.huntersandgates.families.chakra.client;

import com.huntersandgates.client.*;
import com.huntersandgates.families.chakra.ChakraWeave;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Actual source/target geometry, with no replacement player animation or donor art. */
public final class ChakraWeaveRenderer extends EntityRenderer<ChakraWeave> {
    public ChakraWeaveRenderer(EntityRendererProvider.Context context) { super(context); }
    public void render(ChakraWeave weave, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var owner = weave.ownerEntity(); if (owner == null) return;
        Vec3 start = owner.getEyePosition(partial).subtract(weave.position());
        double age = weave.visualAge() + partial;
        for (int i = 0; i < (weave.palm() ? 1 : 4); i++) {
            var target = weave.targetEntity(i); if (target == null) continue;
            Vec3 end = target.getBoundingBox().getCenter().subtract(weave.position());
            if (weave.palm()) {
                Vec3 forward = end.subtract(start).normalize();
                Vec3 side = forward.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 up = side.cross(forward).normalize();
                Vec3 center = start.lerp(end, Math.min(1, age / 6));
                for (int strand = 0; strand < 3; strand++) {
                    Vec3 previous = center;
                    for (int n = 1; n <= 12; n++) {
                        double angle = age * .45 + n * .7 + strand * Math.PI * 2 / 3;
                        double radius = .3 * n / 12;
                        Vec3 next = center.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
                        PowerGeometry.beam(pose, buffers, previous, next, .018, 0xA7E9FF, .75f); previous = next;
                    }
                }
                FamilyRenderAudit.drawn(weave.sourceAbility(), "chakra", "chakra_palm");
            } else {
                // Paired strands show exact endpoints; a cut strand disappears on the next sync.
                PowerGeometry.beam(pose, buffers, start.add(.04, -.15, 0), end, .018, 0x52B8EF, .7f);
                PowerGeometry.beam(pose, buffers, start.add(-.04, -.15, 0), end, .008, 0xD3F8FF, .85f);
                if (weave.lattice()) {
                    Vec3 previous = end.add(.4, 0, 0);
                    for (int n = 1; n <= 12; n++) {
                        double angle = n * Math.PI / 6;
                        Vec3 next = end.add(Math.cos(angle) * .4, Math.sin(angle) * .4, 0);
                        PowerGeometry.beam(pose, buffers, previous, next, .012, 0xA7E9FF, .7f); previous = next;
                    }
                }
                FamilyRenderAudit.drawn(weave.sourceAbility(), "chakra", "chakra_threads");
            }
        }
    }
    public ResourceLocation getTextureLocation(ChakraWeave weave) { return TextureAtlas.LOCATION_BLOCKS; }
}
