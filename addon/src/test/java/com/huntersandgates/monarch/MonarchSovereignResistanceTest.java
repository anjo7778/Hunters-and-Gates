package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonarchSovereignResistanceTest {
    @Test void everyCertificateRequiresTwelveUsefulNativeFormOutcomesAcrossFourOpponentsAndThreeEncounters() {
        for (var profile : MonarchSovereignResistanceRules.profiles()) {
            var challenge = MonarchSovereignResistance.challenges(profile.monarch()).getFirst();
            var progress = new FamilyProgress(PowerMastery.MASTER, Set.of(), Map.of(), Set.of());
            var opponents = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
            for (int encounter = 0; encounter < 3; encounter++) {
                var id = UUID.randomUUID();
                for (int target = 0; target < 4; target++) {
                    long tick = 100 + encounter * 1000L + target * 40L;
                    var event = evidence(challenge, id, opponents.get(target), tick, MasteryEvidence.Kind.TRANSFORMATION,
                            true, false, false, true);
                    progress = progress.observe(List.of(challenge), event);
                    if (encounter != 2 || target != 3) assertFalse(progress.completed().contains(challenge.id()));
                    assertSame(progress, progress.observe(List.of(challenge), event));
                }
            }
            assertTrue(progress.completed().contains(challenge.id()));
            assertEquals(PowerMastery.MASTER, progress.earned());
        }
    }

    @Test void repeatedTargetsAndNonMeleeOrFarmEvidenceDoNotSubstituteForTheTrial() {
        var challenge = MonarchSovereignResistance.challenges("iron_body").getFirst();
        var progress = new FamilyProgress(PowerMastery.MASTER, Set.of(), Map.of(), Set.of());
        for (var event : List.of(
                evidence(challenge, UUID.randomUUID(), UUID.randomUUID(), 100, MasteryEvidence.Kind.HIT, true, false, false, true),
                evidence(challenge, UUID.randomUUID(), UUID.randomUUID(), 200, MasteryEvidence.Kind.TRANSFORMATION, false, false, false, true),
                evidence(challenge, UUID.randomUUID(), UUID.randomUUID(), 300, MasteryEvidence.Kind.TRANSFORMATION, true, true, false, true),
                evidence(challenge, UUID.randomUUID(), UUID.randomUUID(), 400, MasteryEvidence.Kind.TRANSFORMATION, false, false, true, true),
                evidence(challenge, UUID.randomUUID(), UUID.randomUUID(), 500, MasteryEvidence.Kind.TRANSFORMATION, true, false, false, false)))
            assertSame(progress, progress.observe(List.of(challenge), event));
        var encounter = UUID.randomUUID(); var target = UUID.randomUUID();
        for (int i = 0; i < 20; i++) progress = progress.observe(List.of(challenge), evidence(challenge,
                encounter, target, 1000 + i * 100L, MasteryEvidence.Kind.TRANSFORMATION, true, false, false, true));
        assertEquals(1, progress.evidence().get(challenge.id()).outcomes());
        assertFalse(progress.completed().contains(challenge.id()));
    }

    @Test void anOptionalResistanceDoesNotChangeOrdinaryTranscendenceRequirements() {
        var ordinary = new MasteryChallenge("ordinary_iron_transcendent", PowerMastery.TRANSCENDENT,
                Set.of(MasteryEvidence.Kind.HIT), Set.of("super_strength_1"), 1, 1, 1, 20, 1, false);
        var goals = new ArrayList<>(MonarchSovereignResistance.challenges("iron_body")); goals.add(ordinary);
        var progress = new FamilyProgress(PowerMastery.MASTER, Set.of("ordinary_master"), Map.of(), Set.of());
        progress = progress.observe(goals, new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "super_strength_1", MasteryEvidence.Kind.HIT, 100, 3, true, false, false));
        assertEquals(PowerMastery.TRANSCENDENT, progress.earned());
        assertFalse(progress.completed().contains(MonarchSovereignResistance.certificate("iron_body")));
    }

    @Test void missingOrUnknownOwnersCannotAcquireOrUseResistance() {
        var base = List.<MasteryChallenge>of();
        assertSame(base, MonarchSovereignResistance.withCertificates(null, "super_strength", base));
        assertFalse(MonarchSovereignResistance.has(null));
        assertTrue(MonarchSovereignResistance.challenges("unknown").isEmpty());
        assertTrue(MonarchSovereignResistance.describe(null).isEmpty());
        assertNull(MonarchSovereignResistance.create(null, null));
    }

    private static MasteryEvidence evidence(MasteryChallenge challenge, UUID encounter, UUID target, long tick,
                                            MasteryEvidence.Kind kind, boolean hostile, boolean temporary,
                                            boolean training, boolean pressured) {
        return new MasteryEvidence(UUID.randomUUID(), encounter, target, challenge.abilities().iterator().next(),
                kind, tick, 4, hostile, temporary, training,
                pressured ? Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE) : Set.of());
    }
}
