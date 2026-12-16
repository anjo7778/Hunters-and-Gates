package com.huntersandgates.citylife;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RecoveryRecordsTest {
    private final CityLifeState state = new CityLifeState();
    private final UUID actor = new UUID(1, 1);

    RecoveryRecordsTest() {
        state.bind("a".repeat(64));
        for (int i = 0; i < 4096; i++) state.recoveryUsedCycle.put(new UUID(2, i), 20L);
    }

    @Test void admissionDoesNotPruneHistoryOrChangeTheSave() {
        assertFalse(RecoveryRecords.hasRoom(state, actor, 50));
        state.recoveryUsedCycle.put(new UUID(2, 0), 19L);
        String before = CityLifeCodec.encode(state);
        assertTrue(RecoveryRecords.hasRoom(state, actor, 50));
        assertEquals(before, CityLifeCodec.encode(state));
    }

    @Test void recordedCareReplacesExpiredSlotAndPreservesBoundaryDay() {
        var expired = new UUID(2, 0);
        state.recoveryUsedCycle.put(expired, 19L);
        assertTrue(RecoveryRecords.hasRoom(state, actor, 50));
        RecoveryRecords.record(state, actor, 50);
        var restored = CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(4096, restored.recoveryUsedCycle.size());
        assertFalse(restored.recoveryUsedCycle.containsKey(expired));
        assertEquals(20L, restored.recoveryUsedCycle.get(new UUID(2, 1)));
        assertEquals(50L, restored.recoveryUsedCycle.get(actor));
        assertTrue(RecoveryRecords.hasRoom(restored, actor, 51));
    }
}
