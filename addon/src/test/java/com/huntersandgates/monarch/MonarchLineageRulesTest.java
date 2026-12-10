package com.huntersandgates.monarch;

import com.huntersandgates.families.destruction.DestructionBreathRules;
import com.huntersandgates.families.sans.MonarchJudgmentRules;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonarchLineageRulesTest {
    @Test void ruinHasThreeChargedVolleysAndAnActualDirectionalBoundary() {
        var ages = new ArrayList<Integer>();
        for (int age = -10; age < 10_000; age++) if (DestructionBreathRules.fires(age)) ages.add(age);
        assertEquals(List.of(24, 44, 64), ages);
        assertTrue(DestructionBreathRules.covered(24 * 24, 24));
        assertFalse(DestructionBreathRules.covered(25 * 25, 25));
        assertFalse(DestructionBreathRules.covered(16, -4));
        assertFalse(DestructionBreathRules.covered(25, 3));
        assertFalse(DestructionBreathRules.covered(Double.NaN, 1));
        assertFalse(DestructionBreathRules.covered(16, Double.POSITIVE_INFINITY));
    }

    @Test void judgmentCannotInventReceiptsOrReplayACommittedDischarge() {
        var rules = new MonarchJudgmentRules(false);
        var hostile = UUID.randomUUID();
        assertEquals(0, rules.quote(hostile));
        assertFalse(rules.commit(hostile, 1));
        rules.observe(hostile, Double.NaN);
        rules.observe(hostile, -4);
        assertTrue(rules.targets().isEmpty());
        rules.observe(hostile, 10);
        assertEquals(5, rules.quote(hostile));
        assertFalse(rules.commit(hostile, 5.01));
        assertTrue(rules.commit(hostile, 5));
        assertFalse(rules.commit(hostile, 5));
        assertEquals(19, rules.remainingReturn());
    }

    @Test void judgmentBoundsBothPerTargetDebtAndTheWholeSource() {
        var rules = new MonarchJudgmentRules(false);
        for (int i = 0; i < 100; i++) rules.observe(UUID.randomUUID(), Double.MAX_VALUE);
        assertEquals(8, rules.targets().size());
        assertTrue(rules.targets().stream().allMatch(id -> rules.quote(id) == 6));
        double returned = 0;
        for (var id : rules.targets()) {
            double quote = rules.quote(id);
            if (quote > 0) { assertTrue(rules.commit(id, quote)); returned += quote; }
        }
        assertEquals(24, returned);
        assertEquals(0, rules.remainingReturn());
        var extra = UUID.randomUUID();
        rules.observe(extra, 100);
        assertEquals(0, rules.quote(extra));
        var refined = new MonarchJudgmentRules(true);
        assertEquals(32, refined.remainingReturn());
    }

    @Test void escapeDiscardsUnpaidDebtWithoutCreatingARefund() {
        var rules = new MonarchJudgmentRules(false);
        var escaped = UUID.randomUUID();
        var remaining = UUID.randomUUID();
        rules.observe(escaped, 12);
        rules.observe(remaining, 8);
        rules.retain(Set.of(remaining));
        assertEquals(0, rules.quote(escaped));
        assertEquals(4, rules.quote(remaining));
        assertEquals(24, rules.remainingReturn());
    }

    @Test void optionalCertificatesDoNotBecomeANewTranscendencePrerequisite() {
        var progress = new FamilyProgress(PowerMastery.MASTER, Set.of("ordinary_master"), java.util.Map.of(), Set.of());
        var ordinary = new MasteryChallenge("ordinary_transcendent", PowerMastery.TRANSCENDENT,
                Set.of(MasteryEvidence.Kind.HIT), Set.of("destruction_1"), 1, 1, 1, 20, 1, false);
        var challenges = new ArrayList<MasteryChallenge>();
        challenges.add(ordinary);
        MonarchLineages.certificates().stream().filter(c -> c.monarch().equals("destruction"))
                .map(MonarchLineages.Certificate::challenge).forEach(challenges::add);
        var evidence = new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "destruction_1",
                MasteryEvidence.Kind.HIT, 100, 2, true, false, false);
        var next = progress.observe(challenges, evidence);
        assertEquals(PowerMastery.TRANSCENDENT, next.earned());
        assertTrue(next.completed().contains("ordinary_transcendent"));
        assertFalse(next.completed().contains(MonarchLineages.DRAGON_HEART));
    }

    @Test void productionLineageNeedsDistinctUsefulOpponentsAndMoreThanOneEncounter() {
        var challenge = MonarchLineages.certificates().stream().filter(c -> c.challenge().id().equals(MonarchLineages.PREDATOR))
                .findFirst().orElseThrow().challenge();
        var progress = new FamilyProgress(PowerMastery.MASTER, Set.of(), java.util.Map.of(), Set.of());
        var encounter = UUID.randomUUID();
        for (int i = 0; i < 3; i++) progress = progress.observe(List.of(challenge),
                new MasteryEvidence(UUID.randomUUID(), encounter, UUID.randomUUID(), "monarch_evolution_manifestation",
                        MasteryEvidence.Kind.TRANSFORMATION, 100L + i * 40, 3, true, false, false,
                        Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE)));
        assertFalse(progress.completed().contains(challenge.id()));
        progress = progress.observe(List.of(challenge), new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "monarch_evolution_manifestation", MasteryEvidence.Kind.TRANSFORMATION, 800, 3, true, false, false,
                Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE)));
        assertTrue(progress.completed().contains(challenge.id()));
        assertEquals(PowerMastery.MASTER, progress.earned());
    }
}
