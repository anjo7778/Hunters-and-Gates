package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

final class RangedUtilityCapacityTest {
    @Test void utilityCannotInventConstructPointsOrBypassTheOriginalSharedSourceBound(){
        var l=new RangedCapacityLedger(UUID.randomUUID(),UUID.randomUUID());var limits=new RangedCapacityLedger.Limits(1,4);var leases=new ArrayList<RangedCapacityLedger.Lease>();
        assertTrue(l.reserve(UUID.randomUUID(),UUID.randomUUID(),0,0,limits,1).isEmpty());
        for(int i=0;i<64;i++)leases.add(l.commit(l.reserveUtility(UUID.randomUUID(),UUID.randomUUID(),limits,1).orElseThrow(),limits,1).orElseThrow());
        assertEquals(new RangedCapacityLedger.Occupied(0,0,64,0),l.occupied());
        assertTrue(l.reserveUtility(UUID.randomUUID(),UUID.randomUUID(),limits,1).isEmpty());
        assertTrue(l.reserve(UUID.randomUUID(),UUID.randomUUID(),1,0,limits,1).isEmpty());
        l.release(leases.getFirst());var real=l.reserve(UUID.randomUUID(),UUID.randomUUID(),1,4,limits,2).orElseThrow();assertTrue(l.commit(real,limits,2).isPresent());
        assertEquals(new RangedCapacityLedger.Occupied(1,4,64,0),l.occupied());
    }
    @Test void expiredUtilityReservationNeverBecomesAReplacementFundingOrCapacityToken(){
        var l=new RangedCapacityLedger(UUID.randomUUID(),UUID.randomUUID());var limits=new RangedCapacityLedger.Limits(1,4);
        var r=l.reserveUtility(UUID.randomUUID(),UUID.randomUUID(),limits,1).orElseThrow();assertEquals(1,l.occupied().pending());
        assertTrue(l.commit(r,limits,4).isEmpty());assertEquals(new RangedCapacityLedger.Occupied(0,0,0,0),l.occupied());
    }
}
