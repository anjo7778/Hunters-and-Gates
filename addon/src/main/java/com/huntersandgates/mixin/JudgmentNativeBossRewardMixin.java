package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentHall;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.solocraft.procedures.GiveKillAdvancementsProcedure","net.solocraft.procedures.GuildBossKillProcedure"},remap=false)
public abstract class JudgmentNativeBossRewardMixin {
    @Inject(method="onBossDeath",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$excludeTrial(LivingDeathEvent event,CallbackInfo ci){
        if(JudgmentHall.isTrialEntity(event.getEntity()))ci.cancel();
    }
}
