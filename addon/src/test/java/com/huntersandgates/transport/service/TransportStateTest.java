package com.huntersandgates.transport.service;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.transport.service.TransportState.*;

final class TransportStateTest {
    private static final Actor ACTOR=new Actor(ActorKind.CIVILIAN,UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static Route route(String id,String from,String to,long price,long duration){return new Route(id,from,to,Mode.BUS,0,100,price,duration,1,ServiceStatus.READY,"verified",List.of("cell/0/0"));}
    private static TransportState state(){var s=new TransportState();s.register(route("a","home","station",5,2));s.register(route("b","station","work",7,3));return s;}
    @Test void multiLegFareEscrowIsConservedAcrossArrivalAndCancellation(){
        var s=state();var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a"),s.route("b")),0,"");
        assertEquals(12,trip.paid());s.advanceOffscreen(trip.id(),2);assertEquals(Status.TRANSFER,s.trip(trip.id()).status());
        assertEquals(5,s.revenue(0));assertEquals(7,s.trip(trip.id()).refundable());assertTrue(s.cancel(ACTOR,trip.id(),2));
        assertEquals(7,s.refund(ACTOR));assertEquals(12,s.refund(ACTOR)+s.revenue(0));assertFalse(s.cancel(ACTOR,trip.id(),3));
        assertTrue(s.claimRefund(ACTOR,7));assertFalse(s.claimRefund(ACTOR,7));
    }
    @Test void stationaryClockAndRepeatedCyclesCannotAdvanceTripsOrDuplicateRevenue(){
        var s=state();var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),7,"");
        s.advanceOffscreen(trip.id(),7);assertEquals(0,s.trip(trip.id()).elapsed());s.advanceOffscreen(trip.id(),8);assertEquals(1,s.trip(trip.id()).elapsed());
        s.advanceOffscreen(trip.id(),8);s.advanceOffscreen(trip.id(),6);assertEquals(1,s.trip(trip.id()).elapsed());
        s.advanceOffscreen(trip.id(),9);s.advanceOffscreen(trip.id(),10000);assertEquals(5,s.revenue(0));assertEquals(Status.ARRIVED,s.trip(trip.id()).status());
    }
    @Test void farePlannerFindsAffordableTransfersAndRejectsClosedCorridors(){
        var s=state();s.register(route("expensive","home","work",99,1));
        assertEquals(List.of("a","b"),s.itinerary("home","work",0,12,Set.of(Mode.BUS)).stream().map(Route::id).toList());
        assertTrue(s.itinerary("home","work",0,11,Set.of(Mode.BUS)).isEmpty());s.closeRoad("cell/0/0",true);assertTrue(s.itinerary("home","work",0,999,Set.of(Mode.BUS)).isEmpty());
    }
    @Test void incidentsCannotReopenEachOthersOrManualClosure(){
        var s=state();UUID one=UUID.randomUUID(),two=UUID.randomUUID();s.closeRoad("incident/"+one+"/cell/0/0",true);s.closeRoad("incident/"+two+"/cell/0/0",true);
        s.clearIncidentClosures(one);assertFalse(s.available(s.route("a")));s.closeRoad("cell/0/0",true);s.clearIncidentClosures(two);assertFalse(s.available(s.route("a")));
        s.closeRoad("cell/0/0",false);assertTrue(s.available(s.route("a")));
    }
    @Test void oneAuthoritativeTravelerCannotBookTwoActiveTickets(){
        var s=state();s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");assertFalse(s.canBook(ACTOR,List.of(s.route("b")),0));
        assertThrows(IllegalStateException.class,()->s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,""));
    }
    @Test void playerTravelNeverAdvancesOffscreenButEscrowedFreightDoes(){
        var s=state();Actor player=new Actor(ActorKind.PLAYER,UUID.randomUUID());var trip=s.book(UUID.randomUUID(),player,Purpose.PERSONAL,List.of(s.route("a")),0,"");
        s.advanceOffscreen(trip.id(),99);assertEquals(Status.WAITING,s.trip(trip.id()).status());s.cancel(player,trip.id(),99);
        var cargo=s.book(UUID.randomUUID(),player,Purpose.FREIGHT,List.of(s.route("a")),100,"parcel");s.advanceOffscreen(cargo.id(),102);assertEquals(Status.ARRIVED,s.trip(cargo.id()).status());
        s.prune(1000);assertNotNull(s.trip(cargo.id()),"Cargo outcome remains until the escrow owner acknowledges collection");
    }
    @Test void physicalAndOffscreenRepresentationsCannotBothAdvance(){
        var s=state();var t=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");UUID id=UUID.randomUUID();
        s.registerVehicle(vehicle(id,"automobility:standard_white"));assertTrue(s.materialize(t.id(),id,0));assertFalse(s.materialize(t.id(),id,0));
        s.advanceOffscreen(t.id(),100);assertEquals(0,s.trip(t.id()).elapsed());assertFalse(s.cancel(ACTOR,t.id(),100));
        assertTrue(s.dematerialize(t.id(),id,1));s.advanceOffscreen(t.id(),3);assertEquals(Status.ARRIVED,s.trip(t.id()).status());
    }
    @Test void aNativeTrainHasOneFleetIdentityAndMultipleIndependentTickets(){
        var s=state();UUID id=UUID.randomUUID();s.registerVehicle(vehicle(id,"mtr:light_rail_3r_rht"));
        var one=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");
        var other=new Actor(ActorKind.PLAYER,UUID.randomUUID());var two=s.book(UUID.randomUUID(),other,Purpose.PERSONAL,List.of(s.route("a")),0,"");
        assertTrue(s.materialize(one.id(),id,0));assertTrue(s.materialize(two.id(),id,0));assertEquals(1,s.vehicles().size());
        assertTrue(s.arrivePhysical(one.id(),id,2));assertTrue(s.trip(two.id()).materialized());assertTrue(s.arrivePhysical(two.id(),id,2));assertEquals(10,s.revenue(0));
    }
    @Test void escrowCapacityCannotDetachAPassengerBeforeArrivalCommit(){
        var s=state();var t=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");UUID id=UUID.randomUUID();s.registerVehicle(vehicle(id,"automobility:standard_white"));s.materialize(t.id(),id,0);
        s.revenue.put(0,TransportState.MAX_MONEY);assertFalse(s.arrivePhysical(t.id(),id,2));assertTrue(s.trip(t.id()).materialized());assertEquals(t.id(),s.vehicle(id).trip());
    }
    @Test void savedRouteIdentityCannotChangeAnAlreadyPaidFareOrSchedule(){
        var s=state();assertThrows(IllegalArgumentException.class,()->s.register(route("a","home","station",9,2)));
        assertThrows(IllegalArgumentException.class,()->s.register(route("a","home","station",5,3)));
        s.register(s.route("a").withStatus(ServiceStatus.CLOSED,"verified"));assertFalse(s.available(s.route("a")));
    }
    @Test void vehicleKeysOwnershipAndNativeIdentityCannotBeForged(){
        var s=state();UUID id=UUID.randomUUID();var v=vehicle(id,"automobility:standard_white");s.registerVehicle(v);Actor stranger=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        assertFalse(s.setKeys(id,stranger,false,Set.of()));assertTrue(s.setKeys(id,v.owner(),true,Set.of(stranger.id())));assertTrue(s.vehicle(id).canUse(stranger.id(),0));
        assertFalse(s.transferVehicle(id,stranger,ACTOR,"elsewhere"));
        var duplicate=new Vehicle(UUID.randomUUID(),v.owner(),v.model(),v.garage(),v.status(),v.entityId(),null,null,-1,10,true,Set.of(),0,100,"");assertThrows(IllegalArgumentException.class,()->s.registerVehicle(duplicate));
    }
    @Test void workBudgetIsBoundedAndDoesNotReplayWithinSameCycle(){
        var s=state();for(int i=0;i<40;i++)s.book(UUID.randomUUID(),new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),Purpose.COMMUTE,List.of(s.route("a")),0,"");
        assertEquals(32,s.work(1,999).size());assertEquals(8,s.work(1,999).size());assertTrue(s.work(1,999).isEmpty());assertEquals(3,s.work(2,3).size());
    }
    private static Vehicle vehicle(UUID id,String model){return new Vehicle(id,new Actor(ActorKind.PLAYER,UUID.randomUUID()),model,"garage",VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,100,true,Set.of(),0,100,model.startsWith("mtr:")?"mtr/1/2":"");}
}
