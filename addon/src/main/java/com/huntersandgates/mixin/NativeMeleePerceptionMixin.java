package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Also covers reviewed SLR LegacyMeleeAttackGoal and Dungeon StateAwareMeleeGoal inheritance. */
@Mixin(MeleeAttackGoal.class)
public abstract class NativeMeleePerceptionMixin {
    @Shadow @Final protected PathfinderMob mob;

    @Inject(method = {"canUse", "canContinueToUse"}, at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedChase(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedMeleeAim(CallbackInfo callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.cancel();
    }
}
