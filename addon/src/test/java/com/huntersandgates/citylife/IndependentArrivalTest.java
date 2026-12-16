package com.huntersandgates.citylife;

import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportCodec;
import static com.huntersandgates.transport.service.TransportState.*;
import java.util.UUID;
import static com.huntersandgates.citylife.CityLifeState.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class IndependentArrivalTest {
    private final UUID hunter = new UUID(1,2), group = new UUID(3,4), other = new UUID(5,6);
    private HunterJourney journey(JourneyKind kind, JourneyStage stage) {
        var j = new HunterJourney(hunter,group,kind,"a","b",new Position(1,80,2),10);
        j.stage=stage;
        return j;
    }

    @Test void onlyTheMatchingCompletedLastMileConfirmsCityArrival() {
        for (var kind : JourneyKind.values()) for (var stage : JourneyStage.values()) {
            var j=journey(kind,stage);
            boolean success=stage==JourneyStage.ARRIVED && kind==JourneyKind.INDEPENDENT_GATE;
            assertEquals(success,IndependentArrival.confirmed(true,hunter,group,j));
            assertFalse(IndependentArrival.confirmed(true,hunter,other,j));
            assertFalse(IndependentArrival.confirmed(true,other,group,j));
        }
        assertFalse(IndependentArrival.confirmed(true,hunter,group,null));
    }

    @Test void missingPlanCannotConvertCurrentCancellationOrPendingTransitIntoArrival() {
        assertTrue(IndependentArrival.confirmed(false,hunter,group,null));
        var j=journey(JourneyKind.INDEPENDENT_GATE,JourneyStage.WAITING);
        assertFalse(IndependentArrival.confirmed(false,hunter,group,j));
        assertFalse(IndependentArrival.confirmed(false,hunter,other,j));
        j.stage=JourneyStage.CANCELLED;
        assertFalse(IndependentArrival.confirmed(false,hunter,group,j));
        assertTrue(IndependentArrival.confirmed(false,hunter,other,j));
        assertFalse(IndependentArrival.confirmed(false,hunter,null,j));
    }

    @Test void absentOrUnrelatedJourneysNeverProveAnUnloadedAbort() {
        var transit=new TransportState();
        for (var kind : JourneyKind.values()) for (var stage : JourneyStage.values()) {
            var j=journey(kind,stage);
            assertEquals(kind==JourneyKind.INDEPENDENT_GATE && stage==JourneyStage.CANCELLED,
                    IndependentArrival.cancelled(hunter,group,j,transit));
            assertFalse(IndependentArrival.cancelled(other,group,j,transit));
            assertFalse(IndependentArrival.cancelled(hunter,other,j,transit));
        }
        assertFalse(IndependentArrival.cancelled(hunter,group,null,transit));
    }

    @Test void missingLiveAndForeignTicketsBlockReleaseAcrossCodecReload() {
        var actor=new Actor(ActorKind.HUNTER,hunter);
        var route=new Route("road/local","a","b",Mode.BUS,0,128,17,10,1,ServiceStatus.READY,"verified",java.util.List.of());
        var j=journey(JourneyKind.INDEPENDENT_GATE,JourneyStage.CANCELLED);
        var transit=new TransportState();
        transit.register(route);
        j.trip=other;
        assertFalse(IndependentArrival.cancelled(hunter,group,j,transit));
        transit.book(other,actor,Purpose.GATE,java.util.List.of(route),0,"");
        assertFalse(IndependentArrival.cancelled(hunter,group,j,transit));
        assertTrue(transit.cancel(actor,other,1));
        transit=TransportCodec.decode(TransportCodec.encode(transit));
        assertTrue(IndependentArrival.cancelled(hunter,group,j,transit));
        var foreign=new Actor(ActorKind.HUNTER,other);
        j.trip=new UUID(12,13);
        transit.book(j.trip,foreign,Purpose.GATE,java.util.List.of(route),2,"");
        assertTrue(transit.cancel(foreign,j.trip,3));
        assertFalse(IndependentArrival.cancelled(hunter,group,j,transit));
    }
}
