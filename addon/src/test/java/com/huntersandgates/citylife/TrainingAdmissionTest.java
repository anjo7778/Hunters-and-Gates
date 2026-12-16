package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TrainingAdmissionTest {
    private final CityLifeState state = new CityLifeState();
    private final UUID actor = new UUID(1,1);
    private int targets, payments;
    private long gold = 100;
    private boolean blocked, declined;
    TrainingAdmissionTest() {
        state.bind("a".repeat(64));
        state.registerFacility("arena","TRAINING_CENTER",0,0,"Arena");
    }

    private Outcome start(Equipment scenario) {
        return TrainingAdmission.admit(state,state.property("arena"),actor,scenario,Grade.E,50,true,gold,
                () -> { if (blocked) return false; targets++; return true; },
                () -> targets--, fee -> { payments++; if (declined) return false; gold-=fee; return true; });
    }

    @Test void fullRecoveryRecordsDenyBeforePaymentAndPreserveExistingEntries() {
        for (int i=0;i<4096;i++) state.recoveryUsedCycle.put(new UUID(2,i),45L);
        long before=state.changes();
        assertFalse(start(Equipment.RECOVERY).ok());
        assertEquals(before,state.changes());
        assertEquals(0,payments);
        assertEquals(100,gold);
        state.recoveryUsedCycle.remove(new UUID(2,0));
        state.recoveryUsedCycle.put(actor,49L);
        assertTrue(start(Equipment.RECOVERY).ok());
        assertEquals(4096,state.recoveryUsedCycle.size());
        assertEquals(50L,state.recoveryUsedCycle.get(actor));
        assertFalse(start(Equipment.RECOVERY).ok());
        assertEquals(1,payments);
        assertEquals(80,gold);
    }

    @Test void expiredSlotCanBeReusedOnlyAfterAPaidAdmission() {
        for (int i=0;i<4096;i++) state.recoveryUsedCycle.put(new UUID(2,i),45L);
        var expired=new UUID(2,1);
        state.recoveryUsedCycle.put(expired,19L);
        declined=true;
        assertFalse(start(Equipment.RECOVERY).ok());
        assertTrue(state.recoveryUsedCycle.containsKey(expired));
        declined=false;
        assertTrue(start(Equipment.RECOVERY).ok());
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(50L,loaded.recoveryUsedCycle.get(actor));
        assertFalse(loaded.recoveryUsedCycle.containsKey(expired));
        assertEquals(0,targets);
    }

    @Test void targetFailureAndDeclinedPaymentDoNotLeaveATargetOrDebit() {
        var before=CityLifeCodec.encode(state);
        blocked=true;
        assertFalse(start(Equipment.DUMMY).ok());
        assertEquals(0,payments);
        blocked=false;
        declined=true;
        assertFalse(start(Equipment.SIMULATION).ok());
        assertEquals(0,targets);
        assertEquals(100,gold);
        assertEquals(before,CityLifeCodec.encode(state));
        declined=false;
        long publicFunds=state.publicBalance(0);
        assertTrue(start(Equipment.PRECISION).ok());
        assertEquals(1,targets);
        assertEquals(80,gold);
        assertEquals(publicFunds+20,state.publicBalance(0));
    }

    @Test void changedRoomDuringPlacementCancelsBeforePayment() {
        var property = state.property("arena");
        var result = TrainingAdmission.admit(state,property,actor,Equipment.DUMMY,Grade.E,50,true,gold,
                () -> { targets++; property.version++; return true; },
                () -> targets--, fee -> { payments++; return true; });
        assertFalse(result.ok());
        assertEquals(0,targets);
        assertEquals(0,payments);
    }

    @Test void insufficientFundsAndPriorHospitalCareDenyWithoutSpawningOrCharging() {
        gold=19;
        assertFalse(start(Equipment.REFLEX).ok());
        gold=100;
        state.recoveryUsedCycle.put(actor,50L);
        assertFalse(start(Equipment.RECOVERY).ok());
        assertEquals(0,targets);
        assertEquals(0,payments);
    }
}
