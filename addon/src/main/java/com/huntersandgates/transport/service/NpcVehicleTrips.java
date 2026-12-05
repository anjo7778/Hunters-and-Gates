package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Owned road journeys reuse one ticket and one registration; there is no second fleet owner. */
public final class NpcVehicleTrips {
    private NpcVehicleTrips(){}
    public static Vehicle availableOwnedVehicle(MinecraftServer server,Actor actor,String origin){
        var state=TransportService.state(server);var from=InfrastructureServer.facility(server.overworld(),origin).orElse(null);
        if(state==null||from==null||actor.kind()!=ActorKind.CIVILIAN&&actor.kind()!=ActorKind.HUNTER)return null;
        return state.vehicles().stream().filter(v->v.status()==VehicleStatus.STORED&&v.trip()==null&&v.renter()==null&&v.condition()>0
                        &&RoadVehicleBackends.forModel(v.model())!=null&&RoadVehicleCatalog.display(v.model())!=null
                        &&(!RegionalRoadVehicles.nativeModel(v)||RegionalRoadVehicles.ready(v))
                        &&VehicleOwnershipService.ownedByActor(server,actor,v))
                .filter(v->{var garage=InfrastructureServer.facility(server.overworld(),v.garage()).orElse(null);
                    return garage!=null&&garage.entrance().distSqr(from.entrance())<=1024*1024;})
                .min(Comparator.comparingDouble((Vehicle v)->InfrastructureServer.facility(server.overworld(),v.garage()).orElseThrow().entrance().distSqr(from.entrance()))
                        .thenComparing(Vehicle::id)).orElse(null);
    }
    /** Null means no suitable private car; the ordinary funded public itinerary remains available. */
    public static TransportService.TripResult tryRequest(MinecraftServer server,Actor actor,String origin,String destination,Purpose purpose,long budget){
        if(purpose==Purpose.FREIGHT||purpose==Purpose.EMERGENCY||!RoadVehicleBackends.available())return null;
        var state=TransportService.state(server);var vehicle=availableOwnedVehicle(server,actor,origin);
        var from=InfrastructureServer.facility(server.overworld(),origin).orElse(null);var to=InfrastructureServer.facility(server.overworld(),destination).orElse(null);
        if(state==null||vehicle==null||from==null||to==null||from.entrance().distSqr(to.entrance())<64*64)return null;
        if(!state.options().internationalTravel()&&from.countryId()!=to.countryId())return null;
        List<Route> itinerary=new ArrayList<>();
        var road=TransportService.quote(server,vehicle.garage(),destination,TransportState.MAX_MONEY,Set.of(Mode.TAXI));
        if(!road.available()||road.legs().size()!=1)return null;
        Route surveyed=road.legs().getFirst();
        if(RegionalRoadVehicles.nativeModel(vehicle)&&!RegionalRoadVehicles.routeReady(server.overworld(),vehicle,surveyed,
                TransportService.roadPath(server.overworld(),surveyed)))return null;
        if(!origin.equals(vehicle.garage())){
            var approach=TransportService.quote(server,origin,vehicle.garage(),0,Set.of(Mode.WALK));
            if(approach.available()&&approach.legs().size()<=2)itinerary.addAll(approach.legs());
            else{
                var walking=TransportService.quote(server,origin,vehicle.garage(),TransportState.MAX_MONEY,Set.of(Mode.TAXI));
                if(!walking.available()||walking.legs().size()!=1)return null;
                Route path=walking.legs().getFirst();if(path.distance()>1024||path.distance()>Math.max(192,surveyed.distance()/2))return null;
                String walkId="ownedwalk/"+vehicle.id()+"/"+UUID.nameUUIDFromBytes((path.origin()+">"+path.destination()+":"+path.verification()).getBytes(StandardCharsets.UTF_8));
                if(state.routes().size()>=TransportState.MAX_ROUTES&&state.route(walkId)==null)return null;
                Route walk=new Route(walkId,path.origin(),path.destination(),Mode.WALK,path.country(),path.distance(),0,Math.max(1,Math.ceilDiv(path.distance(),4)),1,path.status(),path.verification(),path.roadEdges());
                state.register(walk);itinerary.add(walk);
            }
        }
        String id="owned/"+vehicle.id()+"/"+UUID.nameUUIDFromBytes((surveyed.origin()+">"+surveyed.destination()+":"+surveyed.verification()).getBytes(StandardCharsets.UTF_8));
        Route car=new Route(id,surveyed.origin(),surveyed.destination(),Mode.CAR,surveyed.country(),surveyed.distance(),0,
                surveyed.duration(),1,surveyed.status(),surveyed.verification(),surveyed.roadEdges());
        if(state.routes().size()>=TransportState.MAX_ROUTES&&state.route(id)==null)return null;
        state.register(car);itinerary.add(car);long now=TransportService.clock(server);
        if(!state.canBook(actor,itinerary,now))return null;
        UUID trip=UUID.randomUUID();state.book(trip,actor,purpose,itinerary,now,"");
        if(!state.reserveOwnedVehicle(actor,trip,vehicle.id()))throw new IllegalStateException("Preflighted owned car reservation changed on the server thread");
        SocietyServices.changed(server);return new TransportService.TripResult(true,"Owned vehicle reserved; walk to its actual parking address, then drive the surveyed route.",trip);
    }
    public static Vehicle reservedVehicle(TransportState state,Trip trip){return state==null?null:state.reservedOwnedVehicle(trip);}
    public static boolean isReserved(TransportState state,Trip trip,Vehicle vehicle){return state!=null&&state.validOwnedReservation(trip,vehicle);}
}
