package com.huntersandgates.families.fire;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Authored progression contract tests. Native outcome production is tested separately. */
class FireMasteryJourneyTest {
    @Test void everyAuthoredTransitionIsReachableWithoutAuthorityOrRankAndRetainsLegacyUnlocks() {
        var challenges = PowerMasteryCatalog.challenges("fire");
        var progress = FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.BEGINNER, List.of("fire_authority"));
        long tick = 100;
        for (var stage : PowerMastery.values()) {
            if (stage == PowerMastery.BEGINNER) continue;
            var challenge = challenges.stream().filter(c -> c.unlocks() == stage).findFirst().orElseThrow();
            var source = challenge.abilities().iterator().next();
            var ability = PowerCatalog.get().abilities().get(source);
            assertEquals("fire", ability.family());
            assertNotEquals("authority", ability.tier());
            assertTrue(ability.requiredMastery().ordinal() < stage.ordinal() || ability.tier().equals("awakening"));
            for (int i = 0; i < challenge.outcomes(); i++) {
                tick += challenge.minimumInterval();
                var receipt = receipt(challenge, source, tick, UUID.randomUUID(), UUID.randomUUID(), false, challenge.tactics());
                var next = progress.observe(challenges, receipt);
                assertNotSame(progress, next, "A distinct, spaced useful receipt must advance " + challenge.id());
                if (i < challenge.outcomes()-1) assertEquals(PowerMastery.values()[stage.ordinal()-1], next.earned());
                progress = next;
                assertSame(progress, progress.observe(challenges, receipt), "Replaying an accepted receipt cannot advance the next stage");
            }
            assertEquals(stage, progress.earned(), challenge.id());
            assertTrue(progress.completed().contains(challenge.id()));
            assertTrue(progress.legacyAbilities().contains("fire_authority"), "The stable historical signature remains learned");
            assertTrue(progress.evidence().isEmpty(), "Completed transition witnesses are released");
        }
        assertEquals(5, progress.completed().size());
        var portfolio = PowerPortfolio.EMPTY.acquire("fire").acquire("water").progress("fire", progress);
        assertEquals(PowerMastery.BEGINNER, portfolio.families().get("water").earned());
    }

    @Test void primordialDisciplineRejectsUnqualifiedTemporaryAndRepeatedEncounterOutcomes() {
        var challenge = PowerMasteryCatalog.challenges("fire").stream().filter(c -> c.unlocks()==PowerMastery.TRANSCENDENT).findFirst().orElseThrow();
        var challenges = List.of(challenge);
        var progress = FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.MASTER, List.of("fire_authority"));
        var target = UUID.randomUUID();
        var encounter = UUID.randomUUID();
        var source = challenge.abilities().iterator().next();
        assertSame(progress, progress.observe(challenges, receipt(challenge, source, 1000, target, encounter, false, Set.of())));
        assertSame(progress, progress.observe(challenges, receipt(challenge, source, 1000, target, encounter, true, challenge.tactics())));
        var first = progress.observe(challenges, receipt(challenge, source, 1000, target, encounter, false, challenge.tactics()));
        assertNotSame(progress, first);
        assertSame(first, first.observe(challenges, receipt(challenge, source, 2000, target, encounter, false, challenge.tactics())));
        assertSame(first, first.observe(challenges, receipt(challenge, source, 999, UUID.randomUUID(), UUID.randomUUID(), false, challenge.tactics())));
        assertEquals(PowerMastery.MASTER, first.earned());
    }

    private static MasteryEvidence receipt(MasteryChallenge challenge, String source, long tick, UUID target,
            UUID encounter, boolean temporary, Set<MasteryEvidence.Tactic> tactics) {
        return new MasteryEvidence(UUID.randomUUID(), encounter, target, source,
                challenge.kinds().iterator().next(), tick, challenge.minimumMagnitude()+1, true, temporary, false, tactics);
    }
}
