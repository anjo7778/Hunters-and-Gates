package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Potion/ranged AI can retain this subject after the native target owner clears Mob.target. */
@Mixin(RangedAttackGoal.class)
public abstract class NativeCachedRangedPerceptionMixin {
    @Shadow @Final private Mob mob;
    @Shadow private LivingEntity target;

    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedCachedTarget(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksSubject(mob, target)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedCachedAim(CallbackInfo callback) {
        if (NativePerceptionGate.blocksSubject(mob, target)) callback.cancel();
    }
}
