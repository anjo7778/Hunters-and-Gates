package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.MonarchAuraClientProbe;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observation follows a submitted native vertex, after all native alpha,
 * camera and degenerate-geometry guards. It changes no drawing state. */
@Pseudo
@Mixin(targets="net.slraura.client.aura.HunterAuraFlameRenderer", remap=false)
abstract class NativeAuraWispObservationMixin {
    @Inject(method="drawRibbon([Lnet/minecraft/world/phys/Vec3;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/Vec3;Lnet/slraura/client/aura/HunterAuraFlameRenderer$FlameWisp;FFFFFF)V",
            at=@At(value="INVOKE", target="Lcom/mojang/blaze3d/vertex/VertexConsumer;setColor(FFFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;", ordinal=0, shift=At.Shift.AFTER), require=1)
    private static void huntersgates$observeSubmittedWisp(Vec3[] points, Matrix4f matrix, VertexConsumer vertices,
            Vec3 camera, @Coerce Object wisp, float alpha, float width, float red, float green, float blue,
            float alphaScale, CallbackInfo callback) {
        MonarchAuraClientProbe.observeNativeWisp(wisp);
    }
}
