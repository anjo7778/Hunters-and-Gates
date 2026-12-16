package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.society.NativePowerCodec;
import com.huntersandgates.society.NativePowerState;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.progression.MasteryEvidence.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class MasteryTrainingTest {
    private static MasteryChallenge challenge(MasteryEvidence.Kind kind, boolean allowsTraining) {
        return new MasteryChallenge("field_control", PowerMastery.INTERMEDIATE, Set.of(kind),
                Set.of("practice"), 2, 2, 2, 20, 1, allowsTraining);
    }

    private static MasteryEvidence event(MasteryEvidence.Kind kind, int id, long tick, boolean training, boolean hostile) {
        return new MasteryEvidence(new UUID(1, id), new UUID(2, id), new UUID(3, id),
                "practice", kind, tick, 2, hostile, false, training);
    }

    @Test void trainingRequiresExplicitOptInEvenForSupportOrHostileTargets() {
        for (var kind : List.of(HEAL, CLEANSE, REPAIR, ALLY_PROTECTION, GUARD, INTERCEPT, HIT)) {
            var drill = event(kind, 1, 20, true, kind == HIT);
            assertFalse(challenge(kind, false).accepts(drill), kind.name());
            assertTrue(challenge(kind, true).accepts(drill), kind.name());
            assertTrue(challenge(kind, false).accepts(event(kind, 1, 20, false, kind == HIT)), kind.name());
        }
        assertFalse(challenge(HIT, true).accepts(event(HIT, 1, 20, false, false)));
    }

    @Test void fieldMasterySurvivesReloadWithoutCountingTrainingOrReplayedOutcomes() {
        var challenges = List.of(challenge(HEAL, false));
        var hunter = NativePowerState.fresh(new UUID(44, 147), "healing");
        var first = FamilyProgress.BEGINNER.observe(challenges, event(HEAL, 1, 20, false, false));
        assertEquals(PowerMastery.BEGINNER, first.earned());
        var saved = hunter.withPortfolio(hunter.portfolio().progress("healing", first));
        var restored = NativePowerCodec.read(NativePowerCodec.write(saved));
        assertEquals(saved, restored);
        var progress = restored.portfolio().families().get("healing");
        assertSame(progress, progress.observe(challenges, event(HEAL, 1, 40, false, false)));
        assertSame(progress, progress.observe(challenges, event(HEAL, 2, 40, true, false)));
        var second = event(HEAL, 3, 60, false, false);
        var earned = progress.observe(challenges, second);
        var updated = restored.withPortfolio(restored.portfolio().progress("healing", earned));
        var finalState = NativePowerCodec.read(NativePowerCodec.write(updated));
        assertEquals(PowerMastery.INTERMEDIATE, finalState.earnedMastery());
        assertEquals(hunter.hunterId(), finalState.hunterId());
        var recorded = finalState.portfolio().families().get("healing");
        assertSame(recorded, recorded.observe(challenges, second));
        assertSame(finalState, finalState.observeMastery(100));
    }

    @Test void hostileSimulationsNeverSubstituteForFieldOnlyJudgmentEvents() {
        for (String id:List.of("judgment_contact","judgment_practice","judgment_rotation","judgment_pressure","judgment_synergy")) {
            var field=new MasteryChallenge(id, PowerMastery.INTERMEDIATE, Set.of(HIT),
                    Set.of("practice"),2,2,2,20,1,false);
            assertFalse(field.accepts(event(HIT,1,20,true,true)),id);
            assertTrue(field.accepts(event(HIT,1,20,false,true)),id);
        }
    }
}
