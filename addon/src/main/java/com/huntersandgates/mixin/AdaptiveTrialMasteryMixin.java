package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Even a pre-entry wound cannot turn support inside this explicit practice into new mastery progress. */
@Mixin(value = PowerMasteryEvents.class, remap = false)
public abstract class AdaptiveTrialMasteryMixin {
    @Inject(method = "outcome(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;Lcom/huntersandgates/progression/MasteryEvidence$Kind;DZLjava/util/Set;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$practiceProducesNoMasteryEvidence(LivingEntity actor, LivingEntity target, String source,
            MasteryEvidence.Kind kind, double magnitude, boolean hostile, Set<MasteryEvidence.Tactic> tactics, CallbackInfo callback) {
        if (AdaptiveTrialRewards.practiceParticipantOrTarget(actor) || AdaptiveTrialRewards.practiceParticipantOrTarget(target)) callback.cancel();
    }
}
