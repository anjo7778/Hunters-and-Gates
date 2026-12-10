package com.huntersandgates.client.epic;

import com.huntersandgates.client.epic.mixin.NativeHunterRendererInvoker;
import com.huntersandgates.client.epic.mixin.NativeHunterVariantAccessor;
import com.huntersandgates.integration.epic.NativeHumanLocomotionPatch;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Mob;
import net.solocraft.entity.HunterEntity;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.renderer.patched.layer.RenderOriginalModelLayer;

/** Reuses each native variant's actual predicate and texture on the current EF pose. */
public final class NativeHunterVariantLayer<T extends Mob> extends PatchedLayer<
        T, NativeHumanLocomotionPatch<T>, HumanoidModel<T>, RenderLayer<T, HumanoidModel<T>>> {
    private final RenderOriginalModelLayer<T, NativeHumanLocomotionPatch<T>, HumanoidModel<T>> unknownLayer =
            new RenderOriginalModelLayer<>("Root", new Vec3f(0, .75F, 0), new Vec3f(0, 0, 0));

    @Override
    protected void renderLayer(NativeHumanLocomotionPatch<T> patch, T entity,
            RenderLayer<T, HumanoidModel<T>> original, PoseStack poseStack, MultiBufferSource buffers,
            int packedLight, OpenMatrix4f[] poses, float age, float headYaw, float headPitch, float partialTick) {
        if (!(entity instanceof HunterEntity hunter) || !(original instanceof NativeHunterVariantAccessor variant)) {
            // Preserve any unrelated optional layer using EF's own normal fallback.
            unknownLayer.renderLayer(entity, patch, original, poseStack, buffers, packedLight,
                    poses, age, headYaw, headPitch, partialTick);
            return;
        }
        boolean noInvisVariant = original.getClass().getName().equals("net.solocraft.client.renderer.HunterRenderer$2");
        boolean visible = noInvisVariant
                ? NativeHunterRendererInvoker.huntersgates$variantVisibleNoInvis(hunter,
                        variant.huntersgates$variantAccessor(), variant.huntersgates$variantValue())
                : NativeHunterRendererInvoker.huntersgates$variantVisible(hunter,
                        variant.huntersgates$variantAccessor(), variant.huntersgates$variantValue());
        if (!visible) return;
        var mesh = Meshes.BIPED.get();
        mesh.initialize();
        mesh.draw(poseStack, buffers, RenderType.entityCutoutNoCull(variant.huntersgates$variantTexture()),
                LightTexture.FULL_BRIGHT, 1, 1, 1, 1,
                LivingEntityRenderer.getOverlayCoords(entity, 0), patch.getArmature(), poses);
    }
}
