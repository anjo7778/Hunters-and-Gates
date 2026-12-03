package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentHall;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.solocraft.util.daily.DailyQuestObjectiveManager",remap=false)
public abstract class JudgmentNativeDailyRewardMixin {
    @Inject(method="isEligibleThreat",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$excludeTrial(LivingEntity victim,ServerPlayer player,CallbackInfoReturnable<Boolean> cir){
        if(JudgmentHall.isTrialEntity(victim))cir.setReturnValue(false);
    }
}
