package com.huntersandgates.history;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

class HistoricalLegacyTest {
    private static final UUID REGION = new UUID(317, 1);
    private static final UUID HUNTER = new UUID(317, 2);
    private static final UUID RIVAL = new UUID(317, 3);
    private static UUID id(long n) { return new UUID(319, n); }
    private static WorldChronicle history() {
        return WorldChronicle.newWorld(42, 10, Era.ESTABLISHED, List.of(REGION));
    }
    private static Event record(long n, long cycle, Kind kind, Origin origin, Visibility visibility,
                                List<UUID> subjects, List<UUID> causes) {
        return new Event(id(n), cycle, REGION, kind, origin, visibility, subjects, causes);
    }
    private static Event publicRecord(long n, long cycle, Kind kind, UUID hunter, List<UUID> causes) {
        return record(n, cycle, kind, Origin.COMMITTED, Visibility.PUBLIC, List.of(hunter), causes);
    }

    @Test void reputationRequiresDisclosedIndividualAchievementsAndRecognition() {
        var h = history();
        h.observe(publicRecord(1, 11, Kind.RANK_ASSESSMENT, HUNTER, List.of()));
        h.observe(publicRecord(2, 12, Kind.OPERATION_SUCCESS_REPORTED, HUNTER, List.of()));
        h.observe(publicRecord(3, 13, Kind.LEGEND_RECOGNIZED, HUNTER, List.of(id(1))));
        assertTrue(HistoricalLegacy.view(h, HUNTER, who -> true).isEmpty());
        h.observe(publicRecord(4, 14, Kind.HUNTER_ACHIEVEMENT, RIVAL, List.of()));
        h.observe(publicRecord(5, 15, Kind.LEGEND_RECOGNIZED, HUNTER, List.of(id(4))));
        assertTrue(HistoricalLegacy.view(h, HUNTER, who -> true).isEmpty());
        h.observe(publicRecord(6, 16, Kind.HUNTER_ACHIEVEMENT, HUNTER, List.of()));
        assertFalse(HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow().legendary());
        h.observe(publicRecord(7, 17, Kind.LEGEND_RECOGNIZED, HUNTER, List.of(id(6))));
        var view = HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow();
        assertEquals(1, view.achievements());
        assertEquals(List.of(id(6)), view.recentAchievements());
        assertEquals(id(7), view.recognition().orElseThrow());
        assertFalse(HistoricalLegacy.view(h, RIVAL, who -> true).orElseThrow().legendary());
        assertEquals(view, HistoricalLegacy.view(ChronicleCodec.decode(ChronicleCodec.encode(h)),
                HUNTER, who -> true).orElseThrow());
    }

    @Test void privateRumoredAndGroupAchievementsAreNotAttributedToIndividuals() {
        var h = history();
        h.observe(record(1, 11, Kind.HUNTER_ACHIEVEMENT, Origin.COMMITTED,
                Visibility.PRIVATE, List.of(HUNTER), List.of()));
        h.observe(record(2, 12, Kind.HUNTER_ACHIEVEMENT, Origin.RUMOR,
                Visibility.PUBLIC, List.of(HUNTER), List.of()));
        h.observe(record(3, 13, Kind.HUNTER_ACHIEVEMENT, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(HUNTER, RIVAL), List.of()));
        h.observe(publicRecord(4, 14, Kind.LEGEND_RECOGNIZED, HUNTER, List.of(id(1), id(3))));
        assertTrue(HistoricalLegacy.view(h, HUNTER, who -> true).isEmpty());
        h.observe(publicRecord(5, 15, Kind.HUNTER_ACHIEVEMENT, HUNTER, List.of()));
        assertTrue(HistoricalLegacy.view(h, HUNTER, who -> false).isEmpty());
        assertEquals(1, HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow().achievements());
    }

    @Test void historicalLegacySurvivesRetirementAndDeathWithoutResurrection() {
        var h = history();
        h.observe(publicRecord(1, 11, Kind.HUNTER_ACHIEVEMENT, HUNTER, List.of()));
        h.observe(publicRecord(2, 12, Kind.LEGEND_RECOGNIZED, HUNTER, List.of(id(1))));
        h.observe(publicRecord(3, 13, Kind.HUNTER_RETIRED, HUNTER, List.of()));
        assertEquals(HistoricalLegacy.Career.RETIRED,
                HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow().career());
        h.observe(publicRecord(4, 14, Kind.HUNTER_DECEASED, HUNTER, List.of()));
        h.observe(publicRecord(5, 15, Kind.HUNTER_RETIRED, HUNTER, List.of()));
        var view = HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow();
        assertTrue(view.legendary());
        assertEquals(HistoricalLegacy.Career.DECEASED, view.career());
        assertEquals(id(4), view.careerEvidence().orElseThrow());
        assertEquals(1, view.achievements());
    }

    @Test void recentEvidenceIsBoundedWithoutLosingTotalAchievementCount() {
        var h = history();
        for (int n = 1; n <= 40; n++)
            h.observe(publicRecord(n, 10 + n, Kind.HUNTER_ACHIEVEMENT, HUNTER, List.of()));
        var view = HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow();
        assertEquals(40, view.achievements());
        assertEquals(HistoricalLegacy.MAX_EVIDENCE, view.recentAchievements().size());
        assertEquals(id(40), view.recentAchievements().getFirst());
        assertFalse(view.legendary());
    }
}
