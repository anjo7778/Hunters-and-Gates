package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import net.solocraft.procedures.SpeedUpdateProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bound only the native agility-derived sprint factor. Do not overwrite other
 * movement modifiers, speedpercent, swimming tiers or native step height. */
@Mixin(value = SpeedUpdateProcedure.class, remap = false)
public abstract class NativeProjectedMovementMixin {
    @Inject(method = "agilityMovementMultiplier(DDDZ)D", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void hg$uncappedSprint(double dash, double agility, double usage, boolean sprinting, CallbackInfoReturnable<Double> ci) {
        if (NativeStatProjectionConfig.enabled()) {
            if (!Double.isFinite(dash) || dash < 0 || dash > com.huntersandgates.progression.UncappedProgressionRules.MAX_EXACT_INTEGER_STAT || !Double.isFinite(agility) || agility < 0 || agility > com.huntersandgates.progression.UncappedProgressionRules.MAX_EXACT_INTEGER_STAT || !Double.isFinite(usage) || usage > com.huntersandgates.progression.UncappedProgressionRules.MAX_EXACT_INTEGER_STAT) return;
            ci.setReturnValue(UncappedStatChannels.sprintMultiplier(dash, agility, Math.max(0, usage), sprinting));
        }
    }
}
