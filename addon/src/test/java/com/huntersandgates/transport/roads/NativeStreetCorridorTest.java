package com.huntersandgates.transport.roads;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.transport.roads.NativeStreetStrip.*;
import static com.huntersandgates.transport.roads.NativeStreetCorridor.inspect;

final class NativeStreetCorridorTest {
    private static final List<Point> TURN=List.of(new Point(-16,-16),new Point(-8,-16),new Point(-8,-8));
    private static Column clear(int y){return new Column(Reason.CLEAR,y);}
    @Test void connectedNegativeCoordinatesRetainExactMeasuredProfileAndTurningSquare(){
        var reads=new AtomicInteger();
        var result=inspect(TURN,2,(x,z)->{reads.incrementAndGet();return clear(1152);});
        assertTrue(result.clear());assertEquals(16,result.distance());assertEquals(17,result.centerline().size());
        assertEquals(TURN.getFirst(),result.centerline().getFirst().point());
        assertEquals(TURN.getLast(),result.centerline().getLast().point());
        assertEquals(reads.get(),result.inspected());assertEquals(reads.get(),result.footprint().size());
        assertTrue(result.footprint().containsKey(new Point(-6,-18)));
        var reversed=inspect(TURN.reversed(),2,(x,z)->clear(1152));
        assertEquals(result.centerline().reversed(),reversed.centerline());assertEquals(result.footprint(),reversed.footprint());
        assertThrows(UnsupportedOperationException.class,()->result.centerline().clear());
        assertThrows(UnsupportedOperationException.class,()->result.footprint().clear());
    }
    @Test void individuallyClearStripsCannotBypassAnUnsafeJunction(){
        var blocked=inspect(TURN,2,(x,z)->x==-6&&z==-18?Column.unavailable(Reason.OBSTRUCTED):clear(1152));
        assertFalse(blocked.clear());assertEquals(NativeStreetCorridor.Stage.JUNCTION,blocked.failure().stage());
        assertEquals(new Point(-6,-18),blocked.failure().point());assertTrue(blocked.centerline().isEmpty());assertTrue(blocked.footprint().isEmpty());
        var steep=inspect(TURN,2,(x,z)->clear(x==-6&&z==-18?1161:1152));
        assertEquals(Reason.CROSS_SLOPE,steep.failure().reason());assertEquals(NativeStreetCorridor.Stage.JUNCTION,steep.failure().stage());
        var gap=inspect(TURN,2,(x,z)->x==-12&&z==-16?Column.unavailable(Reason.NO_PAVEMENT):clear(1152));
        assertEquals(NativeStreetCorridor.Stage.SEGMENT,gap.failure().stage());assertTrue(gap.centerline().isEmpty());
    }
    @Test void collinearSegmentsKeepMeasuredGradeAndDeduplicateSharedColumns(){
        var straight=inspect(List.of(new Point(0,0),new Point(128,0),new Point(256,0),new Point(384,0),new Point(512,0)),3,(x,z)->clear(1152));
        assertTrue(straight.clear());assertEquals(3591,straight.inspected());assertEquals(513,straight.centerline().size());
        var slope=inspect(List.of(new Point(0,0),new Point(4,0),new Point(8,0)),1,(x,z)->clear(1152+x*8));
        assertTrue(slope.clear());assertEquals(1216,slope.centerline().getLast().surface16());
    }
    @Test void malformedOrRepeatedCenterlineRejectedBeforeAnyNativeRead(){
        var reads=new AtomicInteger();
        Reader reader=(x,z)->{reads.incrementAndGet();return clear(0);};
        for(var points:List.of(List.of(new Point(0,0),new Point(4,4)),
                List.of(new Point(0,0),new Point(4,0),new Point(0,0)),
                List.of(new Point(0,0),new Point(4,0),new Point(4,4),new Point(2,4),new Point(2,-1)),
                List.of(new Point(0,0),new Point(129,0)),
                List.of(new Point(0,0),new Point(128,0),new Point(256,0),new Point(384,0),new Point(512,0),new Point(513,0)),
                List.of(new Point(29999984,0),new Point(29999984,1)),
                List.of(new Point(0,0),new Point(4,0),new Point(4,0)))){
            assertThrows(IllegalArgumentException.class,()->inspect(points,1,reader));
        }
        assertThrows(IllegalArgumentException.class,()->inspect(TURN,4,reader));
        assertEquals(0,reads.get());
    }
}
