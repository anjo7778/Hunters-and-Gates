package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedCapacityLedger;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedCapacityLedgerTest {
    private static final RangedCapacityLedger.Limits LIMITS=new RangedCapacityLedger.Limits(16,128);
    private RangedCapacityLedger ledger(){return new RangedCapacityLedger(UUID.randomUUID(),UUID.randomUUID());}
    @Test void temporaryPersistentAndGateSourcesCannotReserveSeparateFullPools(){
        var ledger=ledger();
        var one=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),8,64,LIMITS,1).orElseThrow();
        var two=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),8,64,LIMITS,1).orElseThrow();
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,LIMITS,1).isEmpty());
        ledger.commit(one,LIMITS,1).orElseThrow();ledger.commit(two,LIMITS,1).orElseThrow();
        assertEquals(new RangedCapacityLedger.Occupied(16,128,2,0),ledger.occupied());
    }
    @Test void abortedOrExpiredPreparationCannotLoseTheOldPaidSourceOrLeakReservedCapacity(){
        var ledger=ledger();var old=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),8,0,LIMITS,0).orElseThrow(),LIMITS,0).orElseThrow();
        var resizing=ledger.resize(UUID.randomUUID(),old,12,0,LIMITS,1).orElseThrow();
        assertEquals(12,ledger.occupied().blasters());ledger.abort(resizing);
        assertEquals(8,ledger.occupied().blasters());assertTrue(old.active());
        var another=ledger.resize(UUID.randomUUID(),old,12,0,LIMITS,2).orElseThrow();ledger.tick(5);
        assertFalse(another.pending());assertEquals(8,ledger.occupied().blasters());
    }
    @Test void resizeHoldsOnlyPositiveDifferencesAndCannotBeCommittedTwice(){
        var ledger=ledger();var old=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),8,0,LIMITS,0).orElseThrow(),LIMITS,0).orElseThrow();
        var resize=ledger.resize(UUID.randomUUID(),old,12,0,LIMITS,1).orElseThrow();
        var other=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),4,0,LIMITS,1).orElseThrow();
        assertTrue(ledger.resize(UUID.randomUUID(),old,10,0,LIMITS,1).isEmpty());
        assertSame(old,ledger.commit(resize,LIMITS,1).orElseThrow());
        assertTrue(ledger.commit(resize,LIMITS,1).isEmpty());ledger.commit(other,LIMITS,1).orElseThrow();
        assertEquals(16,ledger.occupied().blasters());
    }
    @Test void reducedLiveLimitsDenyNewExpansionButPermitSafeDrain(){
        var ledger=ledger();var old=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),12,0,LIMITS,0).orElseThrow(),LIMITS,0).orElseThrow();
        var reduced=new RangedCapacityLedger.Limits(8,128);
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,reduced,1).isEmpty());
        var down=ledger.resize(UUID.randomUUID(),old,8,0,reduced,1).orElseThrow();ledger.commit(down,reduced,1).orElseThrow();
        assertEquals(8,ledger.occupied().blasters());
    }
    @Test void aForeignLedgerOrClosedSourceCannotActivateACopiedReservation(){
        var first=ledger();var second=ledger();var reservation=first.reserve(UUID.randomUUID(),UUID.randomUUID(),4,0,LIMITS,0).orElseThrow();
        assertTrue(second.commit(reservation,LIMITS,0).isEmpty());
        var original=first.commit(reservation,LIMITS,0).orElseThrow();
        var resize=first.resize(UUID.randomUUID(),original,8,0,LIMITS,1).orElseThrow();first.release(original);
        assertTrue(first.commit(resize,LIMITS,1).isEmpty());assertFalse(original.active());assertEquals(0,first.occupied().blasters());
    }
    @Test void aChangedQualificationCannotTurnAReservationIntoExtraCapacity(){
        var ledger=ledger();var pending=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),16,0,LIMITS,0).orElseThrow();
        assertTrue(ledger.commit(pending,new RangedCapacityLedger.Limits(8,128),1).isEmpty());
        assertEquals(0,ledger.occupied().blasters());ledger.close();
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,LIMITS,2).isEmpty());
    }
    @Test void reducedBonusAllowsSeveralOriginalSourcesToDrainWithoutAnyNewExpansion(){
        var ledger=ledger();var boosted=new RangedCapacityLedger.Limits(24,192);
        var one=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),12,96,boosted,0).orElseThrow(),boosted,0).orElseThrow();
        var two=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),12,96,boosted,0).orElseThrow(),boosted,0).orElseThrow();
        var reduced=new RangedCapacityLedger.Limits(16,128);
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,reduced,1).isEmpty());
        assertTrue(ledger.resize(UUID.randomUUID(),one,8,97,reduced,1).isEmpty());
        var first=ledger.resize(UUID.randomUUID(),one,8,64,reduced,1).orElseThrow();
        ledger.commit(first,reduced,1).orElseThrow();assertEquals(20,ledger.occupied().blasters());assertEquals(160,ledger.occupied().bones());
        var second=ledger.resize(UUID.randomUUID(),two,8,64,reduced,1).orElseThrow();
        ledger.commit(second,reduced,1).orElseThrow();assertEquals(16,ledger.occupied().blasters());assertEquals(128,ledger.occupied().bones());
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,reduced,1).isEmpty());
    }
}
