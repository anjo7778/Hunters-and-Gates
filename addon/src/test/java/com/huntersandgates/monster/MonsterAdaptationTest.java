package com.huntersandgates.monster;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonsterAdaptationTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0, 0);
    private static final UUID FIRST = new UUID(71, 1), SECOND = new UUID(71, 2);
    private static MonsterSocietyState original() {
        var state = new MonsterSocietyState(107, 0);
        state.found(HOME, MonsterSocietyState.Species.GOBLIN, 0);
        return state;
    }
    private static UUID individual(MonsterSocietyState state) { return state.presenceVitals(HOME).orElseThrow().individualId(); }
    private static MonsterSocietyState adopted() {
        var state = original(); var lease = state.reservePresence(HOME).orElseThrow();
        assertTrue(state.evolution().observe(state, lease, individual(state), true));
        return state;
    }
    @Test void absentOrDisabledMemoryPreservesOriginalSchemasAndBytes() {
        var state = original(); var lease = state.reservePresence(HOME).orElseThrow(); var id = individual(state);
        byte[] original = state.encode();
        assertEquals(10, ByteBuffer.wrap(original).getInt());
        assertFalse(state.adaptation().observe(state, lease, id, FIRST, 1, true));
        assertArrayEquals(original, state.encode());
        state.evolution().observe(state, lease, id, true); byte[] adopted = state.encode();
        assertEquals(11, ByteBuffer.wrap(adopted).getInt());
        assertFalse(state.adaptation().observe(state, lease, id, FIRST, 1, false));
        assertArrayEquals(adopted, state.encode());
    }
    @Test void distinctSeparatedObservationsLearnWithoutChangingXpResourcesOrNativeOutcomes() {
        var state = adopted(); var lease = state.presence(HOME).orElseThrow(); var id = individual(state);
        var growth = state.evolution().individual(id).orElseThrow(); var colony = state.colony(HOME);
        var vitals = state.presenceVitals(HOME); var objective = state.objectives().current(id);
        assertTrue(state.adaptation().observe(state, lease, id, FIRST, 1, true));
        assertFalse(state.adaptation().observe(state, lease, id, SECOND, 200, true));
        assertTrue(state.adaptation().observe(state, lease, id, SECOND, 201, true));
        assertEquals(2, state.adaptation().memory(id).orElseThrow().observations());
        assertEquals(growth, state.evolution().individual(id).orElseThrow());
        assertEquals(colony, state.colony(HOME)); assertEquals(vitals, state.presenceVitals(HOME));
        assertEquals(objective, state.objectives().current(id));
        assertEquals(12, ByteBuffer.wrap(state.encode()).getInt());
    }
    @Test void sameProjectileBackwardTicksAndForeignIndividualsCannotAddObservations() {
        var state = adopted(); var lease = state.presence(HOME).orElseThrow(); var id = individual(state);
        assertTrue(state.adaptation().observe(state, lease, id, FIRST, 1_000, true));
        byte[] before = state.encode();
        assertFalse(state.adaptation().observe(state, lease, id, FIRST, 1_200, true));
        assertFalse(state.adaptation().observe(state, lease, id, SECOND, 999, true));
        assertFalse(state.adaptation().observe(state, lease, UUID.randomUUID(), SECOND, 1_200, true));
        assertFalse(state.adaptation().observe(state, lease, id, id, 1_200, true));
        assertArrayEquals(before, state.encode());
        assertTrue(state.adaptation().observe(state, lease, id, SECOND, 1_200, true));
        byte[] two = state.encode();
        assertFalse(state.adaptation().observe(state, lease, id, FIRST, 1_400, true));
        assertArrayEquals(two, state.encode(), "Alternating the first two projectile identities cannot teach a third lesson");
    }
    @Test void oneMemoryPerIdentityIsBoundedAndPreservesItsOriginalLastObservation() {
        var state = adopted(); var lease = state.presence(HOME).orElseThrow(); var id = individual(state);
        for (int n = 1; n <= 50; n++)
            assertEquals(n <= 3, state.adaptation().observe(state, lease, id, new UUID(81, n), n * 200L, true));
        var memory = state.adaptation().memory(id).orElseThrow();
        assertEquals(1, state.adaptation().size()); assertEquals(3, memory.observations());
        assertEquals(new UUID(81, 3), memory.projectile()); assertEquals(600, memory.nativeTick());
        assertEquals(List.of(new UUID(81, 1), new UUID(81, 2), new UUID(81, 3)), memory.projectiles());
    }
    @Test void actualIndividualSurvivesLeaseReplacementAndNativeCodecRoundTrip() {
        var state = adopted(); var lease = state.presence(HOME).orElseThrow(); var id = individual(state);
        assertTrue(state.adaptation().observe(state, lease, id, FIRST, 1, true));
        state.adaptation().observe(state, lease, id, SECOND, 201, true);
        var memory = state.adaptation().memory(id).orElseThrow();
        assertArrayEquals(state.encode(), MonsterSocietyState.decode(state.encode()).encode());
        state = MonsterSocietyState.decode(state.encode());
        assertEquals(memory, state.adaptation().memory(id).orElseThrow());
        assertTrue(state.settlePresence(HOME, lease.id(), true));
        var replacement = state.reservePresence(HOME).orElseThrow();
        assertNotEquals(lease.id(), replacement.id()); assertEquals(id, individual(state));
        assertEquals(memory, state.adaptation().memory(id).orElseThrow());
        assertFalse(state.adaptation().observe(state, lease, id, new UUID(81, 3), 401, true));
        assertTrue(state.adaptation().observe(state, replacement, id, new UUID(81, 3), 401, true));
    }
    @Test void nativeDeathRetiresKnowledgeInsteadOfPassingItToASuccessor() {
        var state = adopted(); var lease = state.presence(HOME).orElseThrow(); var id = individual(state);
        assertTrue(state.adaptation().observe(state, lease, id, FIRST, 1, true));
        assertTrue(state.settlePresence(HOME, lease.id(), false));
        assertTrue(state.adaptation().memory(id).isEmpty());
        assertArrayEquals(state.encode(), MonsterSocietyState.decode(state.encode()).encode());
    }
    @Test void memoryExpiresByOriginalEcologicalDaysWithoutInventingAnotherObservation() {
        var memory = new MonsterAdaptation.ProjectileMemory(new UUID(84, 1), HOME, 63, 1,
                List.of(FIRST, SECOND, new UUID(71, 3)));
        assertEquals(0, memory.retainedObservations(62));
        assertEquals(3, memory.retainedObservations(77));
        assertEquals(0, memory.retainedObservations(78));
        assertEquals(0, memory.retainedObservations(Long.MAX_VALUE));
        assertEquals(3, memory.observations());
        assertFalse(MonsterAdaptation.supportsRoutes(MonsterSocietyState.Species.FUNGAL));
        assertFalse(MonsterAdaptation.supportsRoutes(MonsterSocietyState.Species.UNDEAD));
        assertTrue(MonsterAdaptation.seeksCover(MonsterSocietyState.Species.GOBLIN));
        assertFalse(MonsterAdaptation.seeksCover(MonsterSocietyState.Species.BEAST));
    }
    @Test void malformedForeignAndTruncatedMemoryCannotBeSilentlyAdopted() {
        var state = adopted(); var lease = state.presence(HOME).orElseThrow(); var id = individual(state);
        int offset = state.encode().length;
        assertTrue(state.adaptation().observe(state, lease, id, FIRST, 1, true)); byte[] bytes = state.encode();
        byte[] foreign = bytes.clone(); foreign[offset + 4] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(foreign));
        byte[] badCount = bytes.clone(); ByteBuffer.wrap(badCount).putInt(offset, Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(badCount));
        byte[] empty = Arrays.copyOf(bytes, offset + 4); ByteBuffer.wrap(empty).putInt(offset, 0);
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(empty));
        byte[] badObservation = bytes.clone(); badObservation[offset + 4 + 16 + 8 + 8 + 8] = 4;
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(badObservation));
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(Arrays.copyOf(bytes, bytes.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> MonsterSocietyState.decode(Arrays.copyOf(bytes, bytes.length + 1)));
    }
}
