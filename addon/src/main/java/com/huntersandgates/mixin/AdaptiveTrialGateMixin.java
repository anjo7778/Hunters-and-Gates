package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.util.MagicReadingHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps original fees, native prepared tokens, five-tick queue and original failure/reset paths. */
@Mixin(value = DatapackDungeonGateHandler.class, remap = false)
public abstract class AdaptiveTrialGateMixin {
    @Inject(method = "interact(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/entity/DatapackGateEntity;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$readActualPracticeRules(ServerPlayer player, DatapackGateEntity gate, CallbackInfo callback) {
        if (player != null && AdaptiveTrialRuntime.isTrial(gate) && MagicReadingHelper.isHoldingMagicReader(player)) {
            player.sendSystemMessage(Component.literal(AdaptiveTrialRuntime.inspect(player, gate))); callback.cancel();
        }
    }

    @Inject(method = "enter(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/entity/DatapackGateEntity;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/guild/GuildGateHelper;prepareGateEntry(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Z", remap = false),
            cancellable = true, remap = false)
    private static void hg$requireEachPlayersConsent(ServerPlayer player, DatapackGateEntity gate, CallbackInfo callback) {
        String blocked = AdaptiveTrialRuntime.beforeNativeEntry(player, gate);
        if (!blocked.isEmpty()) { player.sendSystemMessage(Component.literal(blocked)); callback.cancel(); }
    }

    @WrapOperation(method = "lambda$teleportEntrants$3(Lnet/solocraft/entity/DatapackGateEntity;Ljava/util/List;Ljava/util/Map;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator;generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;", remap = false), remap = false)
    private static DungeonRuntimeGenerator.GenerationResult hg$freezeActualDelayedAdmission(ServerLevel level, ResourceLocation dungeon,
            BlockPos origin, long seed, Collection<ServerPlayer> entrants, Integer forced,
            Operation<DungeonRuntimeGenerator.GenerationResult> original, @Local(argsOnly = true) DatapackGateEntity gate) {
        return AdaptiveTrialRuntime.nativeGeneration(gate, level, dungeon, origin, seed, entrants, forced,
                () -> original.call(level, dungeon, origin, seed, entrants, forced));
    }

    @Inject(method = "lambda$teleportEntrants$3(Lnet/solocraft/entity/DatapackGateEntity;Ljava/util/List;Ljava/util/Map;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;setReturnPortalDeferred(Z)Z", remap = false),
            cancellable = true, remap = false)
    private static void hg$recheckBeforeNativePortalChanges(DatapackGateEntity gate, List<ServerPlayer> requested,
            Map<UUID, Long> tokens, ResourceLocation dungeon, ProceduralDungeonRank rank, ServerLevel level, BlockPos origin,
            CallbackInfo callback, @Local(index = 7) List<ServerPlayer> actual,
            @Local(index = 10) DungeonInstanceSavedData.Instance instance) {
        String blocker = AdaptiveTrialRuntime.beforeNativeArrival(level, gate, instance, actual);
        if (!blocker.isEmpty()) {
            AdaptiveTrialGateAccess.hg$failEntrants(actual, blocker);
            gate.getPersistentData().putBoolean("slr_datapack_gate_generating", false);
            callback.cancel();
        }
    }

    @Inject(method = "enterInstance(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/DatapackGateEntity;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Lnet/minecraft/core/BlockPos;Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$keepNativeFrozenReentry(ServerLevel level, DatapackGateEntity gate, DungeonInstanceSavedData.Instance instance,
                                                   BlockPos start, ServerPlayer player, CallbackInfo callback) {
        String blocker = AdaptiveTrialRuntime.reentryBlocker(level, gate, instance, player);
        if (!blocker.isEmpty()) {
            AdaptiveTrialGateAccess.hg$resetFailedEntrant(player); player.sendSystemMessage(Component.literal(blocker)); callback.cancel();
        }
    }
}
