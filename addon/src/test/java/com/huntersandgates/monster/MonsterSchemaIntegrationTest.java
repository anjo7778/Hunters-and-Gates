package com.huntersandgates.monster;

import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The two independently developed schema-10 ledgers must not consume one another's bytes. */
final class MonsterSchemaIntegrationTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0, 0);
    private static final UUID TARGET = new UUID(75, 1), EVENT = new UUID(76, 2);

    private static MonsterSocietyState fixture(boolean objectives, boolean intelligence) {
        var state = ExceptionalObjectiveFixture.mature(107, HOME);
        var individual = state.elite(HOME).orElseThrow().id();
        var lease = state.reservePresence(HOME).orElseThrow();
        long tick = state.completedDay() * 24_000L + 100;
        state.configureIntelligenceClock(java.util.Optional.of(new ColonyIntelligence.Clock(tick,state.completedDay())));
        if (objectives) assertTrue(state.objectives().observe(state, lease, individual,
                new EliteObjectives.Observation(TARGET, new EliteObjectives.Point(8, 70, 8), 225), tick));
        if (intelligence) assertTrue(state.reportPresenceKnowledge(HOME, lease.id(), individual,
                new ColonyIntelligence.Report(EVENT, individual, TARGET, "attack:beam", tick, 90, true), tick));
        return state;
    }

    private static byte[] legacy(String name) throws IOException {
        try(var in=MonsterSchemaIntegrationTest.class.getResourceAsStream("/com/huntersandgates/monster/legacy-intelligence/"+name+".bin")) {
            assertNotNull(in,"Original schema11-parent fixture must exist");return in.readAllBytes();
        }
    }
    private static void checkMigrated(MonsterSocietyState state,boolean objectives,boolean intelligence) {
        UUID individual=UUID.fromString("1304f9da-d7c1-313c-8647-35be4023190f");
        assertEquals(73,state.completedDay());assertEquals(individual,state.elite(HOME).orElseThrow().id());
        assertEquals(UUID.fromString("c319bff3-0a8b-3e9b-a03f-02525cc34a7a"),state.presence(HOME).orElseThrow().id());
        assertEquals(objectives?1:0,state.objectives().individuals());
        assertEquals(intelligence?1:0,state.intelligence().groups());
        var mission=state.expedition(HOME).orElseThrow();
        assertEquals(UUID.fromString("8436a284-5011-31e5-b30d-fca399763a22"),mission.id());
        assertEquals(73,mission.departed());assertEquals(1_752_000,mission.departureElapsedTick());
        if(intelligence) {
            var knowledge=state.groupKnowledge(HOME,1_752_100).getFirst();
            assertEquals(EVENT,knowledge.eventId());assertEquals(individual,knowledge.sourceId());
            assertEquals(1_752_100,knowledge.observedTick());assertEquals(1_752_100,knowledge.deliveredTick());
            assertEquals(73,knowledge.deliveredDay());assertTrue(state.groupKnowledge(HOME,1_752_099).isEmpty());
            state.configureIntelligenceClock(java.util.Optional.of(new ColonyIntelligence.Clock(1_752_100,73)));
            assertFalse(state.reportPresenceKnowledge(HOME,state.presence(HOME).orElseThrow().id(),individual,
                    new ColonyIntelligence.Report(EVENT,individual,TARGET,"attack:beam",1_752_100,90,true),1_752_100));
            var authorized=MonsterSocietyState.decode(state.encode());
            authorized.configureIntelligenceClock(java.util.Optional.of(new ColonyIntelligence.Clock(1_752_100,73)));
            assertTrue(authorized.reportPresenceKnowledge(HOME,authorized.presence(HOME).orElseThrow().id(),individual,
                    new ColonyIntelligence.Report(new UUID(76,3),individual,TARGET,"another:fact",1_752_100,90,true),1_752_100),
                    "Replay refusal must not be caused by an unavailable clock or broken owner");
        }
        assertEquals(12,ByteBuffer.wrap(state.encode()).getInt());
        assertArrayEquals(state.encode(),MonsterSocietyState.decode(state.encode()).encode());
    }

    @Test void combinedCheckpointRetainsBothLedgersAndOriginalPhysicalLease() {
        var original = fixture(true, true);
        byte[] bytes = original.encode();
        assertEquals(12, ByteBuffer.wrap(bytes).getInt());
        var restored = MonsterSocietyState.decode(bytes);
        var individual = original.elite(HOME).orElseThrow().id();
        assertEquals(original.objectives().current(individual), restored.objectives().current(individual));
        long tick = restored.completedDay() * 24_000L + 100;
        assertEquals(original.groupKnowledge(HOME, tick), restored.groupKnowledge(HOME, tick));
        assertEquals(original.presence(HOME), restored.presence(HOME));
        assertEquals(original.presenceVitals(HOME), restored.presenceVitals(HOME));
        assertEquals(original.colony(HOME), restored.colony(HOME));
        restored.configureIntelligenceClock(java.util.Optional.of(new ColonyIntelligence.Clock(tick,restored.completedDay())));
        var lease = restored.presence(HOME).orElseThrow();
        assertFalse(restored.reportPresenceKnowledge(HOME, lease.id(), individual,
                new ColonyIntelligence.Report(EVENT, individual, TARGET, "attack:beam", tick, 90, true), tick));
        assertArrayEquals(bytes, restored.encode());
    }

    @Test void acceptedSchemaTenObjectivesKeepTheirIdentityAndProgress() throws IOException {
        checkMigrated(MonsterSocietyState.decode(legacy("schema10-objectives")),true,false);
    }
    @Test void isolatedSchemaTenIntelligenceKeepsKnowledgeAndReplayOwnership() throws IOException {
        checkMigrated(MonsterSocietyState.decode(legacy("schema10-intelligence")),false,true);
    }
    @Test void schemaElevenKeepsBothLedgersAndItsOriginalMissionBytes() throws IOException {
        checkMigrated(MonsterSocietyState.decode(legacy("schema11-both")),true,true);
    }
    @Test void emptyLegacyLedgerDoesNotInventEitherKindOfState() {
        var original=fixture(false,false);
        assertTrue(original.expedition(HOME).isEmpty(),"Empty mission sections retain their historical wire layout");
        byte[] old=Arrays.copyOf(original.encode(),original.encode().length-4);
        ByteBuffer.wrap(old).putInt(10);
        assertArrayEquals(original.encode(),MonsterSocietyState.decode(old).encode());
    }
    @Test void malformedLegacyAndCombinedPayloadsRemainRejected() throws IOException {
        for(String name:new String[]{"schema10-objectives","schema10-intelligence","schema11-both"}) {
            byte[] bytes=legacy(name);
            assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(bytes,bytes.length-1)));
            assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(bytes,bytes.length+1)));
        }
        byte[] combined=fixture(true,true).encode();
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(combined,combined.length-1)));
        byte[] future=combined.clone();ByteBuffer.wrap(future).putInt(13);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(future));
    }
}
