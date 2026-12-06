package com.huntersandgates.transport.roads;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.transport.roads.NativeStreetStrip.*;

final class NativeStreetRouteFinderTest {
    private static Column clear(int height) { return new Column(Reason.CLEAR,height); }
    private static Column absent() { return Column.unavailable(Reason.NO_PAVEMENT); }
    private static Reader road(List<Point> corners,int halfWidth) {
        var pavement=NativeStreetCorridor.inspect(corners,halfWidth,(x,z)->clear(1120)).footprint();
        return (x,z)->pavement.containsKey(new Point(x,z))?clear(1120):absent();
    }

    @Test void findsTheActualGradedStreetAndMeasuresEverySourceColumnOnce() {
        Map<Point,Integer> reads=new HashMap<>();
        var result=NativeStreetRouteFinder.find(new Point(-20,-16),new Point(-4,-16),1,(x,z)->{
            reads.merge(new Point(x,z),1,Integer::sum);
            return x>=-20&&x<=-4&&z>=-17&&z<=-15?clear(1120+(x+20)*8):absent();
        });
        assertTrue(result.found());assertEquals(List.of(new Point(-20,-16),new Point(-4,-16)),result.corners());
        assertEquals(16,result.evidence().distance());
        assertEquals(1120,result.evidence().centerline().getFirst().surface16());
        assertEquals(1248,result.evidence().centerline().getLast().surface16());
        assertEquals(reads.size(),result.inspected());assertTrue(reads.values().stream().allMatch(n->n==1));
        assertThrows(UnsupportedOperationException.class,()->result.corners().clear());
    }

    @Test void discoversTurnsWithoutProviderSuppliedCornersAndIsDeterministic() {
        var corners=List.of(new Point(-32,-16),new Point(0,-16),new Point(0,16));
        var reader=road(corners,3);
        var first=NativeStreetRouteFinder.find(corners.getFirst(),corners.getLast(),3,reader);
        var second=NativeStreetRouteFinder.find(corners.getFirst(),corners.getLast(),3,reader);
        assertTrue(first.found());assertEquals(first,second);assertEquals(64,first.evidence().distance());
        assertEquals(corners,first.corners());
        assertTrue(first.evidence().footprint().containsKey(new Point(3,-19)));
        var reversed=NativeStreetRouteFinder.find(corners.getLast(),corners.getFirst(),3,reader);
        assertTrue(reversed.found());assertEquals(first.evidence().centerline().reversed(),reversed.evidence().centerline());
    }

    @Test void routesAroundARealObstructionWithoutCrossingItsFootprint() {
        Reader reader=(x,z)->x>=-1&&x<=9&&z>=-1&&z<=7&&!(x==4&&z<=4)?clear(1120):absent();
        var result=NativeStreetRouteFinder.find(new Point(0,0),new Point(8,0),1,reader);
        assertTrue(result.found());assertEquals(20,result.evidence().distance());
        assertTrue(result.evidence().footprint().keySet().stream().noneMatch(p->p.x()==4&&p.z()<=4));
        assertEquals(new Point(0,0),result.evidence().centerline().getFirst().point());
        assertEquals(new Point(8,0),result.evidence().centerline().getLast().point());
    }

    @Test void clearStripsCannotAuthorizeMissingOrSteepTurningAprons() {
        var corners=List.of(new Point(-16,0),new Point(0,0),new Point(0,16));
        var reader=road(corners,3);
        for(boolean steep:List.of(false,true)) {
            var result=NativeStreetRouteFinder.find(corners.getFirst(),corners.getLast(),3,(x,z)->
                    x==3&&z==-3?(steep?clear(1129):Column.unavailable(Reason.OBSTRUCTED)):reader.read(x,z));
            assertFalse(result.found());assertTrue(result.corners().isEmpty());assertNull(result.evidence());
        }
    }

    @Test void missingUnplannedOrUnloadedPavementNeverEscapesAsAPartialPath() {
        var reader=road(List.of(new Point(0,0),new Point(16,0)),2);
        for(var reason:List.of(Reason.UNLOADED,Reason.UNPLANNED,Reason.NOT_ROAD,Reason.NO_PAVEMENT,Reason.UNSUPPORTED,Reason.OBSTRUCTED)) {
            var result=NativeStreetRouteFinder.find(new Point(0,0),new Point(16,0),2,
                    (x,z)->x==8?Column.unavailable(reason):reader.read(x,z));
            assertFalse(result.found());assertTrue(result.corners().isEmpty());assertNull(result.evidence());
        }
    }

    @Test void longStraightPathsSplitIntoTheExistingCorridorSegmentBounds() {
        var corners=List.of(new Point(-512,0),new Point(-384,0),new Point(-256,0),new Point(-128,0),new Point(0,0));
        var result=NativeStreetRouteFinder.find(corners.getFirst(),corners.getLast(),3,road(corners,3));
        assertTrue(result.found());assertEquals(corners,result.corners());
        assertEquals(512,result.evidence().distance());assertEquals(513,result.evidence().centerline().size());
        assertTrue(result.expanded()<=NativeStreetRouteFinder.MAX_EXPANDED);
        assertTrue(result.inspected()<=NativeStreetRouteFinder.MAX_COLUMNS);
    }

    @Test void unreachableGoalStopsAtTheFixedBudgetWithoutAdditionalReads() {
        var reads=new AtomicInteger();
        var result=NativeStreetRouteFinder.find(new Point(0,0),new Point(100,100),3,(x,z)->{
            reads.incrementAndGet();
            return x>=97&&x<=103&&z>=97&&z<=103?Column.unavailable(Reason.UNLOADED):clear(1120);
        });
        assertEquals(NativeStreetRouteFinder.Status.SEARCH_LIMIT,result.status());
        assertTrue(result.corners().isEmpty());assertNull(result.evidence());
        assertEquals(result.inspected(),reads.get());assertTrue(reads.get()<=NativeStreetRouteFinder.MAX_COLUMNS);
        assertTrue(result.expanded()<=NativeStreetRouteFinder.MAX_EXPANDED);
        assertTrue(result.expanded()==NativeStreetRouteFinder.MAX_EXPANDED||reads.get()==NativeStreetRouteFinder.MAX_COLUMNS);
    }

    @Test void invalidRequestsAreRejectedBeforeTheReaderIsCalled() {
        var reads=new AtomicInteger();Reader reader=(x,z)->{reads.incrementAndGet();return clear(1120);};
        for(var endpoints:List.of(List.of(new Point(0,0),new Point(0,0)),
                List.of(new Point(0,0),new Point(513,0)),List.of(new Point(0,0),new Point(256,257)),
                List.of(new Point(29_999_984,0),new Point(29_999_983,0)),
                List.of(new Point(Integer.MIN_VALUE,0),new Point(Integer.MAX_VALUE,0)))) {
            assertThrows(IllegalArgumentException.class,()->NativeStreetRouteFinder.find(endpoints.getFirst(),endpoints.getLast(),1,reader));
        }
        for(int width:List.of(-1,0,4,Integer.MAX_VALUE))
            assertThrows(IllegalArgumentException.class,()->NativeStreetRouteFinder.find(new Point(0,0),new Point(1,0),width,reader));
        assertEquals(0,reads.get());
    }
}
