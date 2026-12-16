package com.huntersandgates.monster.intelligence.hunter;

import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.Observation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class HunterKnowledgeTest {
    private static final UUID HUNTER = new UUID(1, 1);
    private static final UUID GROUP = new UUID(2, 2);
    private static final IntelligenceSettings SETTINGS = IntelligenceSettings.defaults();

    private static HunterKnowledge pending() {
        var notes = new HunterKnowledge(HUNTER);
        var hit = new Observation(new UUID(3, 3), new UUID(4, 4), HUNTER, "attack:beam",
                Observation.Sense.DAMAGE, Observation.Outcome.HIT, 10, new Observation.Point(2, 64, 4), .9);
        assertTrue(notes.observe(hit, GROUP, 10, SETTINGS));
        assertTrue(notes.observeOperation(GROUP, 4, 10));
        return HunterKnowledge.decode(notes.encode(), HUNTER);
    }

    @Test void missedCallbackCannotBorrowALaterRaidWithTheSameGroup() {
        var notes = pending();
        byte[] saved = notes.encode();
        // The first result already advanced 4 to 5 offscreen. Only the later callback is available.
        assertFalse(notes.nativeOutcome(GROUP, 5, 6, 14, true));
        assertFalse(notes.returned(GROUP, 15));
        assertArrayEquals(saved, notes.encode());
        assertTrue(notes.reports(15, SETTINGS).isEmpty());
    }

    @Test void counterJumpCannotTurnAnUnconfirmedWithdrawalIntoASurvivorReport() {
        var notes = pending();
        assertFalse(notes.returned(GROUP, 11));
        assertFalse(notes.nativeOutcome(GROUP, 4, 6, 12, true));
        assertFalse(notes.nativeOutcome(GROUP, 4, Long.MAX_VALUE, 12, true));
        assertFalse(notes.returned(GROUP, 13));
        assertTrue(notes.reports(13, SETTINGS).isEmpty());
        assertEquals(1, notes.facts(13, SETTINGS).size());
    }

    @Test void terminalParticipantCannotReturnAfterAnEarlierSettlementAndRestart() {
        var notes = pending();
        assertTrue(notes.nativeOutcome(GROUP, 4, 5, 11, true));
        notes = HunterKnowledge.decode(notes.encode(), HUNTER);
        // The same pending group still owns the Hunter when a later native update reports non-survival.
        assertFalse(notes.nativeOutcome(new UUID(9, 9), 5, 6, 12, false));
        assertTrue(notes.nativeOutcome(GROUP, 5, 6, 12, false));
        notes = HunterKnowledge.decode(notes.encode(), HUNTER);
        assertFalse(notes.nativeOutcome(GROUP, 5, 6, 13, false));
        assertFalse(notes.nativeOutcome(GROUP, 4, 5, 13, true));
        assertFalse(notes.returned(GROUP, 14));
        assertTrue(notes.pendingOperation().isEmpty());
        assertTrue(notes.reports(14, SETTINGS).isEmpty());
    }

    @Test void oneExactOutcomeAndOneReturnSurviveRepeatedPhysicalCallbacks() {
        var notes = pending();
        assertTrue(notes.nativeOutcome(GROUP, 4, 5, 11, true));
        notes = HunterKnowledge.decode(notes.encode(), HUNTER);
        assertFalse(notes.nativeOutcome(GROUP, 4, 5, 12, true));
        assertFalse(notes.nativeOutcome(GROUP, 5, 6, 12, true));
        assertTrue(notes.reports(12, SETTINGS).isEmpty());
        assertTrue(notes.returned(GROUP, 13));
        notes = HunterKnowledge.decode(notes.encode(), HUNTER);
        byte[] saved = notes.encode();
        assertFalse(notes.nativeOutcome(GROUP, 4, 5, 14, true));
        assertFalse(notes.returned(GROUP, 14));
        assertArrayEquals(saved, notes.encode());
        assertEquals(1, notes.reports(14, SETTINGS).size());
    }

    @Test void fieldEvidenceChangesOnlyCompatiblePreferences(){HunterKnowledgeAssertions.fieldEvidenceChangesOnlyCompatiblePreferences();}
    @Test void survivorRequiresExactOutcomeAndReturn(){HunterKnowledgeAssertions.survivorRequiresExactOutcomeAndReturn();}
    @Test void academyKeepsWitnessAndCannotLaunderReports(){HunterKnowledgeAssertions.academyKeepsWitnessAndCannotLaunderReports();}
    @Test void boundedPersistenceAndOperationContinuity(){HunterKnowledgeAssertions.boundedPersistenceAndOperationContinuity();}
}
