package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A separate target keeps the native owner's shadow field remappable. */
@Mixin(RangedBowAttackGoal.class)
public abstract class NativeBowPerceptionMixin {
    @Shadow @Final private Mob mob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedBowStart(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedBowAim(CallbackInfo callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.cancel();
    }
}
