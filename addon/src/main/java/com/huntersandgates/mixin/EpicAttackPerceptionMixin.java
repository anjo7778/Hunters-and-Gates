package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.world.capabilities.entitypatch.MobPatch;
import yesman.epicfight.world.entity.ai.goal.CombatBehaviors;

/** Do not choose a new series from a hidden target. An activated native combo remains native. */
@Pseudo
@Mixin(targets = "yesman.epicfight.world.entity.ai.goal.AnimatedAttackGoal", remap = false)
public abstract class EpicAttackPerceptionMixin {
    @Shadow @Final protected MobPatch<?> mobpatch;
    @Shadow @Final protected CombatBehaviors<?> combatBehaviors;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedEpicAttackStart(CallbackInfoReturnable<Boolean> callback) {
        if (!combatBehaviors.hasActivatedMove() && NativePerceptionGate.blocksTarget((Mob) mobpatch.getOriginal()))
            callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedEpicAttackChoice(CallbackInfo callback) {
        if (!combatBehaviors.hasActivatedMove() && NativePerceptionGate.blocksTarget((Mob) mobpatch.getOriginal()))
            callback.cancel();
    }
}
