package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentHall;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppress native shadow/gate reward subscribers only for the authored Judgment encounter entities. */
@Mixin(targets={"net.solocraft.procedures.XPGainTShadowProcedure","net.solocraft.procedures.ShadowMonarchXpProcedure","net.solocraft.procedures.BossKilledProcedure"},remap=false)
public abstract class JudgmentNativeDeathRewardMixin {
    @Inject(method="onEntityDeath",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$excludeTrial(LivingDeathEvent event,CallbackInfo ci){
        if(JudgmentHall.isTrialEntity(event.getEntity()))ci.cancel();
    }
}
