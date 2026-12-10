package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.SlrSystemRoutingProbe;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only observation of the actual optional native status renderer. */
@Pseudo
@Mixin(targets = "com.nexs.sls.client.hud.StatusWindow", remap = false)
public abstract class SlsStatusObservationMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("RETURN"), remap = false, require = 0)
    private void huntersgatesTest$statusRendered(PoseStack pose, float partialTick, CallbackInfo ci) {
        SlrSystemRoutingProbe.observeStatusRender(this);
        com.huntersandgates.test.client.UncappedProgressionHudProbe.rendered(this);
    }
}
