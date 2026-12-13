package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * Read-only earned ranged stage. Old fragment stages, legacy trial masks, phase
 * labels, learned roots and player NBT are never an inheritance certificate.
 */
public final class RangedLastJudgmentQualification {
    private RangedLastJudgmentQualification() {}

    public static Optional<AuthorityLedger.Stage> earnedStage(ServerPlayer player) {
        return returnedStage(player);
    }

    /** Trial-only payout eligibility. Association mastery and displayed
     * titles cannot replace the original death, return and portfolio. */
    public static Optional<AuthorityLedger.Stage> returnedStage(ServerPlayer player) {
        return returnedParent(player).map(parent -> RangedCompletionAchievements.qualified(player, parent)
                ? AuthorityLedger.Stage.COMPLETE : AuthorityLedger.Stage.PARTIAL);
    }
    /** Exact original returned inheritance, independent of later achievements. */
    static Optional<com.huntersandgates.policy.LastJudgmentInheritance> returnedParent(ServerPlayer player) {
        if (player == null || player.server == null || !player.server.isSameThread()
                || !PowerPolicyServer.authorityHealthy(player.server) || !RangedJobTrial.adopted(player)
                || !RangedJobTrial.completedNativeJob(player)
                || RangedPlayerSessions.ready(player).filter(ready -> ready.current(player)).isEmpty()
                || PowerPolicyServer.lastJudgmentReturnPending(player.server, player.getUUID())) return Optional.empty();
        var original = PowerPolicyServer.lastJudgmentInheritance(player.server, player.getUUID()).orElse(null);
        if (original == null || !original.owner().equals(player.getUUID()) || !original.returnedVictory()
                || original.returned().filter(r -> r.at() <= player.server.overworld().getGameTime()).isEmpty()
                || !LastJudgmentNativeCheckpoint.ownsCertificate(player, original)
                || !RangedLastJudgmentTrial.supportsCertificate(player.server, original)) return Optional.empty();
        return Optional.of(original);
    }

    public static boolean hasInitialAuthority(ServerPlayer player) {
        return earnedStage(player).filter(stage -> stage == AuthorityLedger.Stage.PARTIAL || stage == AuthorityLedger.Stage.COMPLETE).isPresent();
    }
}
