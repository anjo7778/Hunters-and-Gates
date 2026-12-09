package com.huntersandgates.transport.service;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.transport.service.TransportState.*;

final class TransportStateTest {
    private static final Actor ACTOR=new Actor(ActorKind.CIVILIAN,UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static Route route(String id,String from,String to,long price,long duration){return new Route(id,from,to,Mode.BUS,0,100,price,duration,1,ServiceStatus.READY,"verified",List.of("cell/0/0"));}
    private static TransportState state(){var s=new TransportState();s.register(route("a","home","station",5,2));s.register(route("b","station","work",7,3));return s;}
    @Test void regionalMarketFreightCannotAdvanceOrEarnFareFromElapsedTime(){
        var s=new TransportState();var actor=new Actor(ActorKind.HUNTER,UUID.randomUUID());
        var road=new Route("market/road","source","destination",Mode.FREIGHT_ROAD,0,100,7,2,1,ServiceStatus.READY,"verified",List.of("cell/0/0"));
        s.register(road);var trip=s.book(UUID.randomUUID(),actor,Purpose.FREIGHT,List.of(road),0,UUID.randomUUID().toString());
        long before=s.changes();
        s.advanceOffscreen(trip.id(),10_000);
        assertSame(trip,s.trip(trip.id()));assertEquals(before,s.changes());assertEquals(0,s.revenue(0));assertEquals(7,s.trip(trip.id()).refundable());
        s.holdObserved(trip.id(),20_000);var held=s.trip(trip.id());
        s.advanceOffscreen(trip.id(),30_000);
        assertSame(held,s.trip(trip.id()));assertEquals(0,held.elapsed());assertEquals(Status.WAITING,held.status());
    }
    @Test void domesticAndInternationalPassportPolicyAreIndependent(){
        var s=new TransportState();
        assertFalse(s.passportChecks());s.configurePassportChecks(true);assertTrue(s.passportChecks());
        s.configure(Options.defaults());assertTrue(s.passportChecks());
        assertTrue(TransportState.borderAdmission(false,true,0,0,false));
        assertFalse(TransportState.borderAdmission(false,true,0,1,true));
        assertFalse(TransportState.borderAdmission(true,true,0,1,false));
        assertTrue(TransportState.borderAdmission(true,true,0,1,true));
        assertTrue(TransportState.borderAdmission(true,false,0,1,false));
        assertFalse(TransportState.borderAdmission(true,false,-1,1,true));
    }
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
    @Test void incidentClosuresRetainFundedJourneyAndDoNotDuplicateRefunds(){
        var s=state(); UUID one=UUID.randomUUID(),two=UUID.randomUUID();
        var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a"),s.route("b")),0,"");
        s.advanceOffscreen(trip.id(),2);
        s.replaceIncidentClosures(one,Set.of("cell/0/0"));
        s.replaceIncidentClosures(two,Set.of("cell/0/0"));
        s.advanceOffscreen(trip.id(),3);
        assertEquals(Status.DISRUPTED,s.trip(trip.id()).status());
        assertEquals(7,s.trip(trip.id()).refundable());assertEquals(5,s.revenue(0));
        assertEquals(0,s.refund(ACTOR));
        long revision=s.changes();
        s.replaceIncidentClosures(one,Set.of("cell/0/0"));assertEquals(revision,s.changes());
        s.clearIncidentClosures(one);assertFalse(s.available(s.route("b")));
        s.closeRoad("cell/0/0",true);s.clearIncidentClosures(two);
        assertFalse(s.available(s.route("b")));
        assertTrue(s.cancel(ACTOR,trip.id(),3));assertFalse(s.cancel(ACTOR,trip.id(),3));
        assertEquals(12,s.refund(ACTOR)+s.revenue(0));
        assertTrue(s.canClaimRefund(ACTOR,7));assertTrue(s.claimRefund(ACTOR,7));
        assertFalse(s.canClaimRefund(ACTOR,7));assertFalse(s.claimRefund(ACTOR,7));
        s.closeRoad("cell/0/0",false);assertTrue(s.available(s.route("b")));
    }

    @Test void exhaustedRevisionCannotMutateClosuresTicketsOrFundedRefunds(){
        var s=state();UUID one=UUID.randomUUID();
        var other=new Actor(ActorKind.CIVILIAN,UUID.randomUUID());
        var cancelled=s.book(UUID.randomUUID(),other,Purpose.COMMUTE,List.of(s.route("a")),0,"");
        assertTrue(s.cancel(other,cancelled.id(),0));
        var active=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("b")),0,"");
        s.replaceIncidentClosures(one,Set.of("cell/0/0"));
        s.closeRoad("manual/closed",true);
        var closures=Set.copyOf(s.closedRoadEdges);var effective=s.closedRoadEdges();
        s.changes=Long.MAX_VALUE;
        s.closeRoad("manual/closed",true);s.closeRoad("manual/absent",false);
        s.replaceIncidentClosures(one,Set.of("cell/0/0"));s.clearIncidentClosures(UUID.randomUUID());
        assertThrows(IllegalStateException.class,()->s.closeRoad("manual/new",true));
        assertThrows(IllegalStateException.class,()->s.closeRoad("manual/closed",false));
        assertThrows(IllegalStateException.class,()->s.clearIncidentClosures(one));
        assertEquals(closures,s.closedRoadEdges);assertSame(effective,s.closedRoadEdges());
        assertFalse(s.cancel(ACTOR,active.id(),0));assertEquals(active,s.trip(active.id()));
        assertEquals(0,s.refund(ACTOR));assertEquals(5,s.refund(other));
        assertFalse(s.canClaimRefund(other,5));assertFalse(s.claimRefund(other,5));
        assertEquals(5,s.refund(other));assertEquals(Long.MAX_VALUE,s.changes());
        // Use a route not blocked by the incident to isolate revision admission.
        var open=new TransportState();open.register(route("a","home","work",5,2));
        open.changes=Long.MAX_VALUE;
        assertFalse(open.canBook(other,List.of(open.route("a")),0));
        assertThrows(IllegalStateException.class,()->open.book(UUID.randomUUID(),other,
                Purpose.COMMUTE,List.of(open.route("a")),0,""));
        assertTrue(open.trips().isEmpty());
    }
    @Test void exhaustedRevisionLeavesRouteOptionsAndNativeVehicleCustodyUntouched(){
        var s=state();var originalRoute=s.route("a");var originalOptions=s.options();
        var v=vehicle(UUID.randomUUID(),"huntersgates:delivery_van");s.registerVehicle(v);
        var cargo=new Vehicle(v.id(),v.owner(),v.model(),v.garage(),VehicleStatus.RECOVERING,v.entityId(),
                null,null,-1,v.purchasePrice(),v.locked(),v.keys(),5,90,"{cargo:original}");
        s.registerVehicle(cargo);
        var idle=new Vehicle(UUID.randomUUID(),new Actor(ActorKind.PUBLIC,UUID.randomUUID()),"huntersgates:city_bus",
                "garage",VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,"");
        s.registerVehicle(idle);
        var parked=vehicle(UUID.randomUUID(),"huntersgates:city_car");s.registerVehicle(parked);
        s.changes=Long.MAX_VALUE;
        s.register(originalRoute);s.configurePassportChecks(false);
        assertThrows(IllegalStateException.class,()->s.register(originalRoute.withStatus(ServiceStatus.CLOSED,"verified")));
        assertThrows(IllegalStateException.class,()->s.register(route("new","home","work",5,2)));
        assertThrows(IllegalStateException.class,()->s.configure(new Options(0,false,false,false,false,false,false)));
        assertThrows(IllegalStateException.class,()->s.configurePassportChecks(true));
        var stored=new Vehicle(cargo.id(),cargo.owner(),cargo.model(),cargo.garage(),VehicleStatus.STORED,cargo.entityId(),
                null,null,-1,cargo.purchasePrice(),cargo.locked(),cargo.keys(),5,90,cargo.nativeData());
        assertThrows(IllegalStateException.class,()->s.registerVehicle(stored));
        assertThrows(IllegalStateException.class,()->s.registerVehicle(vehicle(UUID.randomUUID(),"huntersgates:city_car")));
        assertThrows(IllegalStateException.class,()->s.captureVehicle(cargo.id(),"{cargo:changed}",6,70,VehicleStatus.STORED));
        assertFalse(s.setKeys(cargo.id(),cargo.owner(),false,Set.of(UUID.randomUUID())));
        assertFalse(s.transferVehicle(parked.id(),parked.owner(),ACTOR,"other"));
        s.removeIdlePublicVehicle(idle.id());
        assertSame(originalRoute,s.route("a"));assertNull(s.route("new"));
        assertSame(originalOptions,s.options());assertFalse(s.passportChecks());
        assertSame(cargo,s.vehicle(cargo.id()));assertSame(idle,s.vehicle(idle.id()));assertSame(parked,s.vehicle(parked.id()));
        assertEquals(3,s.vehicles().size());assertEquals(Long.MAX_VALUE,s.changes());
    }
    @Test void exactPaidBookingPreflightRejectsInvalidManifestAndIdentityWithoutChangingLedger(){
        var s=state();var legs=List.of(s.route("a"));UUID id=UUID.randomUUID();long revision=s.changes();
        assertTrue(s.canBook(id,ACTOR,Purpose.COMMUTE,legs,0,""));
        assertFalse(s.canBook(null,ACTOR,Purpose.COMMUTE,legs,0,""));
        assertFalse(s.canBook(id,ACTOR,null,legs,0,""));
        assertFalse(s.canBook(id,ACTOR,Purpose.FREIGHT,legs,0,null));
        assertFalse(s.canBook(id,ACTOR,Purpose.FREIGHT,legs,0,"x".repeat(513)));
        assertFalse(s.canBook(id,ACTOR,Purpose.EMERGENCY,legs,0,TransportState.STAFFED_DISPATCH+"bad"));
        assertFalse(s.canBook(id,ACTOR,Purpose.EMERGENCY,legs,0,TransportState.MEDICAL_DISPATCH));
        assertEquals(revision,s.changes());assertTrue(s.trips().isEmpty());assertEquals(0,s.revenue(0));
        var paid=s.book(id,ACTOR,Purpose.COMMUTE,legs,0,"");assertEquals(5,paid.refundable());
        var other=new Actor(ActorKind.CIVILIAN,UUID.randomUUID());
        assertFalse(s.canBook(id,other,Purpose.COMMUTE,legs,0,""));
        assertTrue(s.canBook(UUID.randomUUID(),other,Purpose.COMMUTE,legs,0,""));
        s.changes=Long.MAX_VALUE-1;
        assertTrue(s.hasRevisionRoom(1));assertFalse(s.hasRevisionRoom(2));assertFalse(s.hasRevisionRoom(-1));
        s.changes=Long.MAX_VALUE;
        assertFalse(s.canBook(UUID.randomUUID(),other,Purpose.COMMUTE,legs,0,""));
        assertSame(paid,s.trip(id));assertEquals(1,s.trips().size());
    }
    @Test void sharedArrivalRequiresRevisionHeadroomForEveryPassenger(){
        var s=state();var v=vehicle(UUID.randomUUID(),"mtr:light_rail_3r_rht");s.registerVehicle(v);
        var one=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");
        var other=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        var two=s.book(UUID.randomUUID(),other,Purpose.PERSONAL,List.of(s.route("a")),0,"");
        assertTrue(s.materialize(one.id(),v.id(),0));assertTrue(s.materialize(two.id(),v.id(),0));
        var before=s.vehicle(v.id());var passengers=s.passengers(v.id());
        s.changes=Long.MAX_VALUE-1;
        assertFalse(s.canArriveTogether(v.id(),2));assertEquals(passengers,s.passengers(v.id()));
        assertSame(before,s.vehicle(v.id()));assertEquals(0,s.revenue(0));assertEquals(Long.MAX_VALUE-1,s.changes());
        s.changes=Long.MAX_VALUE-2;
        assertTrue(s.canArriveTogether(v.id(),2));
        assertTrue(s.arrivePhysical(one.id(),v.id(),2));assertTrue(s.arrivePhysical(two.id(),v.id(),2));
        assertEquals(Long.MAX_VALUE,s.changes());assertEquals(10,s.revenue(0));assertTrue(s.passengers(v.id()).isEmpty());
        assertFalse(s.dematerialize(one.id(),v.id(),3));assertFalse(s.arrivePhysical(two.id(),v.id(),3));
        assertEquals(10,s.revenue(0));
    }
    @Test void scheduledWorkCannotSpendOnlyHalfItsRequiredRevisions(){
        var s=state();var trip=s.book(UUID.randomUUID(),ACTOR,Purpose.COMMUTE,List.of(s.route("a")),0,"");
        s.changes=Long.MAX_VALUE-1;
        assertTrue(s.work(1,1).isEmpty());assertEquals(-1,s.workCycle);assertEquals(0,s.cursor);
        assertEquals(Long.MAX_VALUE-1,s.changes());
        s.changes=Long.MAX_VALUE-2;
        assertEquals(List.of(trip.id()),s.work(1,1));assertEquals(1,s.workCycle);assertEquals(1,s.cursor);
        assertEquals(Long.MAX_VALUE,s.changes());assertTrue(s.work(2,1).isEmpty());
        s.advanceOffscreen(trip.id(),100);s.holdObserved(trip.id(),100);
        assertSame(trip,s.trip(trip.id()));assertEquals(0,s.revenue(0));assertEquals(1,s.workCycle);assertEquals(1,s.cursor);
        assertFalse(s.canReserveRefund(ACTOR,5));
    }

    @Test void publicPassengerIdentityNeverSubstitutesForServiceReadiness(){
        var s=state();var route=s.route("a");
        assertTrue(TransportState.hasPublicPassengerIdentity(route));
        assertTrue(TransportState.publicPassengerRoute(route));
        for(var status:List.of(ServiceStatus.PLANNED,ServiceStatus.PROVISIONED,
                ServiceStatus.INCOMPLETE,ServiceStatus.CLOSED,ServiceStatus.FAILED)){
            var unavailable=route.withStatus(status,"proof");
            assertTrue(TransportState.hasPublicPassengerIdentity(unavailable));
            assertFalse(TransportState.publicPassengerRoute(unavailable));
        }
        s.closeRoad("cell/0/0",true);
        assertTrue(TransportState.hasPublicPassengerIdentity(route));
        assertFalse(s.available(route));
        assertFalse(s.canBook(ACTOR,List.of(route),0));
        assertTrue(s.itinerary("home","station",0,100,Set.of(Mode.BUS),TransportState::publicPassengerRoute,1).isEmpty());
        for(String id:List.of("rescue/free","charter/12/private","owned/private","ownedwalk/private"))
            assertFalse(TransportState.hasPublicPassengerIdentity(new Route(id,"home","station",Mode.TAXI,0,
                    100,5,2,1,ServiceStatus.READY,"proof",List.of())));
        assertFalse(TransportState.hasPublicPassengerIdentity(new Route("freight/a","home","station",
                Mode.FREIGHT_ROAD,0,100,5,2,1,ServiceStatus.READY,"proof",List.of())));
        assertFalse(TransportState.hasPublicPassengerIdentity(null));
    }

    @Test void trustedFundedRefundRetentionUsesExistingBoundedClaimLedger(){
        var s=state();
        assertFalse(s.canRetainRefund(null,1));
        assertFalse(s.canRetainRefund(ACTOR,0));
        assertFalse(s.retainRefund(ACTOR,-1));
        assertFalse(s.retainRefund(ACTOR,TransportState.MAX_MONEY+1));
        long revision=s.changes();
        assertTrue(s.canRetainRefund(ACTOR,TransportState.MAX_MONEY));
        assertTrue(s.retainRefund(ACTOR,TransportState.MAX_MONEY));
        assertEquals(revision+1,s.changes());
        assertFalse(s.retainRefund(ACTOR,1));
        assertEquals(TransportState.MAX_MONEY,s.refund(ACTOR));
        assertFalse(s.claimRefund(ACTOR,1));
        assertTrue(s.claimRefund(ACTOR,TransportState.MAX_MONEY));
        assertFalse(s.claimRefund(ACTOR,TransportState.MAX_MONEY));
        assertEquals(0,s.refund(ACTOR));assertEquals(0,s.revenue(0));assertTrue(s.trips().isEmpty());
        s.changes=Long.MAX_VALUE-2;
        assertTrue(s.retainRefund(ACTOR,7));
        assertFalse(s.retainRefund(ACTOR,1));
        assertEquals(7,s.refund(ACTOR));assertTrue(s.canClaimRefund(ACTOR,7));
        assertTrue(s.claimRefund(ACTOR,7));assertEquals(Long.MAX_VALUE,s.changes());
        assertFalse(s.canRetainRefund(ACTOR,1));assertFalse(s.canClaimRefund(ACTOR,7));
    }

    @Test void registeredPassengerPlannerExcludesPrivateSubsidiesAndHonorsExactTransferBounds(){
        var s=new TransportState();
        var first=new Route("road/public-a","home","station",Mode.TAXI,0,120,5,15,1,ServiceStatus.READY,"proof",List.of());
        var second=new Route("mtr/public-b","station","work",Mode.METRO,0,200,7,10,1,ServiceStatus.READY,"proof",List.of());
        s.register(first);s.register(second);
        for(String id:List.of("rescue/free","charter/12/private","owned/private","ownedwalk/private"))
            s.register(new Route(id,"home","work",Mode.TAXI,0,100,0,1,1,ServiceStatus.READY,"private",List.of()));
        s.register(new Route("road/unbuilt","home","work",Mode.TAXI,0,100,1,1,1,ServiceStatus.PROVISIONED,"planned",List.of()));
        var modes=Set.of(Mode.TAXI,Mode.METRO);
        assertEquals(List.of(first,second),s.itinerary("home","work",0,12,modes,TransportState::publicPassengerRoute,3));
        assertTrue(s.itinerary("home","work",0,11,modes,TransportState::publicPassengerRoute,3).isEmpty());
        assertTrue(s.itinerary("home","work",0,12,modes,TransportState::publicPassengerRoute,1).isEmpty());
        var player=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        var ticket=s.book(UUID.randomUUID(),player,Purpose.PERSONAL,List.of(first,second),0,"");
        s.advanceOffscreen(ticket.id(),1000);assertEquals(Status.WAITING,s.trip(ticket.id()).status());
        UUID vehicle=UUID.randomUUID();
        s.registerVehicle(new Vehicle(vehicle,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi","home",
                VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        assertTrue(s.materialize(ticket.id(),vehicle,0));assertTrue(s.arrivePhysical(ticket.id(),vehicle,15));
        assertEquals(Status.TRANSFER,s.trip(ticket.id()).status());assertEquals(second.id(),s.trip(ticket.id()).currentRoute());
        assertEquals(7,s.trip(ticket.id()).refundable());assertEquals(5,s.revenue(0));
        assertTrue(s.cancel(player,ticket.id(),15));assertEquals(7,s.refund(player));
    }
    @Test void explicitTransferLimitRetainsSlowerPathWithEnoughRemainingLegs(){
        var s=new TransportState();
        s.register(new Route("road/a","home","short-hop",Mode.TAXI,0,8,1,1,1,ServiceStatus.READY,"proof",List.of()));
        s.register(new Route("road/b","short-hop","hub",Mode.TAXI,0,8,1,1,1,ServiceStatus.READY,"proof",List.of()));
        var direct=new Route("road/c","home","hub",Mode.TAXI,0,80,3,10,1,ServiceStatus.READY,"proof",List.of());
        var connection=new Route("road/d","hub","work",Mode.BUS,0,80,1,10,1,ServiceStatus.READY,"proof",List.of());
        s.register(direct);s.register(connection);
        assertEquals(List.of(direct,connection),s.itinerary("home","work",0,10,Set.of(Mode.TAXI,Mode.BUS),TransportState::publicPassengerRoute,2),
                "A fast two-leg arrival at the hub cannot prune the only itinerary with one remaining leg");
    }
    @Test void generatedNativePublicServicesKeepTheirStatusThroughPlanningAndClosures(){
        for(var mode:List.of(Mode.METRO,Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,
                Mode.INTERNATIONAL_RAIL,Mode.FERRY,Mode.FLIGHT)){
            var s=new TransportState();String link="mtr/native-"+mode.name().toLowerCase(Locale.ROOT);
            var outbound=new Route(link+"/0","origin","destination",mode,0,1500,25,45,1,
                    ServiceStatus.PROVISIONED,"native-plan",List.of(link));
            var returning=new Route(link+"/1","destination","origin",mode,0,1500,25,45,1,
                    ServiceStatus.PROVISIONED,"native-plan",List.of(link));
            s.register(outbound);s.register(returning);
            assertTrue(TransportState.publicPassengerRoute(outbound));
            assertEquals(List.of(outbound),s.itinerary("origin","destination",0,25,Set.of(mode),TransportState::publicPassengerRoute,1));
            assertEquals(List.of(returning),s.itinerary("destination","origin",0,25,Set.of(mode),TransportState::publicPassengerRoute,1));
            assertSame(outbound,s.route(outbound.id()));
            assertEquals(ServiceStatus.PROVISIONED,s.route(outbound.id()).status(),"Classification must not promote or replace native service state");
            s.closeRoad(link,true);
            assertTrue(s.itinerary("origin","destination",0,25,Set.of(mode),TransportState::publicPassengerRoute,1).isEmpty(),
                    "An existing corridor closure still blocks a provisioned native public service");
            s.closeRoad(link,false);
            assertEquals(List.of(outbound),s.itinerary("origin","destination",0,25,Set.of(mode),TransportState::publicPassengerRoute,1));
        }
    }
    @Test void provisionedRoadsAndUnrelatedNativeRecordsRemainOutsidePublicPlanning(){
        var nativeModes=Set.of(Mode.METRO,Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,
                Mode.INTERNATIONAL_RAIL,Mode.FERRY,Mode.FLIGHT);
        for(var mode:Mode.values())if(!nativeModes.contains(mode))
            assertFalse(TransportState.publicPassengerRoute(new Route("mtr/link/0","origin","destination",mode,0,
                    1500,25,45,1,ServiceStatus.PROVISIONED,"native-plan",List.of("mtr/link"))));
        for(var status:ServiceStatus.values())if(status!=ServiceStatus.READY&&status!=ServiceStatus.PROVISIONED)
            assertFalse(TransportState.publicPassengerRoute(new Route("mtr/link/0","origin","destination",Mode.FLIGHT,0,
                    1500,25,45,1,status,"native-plan",List.of("mtr/link"))));
        for(String id:List.of("mtr/link","mtr/link/2","mtr/other/0","road/link/0","rescue/mtr/link/0",
                "charter/12/mtr/link/0","owned/mtr/link/0","ownedwalk/mtr/link/0"))
            assertFalse(TransportState.publicPassengerRoute(new Route(id,"origin","destination",Mode.FLIGHT,0,
                    1500,25,45,1,ServiceStatus.PROVISIONED,"native-plan",List.of("mtr/link"))));
        for(var edges:List.of(List.<String>of(),List.of("road/link"),List.of("mtr/other"),List.of("mtr/link","mtr/other")))
            assertFalse(TransportState.publicPassengerRoute(new Route("mtr/link/0","origin","destination",Mode.FLIGHT,0,
                    1500,25,45,1,ServiceStatus.PROVISIONED,"native-plan",edges)));
        assertFalse(TransportState.publicPassengerRoute(null));
    }
    @Test void exclusiveAndSubsidizedNativeFlightsNeverBecomePublicStock(){
        for(var status:List.of(ServiceStatus.READY,ServiceStatus.PROVISIONED))
            for(String id:List.of("rescue/free","charter/12/private","owned/private","ownedwalk/private"))
                assertFalse(TransportState.publicPassengerRoute(new Route(id,"origin","destination",Mode.FLIGHT,0,
                        1500,25,45,1,status,"native-plan",List.of("mtr/link"))));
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
    @Test void patientAmbulanceTicketCannotCompleteAbstractlyOrRefundTwice(){
        var s=new TransportState();
        var road=new Route("road/medical-test","public-departure","hospital",Mode.TAXI,0,256,3,32,1,
                ServiceStatus.READY,"verified",List.of("cell/0/0"));
        s.register(road);
        var patient=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        var t=s.book(UUID.randomUUID(),patient,Purpose.EMERGENCY,List.of(road),0,"");
        s.advanceOffscreen(t.id(),10000);
        assertEquals(Status.WAITING,s.trip(t.id()).status());
        assertEquals(0,s.revenue(0));
        assertFalse(s.canBook(patient,List.of(road),1));
        assertFalse(s.cancel(ACTOR,t.id(),10000));
        assertTrue(s.cancel(patient,t.id(),10000));
        assertEquals(3,s.refund(patient));
        assertTrue(s.claimRefund(patient,3));
        assertFalse(s.claimRefund(patient,3));
    }
    @Test void medicalDispatchHasTwoPhysicalLegsAndOnlyCompletedFareIsEarned(){
        var s=new TransportState();
        var out=new Route("road/medical-out","hospital","pickup",Mode.TAXI,0,128,2,16,1,ServiceStatus.READY,"out-proof",List.of("cell/0/0"));
        var back=new Route("road/medical-back","pickup","hospital",Mode.TAXI,0,128,2,16,1,ServiceStatus.READY,"back-proof",List.of("cell/0/0"));
        s.register(out);s.register(back);
        var patient=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        assertTrue(TransportState.medicalItinerary(List.of(out,back)));
        assertFalse(TransportState.medicalItinerary(List.of(out,out)));
        assertThrows(IllegalArgumentException.class,()->s.book(UUID.randomUUID(),patient,Purpose.EMERGENCY,List.of(out),0,TransportState.MEDICAL_DISPATCH));
        var trip=s.book(UUID.randomUUID(),patient,Purpose.EMERGENCY,List.of(out,back),0,TransportState.MEDICAL_DISPATCH);
        assertTrue(trip.dispatching());
        s.advanceOffscreen(trip.id(),1000);assertEquals(Status.WAITING,s.trip(trip.id()).status());
        UUID vehicleId=UUID.randomUUID();
        s.registerVehicle(new Vehicle(vehicleId,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:ambulance","hospital",
                VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        assertTrue(s.materialize(trip.id(),vehicleId,0));
        assertFalse(s.cancel(patient,trip.id(),1));
        assertTrue(s.arrivePhysical(trip.id(),vehicleId,16));
        var pickup=s.trip(trip.id());
        assertTrue(pickup.medicalDispatch());assertFalse(pickup.dispatching());
        assertEquals(Status.TRANSFER,pickup.status());assertEquals(2,pickup.refundable());assertEquals(2,s.revenue(0));
        s.advanceOffscreen(trip.id(),1000);assertEquals(Status.TRANSFER,s.trip(trip.id()).status());
        assertTrue(s.cancel(patient,trip.id(),17));assertEquals(2,s.refund(patient));assertEquals(2,s.revenue(0));
        assertFalse(s.cancel(patient,trip.id(),18));
    }
    @Test void privateRoadsidePickupNeverAppearsInOrdinaryItineraries(){
        var s=new TransportState();
        var pickup=new MedicalPickup(896,0);
        assertEquals(pickup,MedicalPickup.parse(pickup.id()));
        assertNull(MedicalPickup.parse("medical-pickup/0896/0"));
        assertNull(MedicalPickup.parse("medical-pickup/30000000/0"));
        assertNull(MedicalPickup.parse("medical-pickup/1/2/3"));
        var out=new Route(MedicalPickup.ROUTE+UUID.randomUUID(),"hospital",pickup.id(),Mode.TAXI,0,128,2,16,1,
                ServiceStatus.READY,"out-proof",List.of());
        var back=new Route(MedicalPickup.ROUTE+UUID.randomUUID(),pickup.id(),"hospital",Mode.TAXI,0,128,2,16,1,
                ServiceStatus.READY,"back-proof",List.of());
        s.register(out);s.register(back);
        assertTrue(s.itinerary("hospital",pickup.id(),0,100,Set.of(Mode.TAXI)).isEmpty());
        var patient=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        assertThrows(IllegalArgumentException.class,()->s.book(UUID.randomUUID(),patient,Purpose.PERSONAL,List.of(out),0,""));
        var ticket=s.book(UUID.randomUUID(),patient,Purpose.EMERGENCY,List.of(out,back),0,TransportState.MEDICAL_DISPATCH);
        assertEquals(ticket,s.trip(ticket.id()));
        assertTrue(s.trip(ticket.id()).dispatching());
        assertThrows(IllegalArgumentException.class,()->new Route("road/ordinary","hospital",pickup.id(),Mode.TAXI,0,128,2,16,1,
                ServiceStatus.READY,"proof",List.of()));
    }
    @Test void staffedDispatchReservesExactlyOneClinicianAndKeepsLegacyTicketsReadable(){
        var s=new TransportState();
        var out=new Route("road/crew-out","hospital","pickup",Mode.TAXI,0,128,2,16,1,ServiceStatus.READY,"out-proof",List.of());
        var back=new Route("road/crew-back","pickup","hospital",Mode.TAXI,0,128,2,16,1,ServiceStatus.READY,"back-proof",List.of());
        s.register(out);s.register(back);
        UUID clinician=UUID.randomUUID();
        var one=new Actor(ActorKind.PLAYER,UUID.randomUUID());var two=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        var manifest=TransportState.medicalCrewManifest(clinician);
        var ticket=s.book(UUID.randomUUID(),one,Purpose.EMERGENCY,List.of(out,back),0,manifest);
        assertTrue(ticket.medicalDispatch());assertTrue(ticket.dispatching());assertEquals(clinician,ticket.clinician());
        assertEquals(ticket,s.activeMedicalCrew(clinician));
        assertThrows(IllegalArgumentException.class,()->s.book(UUID.randomUUID(),two,Purpose.EMERGENCY,List.of(out,back),0,manifest));
        assertThrows(IllegalArgumentException.class,()->s.book(UUID.randomUUID(),two,Purpose.EMERGENCY,List.of(out,back),0,"medical_dispatch_v2/invalid"));
        assertEquals(ticket,s.activeMedicalCrew(clinician));
        assertTrue(s.cancel(one,ticket.id(),0));assertNull(s.activeMedicalCrew(clinician));
        var next=s.book(UUID.randomUUID(),two,Purpose.EMERGENCY,List.of(out,back),1,manifest);
        assertEquals(clinician,next.clinician());
        var legacy=s.book(UUID.randomUUID(),one,Purpose.EMERGENCY,List.of(out,back),1,TransportState.MEDICAL_DISPATCH);
        assertTrue(legacy.medicalDispatch());assertNull(legacy.clinician());
    }
    @Test void medicalDispatchCanCompleteBothLegsWithTheSameNativeRegistration(){
        var s=new TransportState();
        var out=new Route("road/out","hospital","pickup",Mode.TAXI,0,128,2,16,1,ServiceStatus.READY,"out-proof",List.of());
        var back=new Route("road/back","pickup","hospital",Mode.TAXI,0,128,2,16,1,ServiceStatus.READY,"back-proof",List.of());
        s.register(out);s.register(back);
        var patient=new Actor(ActorKind.PLAYER,UUID.randomUUID());
        var trip=s.book(UUID.randomUUID(),patient,Purpose.EMERGENCY,List.of(out,back),0,TransportState.MEDICAL_DISPATCH);
        UUID registration=UUID.randomUUID(),entity=UUID.randomUUID();
        var publicOwner=new Actor(ActorKind.PUBLIC,new UUID(0,1));
        s.registerVehicle(new Vehicle(registration,publicOwner,"huntersgates:ambulance","hospital",VehicleStatus.STORED,
                entity,null,null,-1,0,true,Set.of(),0,100,""));
        assertTrue(s.materialize(trip.id(),registration,0));
        assertTrue(s.arrivePhysical(trip.id(),registration,16));
        s.registerVehicle(new Vehicle(registration,publicOwner,"huntersgates:ambulance","pickup",VehicleStatus.STORED,
                entity,null,null,-1,0,true,Set.of(),128,100,"{original:1}"));
        var reopened=s;
        assertEquals(Status.TRANSFER,reopened.trip(trip.id()).status());
        assertEquals(entity,reopened.vehicle(registration).entityId());
        assertEquals("{original:1}",reopened.vehicle(registration).nativeData());
        assertTrue(reopened.materialize(trip.id(),registration,16));
        assertTrue(reopened.arrivePhysical(trip.id(),registration,32));
        assertEquals(Status.ARRIVED,reopened.trip(trip.id()).status());
        assertEquals(4,reopened.revenue(0));assertEquals(0,reopened.refund(patient));
        assertEquals(entity,reopened.vehicle(registration).entityId());
        assertFalse(reopened.arrivePhysical(trip.id(),registration,33));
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
