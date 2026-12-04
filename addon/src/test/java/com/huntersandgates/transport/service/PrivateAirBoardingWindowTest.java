package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PrivateAirBoardingWindowTest {
    private static final Actor CUSTOMER=new Actor(ActorKind.PLAYER,UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final UUID TICKET=UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final long CREATED=1000;

    private static TransportState booking(){
        var state=new TransportState();
        var route=new Route("charter/17/"+TICKET,"origin-airport","destination-airport",Mode.FLIGHT,
                0,1701,500,48,1,ServiceStatus.READY,"native-flight",List.of("mtr/flight"));
        state.register(route);
        state.book(TICKET,CUSTOMER,Purpose.PERSONAL,List.of(route),CREATED,"");
        return state;
    }

    @Test void waitingForTheNativeCircuitDoesNotUseTheShortDirectFlightEstimate(){
        var state=booking();
        // The rendered regression boarded after roughly 280 game seconds,
        // beyond the old four-times-flight estimate (48 * 4 = 192 seconds).
        state.holdObserved(TICKET,CREATED+280);
        var pending=state.trip(TICKET);
        assertEquals(Status.WAITING,pending.status());
        assertFalse(PrivateAirService.expiredBeforeBoarding(pending,CREATED+280));
        assertEquals(500,pending.refundable());
    }

    @Test void savedCreationTimeKeepsTheExactDeadlineAndCancellationRefundsOnlyOnce(){
        var state=booking();
        state.holdObserved(TICKET,CREATED+2000);
        var restored=TransportCodec.decode(TransportCodec.encode(state));
        var pending=restored.trip(TICKET);
        assertEquals(CREATED,pending.createdCycle());
        assertEquals(CREATED+2000,pending.lastCycle());
        assertFalse(PrivateAirService.expiredBeforeBoarding(pending,CREATED+2700),
                "All 45 game minutes remain available after observation and save/load");
        assertTrue(PrivateAirService.expiredBeforeBoarding(pending,CREATED+2701),
                "Observation and save/load must not restart the paid reservation window");
        assertTrue(restored.cancel(CUSTOMER,TICKET,CREATED+2701));
        assertEquals(500,restored.refund(CUSTOMER));
        assertTrue(restored.claimRefund(CUSTOMER,500));

        var settled=TransportCodec.decode(TransportCodec.encode(restored));
        assertEquals(Status.CANCELLED,settled.trip(TICKET).status());
        assertFalse(PrivateAirService.expiredBeforeBoarding(settled.trip(TICKET),CREATED+5400));
        assertFalse(settled.cancel(CUSTOMER,TICKET,CREATED+5400));
        assertEquals(0,settled.refund(CUSTOMER),"A later tick or reload cannot recreate the claimed refund");
    }

    @Test void boardingAndPhysicalArrivalRetireTheWaitingDeadline(){
        var state=booking();UUID aircraft=UUID.fromString("00000000-0000-0000-0000-000000000003");
        state.registerVehicle(new Vehicle(aircraft,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"mtr:a320",
                "origin-airport",VehicleStatus.TRAVELLING,aircraft,null,CUSTOMER.id(),Long.MAX_VALUE,
                0,true,Set.of(),0,100,"mtr/1/17"));
        assertTrue(state.materialize(TICKET,aircraft,CREATED+280));
        assertFalse(PrivateAirService.expiredBeforeBoarding(state.trip(TICKET),CREATED+2701),
                "The pending boarding window cannot cancel an actual in-flight passenger");
        assertTrue(state.arrivePhysical(TICKET,aircraft,CREATED+2800));
        assertEquals(Status.ARRIVED,state.trip(TICKET).status());
        assertFalse(PrivateAirService.expiredBeforeBoarding(state.trip(TICKET),CREATED+5400));
        assertEquals(500,state.revenue(0));
        assertEquals(0,state.refund(CUSTOMER));
    }

    @Test void clockRollbackCannotFabricateExpiredBookingAge(){
        var pending=booking().trip(TICKET);
        assertFalse(PrivateAirService.expiredBeforeBoarding(pending,CREATED-1));
        assertFalse(PrivateAirService.expiredBeforeBoarding(pending,Long.MIN_VALUE),
                "Reject backward time before subtracting, so overflow cannot fabricate elapsed time");
        assertFalse(PrivateAirService.expiredBeforeBoarding(pending,CREATED));
    }
}
