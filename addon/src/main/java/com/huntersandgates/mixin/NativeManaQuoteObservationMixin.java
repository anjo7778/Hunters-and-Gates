package com.huntersandgates.mixin;

import com.huntersandgates.power.NativeManaPayments;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.solocraft.util.ManaRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pinned SLR1.3.3 observation only. Other native cost callers receive their original bits unchanged. */
@Mixin(value = ManaRules.class, remap = false)
public abstract class NativeManaQuoteObservationMixin {
    @WrapOperation(method = "costFor(DLnet/solocraft/util/ManaRules$Band;IID)I",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;ceil(D)D"), require = 1, expect = 1, allow = 1)
    private static double hg$observeOriginalRoundedQuote(double value, Operation<Double> original) {
        double rounded = original.call(value);
        NativeManaPayments.roundedNativeQuote(rounded);
        return rounded;
    }
}
