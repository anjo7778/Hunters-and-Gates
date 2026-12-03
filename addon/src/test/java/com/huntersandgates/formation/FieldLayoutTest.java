package com.huntersandgates.formation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FieldLayoutTest {
    @Test void fieldsStayFiniteAndRotateWithTheirCasterRatherThanChangingWorldTerrain(){
        for(var pattern:FieldLayout.Pattern.values())for(int count:new int[]{1,4,8,9,16}){
            var forward=FieldLayout.offsets(pattern,count,new FieldLayout.Point(0,0,1));var right=FieldLayout.offsets(pattern,count,new FieldLayout.Point(1,0,0));
            assertEquals(count,forward.size());assertEquals(count,forward.stream().distinct().count());
            for(int i=0;i<count;i++){
                var a=forward.get(i);var b=right.get(i);assertEquals(0,a.y());assertTrue(Math.hypot(a.x(),a.z())<16);
                assertEquals(a.z(),b.x(),1e-8);assertEquals(-a.x(),b.z(),1e-8);
            }
        }
        assertThrows(IllegalArgumentException.class,()->FieldLayout.offsets(FieldLayout.Pattern.STORM,17,new FieldLayout.Point(0,0,1)));
    }
    @Test void steeringARealSafeLaneMovesItsExclusionsInsteadOfHidingTheWholeStorm(){
        var north=new FieldLayout.Point(0,0,1);var east=new FieldLayout.Point(1,0,0);
        assertTrue(FieldLayout.corridor(new FieldLayout.Point(.3,0,5),north,1));assertFalse(FieldLayout.corridor(new FieldLayout.Point(3,0,5),north,1));
        assertFalse(FieldLayout.corridor(new FieldLayout.Point(.3,0,-5),north,1));assertFalse(FieldLayout.corridor(new FieldLayout.Point(.3,0,5),east,1));
        assertTrue(FieldLayout.corridor(new FieldLayout.Point(5,0,.3),east,1));
    }
}
