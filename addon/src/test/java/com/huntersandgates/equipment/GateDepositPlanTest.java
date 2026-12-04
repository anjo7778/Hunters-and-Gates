package com.huntersandgates.equipment;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.equipment.GateDepositPlan.*;

class GateDepositPlanTest {
    private static final Cell ORIGIN=new Cell(40,60,-40);
    private static final UUID INSTANCE=new UUID(1,2);
    private static List<Cell> cells(){
        var list=new ArrayList<Cell>();
        for(int i=0;i<64;i++)list.add(new Cell(40+i%8,60,-40+i/8));
        return list;
    }
    @Test void allNativeThreatsHaveExplicitFiniteQuotas(){
        int[] counts={0,6,10,14,16,18,22,26,20};
        for(int threat=1;threat<=9;threat++){
            var plan=plan(10,INSTANCE,threat,ORIGIN,cells()).orElseThrow();
            assertEquals(counts[threat-1],plan.size());
            assertEquals(plan.size(),plan.stream().map(Placement::cell).distinct().count());
            for(var q:quotas(threat))
                assertEquals(q.count(),plan.stream().filter(p->p.metal()==q.metal()).count());
            assertTrue(plan.stream().noneMatch(p->p.metal().oreId().contains("divine")));
        }
        assertThrows(IllegalArgumentException.class,()->quotas(0));
        assertThrows(IllegalArgumentException.class,()->quotas(10));
    }
    @Test void placementIsStableAcrossOrderingAndDoesNotFillDuplicateCells(){
        var c=cells();
        var expected=plan(10,INSTANCE,8,ORIGIN,c).orElseThrow();
        Collections.reverse(c);c.add(c.getFirst());
        assertEquals(expected,plan(10,INSTANCE,8,ORIGIN,c).orElseThrow());
        assertNotEquals(expected,plan(10,new UUID(1,3),8,ORIGIN,c).orElseThrow());
        assertTrue(plan(10,INSTANCE,8,ORIGIN,Collections.nCopies(64,ORIGIN)).isEmpty());
        assertTrue(plan(10,INSTANCE,8,ORIGIN,c.subList(0,5)).isEmpty());
    }
    @Test void boundsRejectOverlargeAndUnreviewedInputs(){
        assertThrows(IllegalArgumentException.class,()->plan(1,INSTANCE,2,ORIGIN,Collections.nCopies(257,ORIGIN)));
        assertThrows(IllegalArgumentException.class,()->plan(1,INSTANCE,2,ORIGIN,List.of(new Cell(73,60,-40))));
        assertThrows(IllegalArgumentException.class,()->plan(1,INSTANCE,2,ORIGIN,List.of(new Cell(Integer.MIN_VALUE,60,-40))));
    }
}
