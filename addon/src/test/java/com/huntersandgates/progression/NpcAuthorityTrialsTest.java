package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerMastery;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcAuthorityTrialsTest {
    @Test void selectiveFamilyRoutesExcludeSansAndOrdinarySignatureFamilies() {
        int supported = 0;
        for (var family : PowerCatalog.get().families().values()) {
            assertEquals(family.authorityEligible() && !family.id().equals("sans"), NpcAuthorityTrials.supports(family.id()), family.id());
            if (!NpcAuthorityTrials.supports(family.id())) continue;
            supported++;
            for (var stage : new AuthorityLedger.Stage[]{AuthorityLedger.Stage.PARTIAL, AuthorityLedger.Stage.COMPLETE}) {
                var trials = NpcAuthorityTrials.challenges(family.id(), stage); assertFalse(trials.isEmpty());
                for (var trial : trials) {
                    assertEquals(PowerMastery.TRANSCENDENT, trial.unlocks()); assertFalse(trial.allowsTraining());
                    assertTrue(trial.distinctEncounters() >= 6 && trial.distinctTargets() >= 6);
                    for (String id : trial.abilities()) {
                        var ability = PowerCatalog.get().abilities().get(id); assertEquals(family.id(), ability.family());
                        if (stage == AuthorityLedger.Stage.PARTIAL) assertNotEquals("authority", ability.tier());
                    }
                }
            }
        }
        assertEquals(15, supported);
    }

    @Test void grandfatheredTranscendentLevelAndPartialPossessionDoNotSatisfyNewTrials() {
        var legacy = FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.TRANSCENDENT, Set.of("gravity_1", "gravity_2"));
        assertFalse(NpcAuthorityTrials.masteryProven("gravity", legacy));
        var proven = proven(); assertTrue(NpcAuthorityTrials.masteryProven("gravity", proven));
        assertFalse(NpcAuthorityTrials.complete("gravity", AuthorityLedger.Stage.PARTIAL, proven, 0));
        assertFalse(NpcAuthorityTrials.complete("gravity", AuthorityLedger.Stage.COMPLETE, proven, 0));
    }

    @Test void actualAuthoredEvidenceQualifiesLaterTrialsWithoutChangingMasteryOrGrantingTheNextStage() {
        FamilyProgress progress = proven(); long tick = 1000;
        var challenges = NpcAuthorityTrials.challenges("gravity", AuthorityLedger.Stage.PARTIAL);
        for (var challenge : challenges) {
            for (int i = 0; i < challenge.outcomes(); i++) {
                var evidence = new MasteryEvidence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                        challenge.abilities().iterator().next(), challenge.kinds().iterator().next(), tick,
                        2, true, false, false, challenge.tactics());
                progress = progress.observe(challenges, evidence); tick += challenge.minimumInterval();
            }
        }
        assertEquals(PowerMastery.TRANSCENDENT, progress.earned());
        assertTrue(NpcAuthorityTrials.complete("gravity", AuthorityLedger.Stage.PARTIAL, progress, 999));
        assertFalse(NpcAuthorityTrials.complete("gravity", AuthorityLedger.Stage.PARTIAL, progress, tick));
        assertFalse(NpcAuthorityTrials.complete("gravity", AuthorityLedger.Stage.COMPLETE, progress, 999));
    }

    @Test void trainingTemporaryTargetsAndRepeatedEncounterTargetsCannotEarnAuthorityTrials() {
        var challenge = NpcAuthorityTrials.challenges("gravity", AuthorityLedger.Stage.PARTIAL).getFirst();
        var target = UUID.randomUUID(); var encounter = UUID.randomUUID();
        var source = challenge.abilities().iterator().next(); var kind = challenge.kinds().iterator().next();
        var training = new MasteryEvidence(UUID.randomUUID(), encounter, target, source, kind, 1000, 2, false, false, true, challenge.tactics());
        var temporary = new MasteryEvidence(UUID.randomUUID(), encounter, target, source, kind, 1000, 2, true, true, false, challenge.tactics());
        assertEquals(ChallengeProgress.EMPTY, ChallengeProgress.EMPTY.observe(challenge, training));
        assertEquals(ChallengeProgress.EMPTY, ChallengeProgress.EMPTY.observe(challenge, temporary));
        var actual = new MasteryEvidence(UUID.randomUUID(), encounter, target, source, kind, 1000, 2, true, false, false, challenge.tactics());
        var first = ChallengeProgress.EMPTY.observe(challenge, actual);
        var repeated = new MasteryEvidence(UUID.randomUUID(), encounter, target, source, kind, 2000, 2, true, false, false, challenge.tactics());
        assertEquals(1, first.outcomes()); assertEquals(first, first.observe(challenge, repeated));
    }

    @Test void zeroDamageTimeDomainRequiresItsRealControlOutcomeRatherThanDamage() {
        for (var challenge : PowerMasteryCatalog.challenges("time")) if (challenge.abilities().contains("time_1"))
            assertEquals(Set.of(MasteryEvidence.Kind.CONTROL), challenge.kinds());
        var partial = NpcAuthorityTrials.challenges("time", AuthorityLedger.Stage.PARTIAL).getFirst();
        assertEquals(Set.of(MasteryEvidence.Kind.CONTROL), partial.kinds());
    }

    private static FamilyProgress proven() {
        var completed = PowerMasteryCatalog.challenges("gravity").stream().map(MasteryChallenge::id).collect(Collectors.toSet());
        return new FamilyProgress(PowerMastery.TRANSCENDENT, completed, Map.of(), Set.of());
    }
}
