package com.huntersandgates.equipment;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;
import static com.huntersandgates.equipment.UpperOreFaceSurvey.*;

class UpperOreOutcropPlanTest {
    private static final Size SIZE=new Size(19,8,19);
    private static Map<Cell,Kind> floor(){
        var blocks=new HashMap<Cell,Kind>();
        for(int x=1;x<18;x++)for(int z=1;z<18;z++){
            blocks.put(new Cell(x,0,z),Kind.FULL_SUPPORT);
            for(int y=1;y<=3;y++)blocks.put(new Cell(x,y,z),Kind.AIR);
        }
        return blocks;
    }
    @Test void addsOnlyExplicitAirWithIndependentWideAccess(){
        var blocks=floor();var n=new UpperOreOutcropPlan.Node(new Cell(2,1,8),Facing.EAST);
        assertTrue(UpperOreOutcropPlan.valid(SIZE,blocks,List.of(),n));
        for(var p:n.footprint()){
            var bad=new HashMap<>(blocks);bad.remove(p);
            assertFalse(UpperOreOutcropPlan.valid(SIZE,bad,List.of(),n));
        }
        blocks.put(n.cell(),Kind.SUBSTRATE);
        assertFalse(UpperOreOutcropPlan.valid(SIZE,blocks,List.of(),n));
        assertFalse(UpperOreOutcropPlan.valid(SIZE,floor(),List.of(new Exclusion(n.cell(),n.cell())),n));
        assertFalse(UpperOreOutcropPlan.valid(SIZE,floor(),List.of(),new UpperOreOutcropPlan.Node(new Cell(9,1,9),Facing.EAST)));
    }
    @Test void deterministicBoundedSelectionPreservesOtherNodesClearance(){
        var blocks=floor();var nodes=UpperOreOutcropPlan.survey(SIZE,blocks,List.of(),81273,n->true);
        assertEquals(8,nodes.size());
        for(var a:nodes)for(var b:nodes)if(!a.equals(b)){
            assertFalse(a.footprint().contains(b.cell()));assertFalse(UpperOreOutcropPlan.near(a.cell(),b.cell()));
        }
        var reversed=new LinkedHashMap<Cell,Kind>();var keys=new ArrayList<>(blocks.keySet());keys.sort(Comparator.reverseOrder());
        for(var p:keys)reversed.put(p,blocks.get(p));
        assertEquals(nodes,UpperOreOutcropPlan.survey(SIZE,reversed,List.of(),81273,n->true));
        assertTrue(UpperOreOutcropPlan.survey(SIZE,blocks,List.of(),81273,n->false).isEmpty());
    }
    @Test void finiteExactAllOrNothingUpperRankQuotas(){
        var sites=new ArrayList<UpperOreOutcropPlan.Candidate>();
        for(int r=0;r<5;r++)for(int p=0;p<8;p++)sites.add(new UpperOreOutcropPlan.Candidate("room_"+r,new Cell(r*40+p*3,80,0)));
        var id=new UUID(8,9);
        for(int threat:List.of(7,8,9)){
            var plan=UpperOreOutcropPlan.allocate(12,id,threat,sites).orElseThrow();
            assertEquals(GateDepositPlan.count(threat),plan.size());
            assertEquals(plan.size(),plan.stream().map(GateDepositPlan.Placement::cell).distinct().count());
            for(var q:GateDepositPlan.quotas(threat))assertEquals(q.count(),plan.stream().filter(p->p.metal()==q.metal()).count());
            assertTrue(UpperOreOutcropPlan.allocate(12,id,threat,sites.subList(0,19)).isEmpty());
            Collections.reverse(sites);
            assertEquals(plan,UpperOreOutcropPlan.allocate(12,id,threat,sites).orElseThrow());
        }
        assertThrows(IllegalArgumentException.class,()->UpperOreOutcropPlan.allocate(12,id,6,sites));
        var duplicate=new ArrayList<>(sites);duplicate.add(sites.getFirst());
        assertThrows(IllegalArgumentException.class,()->UpperOreOutcropPlan.allocate(12,id,7,duplicate));
    }
}
