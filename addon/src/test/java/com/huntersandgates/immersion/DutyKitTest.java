package com.huntersandgates.immersion;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DutyKitTest {
    @Test void propsAreSmallImmutableDistinctOriginalGeometries(){
        var shapes=new HashSet<>();
        for(var kit:DutyKit.values()){
            if(kit==DutyKit.NONE){assertTrue(kit.pieces().isEmpty());continue;}
            assertTrue(kit.pieces().size()>=3&&kit.pieces().size()<=5);
            assertTrue(shapes.add(kit.pieces()));
            assertThrows(UnsupportedOperationException.class,()->kit.pieces().clear());
            for(var p:kit.pieces()){
                assertTrue(p.x()>=-8&&p.x()+p.width()<=8);
                assertTrue(p.y()>=-2&&p.y()+p.height()<=14);
                assertTrue(p.z()>=-8&&p.z()+p.depth()<=8);
            }
        }
        assertEquals(DutyKit.values().length-1,shapes.size());
    }
    @Test void invalidGeometryIsRejected(){
        assertThrows(IllegalArgumentException.class,()->new DutyKit.Piece(0,0,0,Float.NaN,1,1,0));
        assertThrows(IllegalArgumentException.class,()->new DutyKit.Piece(0,0,0,1,1,0,0));
        assertThrows(IllegalArgumentException.class,()->new DutyKit.Piece(0,0,0,1,1,1,0x1000000));
        assertThrows(IllegalArgumentException.class,()->new DutyKit.Piece(7,0,0,2,1,1,0));
    }
}
