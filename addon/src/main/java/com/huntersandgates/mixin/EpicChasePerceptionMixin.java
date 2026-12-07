package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pinned optional override reads live target distance before calling vanilla's melee tick. */
@Pseudo
@Mixin(targets = "yesman.epicfight.world.entity.ai.goal.TargetChasingGoal", remap = false)
public abstract class EpicChasePerceptionMixin extends MeleeAttackGoal {
    protected EpicChasePerceptionMixin(PathfinderMob mob, double speed, boolean follow) { super(mob, speed, follow); }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedEpicChase(CallbackInfo callback) {
        if (NativePerceptionGate.blocksTarget(mob)) callback.cancel();
    }
}
