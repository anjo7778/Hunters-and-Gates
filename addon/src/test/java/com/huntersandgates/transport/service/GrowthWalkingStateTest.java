package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Ledger-only controls; the separate native journey proves actual arrival. */
final class GrowthWalkingStateTest {
    private static final Actor RESIDENT=new Actor(ActorKind.CIVILIAN,UUID.fromString("00000000-0000-0000-0000-000000000099"));
    private static Route link(String prefix){
        return new Route(prefix+"road/growth-walk/declared","f/0/0/workshop/0","f/0/0/house/2",Mode.WALK,0,36,0,9,1,
                ServiceStatus.READY,"declared-native-link",List.of("growth/"+"a".repeat(64),"cell/1/1"));
    }
    @Test void elapsedTimeAndAFullObservedEstimateCannotFinishAnExpansionWalk(){
        var state=new TransportState();var route=link("");state.register(route);
        var trip=state.book(UUID.randomUUID(),RESIDENT,Purpose.COMMUTE,List.of(route),0,"");
        state.advanceOffscreen(trip.id(),100_000);
        assertFalse(state.trip(trip.id()).terminal());assertEquals(0,state.trip(trip.id()).elapsed());
        assertEquals(100_000,state.trip(trip.id()).lastCycle());
        assertTrue(state.observeWalking(RESIDENT,trip.id(),route.duration(),100_001));
        assertEquals(route.duration()-1,state.trip(trip.id()).elapsed());
        state.advanceOffscreen(trip.id(),200_000);assertFalse(state.trip(trip.id()).terminal());
        assertEquals(0,state.revenue(0));assertEquals(0,state.trip(trip.id()).paid());
        assertTrue(state.arriveWalking(RESIDENT,trip.id(),200_001));
        assertTrue(state.trip(trip.id()).terminal());assertFalse(state.arriveWalking(RESIDENT,trip.id(),200_002));
    }
    @Test void emergencyCopiesKeepNativeArrivalAndClosuresKeepTheOriginalTicket(){
        var state=new TransportState();var route=link("rescue/");state.register(route);
        var trip=state.book(UUID.randomUUID(),RESIDENT,Purpose.EMERGENCY,List.of(route),1,"");
        state.advanceOffscreen(trip.id(),1000);assertFalse(state.trip(trip.id()).terminal());
        state.closeRoad("cell/1/1",true);state.advanceOffscreen(trip.id(),1001);
        assertEquals(Status.DISRUPTED,state.trip(trip.id()).status());
        assertFalse(state.arriveWalking(RESIDENT,trip.id(),1002));
        assertTrue(state.itinerary(route.origin(),route.destination(),1002,0,Set.of(Mode.WALK)).isEmpty());
        state.closeRoad("cell/1/1",false);
        assertTrue(state.arriveWalking(RESIDENT,trip.id(),1003));assertEquals(0,state.revenue(0));
    }
    @Test void expansionLinkCannotMasqueradeAsFreightVehicleOrPaidService(){
        var route=link("");
        assertThrows(IllegalArgumentException.class,()->new Route(route.id(),route.origin(),route.destination(),Mode.FREIGHT_ROAD,
                0,36,0,9,1,ServiceStatus.READY,route.verification(),route.roadEdges()));
        assertThrows(IllegalArgumentException.class,()->new Route(route.id(),route.origin(),route.destination(),Mode.WALK,
                0,36,1,9,1,ServiceStatus.READY,route.verification(),route.roadEdges()));
        assertThrows(IllegalArgumentException.class,()->new Route(route.id(),route.origin(),route.destination(),Mode.WALK,
                0,193,0,49,1,ServiceStatus.READY,route.verification(),route.roadEdges()));
        assertThrows(IllegalArgumentException.class,()->new Route(route.id(),route.origin(),route.destination(),Mode.WALK,
                0,36,0,9,1,ServiceStatus.READY,route.verification(),List.of("growth/not-a-reservation")));
    }
}
