package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.MonarchAuraClientProbe;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-only receipt of the original particle constructor's palette and actual
 * superclass draw. No particle, palette, lifetime or framebuffer is substituted. */
@Pseudo
@Mixin(targets="net.slraura.client.particle.BlueSmokeParticle", remap=false)
abstract class NativeAuraSmokeObservationMixin {
    @Unique private int huntersgates$originalPalette = -1;

    @Inject(method="<init>(Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/client/particle/SpriteSet;)V",
            at=@At("RETURN"), require=1)
    private void huntersgates$retainNativePalette(ClientLevel level, double x, double y, double z,
            double rise, double size, double color, SpriteSet sprites, CallbackInfo callback) {
        huntersgates$originalPalette = (int)Math.round(color);
    }

    @Inject(method="render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V",
            at=@At(value="INVOKE", target="Lnet/minecraft/client/particle/TextureSheetParticle;render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V", shift=At.Shift.AFTER), require=1)
    private void huntersgates$observeNativeDraw(VertexConsumer vertices, Camera camera, float partial, CallbackInfo callback) {
        MonarchAuraClientProbe.observeNativeSmoke(this, huntersgates$originalPalette);
    }
}
