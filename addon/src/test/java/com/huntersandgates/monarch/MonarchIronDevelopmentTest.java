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

class MonarchIronDevelopmentTest {
    @Test void ironRefinementsNeedSixDistinctUsefulEncounterWitnesses() {
        for (var challenge : MonarchIronDevelopment.challenges()) {
            var progress = new FamilyProgress(PowerMastery.MASTER, Set.of(), Map.of(), Set.of());
            var firstEncounter = UUID.randomUUID();
            var opponents = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
            for (int i = 0; i < 6; i++) progress = progress.observe(List.of(challenge), evidence(challenge,
                    firstEncounter, opponents.get(i % 3), 100 + i * 100));
            assertFalse(progress.completed().contains(challenge.id()));
            assertEquals(3, progress.evidence().get(challenge.id()).outcomes());
            var nextEncounter = UUID.randomUUID();
            for (int i = 0; i < 3; i++) progress = progress.observe(List.of(challenge), evidence(challenge,
                    nextEncounter, opponents.get(i), 1000 + i * 100));
            assertTrue(progress.completed().contains(challenge.id()));
            assertEquals(PowerMastery.MASTER, progress.earned());
        }
    }

    @Test void duplicateWrongTechniqueAndUnpressuredOutcomesGiveNoRefinement() {
        var challenge = MonarchIronDevelopment.challenges().getFirst();
        var progress = new FamilyProgress(PowerMastery.MASTER, Set.of(), Map.of(), Set.of());
        var event = evidence(challenge, UUID.randomUUID(), UUID.randomUUID(), 100);
        progress = progress.observe(List.of(challenge), event);
        assertSame(progress, progress.observe(List.of(challenge), event));
        var wrong = new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "super_strength_2",
                MasteryEvidence.Kind.GUARD, 1000, 4, true, false, false, Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE));
        assertSame(progress, progress.observe(List.of(challenge), wrong));
        var unpressured = new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), MonarchTechniques.IRON_REBUKE,
                MasteryEvidence.Kind.GUARD, 1000, 4, true, false, false);
        assertSame(progress, progress.observe(List.of(challenge), unpressured));
    }

    @Test void optionalRefinementsDoNotReplaceTheOriginalMasterOrTranscendentRequirements() {
        var ordinary = new MasteryChallenge("ordinary_strength_transcendent", PowerMastery.TRANSCENDENT,
                Set.of(MasteryEvidence.Kind.HIT), Set.of("super_strength_1"), 1, 1, 1, 20, 1, false);
        var goals = new ArrayList<>(MonarchIronDevelopment.challenges()); goals.add(ordinary);
        var progress = new FamilyProgress(PowerMastery.MASTER, Set.of("ordinary_master"), Map.of(), Set.of());
        progress = progress.observe(goals, new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "super_strength_1", MasteryEvidence.Kind.HIT, 100, 3, true, false, false));
        assertEquals(PowerMastery.TRANSCENDENT, progress.earned());
        assertTrue(progress.completed().contains("ordinary_strength_transcendent"));
        for (var challenge : MonarchIronDevelopment.challenges()) assertFalse(progress.completed().contains(challenge.id()));
    }

    @Test void missingActorCannotAcquireOrUseARefinement() {
        var base = List.<MasteryChallenge>of();
        assertSame(base, MonarchIronDevelopment.withCertificates(null, "super_strength", base));
        assertFalse(MonarchIronDevelopment.has(null, MonarchIronDevelopment.TEMPERED_COUNTER));
        assertFalse(MonarchIronDevelopment.has(null, null));
        assertEquals(3, MonarchIronDevelopment.challenges().size());
        for (var challenge : MonarchIronDevelopment.challenges()) assertNotNull(MonarchIronDevelopment.description(challenge.id()));
    }

    private static MasteryEvidence evidence(MasteryChallenge challenge, UUID encounter, UUID target, long tick) {
        return new MasteryEvidence(UUID.randomUUID(), encounter, target, challenge.abilities().iterator().next(),
                challenge.kinds().iterator().next(), tick, 4, true, false, false,
                Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE));
    }
}
