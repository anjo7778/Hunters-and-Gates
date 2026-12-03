package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidDebriefLedger.*;

class RaidForecastSettlementTest {
    @Test void wholeBatchIsAtomicAndDoesNotChangeActualResultsOrRest(){
        var a=new UUID(1,1);var b=new UUID(1,2);var g=new UUID(1,3);
        var before=new Counters(0,0,0);var after=new Counters(1,1,0);
        var l=new RaidDebriefLedger();
        assertTrue(l.record(a,g,7,3,Outcome.SUCCESS,before,after,Condition.ACTIVE,0,0));
        assertTrue(l.record(b,g,7,3,Outcome.SUCCESS,before,after,Condition.INJURED,80,3));
        byte[] legacy=l.encode();assertEquals(1,legacy[7]);assertArrayEquals(legacy,RaidDebriefLedger.decode(legacy).encode());
        var f=new Forecast(ExpeditionProgress.Phase.WITHDRAWN,4,0,85);
        var f2=new Forecast(ExpeditionProgress.Phase.WITHDRAWN,4,70,90);
        var good=List.of(new Comparison(a,g,before,after,f),new Comparison(b,g,before,after,f2));
        assertFalse(l.compare(7,3,Outcome.SUCCESS,List.of(good.getFirst(),new Comparison(b,g,before,before,f2))));
        assertFalse(l.compare(7,3,Outcome.SUCCESS,List.of(good.getFirst(),good.getFirst())));
        assertFalse(l.compare(8,3,Outcome.SUCCESS,good));
        assertFalse(l.compare(7,3,Outcome.FAILURE,good));
        assertArrayEquals(legacy,l.encode());
        assertTrue(l.compare(7,3,Outcome.SUCCESS,good));
        assertEquals(f,l.last(a).forecast());assertEquals(f2,l.last(b).forecast());
        assertEquals(Condition.ACTIVE,l.last(a).condition());assertEquals(Outcome.SUCCESS,l.last(a).outcome());
        assertEquals(7,l.last(a).restUntil());assertEquals(10,l.last(b).restUntil());
        byte[] current=l.encode();assertEquals(2,current[7]);assertEquals(legacy.length,current.length);
        assertArrayEquals(current,RaidDebriefLedger.decode(current).encode());
        assertFalse(l.compare(7,3,Outcome.SUCCESS,good));assertArrayEquals(current,l.encode());
        assertTrue(l.record(a,g,8,3,Outcome.FAILURE,after,new Counters(2,1,1),Condition.INJURED,90,1));
        assertNull(l.last(a).forecast());
        assertEquals(f2,l.last(b).forecast());
    }

    @Test void futureOrMalformedComparisonBytesAreNotSilentlyAdopted(){
        var id=new UUID(0,1);var l=new RaidDebriefLedger();
        var before=new Counters(0,0,0);var after=new Counters(1,0,1);
        assertTrue(l.record(id,null,0,9,Outcome.FAILURE,before,after,Condition.ACTIVE,0,0));
        var f=new Forecast(ExpeditionProgress.Phase.ACTIVE,1,100,0);
        assertTrue(l.compare(0,9,Outcome.FAILURE,List.of(new Comparison(id,null,before,after,f))));
        byte[] bytes=l.encode();
        for(int i=0;i<bytes.length;i++){
            byte[] cut=Arrays.copyOf(bytes,i);
            assertThrows(IllegalArgumentException.class,()->RaidDebriefLedger.decode(cut));
        }
        for(int offset:new int[]{69,70,74,75}){
            byte[] bad=bytes.clone();bad[offset]=(byte)255;
            assertThrows(IllegalArgumentException.class,()->RaidDebriefLedger.decode(bad));
        }
        byte[] version=bytes.clone();version[7]=1;
        assertThrows(IllegalArgumentException.class,()->RaidDebriefLedger.decode(version));
        assertThrows(IllegalArgumentException.class,()->new Forecast(ExpeditionProgress.Phase.INCAPACITATED,1,20,0));
        assertThrows(IllegalArgumentException.class,()->new Forecast(ExpeditionProgress.Phase.ACTIVE,0,100,0));
    }
}
