package com.huntersandgates.transport.roads;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.transport.roads.NativeStreetStrip.*;

final class NativeStreetStripTest {
    private static final Point A=new Point(-17,-2), B=new Point(-13,-2);
    private static Column clear(int n){return new Column(Reason.CLEAR,n);}
    @Test void negativeCoordinatesAndFineSlopesAreMeasuredInBothDirections(){
        var flat=inspect(A,B,2,(x,z)->clear(1152));
        assertTrue(flat.clear());assertEquals(25,flat.inspected());assertEquals(1152,flat.minSurface16());assertEquals(1152,flat.maxSurface16());
        var slope=inspect(A,B,2,(x,z)->clear(1152+(x+17)*8));
        assertTrue(slope.clear());assertEquals(1184,slope.maxSurface16());
        assertTrue(inspect(B,A,2,(x,z)->clear(1152+(x+17)*8)).clear());
    }
    @Test void excessiveGradeAndCrossSlopeFailClosed(){
        assertEquals(Reason.GRADE,inspect(A,B,2,(x,z)->clear(x==-17?1152:1161)).reason());
        assertEquals(Reason.CROSS_SLOPE,inspect(A,B,2,(x,z)->clear(1152+(z+4)*3)).reason());
    }
    @Test void everyUnavailableColumnStopsTheStripWithExactLocation(){
        for(var reason:new Reason[]{Reason.UNLOADED,Reason.UNPLANNED,Reason.NOT_ROAD,Reason.NO_PAVEMENT,Reason.UNSUPPORTED,Reason.OBSTRUCTED}){
            var bad=inspect(A,B,2,(x,z)->x==-16&&z==-4?Column.unavailable(reason):clear(1152));
            assertEquals(reason,bad.reason());assertEquals(new Point(-16,-4),bad.failure());assertEquals(6,bad.inspected());
        }
    }
    @Test void fixedBoundsLimitTheWorkAndRejectInvalidGeometry(){
        assertEquals(903,inspect(new Point(0,0),new Point(0,128),3,(x,z)->clear(1152)).inspected());
        assertThrows(IllegalArgumentException.class,()->inspect(A,new Point(-13,0),2,(x,z)->clear(1152)));
        assertThrows(IllegalArgumentException.class,()->inspect(A,A,2,(x,z)->clear(1152)));
        assertThrows(IllegalArgumentException.class,()->inspect(new Point(0,0),new Point(129,0),2,(x,z)->clear(1152)));
        assertThrows(IllegalArgumentException.class,()->inspect(A,B,4,(x,z)->clear(1152)));
        assertThrows(IllegalArgumentException.class,()->inspect(new Point(Integer.MIN_VALUE,0),new Point(Integer.MAX_VALUE,0),1,(x,z)->clear(1152)));
        assertThrows(IllegalArgumentException.class,()->inspect(new Point(29_999_984,0),new Point(29_999_984,1),1,(x,z)->clear(1152)));
        assertThrows(IllegalArgumentException.class,()->clear(5121));
    }
}
