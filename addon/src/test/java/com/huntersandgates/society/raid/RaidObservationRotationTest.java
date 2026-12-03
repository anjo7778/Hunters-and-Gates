package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RaidObservationRotationTest {
    private record Gate(UUID id,boolean tracked){}
    @Test void stableRoundRobinReachesEveryTrackedGateWithinBudget(){
        var rng=new Random(31668);
        for(int trial=0;trial<400;trial++){
            var loaded=new ArrayList<Gate>();
            for(int i=0,n=rng.nextInt(1,201);i<n;i++)
                loaded.add(new Gate(new UUID(rng.nextLong(),rng.nextLong()),rng.nextBoolean()));
            var eligible=loaded.stream().filter(Gate::tracked).sorted(Comparator.comparing(Gate::id)).toList();
            int budget=rng.nextInt(1,9);UUID cursor=null;var seen=new HashSet<UUID>();
            for(int round=0;round<Math.max(1,(eligible.size()+budget-1)/budget);round++){
                Collections.shuffle(loaded,rng);
                var expected=new ArrayList<Gate>();
                for(var g:eligible)if(cursor==null||g.id().compareTo(cursor)>0)expected.add(g);
                if(cursor!=null)for(var g:eligible)if(g.id().compareTo(cursor)<=0)expected.add(g);
                var actual=RaidObservationRotation.select(loaded,cursor,budget,Gate::id,Gate::tracked);
                assertEquals(expected.subList(0,Math.min(budget,expected.size())),actual);
                assertTrue(actual.size()<=budget);
                for(var gate:actual){assertTrue(gate.tracked());seen.add(gate.id());}
                if(!actual.isEmpty())cursor=actual.getLast().id();
            }
            assertEquals(eligible.size(),seen.size());
        }
    }
    @Test void duplicatesAndUntrackedEntriesCannotConsumeMultipleSlots(){
        var gate=new Gate(new UUID(1,1),true);
        var inactive=new Gate(new UUID(1,2),false);
        assertEquals(List.of(gate),RaidObservationRotation.select(Arrays.asList(gate,inactive,null,gate),null,5,Gate::id,Gate::tracked));
        assertTrue(RaidObservationRotation.select(List.of(gate),null,0,Gate::id,Gate::tracked).isEmpty());
        assertTrue(RaidObservationRotation.select(List.of(gate),null,9,Gate::id,Gate::tracked).isEmpty());
    }
}
