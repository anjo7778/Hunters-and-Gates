package com.huntersandgates.citylife;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionLedger.Key;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HospitalRecoveryTest {
    private static final UUID GATE = new UUID(8,2), FUNDER = new UUID(3,5);
    private static final Key ROUTE = new Key("minecraft:overworld",11);
    private static final Key DESK = new Key("minecraft:overworld",13);
    private final PremisesRecovery hospital = new PremisesRecovery(Set.of(ROUTE,DESK));
    private DestructionLedger ledger = new DestructionLedger();

    private long damage(Key cell) {
        var entry = ledger.stageDamage(GATE,FUNDER,cell,"minecraft:stone","minecraft:air",10).orElseThrow();
        assertTrue(ledger.confirmDamage(entry.id()));
        return entry.id();
    }

    private void restore(long id) {
        var job = ledger.createRepairJob(GATE,FUNDER).orElseThrow().id();
        assertTrue(ledger.recordCredit(job,DestructionLedger.repairReceipt(job,id),1));
        assertTrue(ledger.spendRepair(job,id,1));
    }

    @Test void missingJournalAndStagedWorkDenyButCancellationReleasesTheCell() {
        assertThrows(IllegalArgumentException.class,() -> new PremisesRecovery(Set.of()));
        assertFalse(hospital.cleared(null,id -> true));
        assertTrue(hospital.cleared(ledger,id -> false));
        var staged = ledger.stageDamage(GATE,FUNDER,DESK,"minecraft:stone","minecraft:air",1).orElseThrow();
        assertFalse(hospital.cleared(ledger,id -> true));
        assertTrue(ledger.cancelDamage(staged.id()));
        assertTrue(hospital.cleared(ledger,id -> false));
    }

    @Test void onePaidBlockDoesNotCoverAnotherOrOverrideGateClearance() {
        var route = damage(ROUTE);
        var desk = damage(DESK);
        restore(desk);
        ledger = DestructionLedger.decode(ledger.encode());
        assertFalse(hospital.cleared(ledger,id -> true));
        restore(route);
        ledger = DestructionLedger.decode(ledger.encode());
        var before = ledger.encode();
        assertFalse(hospital.cleared(ledger,id -> false));
        assertTrue(hospital.cleared(ledger,GATE::equals));
        assertArrayEquals(before,ledger.encode());
        damage(DESK);
        assertFalse(hospital.cleared(ledger,GATE::equals));
    }

    @Test void conflictsAndUnfundedRestorationStayClosedAcrossReload() {
        damage(new Key("minecraft:the_nether",DESK.position()));
        damage(new Key("minecraft:overworld",99));
        assertTrue(hospital.cleared(ledger,id -> false));
        damage(ROUTE);
        assertTrue(ledger.externalEdit(ROUTE,14));
        ledger = DestructionLedger.decode(ledger.encode());
        assertTrue(ledger.activeEntry(ROUTE).isEmpty());
        assertFalse(hospital.cleared(ledger,id -> true));
        var desk = damage(DESK);
        assertTrue(ledger.markRestored(desk));
        ledger = DestructionLedger.decode(ledger.encode());
        assertFalse(new PremisesRecovery(Set.of(DESK)).cleared(ledger,id -> true));
    }
}
