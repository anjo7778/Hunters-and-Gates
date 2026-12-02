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
            assertTrue(b.oreCells().stream().noneMatch(a.footprint()::contains));
            assertFalse(UpperOreOutcropPlan.near(a.cell(),b.cell()));
        }
        var reversed=new LinkedHashMap<Cell,Kind>();var keys=new ArrayList<>(blocks.keySet());keys.sort(Comparator.reverseOrder());
        for(var p:keys)reversed.put(p,blocks.get(p));
        assertEquals(nodes,UpperOreOutcropPlan.survey(SIZE,reversed,List.of(),81273,n->true));
        assertTrue(UpperOreOutcropPlan.survey(SIZE,blocks,List.of(),81273,n->false).isEmpty());
    }
    @Test void compactClustersKeepClearanceAndMineOnlySupportedPrefixes(){
        var tall=new HashMap<>(floor());
        for(int x=1;x<18;x++)for(int z=1;z<18;z++)tall.put(new Cell(x,4,z),Kind.AIR);
        var columns=UpperOreOutcropPlan.survey(SIZE,tall,List.of(),81273,n->true);
        assertEquals(8,columns.size());
        assertTrue(columns.stream().allMatch(n->n.height()==3));
        for(var a:columns)for(var b:columns)if(!a.equals(b))
            assertTrue(a.oreCells().stream().noneMatch(b.footprint()::contains));
        var groups=new ArrayList<UpperOreOutcropPlan.Cluster>();
        for(int r=0;r<2;r++)for(int i=0;i<6;i++){
            var cells=new ArrayList<Cell>();
            for(int h=0;h<3;h++)cells.add(new Cell(r*50+i*3,80+h,0));
            groups.add(new UpperOreOutcropPlan.Cluster("room_"+r,cells));
        }
        for(int threat:List.of(7,8,9)){
            var allocated=UpperOreOutcropPlan.allocateClusters(12,new UUID(3,4),threat,groups).orElseThrow();
            assertEquals(GateDepositPlan.count(threat),allocated.size());
            var seen=new HashSet<Cell>();
            for(var p:allocated){
                if(p.cell().y()>80)assertTrue(seen.contains(new Cell(p.cell().x(),p.cell().y()-1,p.cell().z())));
                assertTrue(seen.add(p.cell()));
            }
            for(var q:GateDepositPlan.quotas(threat))assertEquals(q.count(),allocated.stream().filter(p->p.metal()==q.metal()).count());
            Collections.reverse(groups);
            assertEquals(allocated,UpperOreOutcropPlan.allocateClusters(12,new UUID(3,4),threat,groups).orElseThrow());
        }
        assertTrue(UpperOreOutcropPlan.allocateClusters(12,new UUID(3,4),9,groups.subList(0,2)).isEmpty());
        assertThrows(IllegalArgumentException.class,()->new UpperOreOutcropPlan.Cluster("bad",List.of(new Cell(1,1,1),new Cell(1,3,1))));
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

    @Test void fourHighColumnsRecoverOneCellShortBudgetWithoutRemovingOverhead(){
        var tall=new HashMap<>(floor());
        for(int x=1;x<18;x++)for(int z=1;z<18;z++)for(int y=4;y<=5;y++)
            tall.put(new Cell(x,y,z),Kind.AIR);
        var checked=new HashSet<UpperOreOutcropPlan.Node>();
        var columns=UpperOreOutcropPlan.survey(SIZE,tall,List.of(),913,n->{
            assertTrue(checked.add(n),"A candidate is live-checked at most once across all search orders");
            return true;
        });
        assertEquals(8,columns.size());
        assertTrue(columns.stream().allMatch(n->n.height()==4));
        var seven=columns.subList(0,7).stream()
            .map(n->new UpperOreOutcropPlan.Cluster("reviewed_normal_room",n.oreCells())).toList();
        var shortBudget=seven.stream().map(c->new UpperOreOutcropPlan.Cluster(c.room(),c.blocks().subList(0,3))).toList();
        assertEquals(21,shortBudget.stream().mapToInt(c->c.blocks().size()).sum());
        assertTrue(UpperOreOutcropPlan.allocateClusters(913,new UUID(5,7),7,shortBudget).isEmpty());
        var plan=UpperOreOutcropPlan.allocateClusters(913,new UUID(5,7),7,seven).orElseThrow();
        assertEquals(22,plan.size());
        assertEquals(10,plan.stream().filter(p->p.metal()==GateDepositPlan.Metal.AETHERIUM).count());
        assertEquals(12,plan.stream().filter(p->p.metal()==GateDepositPlan.Metal.ABYSSIUM).count());
        var written=new HashSet<Cell>();
        for(var p:plan){
            if(p.cell().y()>1)assertTrue(written.contains(new Cell(p.cell().x(),p.cell().y()-1,p.cell().z())));
            assertTrue(written.add(p.cell()));
        }
        for(var a:columns)for(var b:columns)if(!a.equals(b))
            assertTrue(a.oreCells().stream().noneMatch(b.footprint()::contains));
        var column=columns.getFirst();
        var ceiling=new Cell(column.cell().x(),column.cell().y()+column.height(),column.cell().z());
        tall.put(ceiling,Kind.FULL_SUPPORT);
        assertFalse(UpperOreOutcropPlan.valid(SIZE,tall,List.of(),column),"Overhead clearance must remain explicit air");
        assertFalse(UpperOreOutcropPlan.valid(SIZE,tall,List.of(new Exclusion(column.cell(),column.cell())),column));
    }
}
