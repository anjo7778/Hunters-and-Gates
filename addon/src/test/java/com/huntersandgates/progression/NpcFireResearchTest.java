package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcFireResearchTest {
    private static UUID id(long value) { return new UUID(0, value); }
    private static FamilyProgress advanced() {
        return new FamilyProgress(PowerMastery.ADVANCED, Set.of("fire_intermediate", "fire_advanced"),
                Map.of(), Set.of("fire_1"), 9_000);
    }
    private static NpcFireResearch.Sample sample(int number, long tick) {
        return new NpcFireResearch.Sample(id(1), id(2), "room_" + number, id(10 + number), id(20 + number),
                id(30 + number), id(40 + number), tick - 100, tick - 12, tick, 10, 19,
                new NpcFireResearch.Health(20, 14), new NpcFireResearch.Health(20, 18));
    }
    private static FamilyProgress earned() {
        var progress = advanced();
        for (int i = 0; i < 3; i++) progress = NpcFireResearch.observe(progress, sample(i, 200 + i * 200L));
        return progress;
    }

    @Test void threeDistinctSampleDescriptionsEarnOnlyTheNamedCertificate() {
        var original = advanced(); var progress = original;
        for (int i = 0; i < 3; i++) {
            progress = NpcFireResearch.observe(progress, sample(i, 200 + i * 200L));
            assertEquals(i + 1, NpcFireResearch.samples(progress));
            assertEquals(i == 2, NpcFireResearch.certified(progress));
            assertEquals(original.earned(), progress.earned());
            assertEquals(original.lastOutcomeTick(), progress.lastOutcomeTick());
            assertEquals(original.legacyAbilities(), progress.legacyAbilities());
        }
        assertEquals(Set.of("fire_intermediate", "fire_advanced", NpcFireResearch.CERTIFICATE), progress.completed());
        assertFalse(progress.evidence().containsKey(NpcFireResearch.CERTIFICATE));
        assertSame(progress, NpcFireResearch.observe(progress, sample(4, 1_200)));
    }

    @Test void importedStageAndLegacyVariantStringCannotBecomeDiscovery() {
        var legacy = FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.TRANSCENDENT, Set.of(NpcFireResearch.VARIANT));
        assertFalse(NpcFireResearch.eligible(legacy));
        assertSame(legacy, NpcFireResearch.observe(legacy, sample(0, 200)));
        var oneMilestone = new FamilyProgress(PowerMastery.ADVANCED, Set.of("fire_advanced"), Map.of(), Set.of());
        assertFalse(NpcFireResearch.eligible(oneMilestone));
        assertFalse(NpcFireResearch.certified(new FamilyProgress(PowerMastery.ADVANCED,
                Set.of(NpcFireResearch.CERTIFICATE), Map.of(), Set.of())));
    }

    @Test void sameReceiptOrEncounterOrTargetAndEarlyOrRewoundTimeCannotAdvance() {
        var event = sample(0, 200); var first = NpcFireResearch.observe(advanced(), event);
        assertSame(first, NpcFireResearch.observe(first, event));
        var anotherCastSameEncounter = new NpcFireResearch.Sample(id(1), id(2), "room_0", id(99), id(98), id(97), id(96),
                500, 588, 600, 10, 19, event.primaryHealth(), event.secondaryHealth());
        assertSame(first, NpcFireResearch.observe(first, anotherCastSameEncounter));
        var anotherEncounterSameTarget = new NpcFireResearch.Sample(id(1), id(2), "room_1", id(91), event.secondary(), id(92), id(93),
                500, 588, 600, 10, 19, event.primaryHealth(), event.secondaryHealth());
        assertSame(first, NpcFireResearch.observe(first, anotherEncounterSameTarget));
        assertSame(first, NpcFireResearch.observe(first, sample(1, 399)));
        assertSame(first, NpcFireResearch.observe(first, sample(1, 199)));
        assertEquals(2, NpcFireResearch.samples(NpcFireResearch.observe(first, sample(1, 400))));
    }

    @Test void stableNativeInstanceAndEncounterIdentitySurviveCallbackRecreation() {
        var a = sample(0, 200); var copy = new NpcFireResearch.Sample(a.hunter(), a.instance(), a.encounter(), a.primary(), a.secondary(),
                a.markCast(), a.fieldCast(), a.markTick(), a.fieldTick(), a.tick(), a.markPaid(), a.fieldPaid(), a.primaryHealth(), a.secondaryHealth());
        assertEquals(a.eventIdentity(), copy.eventIdentity()); assertEquals(a.encounterIdentity(), copy.encounterIdentity());
        var otherInstance = new NpcFireResearch.Sample(a.hunter(), id(99), a.encounter(), a.primary(), a.secondary(),
                a.markCast(), a.fieldCast(), a.markTick(), a.fieldTick(), a.tick(), a.markPaid(), a.fieldPaid(), a.primaryHealth(), a.secondaryHealth());
        assertNotEquals(a.encounterIdentity(), otherInstance.encounterIdentity());
        assertNotEquals(a.eventIdentity(), otherInstance.eventIdentity());
    }

    @Test void bothPositiveNativePaymentsAndOrderedBoundedSourcesAreNecessary() {
        var a = sample(0, 200);
        for (int[] paid : new int[][]{{0, 19}, {10, 0}, {-1, 19}, {10, 101}}) assertThrows(IllegalArgumentException.class, () ->
                new NpcFireResearch.Sample(a.hunter(), a.instance(), a.encounter(), a.primary(), a.secondary(), a.markCast(), a.fieldCast(),
                        a.markTick(), a.fieldTick(), a.tick(), paid[0], paid[1], a.primaryHealth(), a.secondaryHealth()));
        assertThrows(IllegalArgumentException.class, () -> new NpcFireResearch.Sample(a.hunter(), a.instance(), a.encounter(),
                a.primary(), a.secondary(), a.markCast(), a.markCast(), a.markTick(), a.fieldTick(), a.tick(), 10, 19, a.primaryHealth(), a.secondaryHealth()));
        assertThrows(IllegalArgumentException.class, () -> new NpcFireResearch.Sample(a.hunter(), a.instance(), a.encounter(),
                a.primary(), a.secondary(), a.markCast(), a.fieldCast(), 60, a.fieldTick(), 200, 10, 19, a.primaryHealth(), a.secondaryHealth()));
        assertThrows(IllegalArgumentException.class, () -> new NpcFireResearch.Sample(a.hunter(), a.instance(), a.encounter(),
                a.primary(), a.secondary(), a.markCast(), a.fieldCast(), 100, 100, 110, 10, 19, a.primaryHealth(), a.secondaryHealth()));
    }

    @Test void zeroHealingAbsorptionOnlyAndDeadTargetsDoNotDescribeUsefulHpWrites() {
        for (float[] values : new float[][]{{20, 20}, {19, 20}, {20, 19.5F}, {20, 0}, {Float.NaN, 3}, {20, Float.POSITIVE_INFINITY}})
            assertThrows(IllegalArgumentException.class, () -> new NpcFireResearch.Health(values[0], values[1]));
        assertEquals(1F, new NpcFireResearch.Health(2, 1).loss());
    }

    @Test void originalPortfolioCodecRetainsPartialAndCompletedResearchWithoutSchemaChange() {
        var portfolio = PowerPortfolio.EMPTY.acquire("fire").acquire("frost").progress("fire", advanced());
        var original = PowerPortfolioNbt.write(portfolio);
        assertEquals(2, original.getInt("schema"));
        assertEquals(original, PowerPortfolioNbt.write(PowerPortfolioNbt.read(original)));
        for (var research : new FamilyProgress[]{NpcFireResearch.observe(advanced(), sample(0, 200)), earned()}) {
            var next = portfolio.progress("fire", research); assertTrue(next.preserves(portfolio));
            var saved = PowerPortfolioNbt.write(next); var restored = PowerPortfolioNbt.read(saved);
            assertEquals(2, saved.getInt("schema")); assertEquals(next, restored); assertEquals(saved, PowerPortfolioNbt.write(restored));
            assertEquals(portfolio.families().get("frost"), restored.families().get("frost"));
            assertEquals(9_000, restored.families().get("fire").lastOutcomeTick());
        }
    }

    @Test void rawWrongTypedResearchCounterRemainsARejectedOriginalPortfolio() {
        var progress = NpcFireResearch.observe(advanced(), sample(0, 200));
        var raw = PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("fire").progress("fire", progress));
        var proof = raw.getCompound("families").getCompound("fire").getCompound("evidence").getCompound(NpcFireResearch.CERTIFICATE);
        assertTrue(proof.contains("outcomes", Tag.TAG_INT)); proof.putFloat("outcomes", 1F);
        var untouched = raw.copy(); assertThrows(IllegalArgumentException.class, () -> PowerPortfolioNbt.read(raw)); assertEquals(untouched, raw);
    }

    @Test void incoherentPairSetsCannotActAsAResearchPrefix() {
        var original = advanced(); var proof = new ChallengeProgress(1, 200, Set.of(id(1)), Set.of(id(2)), Set.of(id(3)), Set.of(id(4) + ":" + id(2)));
        var malformed = new FamilyProgress(original.earned(), original.completed(), Map.of(NpcFireResearch.CERTIFICATE, proof), original.legacyAbilities());
        assertFalse(NpcFireResearch.healthy(malformed)); assertEquals(-1, NpcFireResearch.samples(malformed));
        assertSame(malformed, NpcFireResearch.observe(malformed, sample(1, 400)));
    }

    @Test void fullExistingStoragePreservesTheUncommittedExperiment() {
        var original = advanced(); var records = new LinkedHashMap<String, ChallengeProgress>();
        for (int i = 0; i < 64; i++) records.put("unrelated_" + i, ChallengeProgress.EMPTY);
        var fullEvidence = new FamilyProgress(original.earned(), original.completed(), records, original.legacyAbilities());
        assertSame(fullEvidence, NpcFireResearch.observe(fullEvidence, sample(0, 200)));
        var two = NpcFireResearch.observe(NpcFireResearch.observe(original, sample(0, 200)), sample(1, 400));
        var completed = new HashSet<>(two.completed()); for (int i = 0; completed.size() < 128; i++) completed.add("earned_" + i);
        var fullCertificates = new FamilyProgress(two.earned(), completed, two.evidence(), two.legacyAbilities(), two.lastOutcomeTick());
        assertSame(fullCertificates, NpcFireResearch.observe(fullCertificates, sample(2, 600)));
        assertEquals(2, NpcFireResearch.samples(fullCertificates));
    }

    @Test void sameTickOrdinaryEvidenceIsPreservedRatherThanReplacedByResearch() {
        var challenge = new MasteryChallenge("unrelated_expert", PowerMastery.EXPERT, Set.of(MasteryEvidence.Kind.HIT), Set.of("fire_1"), 2, 2, 1, 20, 1, false);
        var before = new FamilyProgress(PowerMastery.ADVANCED, advanced().completed(), Map.of(), Set.of(), -1);
        var hit = new MasteryEvidence(id(90), id(91), id(92), "fire_1", MasteryEvidence.Kind.HIT, 200, 2, true, false, false);
        var ordinary = before.observe(java.util.List.of(challenge), hit);
        var after = NpcFireResearch.observe(ordinary, sample(0, 200));
        assertEquals(ordinary.evidence().get(challenge.id()), after.evidence().get(challenge.id()));
        assertEquals(ordinary.lastOutcomeTick(), after.lastOutcomeTick()); assertEquals(1, NpcFireResearch.samples(after));
        var researchFirst = NpcFireResearch.observe(before, sample(0, 200));
        assertEquals(after, researchFirst.observe(java.util.List.of(challenge), hit));
    }
}
