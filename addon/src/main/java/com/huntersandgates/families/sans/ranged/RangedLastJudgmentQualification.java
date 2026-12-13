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
        if (!JudgmentAwakening.awakened(player)) return returnedStage(player);
        return natural(player).flatMap(q -> authority(q.tier()));
    }

    /** Read-only combat permissions. No trial or reward code may use these as a receipt. */
    public static Optional<JudgmentDevelopment.Qualification> natural(ServerPlayer p) {
        if(!JudgmentAwakening.awakened(p) || !PowerPolicyServer.authorityHealthy(p.server)
                || !RangedJobTrial.adopted(p) || p.isCreative() || p.isInvulnerable() || p.noPhysics
                || net.solocraft.api.HunterMana.isFree(p)
                || p.getPersistentData().getBoolean("slr_command_vessel_selection_authorized")
                || p.getPersistentData().getBoolean(com.huntersandgates.citylife.TrainingService.SIMULATION)
                || com.huntersandgates.citylife.TrainingService.active(p)
                || com.huntersandgates.tournament.TournamentService.protectedEntity(p)
                || com.huntersandgates.tournament.TournamentSuppression.limited(p)
                || PowerPolicyServer.lastJudgmentReturnPending(p.server,p.getUUID())
                || PowerPolicyServer.judgmentAscensionReturnPending(p.server,p.getUUID())
                || RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isEmpty()) return Optional.empty();
        return JudgmentDevelopment.qualification(p).filter(q->q.current(p));
    }
    static Optional<AuthorityLedger.Stage> authority(RangedDevelopmentLimits tier) {
        return switch(tier){
            case PARTIAL_AUTHORITY -> Optional.of(AuthorityLedger.Stage.PARTIAL);
            case COMPLETE_AUTHORITY,TRANSCENDENT,DIVINE -> Optional.of(AuthorityLedger.Stage.COMPLETE);
            default -> Optional.empty();
        };
    }
    static boolean permits(ServerPlayer player,RangedAuthorityRules.Mode mode){
        if(mode==null)return false;
        if(!JudgmentAwakening.awakened(player))return hasInitialAuthority(player);
        return natural(player).filter(q->permits(q.tier(),mode)).isPresent();
    }
    static boolean permits(RangedDevelopmentLimits tier,RangedAuthorityRules.Mode mode){
        return authority(tier).filter(s->mode==RangedAuthorityRules.Mode.GATE
                ||mode==RangedAuthorityRules.Mode.DOMAIN&&s==AuthorityLedger.Stage.COMPLETE).isPresent();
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
