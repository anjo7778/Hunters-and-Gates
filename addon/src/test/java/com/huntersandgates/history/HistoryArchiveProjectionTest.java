package com.huntersandgates.history;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.history.WorldChronicle.*;
import static com.huntersandgates.history.HistoryArchiveView.*;

class HistoryArchiveProjectionTest {
    private static final UUID REGION = new UUID(317, 1);
    private static final UUID HUNTER = new UUID(317, 2);
    private static UUID id(int n) { return new UUID(330, n); }

    @Test void projectionNeverTransmitsPrivateRowsOrCountsAndDistinguishesProvenance() {
        var history = WorldChronicle.newWorld(42, 10, Era.DEVELOPING, List.of(REGION));
        history.observe(new Event(id(1), 11, REGION, Kind.HUNTER_DISCOVERY, Origin.COMMITTED,
                Visibility.PRIVATE, List.of(HUNTER), List.of()));
        history.observe(new Event(id(2), 12, REGION, Kind.MONSTER_INCIDENT_OBSERVED, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(), List.of()));
        history.observe(new Event(id(3), 13, REGION, Kind.DISCOVERY_REPORTED, Origin.RUMOR,
                Visibility.PUBLIC, List.of(HUNTER), List.of()));
        history.observe(new Event(id(4), 14, REGION, Kind.HUNTER_DECEASED, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(HUNTER), List.of()));
        var view = HistoryArchiveProjection.page(history, Map.of(REGION, "Asterra"), Query.initial(), false);
        assertEquals(4, view.total());
        assertEquals(4, view.ceiling());
        assertEquals(List.of(Provenance.RECORDED, Provenance.UNVERIFIED, Provenance.OBSERVED,
                Provenance.BACKSTORY), view.rows().stream().map(Row::provenance).toList());
        assertFalse(view.toString().contains(HUNTER.toString()));
        assertFalse(view.toString().contains(id(2).toString()));
        assertFalse(view.rows().stream().anyMatch(row -> row.title().equals("Hunter discovery")));
        var rumor = HistoryArchiveProjection.page(history, Map.of(), new Query(Filter.RUMORS, 0, -1), true);
        assertEquals(1, rumor.total());
        assertTrue(rumor.incomplete());
        assertEquals("Region unavailable", rumor.rows().getFirst().country());
    }

    @Test void publicPagingPrefixIgnoresPrivateAppendsAndRefreshIncludesNewPublicRecord() {
        var history = WorldChronicle.existingWorld(42, 10, Era.ESTABLISHED, List.of(REGION));
        for (int n = 1; n <= 16; n++)
            assertEquals(Result.ADDED, history.observe(new Event(id(n), 10 + n, REGION,
                    Kind.HUNTER_DISCOVERY, Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER), List.of())));
        var first = HistoryArchiveProjection.page(history, Map.of(), Query.initial(), false);
        history.observe(new Event(id(17), 30, REGION, Kind.HUNTER_DISCOVERY, Origin.COMMITTED,
                Visibility.PRIVATE, List.of(HUNTER), List.of()));
        history.observe(new Event(id(18), 31, REGION, Kind.HUNTER_DISCOVERY, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(HUNTER), List.of()));
        var second = HistoryArchiveProjection.page(history, Map.of(), new Query(Filter.ALL, 1, first.ceiling()), false);
        assertEquals(16, second.total());
        assertEquals(18, second.rows().getFirst().cycle());
        var refreshed = HistoryArchiveProjection.page(history, Map.of(), Query.initial(), false);
        assertEquals(17, refreshed.total());
        assertEquals(31, refreshed.rows().getFirst().cycle());
    }
}
