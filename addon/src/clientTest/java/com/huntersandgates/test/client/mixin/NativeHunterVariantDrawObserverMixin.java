package com.huntersandgates.test.client.mixin;

import com.huntersandgates.client.epic.mixin.NativeHunterVariantAccessor;
import com.huntersandgates.client.epic.NativeHunterVariantLayer;
import com.huntersandgates.test.client.NativeNpcLocomotionClientProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.client.mesh.HumanoidMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

/** Test-only observation of the exact production draw arguments, after one original call. */
@Mixin(value = NativeHunterVariantLayer.class, remap = false)
public abstract class NativeHunterVariantDrawObserverMixin {
    @WrapOperation(method = "renderLayer", at = @At(value = "INVOKE",
            target = "Lyesman/epicfight/client/mesh/HumanoidMesh;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;IFFFFILyesman/epicfight/api/model/Armature;[Lyesman/epicfight/api/utils/math/OpenMatrix4f;)V"), require = 1)
    private void huntersgates$observeCompletedOverlay(HumanoidMesh mesh, PoseStack poses, MultiBufferSource buffers,
            RenderType type, int light, float red, float green, float blue, float alpha, int overlay,
            Armature armature, OpenMatrix4f[] transforms, Operation<Void> original,
            @Local(argsOnly = true) Mob actor, @Local(argsOnly = true) RenderLayer<?, ?> nativeLayer) {
        original.call(mesh, poses, buffers, type, light, red, green, blue, alpha, overlay, armature, transforms);
        if (nativeLayer instanceof NativeHunterVariantAccessor variant)
            NativeNpcLocomotionClientProbe.completedOverlayDraw(actor, variant.huntersgates$variantTexture(),
                    type, mesh, armature, transforms);
    }
}
