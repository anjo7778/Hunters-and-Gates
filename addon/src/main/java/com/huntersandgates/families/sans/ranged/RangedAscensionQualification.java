package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.JudgmentCompletion;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Earned projections of the same native Soul Warden identity. Old level,
 * mastery and legacy trial labels cannot supply these returned descendants.
 * A pending Divine attempt does not revoke its original returned Beyond. */
public final class RangedAscensionQualification {
    private RangedAscensionQualification() {}

    public static Optional<RangedDevelopmentLimits> earned(ServerPlayer owner) {
        var completion = completeParent(owner).orElse(null);
        if (completion == null) return Optional.empty();
        var beyond = returned(owner, JudgmentAscension.Kind.BEYOND_SOVEREIGN, completion, null).orElse(null);
        if (beyond == null) return Optional.empty();
        return returned(owner, JudgmentAscension.Kind.DIVINE, completion, beyond).isPresent()
                ? Optional.of(RangedDevelopmentLimits.DIVINE) : Optional.of(RangedDevelopmentLimits.TRANSCENDENT);
    }

    static Optional<JudgmentCompletion> completeParent(ServerPlayer owner) {
        var original = RangedLastJudgmentQualification.returnedParent(owner).orElse(null);
        if (original == null || !RangedCompletionAchievements.qualified(owner, original)) return Optional.empty();
        return PowerPolicyServer.judgmentCompletion(owner.server, owner.getUUID())
                .filter(record -> record.matches(original) && record.completed());
    }
    static Optional<JudgmentAscension> beyondParent(ServerPlayer owner, JudgmentCompletion completion) {
        return returned(owner, JudgmentAscension.Kind.BEYOND_SOVEREIGN, completion, null);
    }
    private static Optional<JudgmentAscension> returned(ServerPlayer owner, JudgmentAscension.Kind kind,
                                                        JudgmentCompletion completion, JudgmentAscension beyond) {
        if (owner == null || completion == null || owner.server == null || !owner.server.isSameThread()
                || !PowerPolicyServer.authorityHealthy(owner.server) || !supports(kind)) return Optional.empty();
        var ledger = PowerPolicyServer.authorityLedger(owner.server);
        if (ledger.judgmentCompletions().get(owner.getUUID()) != completion) return Optional.empty();
        return PowerPolicyServer.judgmentAscension(owner.server, owner.getUUID(), kind).filter(record -> record.owner().equals(owner.getUUID())
                && record.kind() == kind && record.returnedVictory() && record.matches(completion, beyond)
                && record.returned().filter(receipt -> receipt.at() <= owner.server.overworld().getGameTime()).isPresent()
                && RangedAscensionCheckpoint.owns(owner, record));
    }
    static boolean supports(JudgmentAscension.Kind kind) {
        return kind == JudgmentAscension.Kind.BEYOND_SOVEREIGN
                ? RangedLastJudgeBoss.supportsBaseline(3) && RangedLastJudgeBoss.supportsBaseline(4)
                : kind == JudgmentAscension.Kind.DIVINE && RangedLastJudgeBoss.supportsBaseline(5);
    }
}
