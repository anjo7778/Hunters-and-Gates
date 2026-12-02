package com.huntersandgates.history;

import com.huntersandgates.society.civic.CivicState;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CivicHistoryFactsTest {
    private static final UUID HUNTER = new UUID(317, 1);
    private static final UUID SOURCE = new UUID(317, 2);
    private static final long SEED = 123L;

    private static CivicState.HistoryFact fact(CivicState.HistoryFactKind kind, long total) {
        return new CivicState.HistoryFact(SOURCE, HUNTER, 0, 42, kind, total);
    }

    @Test void recognitionRequiresExactCommittedAchievementThreshold() {
        for (var kind : CivicState.HistoryFactKind.values()) {
            long threshold = switch (kind) {
                case RAID_CLEAR -> CivicHistoryFacts.LEGEND_RAIDS;
                case RESCUE -> CivicHistoryFacts.LEGEND_RESCUES;
                case DISCOVERY -> CivicHistoryFacts.LEGEND_DISCOVERIES;
                default -> 0;
            };
            if (threshold == 0) {
                assertTrue(CivicHistoryFacts.recognition(fact(kind, 0), SEED).isEmpty());
                continue;
            }
            assertTrue(CivicHistoryFacts.recognition(fact(kind, threshold - 1), SEED).isEmpty());
            assertTrue(CivicHistoryFacts.recognition(fact(kind, threshold + 1), SEED).isEmpty());
            var actual = CivicHistoryFacts.event(fact(kind, threshold), SEED);
            var recognition = CivicHistoryFacts.recognition(fact(kind, threshold), SEED).orElseThrow();
            assertTrue(WorldChronicle.individualAchievement(actual.kind()));
            assertEquals(List.of(actual.id()), recognition.causes());
            assertEquals(List.of(HUNTER), recognition.subjects());
            assertEquals(WorldChronicle.Kind.LEGEND_RECOGNIZED, recognition.kind());
            assertNotEquals(actual.id(), recognition.id());
            assertEquals(recognition, CivicHistoryFacts.recognition(fact(kind, threshold), SEED).orElseThrow());
        }
    }

    @Test void typedFactUsesSourceDomainAndStableRegionalIdentity() {
        var fact = fact(CivicState.HistoryFactKind.RANK_CHANGE, 0);
        var record = CivicHistoryFacts.event(fact, SEED);
        assertEquals(WorldChronicle.Kind.RANK_ASSESSMENT, record.kind());
        assertEquals(CivicChronicleSource.countryRegion(SEED, 0), record.region());
        assertNotEquals(CivicChronicleSource.reportId(SOURCE), record.id());
        assertNotEquals(CivicHistoryFacts.event(fact(CivicState.HistoryFactKind.DEATH, 0), SEED).id(), record.id());
        assertNotEquals(CivicHistoryFacts.event(fact, SEED + 1).region(), record.region());
        assertTrue(CivicHistoryFacts.recognition(fact, SEED).isEmpty());
    }
}
