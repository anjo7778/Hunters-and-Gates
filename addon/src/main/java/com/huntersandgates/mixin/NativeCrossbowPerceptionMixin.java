package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A separate target keeps the native owner's shadow field remappable. */
@Mixin(RangedCrossbowAttackGoal.class)
public abstract class NativeCrossbowPerceptionMixin {
    @Shadow @Final private Mob mob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedCrossbowStart(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedCrossbowAim(CallbackInfo callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.cancel();
    }
}
