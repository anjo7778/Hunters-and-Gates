package com.huntersandgates.society.civic;

import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.history.WorldChronicle.*;
import com.huntersandgates.society.civic.RisingHunterTrends.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RisingHunterTrendsTest {
    private static final UUID REGION = new UUID(1, 1), SECOND_REGION = new UUID(1, 2), HUNTER = id(1);
    private static final CivicState.Registration PUBLIC = person(1, "A Hunter", 0, false, CivicState.LicenseStatus.ACTIVE, false);
    private static final NativeIdentity NATIVE = new NativeIdentity(HUNTER, false, true);

    @Test void equalCompletedWindowsIncludeBothBoundariesAndExcludeTheCurrentNativeCycle() {
        var history = history(0);
        for (long cycle : new long[]{39, 40, 69, 70, 80, 99, 100, 100, 101}) fact(history, cycle, HUNTER, Kind.HUNTER_RAID_CLEAR);
        var view = project(history, 100);
        assertEquals(Status.AVAILABLE, view.status()); assertEquals(new Windows(40, 70, 100), view.windows());
        assertEquals(List.of(new Entry(HUNTER, PUBLIC.name(), 0, 2, 3, 1)), view.entries());
        assertEquals("Completed Society cycles 40–69 vs 70–99; 30 per window.", view.windowDescription());
        assertTrue(view.entries().getFirst().evidence().contains("3 recent vs 2 previous"));
    }

    @Test void anAbsentOrShortArchiveNeverClaimsACompleteZeroBaseline() {
        assertEquals(Status.HISTORY_UNCONFIGURED, project(null, 100).status());
        assertEquals(Status.INSUFFICIENT_HISTORY, project(history(0), 59).status());
        assertEquals(Status.INSUFFICIENT_HISTORY, project(history(41), 100).status());
        assertEquals(Status.AVAILABLE, project(history(40), 100).status());
        assertEquals(Status.NATIVE_UNAVAILABLE, project(history(0), -1).status());
        assertFalse(project(history(41), 100).available()); assertTrue(project(history(40), 100).entries().isEmpty());
    }

    @Test void anySavedCaptureGapRemainsUnavailableEvenWhenItsFirstCyclePredatesBothWindows() {
        var history = history(0); fact(history, 80, HUNTER, Kind.HUNTER_RESCUE);
        history.noteCaptureFailure(new UUID(2, 1), 1);
        var before = ChronicleCodec.encode(history);
        var view = project(history, 100);
        assertEquals(Status.CAPTURE_GAP, view.status()); assertTrue(view.entries().isEmpty());
        assertEquals(view, project(ChronicleCodec.decode(before), 100));
        assertArrayEquals(before, ChronicleCodec.encode(history), "Reading must not repair or erase an unknowable capture gap");
    }

    @Test void relevantPendingFactsMakeComparisonUnavailableWithoutDrainingOrInventingHistory() {
        var history = history(0); var pending = event(91, 99, HUNTER, Kind.HUNTER_DISCOVERY, Origin.COMMITTED, Visibility.PUBLIC);
        assertEquals(Offer.QUEUED, history.enqueue(pending)); var before = ChronicleCodec.encode(history);
        assertEquals(Status.PENDING_FACTS, project(history, 100).status());
        assertArrayEquals(before, ChronicleCodec.encode(history)); assertEquals(1, history.pendingCount()); assertEquals(0, history.archivedCount());
        assertEquals(1, history.drain(1).recorded());
        assertEquals(List.of(new Entry(HUNTER, PUBLIC.name(), 0, 0, 1, 1)), project(history, 100).entries());
    }

    @Test void pendingPrivateOutOfWindowForeignAndUnrelatedFactsCannotDistortPublicAvailability() {
        var history = history(0);
        var foreign = person(2, "Foreign", 1, false, CivicState.LicenseStatus.ACTIVE, false);
        var concealed = person(3, "Concealed", 0, false, CivicState.LicenseStatus.ACTIVE, true);
        var candidates = List.of(PUBLIC, foreign, concealed);
        var identities = List.of(NATIVE, new NativeIdentity(id(2), false, true), new NativeIdentity(id(3), false, true));
        history.enqueue(event(1, 39, HUNTER, Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PUBLIC));
        history.enqueue(event(2, 100, HUNTER, Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PUBLIC));
        history.enqueue(event(3, 90, HUNTER, Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PRIVATE));
        history.enqueue(event(4, 90, HUNTER, Kind.OPERATION_SUCCESS_REPORTED, Origin.COMMITTED, Visibility.PUBLIC));
        history.enqueue(event(5, 90, foreign.id(), Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PUBLIC));
        history.enqueue(event(6, 90, concealed.id(), Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PUBLIC));
        history.enqueue(event(7, 90, id(999), Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PUBLIC));
        var before = ChronicleCodec.encode(history);
        assertEquals(Status.AVAILABLE, RisingHunterTrends.project(history, 100, 0, 3, candidates, identities).status());
        assertEquals(Status.PENDING_FACTS, RisingHunterTrends.project(history, 100, -1, 3, candidates, identities).status());
        assertArrayEquals(before, ChronicleCodec.encode(history));
    }

    @Test void currentPublicLicenseAndOriginalNativeCareerOwnEligibility() {
        var history = history(0); var registrations = new ArrayList<CivicState.Registration>(); var identities = new ArrayList<NativeIdentity>();
        registrations.add(PUBLIC); identities.add(NATIVE); fact(history, 99, HUNTER, Kind.HUNTER_RAID_CLEAR);
        int index = 2;
        for (var status : CivicState.LicenseStatus.values()) if (status != CivicState.LicenseStatus.ACTIVE) {
            var person = person(index++, status.name(), 0, false, status, false);
            registrations.add(person); identities.add(new NativeIdentity(person.id(), false, true)); fact(history, 99, person.id(), Kind.HUNTER_DISCOVERY);
        }
        var concealed = person(index++, "Secret", 0, false, CivicState.LicenseStatus.ACTIVE, true);
        var inactive = person(index++, "Native retired or dead", 0, false, CivicState.LicenseStatus.ACTIVE, false);
        var missing = person(index++, "No original identity", 0, false, CivicState.LicenseStatus.ACTIVE, false);
        var wrongKind = person(index, "Mismatched player identity", 0, true, CivicState.LicenseStatus.ACTIVE, false);
        registrations.addAll(List.of(concealed, inactive, missing, wrongKind));
        identities.addAll(List.of(new NativeIdentity(concealed.id(), false, true), new NativeIdentity(inactive.id(), false, false), new NativeIdentity(wrongKind.id(), false, true)));
        for (var person : List.of(concealed, inactive, missing, wrongKind)) fact(history, 99, person.id(), Kind.HUNTER_RAID_CLEAR);
        var view = RisingHunterTrends.project(history, 100, -1, 128, registrations, identities);
        assertEquals(List.of(HUNTER), view.entries().stream().map(Entry::id).toList());
        assertFalse(view.toString().contains("Secret")); assertFalse(view.toString().contains("Native retired"));
    }

    @Test void onlyThreeExactArchivedIndividualFactKindsCount() {
        var history = history(0);
        for (var kind : List.of(Kind.HUNTER_RAID_CLEAR, Kind.HUNTER_RESCUE, Kind.HUNTER_DISCOVERY)) fact(history, 99, HUNTER, kind);
        for (var kind : List.of(Kind.HUNTER_ACHIEVEMENT, Kind.RANK_ASSESSMENT, Kind.LEGEND_RECOGNIZED,
                Kind.RAID_CLEARED, Kind.OPERATION_SUCCESS_REPORTED, Kind.DISCOVERY_REPORTED, Kind.TOURNAMENT_RESULT, Kind.COMPETITION_COMPLETED))
            fact(history, 99, HUNTER, kind);
        history.observe(event(500, 99, HUNTER, Kind.HUNTER_RAID_CLEAR, Origin.RUMOR, Visibility.PUBLIC));
        history.observe(event(501, 99, HUNTER, Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PRIVATE));
        history.observe(new Event(new UUID(5, 2), 99, REGION, Kind.HUNTER_RESCUE, Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER, id(2)), List.of()));
        var cause = event(502, 90, HUNTER, Kind.OPERATION_SUCCESS_REPORTED, Origin.COMMITTED, Visibility.PUBLIC); history.observe(cause);
        history.observe(new Event(new UUID(5, 3), 99, REGION, Kind.HUNTER_RESCUE, Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER), List.of(cause.id())));
        assertEquals(new Entry(HUNTER, PUBLIC.name(), 0, 0, 3, 3), project(history, 100).entries().getFirst());
    }

    @Test void originalNativeIdentityAndArchivedSourceDuplicatesNeverMultiplyMomentum() {
        var history = history(0); var source = event(1, 99, HUNTER, Kind.HUNTER_RESCUE, Origin.COMMITTED, Visibility.PUBLIC);
        assertEquals(Result.ADDED, history.observe(source)); assertEquals(Result.DUPLICATE, history.observe(source));
        var view = RisingHunterTrends.project(history, 100, -1, 3, List.of(PUBLIC, PUBLIC), List.of(NATIVE, NATIVE));
        assertEquals(List.of(new Entry(HUNTER, PUBLIC.name(), 0, 0, 1, 1)), view.entries());
        for (var conflict : List.of(new NativeIdentity(HUNTER, true, true), new NativeIdentity(HUNTER, false, false))) {
            assertEquals(Status.AMBIGUOUS_NATIVE_IDENTITY, RisingHunterTrends.project(history, 100, -1, 3, List.of(PUBLIC), List.of(NATIVE, conflict)).status());
            assertEquals(Status.AMBIGUOUS_NATIVE_IDENTITY, RisingHunterTrends.project(history, 100, -1, 3, List.of(PUBLIC), List.of(conflict, NATIVE)).status());
        }
    }

    @Test void conflictingPublicDisclosuresAreExcludedInEitherInputOrder() {
        var history = history(0); fact(history, 99, HUNTER, Kind.HUNTER_RAID_CLEAR);
        var concealed = person(1, PUBLIC.name(), 0, false, CivicState.LicenseStatus.ACTIVE, true);
        for (var people : List.of(List.of(PUBLIC, concealed), List.of(concealed, PUBLIC)))
            assertTrue(RisingHunterTrends.project(history, 100, -1, 3, people, List.of(NATIVE)).entries().isEmpty());
    }

    @Test void anOriginalActivePlayerUsesTheSameDisclosedMetricAndCannotBorrowAnNpcIdentity() {
        var player = person(2, "Public player", 0, true, CivicState.LicenseStatus.ACTIVE, false);
        var history = history(0); fact(history, 99, player.id(), Kind.HUNTER_RAID_CLEAR);
        assertEquals(List.of(new Entry(player.id(), player.name(), 0, 0, 1, 1)),
                RisingHunterTrends.project(history, 100, -1, 3, List.of(player), List.of(new NativeIdentity(player.id(), true, true))).entries());
        assertTrue(RisingHunterTrends.project(history, 100, -1, 3, List.of(player), List.of(new NativeIdentity(player.id(), false, true))).entries().isEmpty());
    }

    @Test void standingsAreStableAcrossInsertionOrderAndNativeSaveRepresentation() {
        var history = history(0); var people = new ArrayList<CivicState.Registration>(); var identities = new ArrayList<NativeIdentity>();
        for (int i : new int[]{4, 3, 2, 1}) {
            people.add(person(i, i == 4 ? "Z" : "Same name", 0, false, CivicState.LicenseStatus.ACTIVE, false));
            identities.add(new NativeIdentity(id(i), false, true)); fact(history, 99, id(i), Kind.HUNTER_RAID_CLEAR);
        }
        var before = ChronicleCodec.encode(history); var expected = RisingHunterTrends.project(history, 100, -1, 3, people, identities);
        assertEquals(List.of(id(1), id(2), id(3)), expected.entries().stream().map(Entry::id).toList());
        Collections.reverse(people); Collections.reverse(identities);
        assertEquals(expected, RisingHunterTrends.project(ChronicleCodec.decode(before), 100, -1, 3, people, identities));
        assertArrayEquals(before, ChronicleCodec.encode(history));
    }

    @Test void noIncreaseIsAValidEmptyComparisonAndAnEmptyPriorWindowDoesNotInventAPercentage() {
        var history = history(0);
        fact(history, 69, HUNTER, Kind.HUNTER_RAID_CLEAR); fact(history, 99, HUNTER, Kind.HUNTER_RESCUE);
        assertTrue(project(history, 100).available()); assertTrue(project(history, 100).entries().isEmpty());
        fact(history, 68, HUNTER, Kind.HUNTER_RAID_CLEAR); assertTrue(project(history, 100).entries().isEmpty());
        var fresh = history(0); fact(fresh, 99, HUNTER, Kind.HUNTER_DISCOVERY);
        assertEquals(1, project(fresh, 100).entries().getFirst().increase());
        assertFalse(project(fresh, 100).entries().getFirst().evidence().contains("%"));
    }

    @Test void nationalScopeUsesCurrentPublicRegistrationInsteadOfAnAchievementRegion() {
        var history = history(0); fact(history, 99, HUNTER, Kind.HUNTER_RAID_CLEAR);
        var moved = person(1, "Current public name", 1, false, CivicState.LicenseStatus.ACTIVE, false);
        assertTrue(RisingHunterTrends.project(history, 100, 0, 3, List.of(moved), List.of(NATIVE)).entries().isEmpty());
        var view = RisingHunterTrends.project(history, 100, 1, 3, List.of(moved), List.of(NATIVE));
        assertEquals(new Entry(HUNTER, "Current public name", 1, 0, 1, 1), view.entries().getFirst());
    }

    @Test void sourceCycleBoundsAndTransportDescriptionsRemainBounded() {
        var history = history(Long.MAX_VALUE - 60); fact(history, Long.MAX_VALUE - 1, HUNTER, Kind.HUNTER_RESCUE);
        var view = project(history, Long.MAX_VALUE); assertEquals(1, view.entries().getFirst().increase());
        assertTrue(view.windowDescription().length() <= 160); assertTrue(view.entries().getFirst().evidence().length() <= 160);
        for (var status : Status.values()) if (status != Status.AVAILABLE) assertTrue(RisingHunterTrends.unavailable(status).notice().length() <= 160);
        assertThrows(IllegalArgumentException.class, () -> RisingHunterTrends.project(history, 100, 32, 3, List.of(PUBLIC), List.of(NATIVE)));
        assertThrows(IllegalArgumentException.class, () -> RisingHunterTrends.project(history, 100, 0, 129, List.of(PUBLIC), List.of(NATIVE)));
    }

    private static View project(WorldChronicle history, long current) { return RisingHunterTrends.project(history, current, -1, 3, List.of(PUBLIC), List.of(NATIVE)); }
    private static WorldChronicle history(long start) { return WorldChronicle.existingWorld(17, start, Era.FIRST_AWAKENING, List.of(REGION, SECOND_REGION)); }
    private static UUID id(long n) { return new UUID(7, n); }
    private static CivicState.Registration person(long id, String name, int country, boolean player, CivicState.LicenseStatus status, boolean concealed) {
        return new CivicState.Registration(id(id), player, name, country, "E", status, concealed, 0, 0, 0, 0, 0, 0);
    }
    private static Event event(long n, long cycle, UUID hunter, Kind kind, Origin origin, Visibility visibility) {
        return new Event(new UUID(3, n), cycle, REGION, kind, origin, visibility, List.of(hunter), List.of());
    }
    private static void fact(WorldChronicle history, long cycle, UUID hunter, Kind kind) {
        var event = event(history.archivedCount() + 1L, cycle, hunter, kind, Origin.COMMITTED, Visibility.PUBLIC);
        assertEquals(Result.ADDED, history.observe(event));
    }
}
