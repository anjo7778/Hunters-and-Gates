package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.util.UrgentQuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = UrgentQuestManager.class, remap = false)
public abstract class AdaptiveTrialUrgentQuestMixin {
    @Inject(method = "onPlayerTick(Lnet/neoforged/neoforge/event/tick/PlayerTickEvent$Post;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$noPracticeOfferButKeepActiveTimeouts(PlayerTickEvent.Post event, CallbackInfo callback) {
        if (event.getEntity() instanceof ServerPlayer player && AdaptiveTrialRewards.practicePlayer(player)
                && !UrgentQuestManager.hasActiveQuest(player)) callback.cancel();
    }
    @Inject(method = "onLivingDeath(Lnet/neoforged/neoforge/event/entity/living/LivingDeathEvent;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$practiceMobCannotSettleAnUrgentQuest(LivingDeathEvent event, CallbackInfo callback) {
        if (event != null && AdaptiveTrialRewards.practiceTarget(event.getEntity())) callback.cancel();
    }

    /** Native hurt/critical-hit pressure has an offer producer separate from onPlayerTick. */
    @Inject(method = "startPvpQuest(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$noPracticePvpOffer(ServerPlayer defender, ServerPlayer attacker, CallbackInfo callback) {
        if (AdaptiveTrialRewards.practicePlayer(defender) || AdaptiveTrialRewards.practicePlayer(attacker)) callback.cancel();
    }

    /** Return false before progress so onLivingDeath still reaches the original victim's failure branch. */
    @Inject(method = "recordPvpDefeat(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerPlayer;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$noPracticePvpProgress(ServerPlayer winner, ServerPlayer victim, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRewards.practicePlayer(winner) || AdaptiveTrialRewards.practicePlayer(victim)) callback.setReturnValue(false);
    }
}
