package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gate the voluntary takeoff only. A real airborne leap keeps its native velocity and continuation. */
@Mixin(LeapAtTargetGoal.class)
public abstract class NativeLeapPerceptionMixin {
    @Shadow @Final private Mob mob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedLeapStart(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.setReturnValue(false);
    }
}
