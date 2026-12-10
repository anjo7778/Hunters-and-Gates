package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native stare reaction's cached point must not track a target after the visible stare ends. */
@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanFreezeWhenLookedAt")
public abstract class NativeEndermanLookPerceptionMixin {
    @Shadow @Final private EnderMan enderman;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedStareStart(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksTarget(enderman)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedStare(CallbackInfo callback) {
        if (NativePerceptionGate.blocksTarget(enderman)) callback.cancel();
    }
}
