package com.huntersandgates.mixin;

import com.huntersandgates.progression.CheckedNativeMana;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.ManaRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep quote, precheck and real payment on the same native owner. No new balance.
 * With the adopted policy a rejected quote cannot enter SLR's negative-is-free path. */
@Mixin(value = ManaRules.class, remap = false)
public abstract class NativeCheckedManaMixin {
    @Inject(method = "costFor(DLnet/solocraft/util/ManaRules$Band;IID)I", at = @At("HEAD"),
            cancellable = true, require = 1, allow = 1)
    private static void hg$checkedQuote(double intelligence, ManaRules.Band band, int stage,
            int targets, double modifier, CallbackInfoReturnable<Integer> cir) {
        if (!NativeStatProjectionConfig.enabled()) return;
        if (!NativeStatProjectionConfig.validStat(intelligence) || band == null) {
            cir.setReturnValue(CheckedNativeMana.rejected());
            return;
        }
        cir.setReturnValue(CheckedNativeMana.quote(ManaRules.maximumManaFor(intelligence),
                band.fraction(), band.flatFloor(), ManaRules.stageLoad(stage),
                ManaRules.effectLoad(targets), modifier));
    }

    @Inject(method = {"canAfford(Lnet/minecraft/world/entity/Entity;I)Z",
                      "spend(Lnet/minecraft/world/entity/Entity;I)Z"},
            at = @At("HEAD"), cancellable = true, require = 2, allow = 2)
    private static void hg$denyUnsafePayment(Entity actor, int amount, CallbackInfoReturnable<Boolean> cir) {
        if (!NativeStatProjectionConfig.enabled()) return;
        if (actor == null || amount < 0) { cir.setReturnValue(false); return; }
        if (!NativeStatProjectionConfig.validStat(net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(actor))) {
            cir.setReturnValue(false); return;
        }
        if (!ManaRules.isFree(actor) && !CheckedNativeMana.payable(ManaRules.currentMana(actor), amount))
            cir.setReturnValue(false);
    }
}
