package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidReconLedger.*;

class RaidReconLedgerTest {
    @Test void firstSightingsStayBoundedPrivateAndSessionBoundAcrossReload(){
        var session=new Session(new UUID(0,1),new UUID(0,2),10,20,"minecraft:overworld");
        var foreign=new Session(new UUID(0,3),session.gate(),10,20,session.dimension());
        var later=new Session(session.viewer(),session.gate(),30,40,session.dimension());
        var ledger=new RaidReconLedger(session);
        for(int i=0;i<MAX_SIGHTINGS+1;i++){
            long now=20+i;
            var sample=new Sighting(new UUID(1,i),"minecraft:husk",now,30,3,8,false,100);
            assertFalse(ledger.observe(foreign,sample,now));
            assertTrue(ledger.observe(session,sample,now));
            assertFalse(ledger.observe(session,sample,now));
            ledger=load(ledger.save());
        }
        assertEquals(MAX_SIGHTINGS,ledger.sightings().size());assertTrue(ledger.capped());
        assertFalse(ledger.matches(later,100));assertFalse(ledger.matches(session,19));
        var bytes=ledger.save();assertArrayEquals(bytes,load(bytes).save());
        for(int i=0;i<bytes.length;i++){
            byte[] truncated=Arrays.copyOf(bytes,i);
            assertThrows(IllegalArgumentException.class,()->load(truncated));
        }
    }
    @Test void nativeThreatFactorOnlyFavorsDefenseForElevatedFocusedVisibleThreat(){
        var neutral=new ObservedRaidThreat(10,30,false,true);
        var elevated=neutral.withNativeThreat(1.4*1.35);
        assertEquals(189,elevated.nativeThreatPercent());
        assertEquals(100,ObservedRaidThreat.nativeThreatPercent(Double.NaN));
        var protection=new TacticalActionPriority.Action(10,false,false,false,true,false,false,false);
        var attack=new TacticalActionPriority.Action(10,true,false,false,false,false,false,true);
        var old=new TacticalActionPriority.Situation(100,100,0,4,1,false,neutral);
        var next=new TacticalActionPriority.Situation(100,100,0,4,1,false,elevated);
        assertEquals(17,TacticalActionPriority.score(next,protection)-TacticalActionPriority.score(old,protection));
        assertEquals(TacticalActionPriority.score(old,attack),TacticalActionPriority.score(next,attack));
        assertEquals(Integer.MIN_VALUE,TacticalActionPriority.score(new TacticalActionPriority.Situation(100,100,99,4,1,false,elevated),protection));
        var wounded=new TacticalActionPriority.Situation(100,20,0,4,1,false,elevated);
        var previous=new TacticalActionPriority.Situation(100,20,0,4,1,false,neutral);
        assertEquals(TacticalActionPriority.score(previous,protection),TacticalActionPriority.score(wounded,protection));
    }
}
