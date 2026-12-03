package com.huntersandgates.test.client.mixin;

import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.client.appearance.SansPlayerEyeLayer;
import com.huntersandgates.test.client.NativeEyeLayerSmoke;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=SansPlayerEyeLayer.class,remap=false)
public abstract class EyeLayerObservationMixin {
    @Inject(method="renderEye",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$eye(PoseStack pose,MultiBufferSource buffers,SansEyePulse.Cue cue,
                                            double partialTick,VisualQuality quality,CallbackInfoReturnable<Integer> callback){
        NativeEyeLayerSmoke.observe(cue,callback.getReturnValue());
    }
}
