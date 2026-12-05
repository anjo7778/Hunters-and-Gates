package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** State-owner conservation tests. Actual native physics and item components
 * are exercised separately in the Minecraft fixtures. */
final class NativeRoadCustodyTest {
    private static Vehicle vehicle(String model,Actor owner,String garage){
        return new Vehicle(UUID.randomUUID(),owner,model,garage,VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,
                1200,true,Set.of(),17,91,"original native escrow");
    }
    private static Route route(String id,String from,String to,Mode mode,long fare){
        return new Route(id,from,to,mode,0,100,fare,20,1,ServiceStatus.READY,"proof",List.of("cell/0/0"));
    }
    private static Actor civilian(){return new Actor(ActorKind.CIVILIAN,UUID.randomUUID());}

    @Test void nativePublicTicketRetainsItsOriginalThroughUnloadAndCannotSelectAReplacement(){
        var state=new TransportState();var route=route("road/taxi","a","b",Mode.TAXI,7);state.register(route);
        var original=vehicle(RoadVehicleCatalog.SEDAN.model(),new Actor(ActorKind.PUBLIC,new UUID(0,1)),"a");
        var replacement=vehicle(original.model(),original.owner(),"a");state.registerVehicle(original);state.registerVehicle(replacement);
        var ticket=state.book(UUID.randomUUID(),civilian(),Purpose.COMMUTE,List.of(route),0,"");
        assertTrue(state.materialize(ticket.id(),original.id(),0));state.physicalProgress(ticket.id(),4);
        assertTrue(state.dematerialize(ticket.id(),original.id(),4));
        state=TransportCodec.decode(TransportCodec.encode(state));
        assertEquals(original.id(),state.trip(ticket.id()).vehicle());assertFalse(state.trip(ticket.id()).materialized());
        assertFalse(state.materialize(ticket.id(),replacement.id(),4));
        state.advanceOffscreen(ticket.id(),10_000);state.holdObserved(ticket.id(),10_001);
        assertEquals(4,state.trip(ticket.id()).elapsed());assertEquals(original.id(),state.trip(ticket.id()).vehicle());
        assertEquals(0,state.revenue(0));assertEquals(7,state.trip(ticket.id()).refundable());
        assertEquals(original.nativeData(),state.vehicle(original.id()).nativeData());
        assertFalse(state.cancel(ticket.actor(),ticket.id(),10_001),"A mid-road original cannot return to its origin through cancellation");
        assertTrue(state.materialize(ticket.id(),original.id(),10_001));
        assertTrue(state.arrivePhysical(ticket.id(),original.id(),10_021));
        assertNull(state.trip(ticket.id()).vehicle());assertEquals(7,state.revenue(0));
        assertFalse(state.arrivePhysical(ticket.id(),original.id(),10_022));
    }

    @Test void ownedNativeCarStillAllowsWalkingApproachButNeverConsumesFuelByAbstractTravel(){
        var state=new TransportState();var actor=civilian();var original=vehicle(RoadVehicleCatalog.SEDAN.model(),actor,"garage");
        var walk=route("ownedwalk/test","home","garage",Mode.WALK,0);
        var drive=route("owned/"+original.id()+"/test","garage","work",Mode.CAR,0);
        state.register(walk);state.register(drive);state.registerVehicle(original);
        var ticket=state.book(UUID.randomUUID(),actor,Purpose.COMMUTE,List.of(walk,drive),0,"");
        assertTrue(state.reserveOwnedVehicle(actor,ticket.id(),original.id()));
        state.advanceOffscreen(ticket.id(),5);
        var walking=TransportCodec.decode(TransportCodec.encode(state));
        assertTrue(walking.cancel(actor,ticket.id(),5),"Walking toward an untouched native original remains cancellable");
        assertNull(walking.vehicle(original.id()).trip());
        state.advanceOffscreen(ticket.id(),20);assertEquals(drive.id(),state.trip(ticket.id()).currentRoute());
        state.advanceOffscreen(ticket.id(),10_000);
        assertEquals(Status.TRANSFER,state.trip(ticket.id()).status());assertEquals(0,state.trip(ticket.id()).elapsed());
        assertEquals(original.id(),state.reservedOwnedVehicle(state.trip(ticket.id())).id());
        assertEquals("garage",state.vehicle(original.id()).garage());assertEquals(original.nativeData(),state.vehicle(original.id()).nativeData());
    }

    @Test void nativeBusCapacityAndUnloadedReservationsBelongToTheSameFiniteOriginal(){
        var state=new TransportState();var route=route("road/bus","a","b",Mode.BUS,3);state.register(route);
        var original=vehicle(RoadVehicleCatalog.BUS.model(),new Actor(ActorKind.PUBLIC,new UUID(0,1)),"a");state.registerVehicle(original);
        var tickets=new java.util.ArrayList<Trip>();
        for(int i=0;i<20;i++)tickets.add(state.book(UUID.randomUUID(),civilian(),Purpose.COMMUTE,List.of(route),0,""));
        for(int i=0;i<19;i++)assertTrue(state.materialize(tickets.get(i).id(),original.id(),0));
        assertFalse(state.materialize(tickets.getLast().id(),original.id(),0));
        for(int i=0;i<19;i++)assertTrue(state.dematerialize(tickets.get(i).id(),original.id(),1));
        state.captureVehicle(original.id(),original.nativeData(),17,91,VehicleStatus.STORED);
        state=TransportCodec.decode(TransportCodec.encode(state));
        assertFalse(state.materialize(tickets.getLast().id(),original.id(),1),"An unloaded reserved seat cannot be taken by a new ticket");
        for(int i=0;i<19;i++)assertEquals(original.id(),state.trip(tickets.get(i).id()).vehicle());
        assertEquals(1,state.vehicles().size());assertEquals(0,state.revenue(0));
        for(int i=0;i<19;i++)assertTrue(state.materialize(tickets.get(i).id(),original.id(),1));
        assertEquals(19,state.passengers(original.id()).size());
    }

    @Test void CancellingAnUnstartedNativeReservationReleasesTheTicketWithoutDiscardingItsStock(){
        var state=new TransportState();var route=route("road/taxi","a","b",Mode.TAXI,7);state.register(route);
        var original=vehicle(RoadVehicleCatalog.SEDAN.model(),new Actor(ActorKind.PUBLIC,new UUID(0,1)),"a");state.registerVehicle(original);
        var ticket=state.book(UUID.randomUUID(),civilian(),Purpose.COMMUTE,List.of(route),0,"");
        assertTrue(state.materialize(ticket.id(),original.id(),0));assertTrue(state.dematerialize(ticket.id(),original.id(),1));
        assertTrue(state.cancel(ticket.actor(),ticket.id(),1));assertNull(state.trip(ticket.id()).vehicle());
        assertEquals(7,state.refund(ticket.actor()));state.removeIdlePublicVehicle(original.id());
        assertNotNull(state.vehicle(original.id()));assertEquals(original.nativeData(),state.vehicle(original.id()).nativeData());
    }
}
