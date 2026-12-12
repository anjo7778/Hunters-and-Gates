package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
final class RangedRetainedCapacityTest {
    private RangedCapacityLedger ledger(){return new RangedCapacityLedger(UUID.randomUUID(),UUID.randomUUID());}
    private final RangedCapacityLedger.Limits limits=new RangedCapacityLedger.Limits(3,4);
    @Test void quotingExistingWorkDoesNotFreeItsPointsForAnotherSource(){
        var ledger=ledger();var a=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),2,0,limits,1).orElseThrow(),limits,1).orElseThrow();
        ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,limits,1).orElseThrow(),limits,1).orElseThrow();
        var before=ledger.occupied();var view=ledger.retained(a,limits,1).orElseThrow();
        assertTrue(view.current(limits,1));assertEquals(2,view.blasters());assertEquals(a.source(),view.source());assertEquals(before,ledger.occupied());
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,limits,1).isEmpty());assertEquals(before,ledger.occupied());
    }
    @Test void foreignReleasedAndOldTickViewsCannotSupplyRetainedCapacity(){
        var ledger=ledger();var a=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),2,0,limits,1).orElseThrow(),limits,1).orElseThrow();
        var view=ledger.retained(a,limits,1).orElseThrow();assertTrue(ledger().retained(a,limits,1).isEmpty());
        assertFalse(view.current(limits,2));ledger.release(a);assertFalse(view.current(limits,1));assertTrue(ledger.retained(a,limits,1).isEmpty());
    }
    @Test void resizingDowngradingAndOtherReservationsInvalidateTheOriginalQuote(){
        var ledger=ledger();var a=ledger.commit(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),2,0,limits,1).orElseThrow(),limits,1).orElseThrow();
        var view=ledger.retained(a,limits,1).orElseThrow();assertFalse(view.current(new RangedCapacityLedger.Limits(1,4),1));
        var pending=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),0,1,limits,1).orElseThrow();assertFalse(view.current(limits,1));ledger.abort(pending);
        ledger.commit(ledger.resize(UUID.randomUUID(),a,1,0,limits,1).orElseThrow(),limits,1).orElseThrow();assertFalse(view.current(limits,1));
        var fresh=ledger.retained(a,limits,1).orElseThrow();assertEquals(1,fresh.blasters());ledger.close();assertFalse(fresh.current(limits,1));
    }
}
