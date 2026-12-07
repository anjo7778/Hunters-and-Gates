package com.huntersandgates.monster;

import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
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
        if (objectives) assertTrue(state.objectives().observe(state, lease, individual,
                new EliteObjectives.Observation(TARGET, new EliteObjectives.Point(8, 70, 8), 225), tick));
        if (intelligence) assertTrue(state.reportPresenceKnowledge(HOME, lease.id(), individual,
                new ColonyIntelligence.Report(EVENT, individual, TARGET, "attack:beam", tick, 90, true), tick));
        return state;
    }

    private static byte[] section(MonsterSocietyState state, boolean intelligence) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            if (intelligence) state.intelligence().write(out); else state.objectives().write(out);
        }
        return bytes.toByteArray();
    }

    /** Reconstruct the original schema-10 layout: schema-9 prefix and exactly one original ledger. */
    private static byte[] legacy(MonsterSocietyState state, boolean intelligence) throws IOException {
        byte[] current = state.encode();
        byte[] knowledge = section(state, true), objectives = section(state, false);
        byte[] ledger = intelligence ? knowledge : objectives;
        int prefix = current.length - knowledge.length - objectives.length;
        byte[] result = Arrays.copyOf(current, prefix + ledger.length);
        System.arraycopy(ledger, 0, result, prefix, ledger.length);
        ByteBuffer.wrap(result).putInt(10);
        return result;
    }

    @Test void combinedCheckpointRetainsBothLedgersAndOriginalPhysicalLease() {
        var original = fixture(true, true);
        byte[] bytes = original.encode();
        assertEquals(11, ByteBuffer.wrap(bytes).getInt());
        var restored = MonsterSocietyState.decode(bytes);
        var individual = original.elite(HOME).orElseThrow().id();
        assertEquals(original.objectives().current(individual), restored.objectives().current(individual));
        long tick = restored.completedDay() * 24_000L + 100;
        assertEquals(original.groupKnowledge(HOME, tick), restored.groupKnowledge(HOME, tick));
        assertEquals(original.presence(HOME), restored.presence(HOME));
        assertEquals(original.presenceVitals(HOME), restored.presenceVitals(HOME));
        assertEquals(original.colony(HOME), restored.colony(HOME));
        var lease = restored.presence(HOME).orElseThrow();
        assertFalse(restored.reportPresenceKnowledge(HOME, lease.id(), individual,
                new ColonyIntelligence.Report(EVENT, individual, TARGET, "attack:beam", tick, 90, true), tick));
        assertArrayEquals(bytes, restored.encode());
    }

    @Test void acceptedSchemaTenObjectivesKeepTheirIdentityAndProgress() throws IOException {
        var original = fixture(true, false);
        var restored = MonsterSocietyState.decode(legacy(original, false));
        assertEquals(1, restored.objectives().individuals());
        assertEquals(0, restored.intelligence().groups());
        assertArrayEquals(original.encode(), restored.encode());
    }

    @Test void isolatedSchemaTenIntelligenceKeepsKnowledgeAndReplayOwnership() throws IOException {
        var original = fixture(false, true);
        var restored = MonsterSocietyState.decode(legacy(original, true));
        assertEquals(0, restored.objectives().individuals());
        assertEquals(1, restored.intelligence().groups());
        assertArrayEquals(original.encode(), restored.encode());
    }

    @Test void emptyLegacyLedgerDoesNotInventEitherKindOfState() throws IOException {
        var original = fixture(false, false);
        assertArrayEquals(legacy(original, false), legacy(original, true));
        assertArrayEquals(original.encode(), MonsterSocietyState.decode(legacy(original, false)).encode());
    }

    @Test void malformedLegacyAndCombinedPayloadsRemainRejected() throws IOException {
        for (boolean knowledge : new boolean[] {false, true}) {
            byte[] bytes = legacy(fixture(!knowledge, knowledge), knowledge);
            assertThrows(IllegalArgumentException.class,
                    () -> MonsterSocietyState.decode(Arrays.copyOf(bytes, bytes.length - 1)));
            assertThrows(IllegalArgumentException.class,
                    () -> MonsterSocietyState.decode(Arrays.copyOf(bytes, bytes.length + 1)));
        }
        byte[] combined = fixture(true, true).encode();
        assertThrows(IllegalArgumentException.class,
                () -> MonsterSocietyState.decode(Arrays.copyOf(combined, combined.length - 1)));
    }
}
