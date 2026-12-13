package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeLevelBatchPlan;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.LevelUpProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import java.util.Map;
import java.util.WeakHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.injection.At;

/** DEVELOPMENT ONLY until the pinned class, local capture and native fixtures are qualified.
 * The bounded loop leaves the native commit and rewards in SLR. For the
 * adopted Judgment owner a private level cannot itself promote a public licence. */
@Mixin(value = LevelUpProcedure.class, remap = false)
public abstract class NativeLevelBatchMixin {
    @Unique private static final Logger HG_LEVEL_BATCH_LOG = LoggerFactory.getLogger("HuntersGates.NativeLevelBatch");
    @Unique private static final Map<ServerPlayer, NativeLevelBatchPlan.Status> HG_LEVEL_BATCH_BLOCKS = new WeakHashMap<>();

    @Unique private static void hg$reportBatchStatus(ServerPlayer player, NativeLevelBatchPlan.Status status) {
        // Only the owning server thread calls this. Report a blocked reason once until it changes.
        if (status == NativeLevelBatchPlan.Status.READY || status == NativeLevelBatchPlan.Status.NO_GAIN) {
            HG_LEVEL_BATCH_BLOCKS.remove(player);
        } else if (HG_LEVEL_BATCH_BLOCKS.put(player, status) != status) {
            HG_LEVEL_BATCH_LOG.warn("Native level advancement paused for {}: {}. XP and rewards unchanged.",
                    player.getUUID(), status);
        }
    }
    // SLR 1.3.3 otherwise raises the licence to the new level's floor before
    // granting rank skills. Keep the current licence in native Math.max here.
    // Never restore an old rank after rewards, and never affect reassessment.
    @WrapOperation(method = "lambda$execute$0", at = @At(value = "INVOKE",
            target = "Lnet/solocraft/util/HunterEvaluationRules;rankFloorForLevel(I)I"), require = 1, allow = 1)
    private static int hg$judgmentPrivateLevel(int level, Operation<Integer> original,
            @Local(argsOnly = true) Entity actor,
            @Local(argsOnly = true) SololevelingModVariables.PlayerVariables state) {
        int floor = original.call(level);
        if (!(actor instanceof ServerPlayer p) || p.server == null || !p.server.isSameThread()
                || !Alpha1Profile.monarchsDevelopment() || state == null || state.Level != level
                || !(state.HunterRank >= 1 && state.HunterRank <= 6 && state.HunterRank == Math.rint(state.HunterRank))
                || state.HunterRank >= floor || !PowerPolicyServer.healthy(p.server)
                || PowerPolicyServer.sharedProgressionVersion(p.server) != 1 || PowerPolicyServer.sansRangedVersion(p.server) != 1
                || p.server.getPlayerList().getPlayer(p.getUUID()) != p
                || p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null) != state)
            return floor;
        var owner = MonarchNativeAccess.definition(p).filter(d -> d.id().equals("judgment"));
        if (owner.flatMap(MonarchNativeAccess::claimKey)
                .filter(key -> MonarchNativeAccess.holdsClaim(p.server,p.getUUID(),key)).isEmpty()) return floor;
        return (int)state.HunterRank;
    }

    @WrapOperation(method = "lambda$execute$0", at = @At(value = "INVOKE",
            target = "Lnet/solocraft/util/LevelCapRules;isCapped(II)Z", ordinal = 0), require = 1, allow = 1)
    private static boolean hg$boundedLevelBatch(int level, int cap, Operation<Boolean> original,
            @Local(argsOnly = true) LevelAccessor world,
            @Local(argsOnly = true) Entity actor,
            @Local(argsOnly = true) SololevelingModVariables.PlayerVariables state,
            @Local(name = "newLevel") LocalIntRef newLevel,
            @Local(name = "remainingXp") LocalDoubleRef remainingXp) {
        // Preserve the original Alpha 1 / legacy path until this world explicitly adopts the numerical policy.
        if (!NativeStatProjectionConfig.enabled()) return original.call(level, cap);
        // Server is the only authoritative writer. A client waits for the original capability sync.
        if (world.isClientSide() || !(actor instanceof ServerPlayer player)
                || player.getServer() == null || !player.getServer().isSameThread()) return true;
        if (state == null || level != newLevel.get() || level != state.Level
                || Double.compare(remainingXp.get(), state.Xp) != 0) {
            hg$reportBatchStatus(player, NativeLevelBatchPlan.Status.INVALID_STATE);
            return true;
        }
        var plan = NativeLevelBatchPlan.plan(new NativeLevelBatchPlan.Snapshot(state.Level, state.Xp,
                state.HunterRank, state.Strength, state.Speed, state.perception, state.Vitality,
                state.Intelligence, state.Durability, state.SkillPoints), cap);
        hg$reportBatchStatus(player, plan.status());
        if (plan.ready()) {
            newLevel.set(plan.level());
            remainingXp.set(plan.remainingXp());
        }
        // Break before native overflowing int multiplication. Invalid state leaves both locals
        // unchanged, so the original levelsGained check performs no write or reward.
        return true;
    }
}
