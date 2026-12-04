package com.huntersandgates.worldgen.living.mixin;

import com.huntersandgates.worldgen.LivingNativeFeatureCompletion;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Idle for ordinary worlds; no optional city provider is needed to drain a qualified call. */
@Mixin(MinecraftServer.class)
public abstract class LivingNativeDrainMixin {
    @Inject(method = "stopServer", at = @At("HEAD"), require = 1)
    private void huntersgates$livingDrain(CallbackInfo callback) {
        LivingNativeFeatureCompletion.beginDrain((MinecraftServer) (Object) this);
    }

    @Inject(method = "waitUntilNextTick", at = @At("HEAD"), require = 1)
    private void huntersgates$livingPoll(CallbackInfo callback) {
        LivingNativeFeatureCompletion.pollDraining((MinecraftServer) (Object) this);
    }
}
