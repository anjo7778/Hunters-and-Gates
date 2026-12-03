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
    @Test void repeatedEmergencyDispatchReusesCanonicalVariantsWithoutLeakingFreeFares(){
        var s=state();var modes=Set.of(Mode.BUS);
        for(int i=0;i<96;i++){
            var normal=s.itinerary("home","work",i*10,12,modes);
            assertEquals(List.of("a","b"),normal.stream().map(Route::id).toList());
            var free=s.emergencyItinerary(normal);
            assertEquals(List.of("rescue/a","rescue/b"),free.stream().map(Route::id).toList());
            assertEquals(0,free.stream().mapToLong(Route::fare).sum());
            assertEquals(List.of("cell/0/0"),free.getFirst().roadEdges());
            var actor=new Actor(ActorKind.CIVILIAN,new UUID(2,i+1));
            var ticket=s.book(new UUID(3,i+1),actor,Purpose.EMERGENCY,free,i*10,"");
            assertEquals(0,ticket.paid());assertEquals(0,ticket.refundable());
            s.advanceOffscreen(ticket.id(),i*10+2);s.advanceOffscreen(ticket.id(),i*10+5);
            assertEquals(Status.ARRIVED,s.trip(ticket.id()).status());
            assertTrue(s.itinerary("home","work",i*10,11,modes).isEmpty());
            assertEquals(4,s.routes().size());
        }
        assertEquals(0,s.revenue(0));
        s.closeRoad("cell/0/0",true);
        assertTrue(s.emergencyItinerary(List.of(s.route("a"),s.route("b"))).isEmpty());
        assertTrue(s.itinerary("home","work",1000,TransportState.MAX_MONEY,modes).isEmpty());
    }

    @Test void maximumLengthRouteGetsStableBoundedEmergencyIdentityWithoutTruncation(){
        var s=new TransportState();
        var first=route("x".repeat(127)+"a","home","station",5,2);
        var second=route("x".repeat(127)+"b","station","work",7,3);
        s.register(first);s.register(second);
        var free=s.emergencyItinerary(List.of(first,second));
        assertEquals(2,free.size());assertNotEquals(free.get(0).id(),free.get(1).id());
        assertTrue(free.stream().allMatch(r->r.id().startsWith("rescue/hashed/")&&r.id().length()<=128));
        assertEquals(free,s.emergencyItinerary(List.of(first,second)));
        assertEquals(first.mode(),free.getFirst().mode());
        assertEquals(first.verification(),free.getFirst().verification());
        assertEquals(first.roadEdges(),free.getFirst().roadEdges());
        assertTrue(s.emergencyItinerary(free).isEmpty(),"An emergency route is never a quotation source");
        assertEquals(4,s.routes().size());
    }

    @Test void legacyNestedEmergencyTicketsSurviveButCannotCreateNewAliases(){
        var s=state();
        var old=route("rescue/rescue/a","home","station",0,2);
        s.register(old);
        var ticket=s.book(new UUID(4,1),ACTOR,Purpose.EMERGENCY,List.of(old),0,"");
        assertEquals(List.of("a"),s.itinerary("home","station",0,5,Set.of(Mode.BUS)).stream().map(Route::id).toList());
        assertTrue(s.itinerary("home","station",0,0,Set.of(Mode.BUS)).isEmpty());
        assertTrue(s.emergencyItinerary(List.of(old)).isEmpty());
        s.advanceOffscreen(ticket.id(),2);
        assertEquals(Status.ARRIVED,s.trip(ticket.id()).status());
        assertEquals(List.of(old.id()),s.trip(ticket.id()).routes());
        assertEquals(old,s.route(old.id()));
    }

    @Test void emergencyMultiLegRegistryCapacityAndConflictingIdentityFailWithoutPartialWrites(){
        var s=state();
        for(int i=0;i<TransportState.MAX_ROUTES-3;i++)s.register(route("unused/"+i,"other","elsewhere",1,1));
        long revision=s.changes();
        assertTrue(s.emergencyItinerary(List.of(s.route("a"),s.route("b"))).isEmpty());
        assertEquals(TransportState.MAX_ROUTES-1,s.routes().size());assertEquals(revision,s.changes());
        assertNull(s.route("rescue/a"));assertNull(s.route("rescue/b"));
        var conflict=state();conflict.register(route("rescue/b","station","different",0,3));
        long before=conflict.changes();
        assertTrue(conflict.emergencyItinerary(List.of(conflict.route("a"),conflict.route("b"))).isEmpty());
        assertNull(conflict.route("rescue/a"));assertEquals(before,conflict.changes());
        assertTrue(conflict.emergencyItinerary(List.of(conflict.route("b"),conflict.route("a"))).isEmpty());
    }

    @Test void incidentsCannotReopenEachOthersOrManualClosure(){
        var s=state();UUID one=UUID.randomUUID(),two=UUID.randomUUID();s.closeRoad("incident/"+one+"/cell/0/0",true);s.closeRoad("incident/"+two+"/cell/0/0",true);
        s.clearIncidentClosures(one);assertFalse(s.available(s.route("a")));s.closeRoad("cell/0/0",true);s.clearIncidentClosures(two);assertFalse(s.available(s.route("a")));
        s.closeRoad("cell/0/0",false);assertTrue(s.available(s.route("a")));
    }
    @Test void roadAvailabilityDiagnosticRetainsExactClosureOwnershipWithoutMutation(){
        var s=state();
        UUID one=UUID.randomUUID(),two=UUID.randomUUID();
        String a="incident/"+one+"/cell/0/0",b="incident/"+two+"/cell/0/0";
        s.closeRoad(a,true);s.closeRoad(b,true);s.closeRoad("cell/0/0",true);
        s.closeRoad("cell/9/9",true);
        long revision=s.changes();
        var facts=s.roadAvailabilityDiagnostics(s.route("a"));
        assertEquals("road_closure",facts.get("routeAvailabilityReason"));
        assertEquals("READY",facts.get("routeStatus"));
        assertEquals("3",facts.get("routeClosureCount"));
        assertEquals(List.of(a,b,"cell/0/0").toString(),facts.get("routeClosureSources"));
        assertEquals("[cell/0/0]",facts.get("routeClosedCells"));
        assertFalse(s.available(s.route("a")));assertEquals(revision,s.changes());
        s.clearIncidentClosures(one);
        assertEquals("2",s.roadAvailabilityDiagnostics(s.route("a")).get("routeClosureCount"));
        s.clearIncidentClosures(two);s.closeRoad("cell/0/0",false);
        assertEquals("available",s.roadAvailabilityDiagnostics(s.route("a")).get("routeAvailabilityReason"));
        assertTrue(s.available(s.route("a")));
        assertEquals("missing_route",s.roadAvailabilityDiagnostics(null).get("routeAvailabilityReason"));
        assertEquals("service_status",s.roadAvailabilityDiagnostics(s.route("a").withStatus(ServiceStatus.CLOSED,"verified")).get("routeAvailabilityReason"));
        for(int i=0;i<20;i++)s.closeRoad("incident/"+new UUID(0,i)+"/cell/0/0",true);
        var bounded=s.roadAvailabilityDiagnostics(s.route("a"));
        assertEquals("20",bounded.get("routeClosureCount"));
        assertEquals(16,bounded.get("routeClosureSources").split(", ").length);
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
    @Test void crashedPublicBusRefundsAllUnfinishedFaresAndPreservesTheSameNativeVehicleExactlyOnce(){
        var s=state();UUID id=UUID.randomUUID(),body=UUID.randomUUID();
        var owner=new Actor(ActorKind.PUBLIC,UUID.randomUUID());
        s.registerVehicle(new Vehicle(id,owner,"huntersgates:city_bus","depot",VehicleStatus.STORED,body,null,null,-1,0,true,Set.of(),43,81,""));
        var one=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a"),s.route("b")),0,"");
        var player=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        var two=s.book(UUID.randomUUID(),player,Purpose.PERSONAL,List.of(s.route("a")),0,"");
        assertTrue(s.materialize(one.id(),id,0));assertTrue(s.materialize(two.id(),id,0));
        s.refunds.put(player,TransportState.MAX_MONEY);
        var unchangedOne=s.trip(one.id());var unchangedVehicle=s.vehicle(id);
        assertFalse(s.interruptPhysicalPublicService(id,1,"{inventory:original}"));
        assertEquals(unchangedOne,s.trip(one.id()));assertEquals(unchangedVehicle,s.vehicle(id));assertEquals(0,s.refund(ACTOR));
        s.refunds.remove(player);
        assertTrue(s.interruptPhysicalPublicService(id,1,"{inventory:original}"));
        assertEquals(12,s.refund(ACTOR));assertEquals(5,s.refund(player));assertEquals(0,s.revenue(0));
        assertEquals(Status.CANCELLED,s.trip(one.id()).status());assertEquals(Status.CANCELLED,s.trip(two.id()).status());
        assertTrue(s.passengers(id).isEmpty());var saved=s.vehicle(id);
        assertEquals(body,saved.entityId());assertEquals(owner,saved.owner());assertEquals(43,saved.odometer());assertEquals(81,saved.condition());
        assertEquals("{inventory:original}",saved.nativeData());assertEquals("depot",saved.garage());assertEquals(VehicleStatus.PARKED,saved.status());
        assertFalse(s.interruptPhysicalPublicService(id,2,"{inventory:original}"));
        s.advanceOffscreen(one.id(),100);assertEquals(12,s.refund(ACTOR));assertEquals(0,s.revenue(0));
    }
    @Test void privatelyOwnedNpcCrashStopsAtTheSceneWithoutMovingRegistrationOrAwardingArrival(){
        var s=new TransportState();UUID id=UUID.randomUUID(),body=UUID.randomUUID();
        var route=new Route("owned/"+id+"/survey","parking","work",Mode.CAR,0,160,0,20,1,ServiceStatus.READY,"physical",List.of());s.register(route);
        s.registerVehicle(new Vehicle(id,ACTOR,"huntersgates:city_car","parking",VehicleStatus.STORED,body,null,null,-1,1200,true,Set.of(),75,64,"{cargo:original}"));
        var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(route),0,"");
        assertTrue(s.reserveOwnedVehicle(ACTOR,trip.id(),id));assertTrue(s.materialize(trip.id(),id,0));s.physicalProgress(trip.id(),8);
        assertFalse(s.interruptPhysicalPublicService(id,9,"{cargo:original}"));
        assertTrue(s.interruptPhysicalNpcVehicle(id,9,"{cargo:original,position:scene}"));
        var stopped=s.vehicle(id);assertEquals(VehicleStatus.PARKED,stopped.status());assertEquals("parking",stopped.garage());
        assertEquals(body,stopped.entityId());assertEquals(ACTOR,stopped.owner());assertNull(stopped.trip());
        assertEquals(75,stopped.odometer());assertEquals(64,stopped.condition());assertEquals("{cargo:original,position:scene}",stopped.nativeData());
        assertEquals(Status.CANCELLED,s.trip(trip.id()).status());assertEquals(0,s.revenue(0));assertTrue(s.passengers(id).isEmpty());
        assertFalse(s.interruptPhysicalNpcVehicle(id,10,"{cargo:duplicate}"));s.advanceOffscreen(trip.id(),100);
        assertEquals(stopped,s.vehicle(id));assertEquals(0,s.refund(ACTOR));
    }
    @Test void interruptedPublicFreightKeepsExactTicketCargoAndBodyWithoutAnArrival(){
        var s=new TransportState();UUID id=UUID.randomUUID(),body=UUID.randomUUID(),parcel=UUID.randomUUID();
        var sender=new Actor(ActorKind.PLAYER,UUID.randomUUID());var owner=new Actor(ActorKind.PUBLIC,UUID.randomUUID());
        var route=new Route("freight","origin","destination",Mode.FREIGHT_ROAD,0,400,31,40,1,ServiceStatus.READY,"physical",List.of());s.register(route);
        s.registerVehicle(new Vehicle(id,owner,"huntersgates:delivery_van","origin",VehicleStatus.STORED,body,null,null,-1,0,true,Set.of(),12,80,""));
        var ticket=s.book(UUID.randomUUID(),sender,Purpose.FREIGHT,List.of(route),0,parcel.toString());
        assertTrue(s.materialize(ticket.id(),id,0));assertFalse(s.interruptPhysicalPublicService(id,1,"{cargo:original}"));
        long revision=s.changes;var original=s.trip(ticket.id());var originalBody=s.vehicle(id);s.changes=Long.MAX_VALUE;
        assertFalse(s.interruptPhysicalPublicFreight(id,1,"{cargo:original}"));
        assertEquals(original,s.trip(ticket.id()));assertEquals(originalBody,s.vehicle(id));assertEquals(0,s.refund(sender));s.changes=revision;
        assertTrue(s.interruptPhysicalPublicFreight(id,1,"{cargo:original}"));
        assertEquals(Status.CANCELLED,s.trip(ticket.id()).status());assertEquals(parcel.toString(),s.trip(ticket.id()).cargo());
        assertEquals(31,s.refund(sender));assertEquals(0,s.revenue(0));assertEquals(body,s.vehicle(id).entityId());
        assertEquals(VehicleStatus.PARKED,s.vehicle(id).status());assertEquals("origin",s.vehicle(id).garage());
        assertFalse(s.interruptPhysicalPublicFreight(id,2,"{cargo:duplicate}"));s.advanceOffscreen(ticket.id(),1000);s.prune(100_000);
        assertEquals(Status.CANCELLED,s.trip(ticket.id()).status());assertEquals(31,s.refund(sender));
    }
    private static Vehicle vehicle(UUID id,String model){return new Vehicle(id,new Actor(ActorKind.PLAYER,UUID.randomUUID()),model,"garage",VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,100,true,Set.of(),0,100,model.startsWith("mtr:")?"mtr/1/2":"");}
}
