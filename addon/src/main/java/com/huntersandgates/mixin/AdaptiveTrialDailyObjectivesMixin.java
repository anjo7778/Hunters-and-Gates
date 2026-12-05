package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.util.daily.DailyQuestObjectiveManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native anchors/timers and already-earned checks; practice cannot supply new objective progress. */
@Mixin(value = DailyQuestObjectiveManager.class, remap = false)
public abstract class AdaptiveTrialDailyObjectivesMixin {
    @Inject(method = "isEligibleThreat(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerPlayer;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$excludePracticeThreat(LivingEntity victim, ServerPlayer player, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRewards.practiceTarget(victim) || AdaptiveTrialRewards.practicePlayer(player)) callback.setReturnValue(false);
    }
    @Inject(method = "recordMinedBlock(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$excludePracticeMining(ServerPlayer player, BlockPos block, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRewards.practicePlayer(player)) callback.setReturnValue(false);
    }
    @Inject(method = "recordThreatPoints(Lnet/minecraft/server/level/ServerPlayer;I)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$excludePracticeThreatPoints(ServerPlayer player, int points, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRewards.practicePlayer(player)) callback.setReturnValue(false);
    }
    @Inject(method = "recordDistance(Lnet/minecraft/server/level/ServerPlayer;D)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$keepNativeAnchorWithoutPracticeDistance(ServerPlayer player, double distance, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRewards.practicePlayer(player)) callback.setReturnValue(false);
    }
}
