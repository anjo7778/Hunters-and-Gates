package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native look goal otherwise updates a cached entity's exact coordinates through walls. */
@Mixin(LookAtPlayerGoal.class)
public abstract class NativeLookGoalPerceptionMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected Entity lookAt;

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
    private void huntersgates$perceivedLookStart(CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && NativePerceptionGate.blocksSubject(mob, lookAt)) callback.setReturnValue(false);
    }

    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedLookContinuation(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksSubject(mob, lookAt)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedLookPoint(CallbackInfo callback) {
        if (NativePerceptionGate.blocksSubject(mob, lookAt)) callback.cancel();
    }
}
