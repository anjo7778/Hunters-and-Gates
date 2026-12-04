package com.huntersandgates.equipment;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;
import static com.huntersandgates.equipment.UpperOreFaceSurvey.*;

class UpperOreFaceSurveyTest {
    private static final Size ROOM=new Size(17,9,17);
    private static final Face FACE=new Face(new Cell(4,3,4),Facing.EAST);
    private static Map<Cell,Kind> sample(){
        var cells=new HashMap<Cell,Kind>();
        cells.put(FACE.ore(),Kind.SUBSTRATE);
        cells.put(FACE.backing(),Kind.FULL_SUPPORT);
        cells.put(FACE.feet(),Kind.AIR);
        cells.put(FACE.head(),Kind.AIR);
        cells.put(FACE.floor(),Kind.FULL_SUPPORT);
        return cells;
    }
    @Test void requiresExposedFaceBackingFloorAndHeadClearance(){
        assertEquals(List.of(FACE),survey(ROOM,sample(),List.of()));
        for(var p:FACE.required()){
            var cells=sample();cells.remove(p);
            assertTrue(survey(ROOM,cells,List.of()).isEmpty(),"Unknown cell cannot be assumed air or solid: "+p);
            cells.put(p,Kind.UNSAFE);
            assertTrue(survey(ROOM,cells,List.of()).isEmpty(),"Unsafe block must not be used: "+p);
        }
        var cells=sample();cells.put(FACE.ore(),Kind.FULL_SUPPORT);
        assertTrue(survey(ROOM,cells,List.of()).isEmpty());
    }
    @Test void protectedMarkerAndDoorMarginsAndRoomEdgeAreRejected(){
        for(var p:List.of(FACE.ore(),FACE.backing(),FACE.feet(),FACE.head(),FACE.floor(),new Cell(4,4,5)))
            assertTrue(survey(ROOM,sample(),List.of(new Exclusion(p,p))).isEmpty());
        var edge=new Face(new Cell(0,3,4),Facing.EAST);
        assertFalse(validFace(ROOM,sample(),List.of(),edge));
        assertThrows(IllegalArgumentException.class,()->new Size(129,1,1));
        assertThrows(IllegalArgumentException.class,()->new Size(128,128,128));
    }
    @Test void deterministicSelectionDoesNotMineAnotherFacesSupport(){
        var cells=sample();
        // A second candidate on the opposite side of the first one's backing.
        cells.put(FACE.backing(),Kind.SUBSTRATE);
        var opposite=new Face(FACE.backing(),Facing.WEST);
        cells.put(opposite.feet(),Kind.AIR);cells.put(opposite.head(),Kind.AIR);
        cells.put(opposite.floor(),Kind.FULL_SUPPORT);
        assertTrue(validFace(ROOM,cells,List.of(),FACE));
        assertTrue(validFace(ROOM,cells,List.of(),opposite));
        var selected=survey(ROOM,cells,List.of());
        assertEquals(1,selected.size());
        var reversed=new LinkedHashMap<Cell,Kind>();
        var keys=new ArrayList<>(cells.keySet());keys.sort(Comparator.reverseOrder());
        for(var p:keys)reversed.put(p,cells.get(p));
        assertEquals(selected,survey(ROOM,reversed,List.of()));
        var ore=selected.stream().map(Face::ore).toList();
        assertTrue(selected.stream().flatMap(f->f.required().stream()).noneMatch(ore::contains));
    }
    @Test void finiteUpperRankBudgetUsesOnlyBoundedCompatibleFaces(){
        var size=new Size(35,7,35);var cells=new HashMap<Cell,Kind>();
        // A shared horizontal walking lane with independent solid backing.
        for(int z=2;z<=31;z++){
            var face=new Face(new Cell(8,2,z),Facing.EAST);
            cells.put(face.ore(),Kind.SUBSTRATE);cells.put(face.backing(),Kind.FULL_SUPPORT);
            cells.put(face.feet(),Kind.AIR);cells.put(face.head(),Kind.AIR);cells.put(face.floor(),Kind.FULL_SUPPORT);
        }
        var faces=survey(size,cells,List.of());
        assertEquals(30,faces.size());
        for(int threat:List.of(7,8,9)){
            var plan=GateDepositPlan.plan(5,new UUID(3,4),threat,size.anchor(),faces.stream().map(Face::ore).toList()).orElseThrow();
            assertEquals(GateDepositPlan.count(threat),plan.size());
        }
    }
}
