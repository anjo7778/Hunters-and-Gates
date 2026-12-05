package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes native rewards and supplies a power boundary without awarding native XP. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.HunterProgressionRules", remap = false)
public abstract class HunterProgressionRulesMixin {
    @Inject(method = "conditionFactor(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)D", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$prospectivePhysiology(SocietyHunterProfile profile, CallbackInfoReturnable<Double> callback) {
        double original = callback.getReturnValueD();
        double next = com.huntersandgates.society.life.NativePhysiologyBridge.conditionFactor(profile, original);
        if (Double.compare(original, next) != 0) callback.setReturnValue(next);
    }

    @Inject(
            method = "awardXp(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;J)I",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$continueEarnedNativeXp(
            SocietyHunterProfile profile, long rawAmount, CallbackInfoReturnable<Integer> callback) {
        var replacement = NativeSocietyGrowthBridge.replaceNativeAward(profile, rawAmount);
        if (replacement.isPresent()) callback.setReturnValue(replacement.getAsInt());
    }

    @Inject(
            method = "awardXp(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;J)I",
            at = @At("RETURN"))
    private static void huntersgates$observeNativeAward(
            SocietyHunterProfile profile, long rawAmount, CallbackInfoReturnable<Integer> callback) {
        if (profile != null && rawAmount > 0) {
            NativeSocietyGrowthBridge.onNativeAward(profile, rawAmount);
        }
    }

    @Inject(
            method = "recalculatePower(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)J",
            at = @At("HEAD"))
    private static void huntersgates$projectPower(
            SocietyHunterProfile profile, CallbackInfoReturnable<Long> callback) {
        if (profile != null) {
            NativeSocietyGrowthBridge.projectPower(profile);
        }
    }
}
