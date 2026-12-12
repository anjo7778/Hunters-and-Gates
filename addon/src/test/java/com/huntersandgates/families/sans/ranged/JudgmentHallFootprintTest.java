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
    @Test void earnedTerritoryChargesAdditionalWorkOnlyOnce(){
        assertEquals(12,RangedAuthorityRules.hallWork(hall,16,1));
        assertEquals(15,RangedAuthorityRules.hallWork(hall,32,1));
        assertEquals(30,RangedAuthorityRules.hallWork(hall,32,16));
        assertThrows(IllegalArgumentException.class,()->RangedAuthorityRules.hallWork(hall,16,0));
        assertThrows(IllegalArgumentException.class,()->RangedAuthorityRules.hallWork(hall,48,1));
        assertThrows(IllegalArgumentException.class,()->RangedAuthorityRules.hallWork(hall,32,17));
        assertEquals(JudgmentHallFootprint.INTERVAL,RangedAuthorityRules.UPKEEP_TICKS);
    }
    @Test void enhancementCannotExceedNativeWindowOrBoostContestedContacts(){
        double base=RangedKarmaRules.gain(1,100,0,1,false);
        assertEquals(base*1.2,RangedKarmaRules.gain(1,100,0,hall.markRate(false)/.10,false),1e-10);
        assertEquals(base,RangedKarmaRules.gain(1,100,0,hall.markRate(true)/.10,false),1e-10);
        assertEquals(0,RangedKarmaRules.gain(1,100,5,hall.markRate(false)/.10,true));
    }
}
