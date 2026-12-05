package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeEntityPromotionObservation;
import net.minecraft.gametest.framework.GameTestInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Exact-test fallback releases observations before native finish/cleanup; no outcome is inferred. */
@Mixin(GameTestInfo.class)
public abstract class NativeEntityPromotionFinishMixin {
    @Inject(method = "finish()V", at = @At("HEAD"), require = 1, allow = 1)
    private void huntersgates$promotionCleanup(CallbackInfo callback) {
        try { NativeEntityPromotionObservation.finishing((GameTestInfo)(Object)this); } catch (Throwable ignored) {}
    }
}
