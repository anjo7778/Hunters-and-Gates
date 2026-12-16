package com.huntersandgates.city.ui;

import com.huntersandgates.citylife.CityLifeState.Position;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeskDirectionsTest {
    @Test void onlyTheCurrentInstallationCanOfferItsPublicRoute() {
        var visits = new ImportedDeskVisits<String,Object,Integer>(Set.of("a","b"));
        var first = new Object();
        var next = new Object();
        visits.activate("a",first);
        assertTrue(visits.directions("b", x -> fail("Closed office")).isEmpty());
        assertTrue(visits.directions("unknown", x -> fail("Unknown office")).isEmpty());
        assertTrue(visits.directions("a", x -> Optional.empty()).isEmpty());
        assertTrue(visits.observe("guest","a",10,41,x -> true));
        assertEquals(List.of(6,7),visits.directions("a", x -> Optional.of(List.of(6,7))).orElseThrow());
        assertTrue(visits.directions("a", x -> {
            visits.close("a",first);
            visits.activate("a",next);
            return Optional.of(List.of(6,7));
        }).isEmpty());
        assertNull(visits.current("guest",42,false));
        assertSame(next,visits.directions("a", Optional::of).orElseThrow());
    }

    @Test void directionsNeitherCreateNorConsumeTheCounterClick() {
        var visits = new ImportedDeskVisits<String,Object,Integer>(Set.of("a"));
        var desk=new Object();
        visits.activate("a",desk);
        assertSame(desk,visits.directions("a",Optional::of).orElseThrow());
        assertNull(visits.current("guest",100,true));
        assertTrue(visits.observe("guest","a",10,101,x -> true));
        assertSame(desk,visits.directions("a",Optional::of).orElseThrow());
        assertSame(desk,visits.take("guest","a",102,false).desk());
        assertNull(visits.current("guest",103,false));
    }

    private final ImportedDeskVisits<String,Object,Integer> offices=new ImportedDeskVisits<>(Set.of("a","b"));
    private final Object desk=new Object();
    private final List<Position> walk=List.of(new Position(5,68,3),new Position(6,68,3),new Position(6,69,4));

    @Test void legacyRoadAndUnreservedArrivalDoNotReadOrConsumeAnyDesk(){
        offices.activate("a",desk);
        assertTrue(offices.observe("guest","a",1,41,x->true));
        var legacy=new OfficeRoadArrival<Object>("ordinary","base",null);
        var active=new OfficeRoadArrival<>("ordinary","base",offices);
        var expected=new OfficeRoadArrival.Hint("Arrived · Library",false);
        assertEquals(expected,legacy.atRoad("Library",null,null,true,x->fail()));
        assertEquals(expected,active.atRoad("Library","base",offices,false,x->fail()));
        assertSame(desk,offices.take("guest","a",42,false).desk());
    }
    @Test void arrivalWaitsForDriverThenShowsPublicDoorOnly(){
        offices.activate("a",desk);
        var trip=new OfficeRoadArrival<>("a","base",offices);
        assertTrue(trip.atRoad("Branch","base",offices,true,x->fail()).waitForExit());
        assertTrue(trip.waiting());
        var hint=trip.atRoad("Branch","base",offices,false,x->{assertSame(desk,x);return Optional.of(walk);});
        assertEquals(new OfficeRoadArrival.Hint("Public entrance · 6, 69, 4 · Branch",false),hint);
        assertNull(offices.current("guest",42,false));
    }
    @Test void parkedPassengerPromptExpiresWithoutReadingTheDesk(){
        offices.activate("a",desk);
        var trip=new OfficeRoadArrival<>("a","base",offices);
        for (int i=0;i<30;i++)assertTrue(trip.atRoad("A","base",offices,true,x->fail()).waitForExit());
        assertFalse(trip.atRoad("A","base",offices,true,x->fail()).waitForExit());
    }
    @Test void neverRedirectOnMissingReservationDifferentPlanOrDifferentDesk(){
        var legacy=new OfficeRoadArrival<Object>("a","base",null);
        var closed=new OfficeRoadArrival<>("a","base",offices);
        offices.activate("a",desk);
        var trip=new OfficeRoadArrival<>("a","base",offices);
        var unavailable=new OfficeRoadArrival.Hint("Road reached · Office directions unavailable",false);
        assertEquals(unavailable,legacy.atRoad("A","base",offices,false,x->fail()));
        assertEquals(unavailable,closed.atRoad("A","base",offices,false,x->fail()));
        assertEquals(unavailable,trip.atRoad("A","changed",offices,false,x->fail()));
        assertEquals(unavailable,trip.atRoad("A","base",null,false,x->fail()));
        assertEquals(unavailable,trip.atRoad("A","base",offices,false,x->Optional.empty()));
        assertEquals(unavailable,trip.atRoad("A","base",offices,false,x->Optional.of(List.of())));
        assertEquals(unavailable,trip.atRoad("A","base",offices,false,x->{
            offices.close("a",desk);offices.activate("a",new Object());return Optional.of(walk);
        }));
        assertEquals(unavailable,trip.atRoad("A","base",offices,false,x->fail()));
    }
}
