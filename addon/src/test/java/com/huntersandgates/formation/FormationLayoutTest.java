package com.huntersandgates.formation;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.formation.FormationLayout.*;

class FormationLayoutTest {
    private static final Point FORWARD=new Point(0,0,1);
    @Test void wallHasTwentyFourDistinctSkullsInFourRowsAndSixColumns(){
        Set<Point> positions=new HashSet<>();Set<Double> rows=new HashSet<>(),columns=new HashSet<>();
        for(int i=0;i<24;i++){var p=offset(Shape.WALL,i,24,6,1.25,FORWARD,0);positions.add(p);rows.add(p.y());columns.add(p.x());}
        assertEquals(24,positions.size());assertEquals(4,rows.size());assertEquals(6,columns.size());
        assertEquals(0,positions.stream().mapToDouble(Point::x).average().orElseThrow(),1e-9);
    }
    @Test void allSupportedCapacitiesAndLayoutsStayFiniteAndBounded(){
        for(var shape:Shape.values())for(int count:new int[]{1,4,8,16,24,32,64})for(int i=0;i<count;i++){
            var p=offset(shape,i,count,6,1.25,new Point(0,1,0),37.5);assertTrue(p.lengthSquared()<=256.000001);
            for(var mode:Mode.values())assertEquals(1,direction(mode,p,FORWARD,new Point(8,2,20),i,count,38).lengthSquared(),1e-9);
        }
    }
    @Test void convergingSkullsHaveIndividualOrientationsAndShareAnAimPoint(){
        var target=new Point(3,3,20);Set<Point> directions=new HashSet<>();
        for(int i=0;i<24;i++){var p=offset(Shape.WALL,i,24,6,1.25,FORWARD,0);var d=direction(Mode.CONVERGE,p,FORWARD,target,i,24,0);directions.add(d);
            var ray=p.add(d.scale(Math.sqrt(target.subtract(p).lengthSquared())));assertTrue(ray.subtract(target).lengthSquared()<1e-15);}
        assertEquals(24,directions.size());
    }
    @Test void sequentialOffsetsAndMasteryBudgetsAreIndependentFromDamage(){
        assertArrayEquals(new int[]{1,4,8,16,32,64},java.util.stream.IntStream.range(0,6).map(FormationLayout::capacity).toArray());
        assertEquals(46,offsetTicks(Mode.SEQUENTIAL,23,2));assertEquals(0,offsetTicks(Mode.SIMULTANEOUS,23,2));
        assertThrows(IllegalArgumentException.class,()->offset(Shape.WALL,0,128,6,1.25,FORWARD,0));
    }
}
