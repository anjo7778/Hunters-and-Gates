package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.AdaptiveTrialSocietyRewards;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the full original settlement; exclude only its two player progression producers for one exact practice entry. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class AdaptiveTrialSocietySettlementMixin {
    @Inject(method = "confirmActiveEntry(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;J)V", at = @At("RETURN"))
    private static void hg$observeActualNativeConfirmation(ServerPlayer player, Entity gate, GuildSavedData guilds,
                                                           long time, CallbackInfo callback) {
        AdaptiveTrialSocietyRewards.confirmed(player, gate);
    }

    @WrapOperation(method = "finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/gate/GateEntryManager;reputationForGateClear(II)I"))
    private static int hg$noPracticeReputationOrFalseAwardMessage(int rank, int playerRank, Operation<Integer> original,
                                                                 @Local(argsOnly = true) ServerPlayer player) {
        return AdaptiveTrialSocietyRewards.excludesCurrentClear(player) ? 0 : original.call(rank, playerRank);
    }

    @WrapOperation(method = "finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/ranker/RankerCareerManager;recordGateClear(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;IZZ)V"))
    private static void hg$noPracticeCareerOrCivicClear(ServerPlayer player, UUID guild, int rank,
            boolean assisted, boolean solo, Operation<Void> original) {
        if (!AdaptiveTrialSocietyRewards.excludesCurrentClear(player)) original.call(player, guild, rank, assisted, solo);
    }

    @WrapMethod(method = "finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V")
    private static void hg$retireOnlyAfterNativeSettlement(ServerPlayer player, GuildSavedData guilds, Operation<Void> original) {
        var captured = AdaptiveTrialSocietyRewards.captureExclusion(player);
        original.call(player, guilds);
        AdaptiveTrialSocietyRewards.afterOriginalCleanup(player, captured);
    }

    @WrapMethod(method = "abandonInterruptedSession(Lnet/minecraft/server/level/ServerPlayer;)V")
    private static void hg$retireOnlyAfterNativeAbandonment(ServerPlayer player, Operation<Void> original) {
        var captured = AdaptiveTrialSocietyRewards.captureExclusion(player);
        original.call(player);
        AdaptiveTrialSocietyRewards.afterOriginalCleanup(player, captured);
    }
}
