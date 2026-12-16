package com.huntersandgates.history;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

class WorldChronicleTest {
    private static final UUID NORTH = new UUID(0, 1);
    private static final UUID SOUTH = new UUID(0, 2);
    private static UUID id(long n) { return new UUID(1, n); }
    private static WorldChronicle world(Era era) {
        return WorldChronicle.newWorld(42L, 100, era, List.of(NORTH, SOUTH));
    }
    private static Event event(long n, long cycle, UUID region, Kind kind) {
        return new Event(id(n), cycle, region, kind, Origin.COMMITTED, Visibility.PUBLIC,
                List.of(), List.of());
    }

    @Test void allPresetsAreSeededAndNeverClaimLiveAchievements() {
        for (Era era : Era.values()) {
            var first = world(era);
            var again = WorldChronicle.newWorld(42L, 100, era, List.of(SOUTH, NORTH));
            assertEquals(first.snapshot(), again.snapshot());
            assertEquals(era.ordinal() * 2, first.snapshot().events().size());
            for (var e : first.snapshot().events()) {
                assertEquals(Origin.BACKSTORY, e.origin());
                assertTrue(e.cycle() < 100);
                assertTrue(e.subjects().isEmpty());
            }
            assertEquals(era, first.recognizedEra(NORTH));
            assertEquals(first.snapshot(), ChronicleCodec.decode(ChronicleCodec.encode(first)).snapshot());
            if (era != Era.FIRST_AWAKENING)
                assertNotEquals(first.snapshot().events(), WorldChronicle.newWorld(
                        43L, 100, era, List.of(NORTH, SOUTH)).snapshot().events());
        }
    }

    @Test void partialFoundingHistoryCannotEstablishARegionOnRestart() {
        var saved = world(Era.ESTABLISHED).snapshot();
        var partial = saved.events().subList(0, saved.events().size() - 1);
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(new Snapshot(
                saved.generationVersion(), saved.seed(), saved.startCycle(), saved.initialEra(),
                false, saved.regions(), partial)));
    }

    @Test void aDifferentEventIdCannotFoundTheSameInstitutionTwice() {
        var saved = world(Era.ESTABLISHED).snapshot();
        var events = new java.util.ArrayList<>(saved.events());
        var last = events.getLast();
        events.add(new Event(id(500), last.cycle(), last.region(), last.kind(), last.origin(),
                last.visibility(), last.subjects(), last.causes()));
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(new Snapshot(
                saved.generationVersion(), saved.seed(), saved.startCycle(), saved.initialEra(),
                false, saved.regions(), events)));
    }

    @Test void anotherRegionsBackstoryCannotSupplyTheMissingFoundingLink() {
        var saved = world(Era.ESTABLISHED).snapshot();
        var events = new java.util.ArrayList<>(saved.events());
        var last = events.removeLast();
        events.add(new Event(last.id(), last.cycle(), last.region(), last.kind(), last.origin(),
                last.visibility(), last.subjects(), List.of(events.getFirst().id())));
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(new Snapshot(
                saved.generationVersion(), saved.seed(), saved.startCycle(), saved.initialEra(),
                false, saved.regions(), events)));
    }

    @Test void erasAdvanceOnlyFromDisclosedCommittedRegionalMilestones() {
        var h = world(Era.FIRST_AWAKENING);
        assertEquals(Result.ADDED, h.observe(event(1, 10000, NORTH, Kind.AWAKENING)));
        assertEquals(Result.ADDED, h.observe(event(2, 10000, NORTH, Kind.GUILD_FORMED)));
        assertEquals(Result.ADDED, h.observe(new Event(id(3), 10001, NORTH,
                Kind.ASSOCIATION_FORMED, Origin.RUMOR, Visibility.PUBLIC, List.of(), List.of())));
        assertEquals(Era.FIRST_AWAKENING, h.recognizedEra(NORTH));
        assertEquals(Result.ADDED, h.observe(event(4, 10002, NORTH, Kind.ASSOCIATION_FORMED)));
        assertEquals(Era.DEVELOPING, h.recognizedEra(NORTH));
        h.observe(event(5, 10003, NORTH, Kind.ACADEMY_OPENED));
        h.observe(event(6, 10004, NORTH, Kind.MARKET_ESTABLISHED));
        assertEquals(Era.ESTABLISHED, h.recognizedEra(NORTH));
        h.observe(event(7, 10005, NORTH, Kind.LEGEND_RECOGNIZED));
        h.observe(event(8, 10006, NORTH, Kind.SUCCESSION));
        assertEquals(Era.ESTABLISHED, h.recognizedEra(NORTH));
        h.observe(event(9, 10007, NORTH, Kind.CRISIS_RECOVERED));
        assertEquals(Era.ESTABLISHED, h.recognizedEra(NORTH));
        assertTrue(h.milestone(NORTH, Kind.LEGEND_RECOGNIZED).isEmpty());
        UUID hunter = id(100);
        h.observe(new Event(id(10), 10008, NORTH, Kind.HUNTER_ACHIEVEMENT,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(hunter), List.of()));
        h.observe(new Event(id(11), 10009, NORTH, Kind.LEGEND_RECOGNIZED,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(hunter), List.of(id(10))));
        assertEquals(Era.VETERAN, h.recognizedEra(NORTH));
        assertEquals(Era.FIRST_AWAKENING, h.recognizedEra(SOUTH));
        var reloaded = ChronicleCodec.decode(ChronicleCodec.encode(h));
        assertEquals(Era.VETERAN, reloaded.recognizedEra(NORTH));
        assertEquals(Era.FIRST_AWAKENING, reloaded.recognizedEra(SOUTH));
    }

    @Test void developingPresetDoesNotRequireRefoundingExistingGuilds() {
        var h = world(Era.DEVELOPING);
        h.observe(event(1, 101, NORTH, Kind.ACADEMY_OPENED));
        h.observe(event(2, 102, NORTH, Kind.MARKET_ESTABLISHED));
        assertEquals(Era.ESTABLISHED, h.recognizedEra(NORTH));
    }

    @Test void replayAndConflictSurviveRoundTripAndFirstMilestoneUsesActualDate() {
        var h = world(Era.FIRST_AWAKENING);
        var newer = event(1, 120, NORTH, Kind.AWAKENING);
        var earlier = event(2, 110, NORTH, Kind.AWAKENING);
        assertEquals(Result.ADDED, h.observe(newer));
        assertEquals(Result.ADDED, h.observe(earlier));
        assertEquals(earlier, h.milestone(NORTH, Kind.AWAKENING).orElseThrow());
        byte[] bytes = ChronicleCodec.encode(h);
        var restored = ChronicleCodec.decode(bytes);
        assertArrayEquals(bytes, ChronicleCodec.encode(restored));
        assertEquals(Result.DUPLICATE, restored.observe(newer));
        assertEquals(Result.CONFLICT, restored.observe(event(1, 121, NORTH, Kind.AWAKENING)));
        assertEquals(2, restored.snapshot().events().size());
    }

    @Test void privateRecordsAndRumorsDoNotBecomePublicEvidence() {
        var h = world(Era.FIRST_AWAKENING);
        var secret = new Event(id(1), 100, NORTH, Kind.RAID_FAILED, Origin.COMMITTED,
                Visibility.PRIVATE, List.of(id(100)), List.of());
        var report = new Event(id(2), 101, NORTH, Kind.CRISIS_RECOVERED, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(), List.of(secret.id()));
        assertEquals(Result.MISSING_CAUSE, h.observe(report));
        assertEquals(Result.ADDED, h.observe(secret));
        assertEquals(Result.ADDED, h.observe(report));
        assertEquals(List.of(), h.publicPage(0, 10).getFirst().causes());
        assertEquals(List.of(), h.milestone(NORTH, Kind.CRISIS_RECOVERED).orElseThrow().causes());
        assertTrue(h.milestone(NORTH, Kind.RAID_FAILED).isEmpty());
        var rumor = new Event(id(3), 102, NORTH, Kind.ALLIANCE, Origin.RUMOR,
                Visibility.PUBLIC, List.of(), List.of());
        h.observe(rumor);
        assertTrue(h.milestone(NORTH, Kind.ALLIANCE).isEmpty());
        assertEquals(Origin.RUMOR, h.publicPage(0, 10).getLast().origin());
        assertThrows(IllegalArgumentException.class, () -> h.observe(new Event(id(4), 103,
                NORTH, Kind.ALLIANCE, Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(rumor.id()))));
        assertThrows(IllegalArgumentException.class, () -> h.observe(new Event(id(5), 100,
                NORTH, Kind.SUCCESSION, Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(report.id()))));
    }

    @Test void migrationInventsNoHistoryAndInvalidPayloadsFailClosed() {
        var h = WorldChronicle.existingWorld(10, 420, Era.ESTABLISHED, List.of(NORTH));
        assertTrue(h.snapshot().migrated());
        assertTrue(h.snapshot().events().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> h.observe(event(1, 419, NORTH, Kind.GUILD_FORMED)));
        assertThrows(IllegalArgumentException.class, () -> h.observe(event(2, 421, SOUTH, Kind.GUILD_FORMED)));
        var bytes = ChronicleCodec.encode(h);
        var future = bytes.clone();
        future[7] = (byte) (ChronicleCodec.SCHEMA + 1);
        assertThrows(IllegalArgumentException.class, () -> ChronicleCodec.decode(future));
        assertThrows(IllegalArgumentException.class, () -> ChronicleCodec.decode(Arrays.copyOf(bytes, bytes.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> ChronicleCodec.decode(Arrays.copyOf(bytes, bytes.length + 1)));
        assertEquals(h.snapshot(), ChronicleCodec.decode(bytes).snapshot());
    }

    @Test void capacityDefersRatherThanEvictsCausalHistory() {
        var h = world(Era.FIRST_AWAKENING);
        for (int i = 1; i <= MAX_EVENTS; i++)
            assertEquals(Result.ADDED, h.observe(event(i, 100L + i, NORTH, Kind.RAID_CLEARED)));
        assertEquals(Result.FULL, h.observe(event(MAX_EVENTS + 1L, 20000, NORTH, Kind.RAID_CLEARED)));
        assertEquals(Result.DUPLICATE, h.observe(event(1, 101, NORTH, Kind.RAID_CLEARED)));
        assertEquals(MAX_EVENTS, ChronicleCodec.decode(ChronicleCodec.encode(h)).snapshot().events().size());
        assertEquals(PAGE_SIZE, h.publicPage(0, PAGE_SIZE).size());
        assertThrows(IllegalArgumentException.class, () -> h.publicPage(0, PAGE_SIZE + 1));
    }

    @Test void invalidCausalityAndUntrustedBackstoryAreRejected() {
        var h = world(Era.ESTABLISHED);
        var fake = new Event(id(1), 0, NORTH, Kind.EARLY_GATE_ACCOUNTS, Origin.BACKSTORY,
                Visibility.PUBLIC, List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> h.observe(fake));
        assertThrows(IllegalArgumentException.class, () -> new Event(id(2), 100, NORTH,
                Kind.RAID_CLEARED, Origin.BACKSTORY, Visibility.PUBLIC, List.of(), List.of()));
        var invalid = new Event(id(3), 100, NORTH, Kind.RAID_FAILED, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(), List.of(id(4)));
        var original = h.snapshot();
        var bad = new Snapshot(original.generationVersion(), original.seed(), original.startCycle(),
                original.initialEra(), false, original.regions(), List.of(invalid));
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(bad));
    }
}
