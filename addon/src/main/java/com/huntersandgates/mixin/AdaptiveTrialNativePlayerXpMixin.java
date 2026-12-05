package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.ICancellableEvent;
import net.solocraft.procedures.XPGainProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = XPGainProcedure.class, remap = false)
public abstract class AdaptiveTrialNativePlayerXpMixin {
    @Inject(method = "execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$excludeOnlyPracticeVictimXp(ICancellableEvent event, LevelAccessor level, Entity victim,
                                                      Entity source, CallbackInfo callback) {
        if (AdaptiveTrialRewards.practiceTarget(victim)) callback.cancel();
    }

    /** The original credited owner is authoritative, including native projectile, tame and shadow credit. */
    @WrapOperation(method = "execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/procedures/XPGainProcedure;awardBaseXp(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/player/Player;IDID)V", remap = false), remap = false)
    private static void hg$noPracticeRecipientFallbackXp(LevelAccessor level, Player creditedPlayer, int base,
            double difficulty, int gameruleMultiplier, double mobMultiplier, Operation<Void> original) {
        if (!(creditedPlayer instanceof ServerPlayer player) || !AdaptiveTrialRewards.practicePlayer(player))
            original.call(level, creditedPlayer, base, difficulty, gameruleMultiplier, mobMultiplier);
    }
}
