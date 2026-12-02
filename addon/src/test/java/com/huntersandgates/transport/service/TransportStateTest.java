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
    @Test void visibleWaitingTimeCannotBecomeTravelWhenTheObserverLeaves(){
        var s=state();var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");
        s.holdObserved(trip.id(),1000);assertEquals(0,s.trip(trip.id()).elapsed());assertEquals(1000,s.trip(trip.id()).lastCycle());
        s.advanceOffscreen(trip.id(),1001);assertEquals(1,s.trip(trip.id()).elapsed());assertFalse(s.trip(trip.id()).terminal());
        s.holdObserved(trip.id(),999);assertEquals(1001,s.trip(trip.id()).lastCycle());
        s.advanceOffscreen(trip.id(),1002);assertEquals(Status.ARRIVED,s.trip(trip.id()).status());assertEquals(5,s.revenue(0));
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
    @Test void ownedCarWaitsForActualApproachAndKeepsOneRegistrationAcrossNativeAndDistantHandoff(){
        var s=new TransportState();UUID id=UUID.randomUUID(),body=UUID.randomUUID();
        var walk=new Route("approach","home","parking",Mode.WALK,0,40,0,10,1,ServiceStatus.READY,"physical",List.of());
        var car=new Route("owned/"+id+"/survey","parking","work",Mode.CAR,0,160,0,20,1,ServiceStatus.READY,"physical",List.of());
        s.register(walk);s.register(car);String components="{parts:kept,cargo:kept,serial:original}";
        s.registerVehicle(new Vehicle(id,ACTOR,"huntersgates:city_car","parking",VehicleStatus.STORED,body,null,null,-1,1200,true,Set.of(),75,91,components));
        var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(walk,car),0,"");
        assertTrue(s.reserveOwnedVehicle(ACTOR,trip.id(),id));assertEquals(trip.id(),s.vehicle(id).trip());
        assertFalse(s.materialize(trip.id(),id,0),"The car cannot skip the traveler's real walking approach");
        assertFalse(s.transferVehicle(id,ACTOR,new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),"elsewhere"));
        s.holdObserved(trip.id(),50);assertEquals("parking",s.vehicle(id).garage());assertEquals(0,s.trip(trip.id()).elapsed());
        assertTrue(s.arriveWalking(ACTOR,trip.id(),50));assertEquals(1,s.trip(trip.id()).leg());assertEquals(trip.id(),s.vehicle(id).trip());
        assertTrue(s.materialize(trip.id(),id,50));assertFalse(s.cancel(ACTOR,trip.id(),50));
        s.physicalProgress(trip.id(),8);assertTrue(s.dematerialize(trip.id(),id,58));assertEquals(trip.id(),s.vehicle(id).trip());
        assertFalse(s.cancel(ACTOR,trip.id(),58),"An in-progress car must not teleport back to the original garage on cancellation");
        s.advanceOffscreen(trip.id(),70);var arrived=s.vehicle(id);
        assertEquals(Status.ARRIVED,s.trip(trip.id()).status());assertEquals("work",arrived.garage());assertEquals(body,arrived.entityId());assertEquals(ACTOR,arrived.owner());
        assertEquals(235,arrived.odometer());assertEquals(91,arrived.condition());assertEquals(components,arrived.nativeData());assertNull(arrived.trip());
        s.advanceOffscreen(trip.id(),999);assertEquals(arrived,s.vehicle(id));assertEquals(1,s.vehicles().size());
    }
    @Test void cancellingTheWalkingApproachReleasesOnlyItsOwnedCar(){
        var s=new TransportState();UUID id=UUID.randomUUID();
        var walk=new Route("walk","home","parking",Mode.WALK,0,40,0,10,1,ServiceStatus.READY,"physical",List.of());
        var car=new Route("owned/"+id+"/survey","parking","work",Mode.CAR,0,160,0,20,1,ServiceStatus.READY,"physical",List.of());s.register(walk);s.register(car);
        s.registerVehicle(new Vehicle(id,ACTOR,"huntersgates:city_car","parking",VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,1200,true,Set.of(),0,100,""));
        var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(walk,car),0,"");
        assertFalse(s.reserveOwnedVehicle(new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),trip.id(),id));assertTrue(s.reserveOwnedVehicle(ACTOR,trip.id(),id));
        s.advanceOffscreen(trip.id(),5);assertTrue(s.cancel(ACTOR,trip.id(),5));assertNull(s.vehicle(id).trip());assertEquals("parking",s.vehicle(id).garage());assertEquals(0,s.vehicle(id).odometer());
    }
    @Test void workBudgetIsBoundedAndDoesNotReplayWithinSameCycle(){
        var s=state();for(int i=0;i<40;i++)s.book(UUID.randomUUID(),new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),Purpose.COMMUTE,List.of(s.route("a")),0,"");
        assertEquals(32,s.work(1,999).size());assertEquals(8,s.work(1,999).size());assertTrue(s.work(1,999).isEmpty());assertEquals(3,s.work(2,3).size());
    }
    @Test void shortTransportClockCannotStarveTravelersBeyondTheFirstBudget(){
        var s=state();for(int i=0;i<80;i++)s.book(UUID.randomUUID(),new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),Purpose.COMMUTE,List.of(s.route("a")),0,"");
        Set<UUID> visited=new HashSet<>();
        for(int second=1;second<=10;second++){var work=s.work(second,8);assertEquals(8,work.size());for(var id:work)assertTrue(visited.add(id),"The next native second continues the bounded round instead of restarting it");}
        assertEquals(80,visited.size());assertEquals(8,s.work(11,8).size());
    }
    @Test void sharedCityBusHasFiniteNativeSeatsAndAtomicConservedArrival(){
        var s=state();UUID id=UUID.randomUUID();
        s.registerVehicle(new Vehicle(id,new Actor(ActorKind.PUBLIC,UUID.randomUUID()),"huntersgates:city_bus","garage",VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        List<Trip> tickets=new ArrayList<>();
        for(int i=0;i<12;i++)tickets.add(s.book(UUID.randomUUID(),new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),Purpose.COMMUTE,List.of(s.route("a")),0,""));
        for(int i=0;i<11;i++)assertTrue(s.materialize(tickets.get(i).id(),id,0));
        assertFalse(s.materialize(tickets.get(11).id(),id,0));assertEquals(11,s.passengers(id).size());assertNull(s.vehicle(id).trip());
        s.revenue.put(0,TransportState.MAX_MONEY-50);assertFalse(s.canArriveTogether(id,2));assertEquals(11,s.passengers(id).size());
        s.revenue.put(0,0L);assertTrue(s.canArriveTogether(id,2));
        for(int i=0;i<11;i++)assertTrue(s.arrivePhysical(tickets.get(i).id(),id,2));
        assertEquals(55,s.revenue(0));assertTrue(s.passengers(id).isEmpty());assertEquals(Status.WAITING,s.trip(tickets.get(11).id()).status());
    }
    @Test void walkingArrivalCannotCompleteAnotherActorOrAnotherMode(){
        var s=state();s.register(new Route("walk","home","station",Mode.WALK,0,64,0,1,1,ServiceStatus.READY,"verified",List.of("cell/0/0")));
        var t=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("walk")),0,"");
        assertFalse(s.arriveWalking(new Actor(ActorKind.CIVILIAN,UUID.randomUUID()),t.id(),1));assertTrue(s.arriveWalking(ACTOR,t.id(),1));assertFalse(s.arriveWalking(ACTOR,t.id(),1));
        var next=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),2,"");assertFalse(s.arriveWalking(ACTOR,next.id(),3));
    }
    private static Vehicle vehicle(UUID id,String model){return new Vehicle(id,new Actor(ActorKind.PLAYER,UUID.randomUUID()),model,"garage",VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,100,true,Set.of(),0,100,model.startsWith("mtr:")?"mtr/1/2":"");}
}
