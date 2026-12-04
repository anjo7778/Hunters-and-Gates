package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.util.Set;
import java.util.UUID;
import static com.huntersandgates.progression.MasteryEvidence.Kind.*;

/** Pure regression for the authored training permission, including non-hostile useful outcomes. */
public final class MasteryTrainingPolicyChecks {
    private MasteryTrainingPolicyChecks() {}
    public static void main(String[] ignored) {
        for (var kind : Set.of(HIT, BEAM, CONTROL, TELEPORT, DODGE, GUARD, HEAL, REPAIR)) {
            var ordinary = new MasteryChallenge("real_only", PowerMastery.MASTER, Set.of(kind),
                    Set.of("bone_barrage"), 1, 1, 1, 20, 1, false);
            var practice = new MasteryChallenge("practice_allowed", PowerMastery.INTERMEDIATE, Set.of(kind),
                    Set.of("bone_barrage"), 1, 1, 1, 20, 1, true);
            boolean hostile = kind != HEAL && kind != REPAIR;
            var real = evidence(kind, hostile, false, false);
            var training = evidence(kind, hostile, false, true);
            var temporary = evidence(kind, hostile, true, true);
            check(ChallengeProgress.EMPTY.observe(ordinary, real).outcomes() == 1, "Real useful evidence remains eligible: " + kind);
            check(ChallengeProgress.EMPTY.observe(ordinary, training).outcomes() == 0, "Training cannot satisfy real-only goals: " + kind);
            check(ChallengeProgress.EMPTY.observe(practice, training).outcomes() == 1, "Authored training allowance is preserved: " + kind);
            check(ChallengeProgress.EMPTY.observe(practice, temporary).outcomes() == 0, "Temporary evidence stays rejected: " + kind);
        }
        var trainingHit = evidence(HIT, false, false, true);
        var allowed = new MasteryChallenge("allowed", PowerMastery.INTERMEDIATE, Set.of(HIT),
                Set.of("bone_barrage"), 1, 1, 1, 20, 1, true);
        check(ChallengeProgress.EMPTY.observe(allowed, trainingHit).outcomes() == 1, "A permitted non-hostile practice hit still counts");
        System.out.println("33 mastery training admission checks passed");
    }
    private static MasteryEvidence evidence(MasteryEvidence.Kind kind, boolean hostile, boolean temporary, boolean training) {
        return new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "bone_barrage", kind, 100, 4, hostile, temporary, training);
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
