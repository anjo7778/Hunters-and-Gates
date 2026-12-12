package com.huntersandgates.families.sans.ranged;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JudgmentHallFootprintTest {
    final JudgmentHallFootprint.Anchor origin=new JudgmentHallFootprint.Anchor(-8,65,4);
    final String body=new String("same");
    final JudgmentHallFootprint<String> hall=new JudgmentHallFootprint<>(origin,16,2,List.of(body),2);
    @Test void originalBodiesOnly(){
        assertTrue(hall.covers(body,-8,65,4));
        assertFalse(hall.covers(new String("same"),-8,65,4));
        assertFalse(hall.covers(null,-8,65,4));
    }
    @Test void controlCannotStackOrBypassContestOrExit(){
        var full=new JudgmentHallFootprint<>(origin,16,3,List.of(body),1);
        assertEquals(1.15,full.controlFactor(body,-8,65,4,false,1),1e-9);
        assertEquals(1.5,full.controlFactor(body,-8,65,4,false,1.5));
        assertEquals(1,full.controlFactor(body,-8,65,4,true,1));
        assertEquals(1,full.controlFactor(body,-8,82,4,false,1));
        assertEquals(1,full.controlFactor(null,-8,65,4,false,1));
        assertThrows(IllegalArgumentException.class,()->full.controlFactor(body,-8,65,4,false,Double.NaN));
    }
    @Test void fixedThreeDimensionalBoundary(){
        assertTrue(hall.covers(body,-8,81,4));
        assertFalse(hall.covers(body,-8,81.00001,4));
        assertFalse(hall.covers(body,8,65,5));
        assertFalse(hall.contains(0,Double.NaN,0));
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint.Anchor(Double.POSITIVE_INFINITY,1,2));
    }
    @Test void intervalNeverRenewsItself(){
        assertFalse(hall.current(-1,0));assertFalse(hall.current(5,4));
        assertTrue(hall.current(5,5));assertTrue(hall.current(5,24));
        assertFalse(hall.current(5,25));assertFalse(hall.current(Integer.MAX_VALUE,Integer.MIN_VALUE));
    }
    @Test void originalListCannotRetargetAPulse(){
        var list=new ArrayList<>(List.of(body));
        var pulse=new JudgmentHallFootprint<>(origin,16,1,list,1);
        list.clear();assertTrue(pulse.covers(body,-8,65,4));
        assertSame(body,pulse.originals().getFirst());
        assertThrows(UnsupportedOperationException.class,()->pulse.originals().clear());
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint<>(origin,16,1,List.of(body,body),2));
    }
    @Test void priceTracksRadiusTierTargetsAndObservedWork(){
        int small=new JudgmentHallFootprint<>(origin,8,1,List.of(),0).weight();
        assertTrue(small>0);
        assertTrue(new JudgmentHallFootprint<>(origin,16,1,List.of(),0).weight()>small);
        assertEquals(12,hall.weight());
        assertEquals(32,new JudgmentHallFootprint<>(origin,16,3,List.of(body),128).weight());
        assertEquals(11,new JudgmentHallFootprint<>(origin,16,2,List.of(),2).weight());
    }
    @Test void unqualifiedScaleAndInvalidCountsRejected(){
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint<>(origin,32,1,List.of(),0));
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint<>(origin,16,4,List.of(),0));
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint<>(origin,16,1,List.of(body),0));
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint<>(origin,16,1,List.of(),129));
        assertThrows(IllegalArgumentException.class,()->new JudgmentHallFootprint<>(origin,16,1,Collections.nCopies(9,body),9));
    }
    @Test void contestedMarksKeepOriginalRate(){
        assertEquals(.10,hall.markRate(true),1e-10);
        assertEquals(.12,hall.markRate(false),1e-10);
    }
    @Test void paidHallSharesSourceEventAndTargetCaps(){
        var ledger=new RangedKarmaLedger();
        var source=java.util.UUID.randomUUID();var event=java.util.UUID.randomUUID();
        assertEquals(1.2,ledger.recordHallContact(body,source,event,10,4,hall,false),1e-10);
        assertEquals(0,ledger.record(body,source,event,10,4));
        assertEquals(.8,ledger.record(body,source,java.util.UUID.randomUUID(),20,4),1e-10);
        assertEquals(0,ledger.recordHallContact(body,source,java.util.UUID.randomUUID(),10,4,hall,false));
        assertEquals(1,ledger.recordHallContact(body,java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),10,4,hall,true));
        assertEquals(1,ledger.hostile(body,java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),100,4));
        assertEquals(4,ledger.amount(body,4));assertEquals(3,ledger.paidAmount(body,4));
    }
}
