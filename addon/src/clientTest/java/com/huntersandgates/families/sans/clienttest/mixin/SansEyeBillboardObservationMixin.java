package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.client.appearance.WorldPowerEffects;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes actual submitted vertices and their side-specific local coordinates, without replacing any draw. */
@Mixin(value=WorldPowerEffects.class,remap=false)
public abstract class SansEyeBillboardObservationMixin {
    @Inject(method="billboard",at=@At("RETURN"))
    private static void huntersgates$observeSubmittedEye(PoseStack pose,MultiBufferSource buffers,ResourceLocation mask,
            Vec3 center,Vec3 right,Vec3 up,double halfWidth,double halfHeight,int argb,boolean emissive,int light,
            CallbackInfoReturnable<Integer> ci){
        SansEyeClientProbe.billboard(mask,center,halfWidth,argb,ci.getReturnValue());
    }
}
