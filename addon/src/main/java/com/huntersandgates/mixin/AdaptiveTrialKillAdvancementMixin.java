package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.advancements.critereon.KilledTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep factual native kill statistics and scoreboard counters; practice kills cannot pay advancement rewards. */
@Mixin(ServerPlayer.class)
public abstract class AdaptiveTrialKillAdvancementMixin {
    @WrapOperation(method = "awardKillScore(Lnet/minecraft/world/entity/Entity;ILnet/minecraft/world/damagesource/DamageSource;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/advancements/critereon/KilledTrigger;trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void hg$keepNativeKillStatisticsWithoutPracticeReward(KilledTrigger trigger, ServerPlayer player,
            Entity victim, DamageSource source, Operation<Void> original) {
        if (!AdaptiveTrialRewards.practiceTarget(victim) && !AdaptiveTrialRewards.practicePlayer(player))
            original.call(trigger, player, victim, source);
    }
}
