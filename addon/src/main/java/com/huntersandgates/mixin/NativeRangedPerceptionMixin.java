package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The pinned generic ranged goal uses target-entity coordinate pursuit. */
@Mixin(RangedAttackGoal.class)
public abstract class NativeRangedPerceptionMixin {
    @Shadow @Final private Mob mob;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedRangedStart(CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedRangedAim(CallbackInfo callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.cancel();
    }
}
