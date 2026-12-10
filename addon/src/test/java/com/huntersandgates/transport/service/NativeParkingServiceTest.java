package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.NativeParkingEndpoint;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Saved owner/value controls. Actual native admission and motion are proved
 * separately against original CityWorld blocks in the process fixture. */
class NativeParkingServiceTest {
    private static final CityProviderBinding BINDING=new CityProviderBinding("huntersgates:cityworld","test-pinned",9,"minecraft:overworld","c".repeat(64));
    private static NativeParkingEndpoint endpoint(int chunkZ){
        int z=chunkZ*16+8;var connector=new ArrayList<NativeParkingEndpoint.Column>();
        for(int x=0;x>=-8;x--)connector.add(new NativeParkingEndpoint.Column(x,z,1120,"b".repeat(64)));
        var berth=new ArrayList<NativeParkingEndpoint.Column>();
        for(int dz=z-3;dz<=z+3;dz++)for(int x=-11;x<=-5;x++)berth.add(new NativeParkingEndpoint.Column(x,dz,1120,"b".repeat(64)));
        return new NativeParkingEndpoint(NativeRoadNavigation.providerFingerprint(BINDING),"native/lot/0/"+chunkZ,"native/district/0/0",0,chunkZ,69,new SiteKey(0,0),connector,berth);
    }
    private static InfrastructurePlan plan(String geography){return InfrastructurePlan.nativeParking(9,geography,BINDING,List.of(endpoint(0),endpoint(3)));}
    private static RoadVehicleRoute.Path path(){
        return RoadVehicleRoute.observed(NativeRoadNavigation.providerFingerprint(BINDING),NativeStreetCorridor.inspect(
                List.of(new NativeStreetStrip.Point(-8,8),new NativeStreetStrip.Point(-8,56)),3,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120)),3).orElseThrow();
    }
    private static Route route(InfrastructurePlan plan,Mode mode){return TransportService.nativeRoute(plan,
            plan.facility(endpoint(0).facilityId()).orElseThrow(),plan.facility(endpoint(3).facilityId()).orElseThrow(),mode,path());}

    @Test void nativeServiceIdentityBindsFrozenManifestModeAndExactOriginalRouteReferences(){
        var plan=plan("a".repeat(64));var taxi=route(plan,Mode.TAXI);var freight=route(plan,Mode.FREIGHT_ROAD);
        assertTrue(TransportService.nativeRoadService(taxi));assertTrue(TransportService.nativeRoadService(freight));
        assertNotEquals(taxi.id(),freight.id());assertEquals(48,taxi.distance());assertEquals(6,taxi.duration());assertEquals(1,taxi.fare());
        assertEquals(path().references(),taxi.roadEdges());assertEquals(path().fingerprint(),taxi.verification());
        assertEquals(taxi,route(plan("a".repeat(64)),Mode.TAXI));
        assertNotEquals(taxi.id(),route(plan("d".repeat(64)),Mode.TAXI).id());
        for(var unsupported:List.of(Mode.CAR,Mode.BUS,Mode.WALK,Mode.REGIONAL_RAIL,Mode.FREIGHT_RAIL,Mode.FERRY,Mode.FLIGHT))
            assertThrows(IllegalArgumentException.class,()->route(plan,unsupported));
    }

    @Test void originalSavedFreightLedgerKeepsExactRouteEscrowAndMaterializedBodyDuringObservedHold(){
        var state=new TransportState();var route=route(plan("a".repeat(64)),Mode.FREIGHT_ROAD);state.register(route);
        var actor=new Actor(ActorKind.PLAYER,UUID.randomUUID());var parcel=UUID.randomUUID();
        var trip=state.book(UUID.randomUUID(),actor,Purpose.FREIGHT,List.of(route),0,parcel.toString());
        UUID vehicle=UUID.randomUUID(),entity=UUID.randomUUID();
        state.registerVehicle(new Vehicle(vehicle,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:delivery_van",route.origin(),
                VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),0,100,""));
        assertTrue(state.materialize(trip.id(),vehicle,0));
        var reopened=TransportCodec.decode(TransportCodec.encode(state));
        var before=reopened.trip(trip.id());reopened.holdObserved(trip.id(),100_000);reopened.advanceOffscreen(trip.id(),100_000);
        assertEquals(before,reopened.trip(trip.id()));assertEquals(trip.paid(),reopened.trip(trip.id()).refundable());assertEquals(0,reopened.revenue(0));
        assertEquals(entity,reopened.vehicle(vehicle).entityId());assertEquals(route,reopened.route(route.id()));
        assertTrue(reopened.arrivePhysical(trip.id(),vehicle,100_000));
        assertEquals(Status.ARRIVED,reopened.trip(trip.id()).status());assertEquals(0,reopened.trip(trip.id()).refundable());
        assertEquals(route.fare(),reopened.revenue(0));assertFalse(reopened.arrivePhysical(trip.id(),vehicle,100_001));
    }

    @Test void boundedQuoteEvictionRetainsEverySavedTicketRouteAndEveryOtherOwner(){
        var state=new TransportState();var original=route(plan("a".repeat(64)),Mode.TAXI);state.register(original);
        var actor=new Actor(ActorKind.PLAYER,UUID.randomUUID());var ticket=state.book(UUID.randomUUID(),actor,Purpose.PERSONAL,List.of(original),0,"");
        for(int i=0;i<TransportState.MAX_ROUTES-1;i++){
            String id=(i<40?"native-service/unused-":"native-network/preserved-")+i;
            state.register(new Route(id,original.origin(),original.destination(),Mode.TAXI,0,48,1,6,1,ServiceStatus.READY,original.verification(),original.roadEdges()));
        }
        long revision=state.changes();state.trimUnusedRoadServices();
        assertEquals(TransportState.MAX_ROUTES-32,state.routes().size());assertEquals(revision+1,state.changes());
        assertEquals(original,state.route(original.id()));assertEquals(ticket,state.trip(ticket.id()));
        assertEquals(TransportState.MAX_ROUTES-41,state.routes().stream().filter(r->r.id().startsWith("native-network/")).count());
        assertEquals(8,state.routes().stream().filter(r->r.id().startsWith("native-service/unused-")).count());
    }
}
