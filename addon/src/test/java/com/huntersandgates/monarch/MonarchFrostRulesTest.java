package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonarchFrostRulesTest {
    @Test void aPillarCannotEraseAHitOrClaimHealthItDidNotSpend() {
        assertEquals(6, MonarchFrostRules.intercept(8, 16));
        assertEquals(8, MonarchFrostRules.intercept(100, 16));
        assertEquals(2, MonarchFrostRules.intercept(8, 2));
        assertEquals(0, MonarchFrostRules.intercept(Float.NaN, 16));
        assertEquals(0, MonarchFrostRules.intercept(Float.POSITIVE_INFINITY, 16));
        assertEquals(0, MonarchFrostRules.intercept(8, -1));
        assertEquals(0, MonarchFrostRules.confirmed(6, 16, 16));
        assertEquals(3, MonarchFrostRules.confirmed(6, 16, 13));
        assertEquals(6, MonarchFrostRules.confirmed(6, 16, 0));
        assertEquals(0, MonarchFrostRules.confirmed(6, Float.NaN, 4));
    }

    @Test void repeatedlyFreezingOneOpponentCannotGrantAnArmy() {
        var challenge = MonarchFrostDevelopment.challenges().getFirst();
        var progress = master();
        var target = UUID.randomUUID(); var encounter = UUID.randomUUID();
        for (int i = 0; i < 100; i++) progress = progress.observe(List.of(challenge),
                event(MonarchTechniques.FROST_DOMAIN, MasteryEvidence.Kind.DOMAIN, target, encounter, i * 40L, true));
        assertEquals(1, progress.evidence().get(challenge.id()).outcomes());
        assertFalse(progress.completed().contains(MonarchFrostDevelopment.GUARDIANS));
        assertEquals(PowerMastery.MASTER, progress.earned());
    }

    @Test void guardianAndBastionUseDistinctRealSourceKindsAndExistingEncounterDeduplication() {
        var guardian = MonarchFrostDevelopment.challenges().getFirst();
        var bastion = MonarchFrostDevelopment.challenges().getLast();
        var progress = master();
        var targets = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        long tick = 100;
        for (int encounter = 0; encounter < 3; encounter++) {
            var id = UUID.randomUUID();
            for (var target : targets) {
                progress = progress.observe(List.of(guardian, bastion), event(MonarchTechniques.FROST_DOMAIN,
                        MasteryEvidence.Kind.DOMAIN, target, id, tick, true));
                tick += 40;
            }
        }
        assertTrue(progress.completed().contains(MonarchFrostDevelopment.GUARDIANS));
        assertFalse(progress.completed().contains(MonarchFrostDevelopment.BASTION));
        for (int i = 0; i < 6; i++) {
            var before = progress;
            progress = progress.observe(List.of(bastion), event(MonarchTechniques.FROST_MANIFESTATION,
                    MasteryEvidence.Kind.HIT, UUID.randomUUID(), UUID.randomUUID(), tick, true));
            assertEquals(before, progress, "The owner's generic melee does not impersonate a guardian");
            tick += 40;
        }
        for (int encounter = 0; encounter < 3; encounter++) {
            var id = UUID.randomUUID();
            for (int target = 0; target < 2; target++) {
                progress = progress.observe(List.of(bastion), event(MonarchTechniques.FROST_MANIFESTATION,
                        MasteryEvidence.Kind.SUMMON_ASSIST, targets.get((encounter + target) % 3), id, tick, true));
                tick += 40;
            }
        }
        assertTrue(progress.completed().contains(MonarchFrostDevelopment.BASTION));
        assertEquals(PowerMastery.MASTER, progress.earned(), "These optional certificates never grant native levels or Authority");
    }

    @Test void temporaryAndUnpressuredOutcomesCannotUnlockFrostConstruction() {
        var challenge = MonarchFrostDevelopment.challenges().getFirst();
        var progress = master();
        for (int i = 0; i < 20; i++) {
            var invalid = new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                    MonarchTechniques.FROST_DOMAIN, MasteryEvidence.Kind.DOMAIN, i * 80L, 4, true, i % 2 == 0,
                    false, i % 2 == 0 ? Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE) : Set.of());
            assertEquals(progress, progress.observe(List.of(challenge), invalid));
        }
    }

    private static FamilyProgress master() { return new FamilyProgress(PowerMastery.MASTER, Set.of(), Map.of(), Set.of()); }
    private static MasteryEvidence event(String ability, MasteryEvidence.Kind kind, UUID target, UUID encounter, long tick, boolean hostile) {
        return new MasteryEvidence(UUID.randomUUID(), encounter, target, ability, kind, tick, 4, hostile, false, false,
                Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE));
    }
}
