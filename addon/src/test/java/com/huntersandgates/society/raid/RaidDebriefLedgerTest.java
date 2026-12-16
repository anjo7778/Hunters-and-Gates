package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidDebriefLedger.*;

class RaidDebriefLedgerTest {
    @Test void exactNativeOutcomesAndRecoveryRoundTripWithoutReplay() {
        UUID hunter=new UUID(316,1),guild=new UUID(316,2);
        for(Outcome outcome:Outcome.values())for(Condition condition:Condition.values())
            for(int fatigue=0;fatigue<=100;fatigue++)for(int injury=0;injury<=3;injury++)for(int threat=1;threat<=9;threat++){
                var ledger=new RaidDebriefLedger();var before=new Counters(10,5,5);
                var after=new Counters(11,5+(outcome==Outcome.SUCCESS?1:0),5+(outcome==Outcome.FAILURE?1:0));
                assertFalse(ledger.record(hunter,guild,7,threat,outcome,before,before,condition,fatigue,injury));
                assertTrue(ledger.record(hunter,guild,7,threat,outcome,before,after,condition,fatigue,injury));
                int wait=condition==Condition.INJURED||injury>0||fatigue>=85?3:outcome==Outcome.FAILURE||fatigue>=65?2:0;
                var row=ledger.last(hunter);assertEquals(7+wait,row.restUntil());
                for(int day=6;day<=11;day++)assertEquals(day>=7&&day<7+wait,row.needsRest(day));
                assertFalse(ledger.record(hunter,guild,8,threat,outcome,before,after,condition,fatigue,injury));
                assertEquals(row,ledger.last(hunter));
                byte[] encoded=ledger.encode();var restored=RaidDebriefLedger.decode(encoded);
                assertEquals(row,restored.last(hunter));assertArrayEquals(encoded,restored.encode());
            }
    }
    @Test void onlyTheCurrentMemberAndOriginalGuildCanReadAnObservedFailure() {
        UUID hunter=new UUID(316,1), guild=new UUID(316,2), other=new UUID(316,3);
        var ledger=new RaidDebriefLedger();
        var before=new Counters(4,2,2);
        var after=new Counters(5,2,3);
        assertTrue(ledger.record(hunter,guild,7,1,Outcome.FAILURE,before,after,Condition.INJURED,30,2));
        var restored=RaidDebriefLedger.decode(ledger.encode());
        var row=restored.last(hunter);
        assertFalse(row.reportableTo(guild,other,guild,7,5));
        assertFalse(row.reportableTo(other,hunter,guild,7,5));
        assertFalse(row.reportableTo(guild,hunter,other,7,5));
        assertFalse(row.reportableTo(other,hunter,other,7,5));
        assertFalse(row.reportableTo(guild,hunter,guild,6,5));
        assertFalse(row.reportableTo(guild,hunter,guild,7,4));
        assertTrue(row.reportableTo(guild,hunter,guild,7,5));
        assertTrue(row.reportableTo(guild,hunter,guild,10,6));
        assertTrue(row.needsRest(9));
        assertFalse(row.needsRest(10));
        assertFalse(restored.record(hunter,other,9,1,Outcome.FAILURE,before,after,Condition.ACTIVE,0,0));
        assertArrayEquals(ledger.encode(),restored.encode());
        var independent=new Debrief(hunter,null,7,5,1,Outcome.FAILURE,Condition.ACTIVE,0,0);
        assertFalse(independent.reportableTo(guild,hunter,guild,7,5));
    }

    @Test void capacityAndInvalidEvidenceAreBounded(){
        var ledger=new RaidDebriefLedger();
        for(int n=0;n<MAX_HUNTERS;n++)assertTrue(ledger.record(new UUID(316,n),null,0,1,Outcome.SUCCESS,
                new Counters(0,0,0),new Counters(1,1,0),Condition.ACTIVE,0,0));
        assertFalse(ledger.record(new UUID(317,0),null,0,1,Outcome.SUCCESS,new Counters(0,0,0),
                new Counters(1,1,0),Condition.ACTIVE,0,0));
        byte[] bytes=ledger.encode();assertEquals(MAX_BYTES,bytes.length);
        assertArrayEquals(bytes,RaidDebriefLedger.decode(bytes).encode());
        for(int offset:new int[]{0,7,11,28,61,62,63,64,65,69,75}){
            byte[] bad=bytes.clone();bad[offset]=(byte)0xff;
            assertThrows(IllegalArgumentException.class,()->RaidDebriefLedger.decode(bad));
        }
        assertThrows(IllegalArgumentException.class,()->RaidDebriefLedger.decode(Arrays.copyOf(bytes,bytes.length-1)));
        assertThrows(IllegalArgumentException.class,()->RaidDebriefLedger.decode(Arrays.copyOf(bytes,bytes.length+1)));
        assertEquals(Long.MAX_VALUE,new Debrief(new UUID(1,1),null,Long.MAX_VALUE-1,1,1,
                Outcome.FAILURE,Condition.INJURED,100,3).restUntil());
        assertFalse(new Counters(Long.MAX_VALUE,5,5).committed(new Counters(Long.MAX_VALUE,6,5),Outcome.SUCCESS));
    }
}
