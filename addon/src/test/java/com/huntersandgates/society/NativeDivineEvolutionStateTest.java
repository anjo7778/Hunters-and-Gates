package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NativeDivineEvolutionState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pure provenance rejection tests. These controlled values are never native gameplay evidence. */
final class NativeDivineEvolutionStateTest {
    static final UUID HUNTER = id(1);
    static final long SEED = 73_912;
    static final String FINGERPRINT = "a".repeat(64);
    static UUID id(long value) { return new UUID(73, value); }
    static Authority authority() { return new Authority(id(2), 10, 20, id(3), 30, 40); }
    static Admission admission(Template template, long base) {
        return new Admission(HUNTER, id(base + 1), id(base + 2), id(4), id(base + 3), id(base + 4), id(base + 5),
                "sololeveling:dungeon_dimension_s", template, "boss-room/0", "boss/0", id(base + 6), base,
                FINGERPRINT, 7, 9);
    }
    static PaidCast paid(Admission source, long offset, String ability) {
        return new PaidCast(id(source.admittedAt() + 100 + offset), source.body(), source.castSession(), ability,
                FINGERPRINT, source.powerPolicyRevision(), source.admittedAt() + offset, 7);
    }
    static Receipt receipt(Template template, long base) {
        var source = admission(template, base);
        var damage = new ArrayList<Damage>();
        for (int i = 1; i <= OFFENSIVE_CASTS; i++)
            damage.add(new Damage(paid(source, i, "divine_energy_1"), source.boss(), base + 10 + i, 100 - i, 99 - i, 40));
        var support = new Support(paid(source, 4, "divine_energy_2"), SupportKind.HEAL, source.body(), source.boss(),
                id(base + 50), base + 15, 3, 2);
        return new Receipt(source, damage, support, base + 20, base + 20);
    }
    static NativeDivineEvolutionState qualified() {
        return new NativeDivineEvolutionState(HUNTER, SEED, authority(), receipt(Template.ABSOLUTE_BEING, 100), null);
    }
    static NativeDivineEvolutionState ascended() { return qualified().withAscension(receipt(Template.RULERS_VIGIL, 200)); }
    static Damage using(Damage hit, PaidCast cast) {
        return new Damage(cast, hit.target(), hit.tick(), hit.healthBefore(), hit.healthAfter(), hit.altarWindowTicks());
    }
    static Receipt using(Receipt source, Admission admission) {
        return new Receipt(admission, source.damage(), source.support(), source.deathTick(), source.dropsTick());
    }
    static Receipt revisions(Receipt source, long admittedRevision, long[] revisions, long[] paidAt) {
        var a = source.admission();
        var entry = new Admission(a.hunter(), a.body(), a.castSession(), a.player(), a.party(), a.gate(), a.instance(),
                a.dimension(), a.template(), a.encounter(), a.marker(), a.boss(), a.admittedAt(),
                a.catalogueFingerprint(), admittedRevision, a.evolutionRevision());
        var hits = new ArrayList<Damage>();
        for (int i = 0; i < OFFENSIVE_CASTS; i++)
            hits.add(using(source.damage().get(i), revision(source.damage().get(i).cast(), revisions[i], paidAt[i])));
        var s = source.support();
        var support = new Support(revision(s.cast(), revisions[3], paidAt[3]), s.kind(), s.recipient(), s.aggressor(),
                s.nativeEvent(), s.tick(), s.available(), s.contributed());
        return new Receipt(entry, hits, support, source.deathTick(), source.dropsTick());
    }
    private static PaidCast revision(PaidCast source, long revision, long paidAt) {
        return new PaidCast(source.identity(), source.body(), source.session(), source.ability(), source.catalogueFingerprint(),
                revision, paidAt, source.paidFatigue());
    }

    @Test void valueTransitionRetainsTheOriginalQualificationAndOnlyOneLaterReceipt() {
        var before = qualified(); var later = receipt(Template.RULERS_VIGIL, 200); var after = before.withAscension(later);
        assertNull(before.ascension()); assertSame(before.qualification(), after.qualification());
        assertEquals(authority(), after.authority()); assertEquals(later, after.ascension());
        assertSame(after, after.withAscension(later));
        assertThrows(IllegalStateException.class, () -> after.withAscension(receipt(Template.RULERS_VIGIL, 300)));
    }

    @Test void completeAuthorityChronologyCannotBeForgedByOneFragmentOrEqualTicks() {
        assertThrows(IllegalArgumentException.class, () -> new Authority(id(2), 10, 20, id(2), 30, 40));
        assertThrows(IllegalArgumentException.class, () -> new Authority(id(2), 10, 10, id(3), 30, 40));
        assertThrows(IllegalArgumentException.class, () -> new Authority(id(2), 10, 20, id(3), 20, 40));
        assertThrows(IllegalArgumentException.class, () -> new Authority(id(2), 10, 20, id(3), 30, 30));
        assertThrows(IllegalArgumentException.class, () -> new NativeDivineEvolutionState(HUNTER, SEED,
                new Authority(id(2), 10, 20, id(3), 30, 100), qualified().qualification(), null));
    }

    @Test void savedValuesCannotMatchAnotherOwnerWorldFamilyOrReplacementAuthority() {
        var state = ascended();
        assertTrue(state.matchesCurrentOwner(HUNTER, SEED, FAMILY, authority(), 220));
        assertFalse(state.matchesCurrentOwner(id(99), SEED, FAMILY, authority(), 220));
        assertFalse(state.matchesCurrentOwner(HUNTER, SEED + 1, FAMILY, authority(), 220));
        assertFalse(state.matchesCurrentOwner(HUNTER, SEED, "sans", authority(), 220));
        assertFalse(state.matchesCurrentOwner(HUNTER, SEED, FAMILY, null, 220));
        assertFalse(state.matchesCurrentOwner(HUNTER, SEED, FAMILY, new Authority(id(2), 10, 20, id(9), 30, 40), 220));
        assertFalse(state.matchesCurrentOwner(HUNTER, SEED, FAMILY, new Authority(id(2), 10, 20, id(3), 30, 41), 220));
    }

    @Test void futureTerminalRecordsRemainUnusableAtTheActualCurrentClock() {
        assertFalse(qualified().matchesCurrentOwner(HUNTER, SEED, FAMILY, authority(), 119));
        assertFalse(ascended().matchesCurrentOwner(HUNTER, SEED, FAMILY, authority(), 219));
        assertFalse(qualified().matchesCurrentOwner(HUNTER, SEED, FAMILY, authority(), -1));
        var veryLate = new NativeDivineEvolutionState(HUNTER, SEED, authority(),
                receipt(Template.ABSOLUTE_BEING, Long.MAX_VALUE - 1_000), null);
        assertFalse(veryLate.matchesCurrentOwner(HUNTER, SEED, FAMILY, authority(), 1_000));
    }

    @Test void exactNativeTemplateOrderingCannotBeReplacedByARankOrAnotherBoss() {
        assertThrows(IllegalArgumentException.class, () -> new NativeDivineEvolutionState(HUNTER, SEED, authority(),
                receipt(Template.RULERS_VIGIL, 100), null));
        assertThrows(IllegalArgumentException.class, () -> qualified().withAscension(receipt(Template.ABSOLUTE_BEING, 200)));
        assertThrows(IllegalArgumentException.class, () -> qualified().withAscension(receipt(Template.RULERS_VIGIL, 120)));
        assertThrows(IllegalArgumentException.class, () -> new NativeDivineEvolutionState(id(999), SEED, authority(),
                qualified().qualification(), null));
    }

    @Test void laterTemplateStillCannotReuseTheOriginalInstance() {
        var later = receipt(Template.RULERS_VIGIL, 200); var a = later.admission();
        var reused = new Admission(a.hunter(), a.body(), a.castSession(), a.player(), a.party(), a.gate(),
                qualified().qualification().admission().instance(), a.dimension(), a.template(), a.encounter(), a.marker(),
                a.boss(), a.admittedAt(), a.catalogueFingerprint(), a.powerPolicyRevision(), a.evolutionRevision());
        assertThrows(IllegalArgumentException.class, () -> qualified().withAscension(using(later, reused)));
    }

    @Test void exactCarrierAndRecordedRecipientsBoundTheFirstSupportedRoute() {
        for (var template : Template.values()) {
            var a = admission(template, 100);
            for (var dimension : List.of("minecraft:overworld", "sololeveling:dungeon_dimension_a", "custom:dungeon_dimension_s"))
                assertThrows(IllegalArgumentException.class, () -> new Admission(a.hunter(), a.body(), a.castSession(),
                        a.player(), a.party(), a.gate(), a.instance(), dimension, a.template(), a.encounter(), a.marker(),
                        a.boss(), a.admittedAt(), a.catalogueFingerprint(), a.powerPolicyRevision(), a.evolutionRevision()));
            var receipt = receipt(template, 100); var s = receipt.support();
            var playerSupport = new Support(s.cast(), s.kind(), a.player(), s.aggressor(), s.nativeEvent(),
                    s.tick(), s.available(), s.contributed());
            assertDoesNotThrow(() -> new Receipt(a, receipt.damage(), playerSupport, 120, 120));
            var otherMember = new Support(s.cast(), s.kind(), id(999), s.aggressor(), s.nativeEvent(),
                    s.tick(), s.available(), s.contributed());
            assertThrows(IllegalArgumentException.class, () -> new Receipt(a, receipt.damage(), otherMember, 120, 120));
        }
    }

    @Test void threeOutcomesNeedThreeDistinctPaidCastsAndASeparateSupportPayment() {
        var source = qualified().qualification(); var hits = new ArrayList<>(source.damage());
        hits.set(1, using(hits.get(1), hits.getFirst().cast()));
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), hits, source.support(), 120, 120));
        var first = source.damage().getFirst().cast();
        var guardCast = new PaidCast(first.identity(), first.body(), first.session(), "divine_energy_authority",
                first.catalogueFingerprint(), first.policyRevision(), first.paidAt(), first.paidFatigue());
        var support = new Support(guardCast, SupportKind.GUARD, source.admission().body(), source.admission().boss(), id(999), 116, 4, 2);
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), source.damage(), support, 120, 120));
    }

    @Test void zeroPaymentAbsorptionOnlyAndClosedGodWindowsCannotBecomeOffensiveProof() {
        var source = admission(Template.ABSOLUTE_BEING, 100); var cast = paid(source, 1, "divine_energy_1");
        assertThrows(IllegalArgumentException.class, () -> new PaidCast(cast.identity(), cast.body(), cast.session(), cast.ability(),
                FINGERPRINT, cast.policyRevision(), cast.paidAt(), 0));
        assertThrows(IllegalArgumentException.class, () -> new Damage(cast, source.boss(), 110, 100, 100, 40));
        assertThrows(IllegalArgumentException.class, () -> new Damage(cast, source.boss(), 110, 100, 99, 0));
        assertThrows(IllegalArgumentException.class, () -> new Damage(cast, source.boss(), 110, Double.POSITIVE_INFINITY, 99, 40));
        assertThrows(IllegalArgumentException.class, () -> new Damage(cast, source.boss(), 110, 100, Double.NaN, 40));
    }

    @Test void copiedBodySessionCatalogueOrPolicyCannotFundAnEncounter() {
        var source = qualified().qualification(); var hit = source.damage().getFirst(); var cast = hit.cast();
        for (var replacement : List.of(
                new PaidCast(cast.identity(), id(999), cast.session(), cast.ability(), FINGERPRINT, 7, 101, 7),
                new PaidCast(cast.identity(), cast.body(), id(999), cast.ability(), FINGERPRINT, 7, 101, 7),
                new PaidCast(cast.identity(), cast.body(), cast.session(), cast.ability(), "b".repeat(64), 7, 101, 7),
                new PaidCast(cast.identity(), cast.body(), cast.session(), cast.ability(), FINGERPRINT, 8, 101, 7),
                new PaidCast(cast.identity(), cast.body(), cast.session(), cast.ability(), FINGERPRINT, 7, 99, 7))) {
            var hits = new ArrayList<>(source.damage()); hits.set(0, using(hit, replacement));
            assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), hits, source.support(), 120, 120));
        }
    }

    @Test void supportMustDebitABoundedRealOutcomeFromTheSameBoss() {
        var source = qualified().qualification(); var s = source.support();
        assertThrows(IllegalArgumentException.class, () -> new Support(s.cast(), s.kind(), s.recipient(), s.aggressor(), s.nativeEvent(), s.tick(), 1, 2));
        assertThrows(IllegalArgumentException.class, () -> new Support(s.cast(), s.kind(), s.recipient(), s.aggressor(), s.nativeEvent(), s.tick(), 2, 0));
        assertThrows(IllegalArgumentException.class, () -> new Support(s.cast(), s.kind(), s.recipient(), s.aggressor(), s.nativeEvent(), s.tick(), Double.NaN, 1));
        var foreign = new Support(s.cast(), s.kind(), s.recipient(), id(999), s.nativeEvent(), s.tick(), 2, 1);
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), source.damage(), foreign, 120, 120));
        var late = new Support(s.cast(), s.kind(), s.recipient(), s.aggressor(), s.nativeEvent(), 121, 2, 1);
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), source.damage(), late, 120, 120));
    }

    @Test void terminalNeedsTheSameNativeDeathDropTickAndTheFixedEvidenceBound() {
        var source = qualified().qualification();
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), source.damage(), source.support(), 120, 121));
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), source.damage().subList(0, 2), source.support(), 120, 120));
        var tooMany = new ArrayList<>(source.damage()); tooMany.add(source.damage().getFirst());
        assertThrows(IllegalArgumentException.class, () -> new Receipt(source.admission(), tooMany, source.support(), 120, 120));
    }

    @Test void receiptCollectionsCannotBeMutatedIntoExtraOutcomesAfterValidation() {
        var source = qualified().qualification(); var original = new ArrayList<>(source.damage());
        var saved = new Receipt(source.admission(), original, source.support(), 120, 120); original.clear();
        assertEquals(3, saved.damage().size());
        assertThrows(UnsupportedOperationException.class, () -> saved.damage().clear());
    }

    @Test void aNewInstanceCannotReplayTheSameOriginalSupportEvent() {
        var prior = qualified(); var later = receipt(Template.RULERS_VIGIL, 200); var s = later.support();
        var replay = new Support(s.cast(), s.kind(), s.recipient(), s.aggressor(), prior.qualification().support().nativeEvent(),
                s.tick(), s.available(), s.contributed());
        var candidate = new Receipt(later.admission(), later.damage(), replay, later.deathTick(), later.dropsTick());
        assertThrows(IllegalArgumentException.class, () -> prior.withAscension(candidate));
    }

    @Test void unrelatedGlobalTransactionsRemainVerbatimInDistinctOriginalPayments() {
        var before = qualified().qualification();
        var after = revisions(before, 7, new long[]{7, 10, 14, 25}, new long[]{101, 102, 103, 104});
        assertEquals(7, after.admission().powerPolicyRevision()); assertEquals(25, after.lastPaymentRevision());
        for (int i = 0; i < OFFENSIVE_CASTS; i++) assertEquals(before.damage().get(i).cast().identity(), after.damage().get(i).cast().identity());
        assertEquals(List.of(7L, 10L, 14L), after.damage().stream().map(hit -> hit.cast().policyRevision()).toList());
        assertEquals(25, after.support().cast().policyRevision());
    }

    @Test void actualPaymentTimeOrdersRevisionsIndependentlyOfLaterImpactOrder() {
        var receipt = revisions(qualified().qualification(), 7, new long[]{9, 7, 8, 10}, new long[]{103, 101, 102, 104});
        assertEquals(List.of(9L, 7L, 8L), receipt.damage().stream().map(hit -> hit.cast().policyRevision()).toList());
        assertEquals(10, receipt.lastPaymentRevision());
    }

    @Test void equalNativePaymentTicksDoNotInventAnUnrecordedCommitOrder() {
        assertDoesNotThrow(() -> revisions(qualified().qualification(), 7,
                new long[]{9, 7, 8, 10}, new long[]{101, 101, 101, 102}));
        assertThrows(IllegalArgumentException.class, () -> revisions(qualified().qualification(), 7,
                new long[]{9, 7, 8, 8}, new long[]{101, 101, 101, 102}));
    }

    @Test void preAdmissionAndBackwardsCrossTickRevisionsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> revisions(qualified().qualification(), 7,
                new long[]{6, 7, 8, 9}, new long[]{101, 102, 103, 104}));
        assertThrows(IllegalArgumentException.class, () -> revisions(qualified().qualification(), 7,
                new long[]{7, 9, 8, 10}, new long[]{101, 102, 103, 104}));
        assertThrows(IllegalArgumentException.class, () -> revisions(qualified().qualification(), 7,
                new long[]{7, 8, 10, 9}, new long[]{101, 102, 103, 104}));
    }

    @Test void storedPaymentsCannotAuthorizeUseAgainstAnEarlierCurrentPowerOwner() {
        var receipt = revisions(qualified().qualification(), 7, new long[]{7, 10, 14, 25}, new long[]{101, 102, 103, 104});
        var state = new NativeDivineEvolutionState(HUNTER, SEED, authority(), receipt, null);
        assertFalse(state.matchesPowerOwnerRevision(-1)); assertFalse(state.matchesPowerOwnerRevision(24));
        assertTrue(state.matchesPowerOwnerRevision(25)); assertTrue(state.matchesPowerOwnerRevision(26));
    }

    @Test void laterAscensionAdmissionCannotPrecedeAnEarlierOriginalPaymentRevision() {
        var first = revisions(qualified().qualification(), 7, new long[]{7, 8, 9, 10}, new long[]{101, 102, 103, 104});
        var state = new NativeDivineEvolutionState(HUNTER, SEED, authority(), first, null);
        assertThrows(IllegalArgumentException.class, () -> state.withAscension(receipt(Template.RULERS_VIGIL, 200)));
        var later = revisions(receipt(Template.RULERS_VIGIL, 200), 10, new long[]{10, 11, 11, 12}, new long[]{201, 202, 203, 204});
        var ascended = state.withAscension(later);
        assertFalse(ascended.matchesPowerOwnerRevision(11)); assertTrue(ascended.matchesPowerOwnerRevision(12));
    }
}
