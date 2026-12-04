package com.huntersandgates.test.client;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.service.MtrNativeAdapter;
import com.huntersandgates.transport.service.PrivateAirService;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.*;
import org.mtr.core.generated.data.VehicleSchema;
import org.mtr.core.simulation.Simulator;
import org.mtr.libraries.it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList;
import org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongSet;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet;

/** Server-thread diagnostic only. Reads existing AIRPLANE state; never advances
 * simulation, computes a wait deadline, admits a rider, repairs state or queries chunks. */
final class NativeFlightObservation {
    private static final int MAX_NATIVE_ENTRIES=4096,MAX_DEPOTS=32,MAX_SIDINGS=64;
    private static final int MAX_ROUTES=128,MAX_PLATFORMS=512,MAX_DEPARTURES=4096,MAX_VEHICLES=128,MAX_VIEW_IDS=256;
    private static final class NativeFields {
        static final Field DEPARTURES,CLIENT_EXISTING,CLIENT_KEEP,CLIENT_UPDATES;
        static final Method CIRCUIT,REPEAT,DEPOT_REPEAT;
        static final Map<String,Field> VEHICLE_FIELDS;
        static final Field CACHED_PATH_RAIL;
        static {
            try {
                DEPARTURES=Siding.class.getDeclaredField("departures");DEPARTURES.setAccessible(true);
                CIRCUIT=Siding.class.getDeclaredMethod("getJourneyTime");CIRCUIT.setAccessible(true);
                REPEAT=Siding.class.getDeclaredMethod("getRepeatInterval",long.class);REPEAT.setAccessible(true);
                DEPOT_REPEAT=Depot.class.getDeclaredMethod("getRepeatDepartures");DEPOT_REPEAT.setAccessible(true);
                CLIENT_EXISTING=Client.class.getDeclaredField("existingVehicleIds");CLIENT_EXISTING.setAccessible(true);
                CLIENT_KEEP=Client.class.getDeclaredField("keepVehicleIds");CLIENT_KEEP.setAccessible(true);
                CLIENT_UPDATES=Client.class.getDeclaredField("vehicleUpdates");CLIENT_UPDATES.setAccessible(true);
                var fields=new LinkedHashMap<String,Field>();
                for(String name:List.of("railProgress","speed","nextStoppingIndexAto","nextStoppingIndexManual","elapsedDwellTime","departureIndex","sidingDepartureTime")){
                    var field=VehicleSchema.class.getDeclaredField(name);field.setAccessible(true);fields.put(name,field);
                }
                for(String name:List.of("lastMovementMillis","stoppingCooldown","doorCooldown","deviation")){
                    var field=Vehicle.class.getDeclaredField(name);field.setAccessible(true);fields.put(name,field);
                }
                VEHICLE_FIELDS=Map.copyOf(fields);
                CACHED_PATH_RAIL=PathData.class.getDeclaredField("rail");CACHED_PATH_RAIL.setAccessible(true);
            }catch(ReflectiveOperationException failure){throw new ExceptionInInitializerError(failure);}
        }
    }
    record Binding(UUID player,UUID ticket,String dimension,String origin,String destination,String displayedRoute,
                   int leg,long originPlatform,long destinationPlatform,long nativeRoute,long charterAircraft) {
        Map<String,Object> facts(){
            var result=new LinkedHashMap<String,Object>();
            result.put("player",player.toString());result.put("ticket",ticket.toString());result.put("dimension",dimension);
            result.put("origin",origin);result.put("destination",destination);result.put("displayed_route",displayedRoute);result.put("leg",leg);
            result.put("origin_platform",Long.toString(originPlatform));result.put("destination_platform",Long.toString(destinationPlatform));
            result.put("native_route",Long.toString(nativeRoute));result.put("charter_aircraft",Long.toString(charterAircraft));
            return Map.copyOf(result);
        }
    }

    static Map<String,Object> read(MinecraftServer server,Binding binding){
        var facts=new LinkedHashMap<String,Object>();facts.put("binding",binding.facts());
        facts.put("recorded_at",java.time.Instant.now().toString());
        try {
            require(server.isSameThread(),"Flight observation requires the original server thread");
            ServerPlayer player=server.getPlayerList().getPlayer(binding.player());
            require(player!=null,"Flight observer's original player is absent from the native server");
            var level=player.serverLevel();facts.put("server_tick",level.getGameTime());
            facts.put("server_player",player.getUUID().toString());facts.put("server_dimension",level.dimension().location().toString());
            facts.put("server_position",List.of(player.getX(),player.getY(),player.getZ()));facts.put("player_alive",player.isAlive());
            require(level.dimension().location().toString().equals(binding.dimension()),"Flight observer's original dimension changed");
            // Inspect only already-cached native SavedData and its existing
            // extension. Neither SavedData.get() nor SocietyServices.state()
            // is safe here: both may initialize missing authoritative state.
            var cached=((WorkshopDataStorageAccessor)(Object)server.overworld().getDataStorage()).huntersgates$cachedData();
            require(cached.size()<=MAX_NATIVE_ENTRIES,"Native SavedData cache scan exceeds the diagnostic bound");
            var matches=cached.entrySet().stream().filter(e->e.getValue() instanceof HunterSocietySavedData).limit(2).toList();
            require(matches.size()==1,"Flight observer requires one already-cached native society save");
            var carrier=(SocietyServicesCarrier)(Object)matches.getFirst().getValue();
            facts.put("native_society_cache_key",matches.getFirst().getKey());
            boolean quarantined=carrier.hg$getQuarantinedServices()!=null;var services=carrier.hg$getServices();
            facts.put("native_services_present",services!=null);facts.put("native_services_quarantined",quarantined);
            var state=services==null||quarantined?null:services.transport();var trip=state==null?null:state.trip(binding.ticket());
            facts.put("ticket_present",trip!=null);facts.put("transport_cycle",TransportService.clock(server));
            if(trip!=null){
                var route=state.route(trip.currentRoute());
                var ticket=new LinkedHashMap<String,Object>();ticket.put("ticket",trip.id().toString());
                ticket.put("actor_kind",trip.actor().kind().name());ticket.put("actor",trip.actor().id().toString());
                ticket.put("origin",trip.origin());ticket.put("destination",trip.destination());ticket.put("status",trip.status().name());
                ticket.put("leg",trip.leg());ticket.put("current_route",trip.currentRoute());ticket.put("routes",trip.routes());
                ticket.put("departure_cycle",trip.departureCycle());ticket.put("paid",trip.paid());ticket.put("materialized",trip.materialized());
                ticket.put("vehicle",trip.vehicle()==null?"":trip.vehicle().toString());
                ticket.put("route_present",route!=null);
                boolean routeMatches=false;
                if(route!=null){
                    ticket.put("route_mode",route.mode().name());ticket.put("route_origin",route.origin());ticket.put("route_destination",route.destination());
                    ticket.put("charter_aircraft",Long.toString(PrivateAirService.charteredAircraft(route)));
                    routeMatches=route.mode()==TransportState.Mode.FLIGHT&&route.origin().equals(binding.origin())&&route.destination().equals(binding.destination())
                            &&route.roadEdges().stream().filter(id->id.startsWith("mtr/")).anyMatch(id->MtrNativeAdapter.stableId("route/"+id)==binding.nativeRoute())
                            &&(binding.charterAircraft()==0?route.id().equals(binding.displayedRoute()):PrivateAirService.charteredAircraft(route)==binding.charterAircraft());
                }
                facts.put("ticket",Map.copyOf(ticket));
                facts.put("ticket_binding_matches",trip.actor().kind()==TransportState.ActorKind.PLAYER&&trip.actor().id().equals(binding.player())
                        &&trip.leg()==binding.leg()&&trip.origin().equals(binding.origin())&&trip.destination().equals(binding.destination())&&routeMatches);
            }else facts.put("ticket_binding_matches",false);

            var plan=RailInfrastructureServer.planFor(level).orElse(null);var simulator=MtrNativeAdapter.simulator(level).orElse(null);
            facts.put("native_plan_present",plan!=null);facts.put("native_simulator_present",simulator!=null);
            if(simulator==null)return Map.copyOf(facts);
            facts.put("native_millis",simulator.getCurrentMillis());facts.put("game_millis_per_day",simulator.getGameMillisPerDay());
            require(simulator.depotIdMap.size()<=MAX_NATIVE_ENTRIES&&simulator.sidingIdMap.size()<=MAX_NATIVE_ENTRIES
                    &&simulator.routeIdMap.size()<=MAX_NATIVE_ENTRIES,"Native flight map scan exceeds the diagnostic bound");
            if(plan!=null){
                require(plan.stops().size()<=MAX_NATIVE_ENTRIES,"Generated stop scan exceeds the diagnostic bound");
                facts.put("plan_fingerprint",plan.fingerprint());
                var generated=new ArrayList<Map<String,Object>>();
                for(var stop:plan.stops())if(stop.depot()&&stop.track().getTransportMode()==TransportMode.AIRPLANE){
                    require(generated.size()<MAX_DEPOTS,"Generated flight depots exceed the diagnostic bound");
                    long id=MtrNativeAdapter.stableId("depot/"+stop.id());
                    generated.add(Map.of("stop",stop.id(),"depot",Long.toString(id),"native_present",simulator.depotIdMap.containsKey(id)));
                }
                facts.put("generated_airplane_depots",List.copyOf(generated));
                for(var endpoint:Map.of("origin",binding.origin(),"destination",binding.destination()).entrySet()){
                    long id=endpoint.getKey().equals("origin")?binding.originPlatform():binding.destinationPlatform();
                    var platform=simulator.platformIdMap.get(id);var stop=plan.stop(endpoint.getValue()).orElse(null);
                    facts.put(endpoint.getKey()+"_platform",Map.of("platform",Long.toString(id),"native_present",platform!=null,
                            "generated_stop_present",stop!=null,"mode",platform==null?"":platform.getTransportMode().name(),
                            "matches_generated_stop",platform!=null&&stop!=null&&platform.containsPos(stop.inside())&&platform.containsPos(stop.entrance())));
                }
            }
            var fleet=readFleet(simulator,facts);
            facts.put("native_client",clientVisibility(player,simulator,fleet));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){
            facts.put("observation_error",error(failure));
        }
        return Map.copyOf(facts);
    }

    private static List<Map<String,Object>> readFleet(Simulator simulator,Map<String,Object> facts)throws ReflectiveOperationException{
        var depots=new ArrayList<Map<String,Object>>();var sidings=new ArrayList<Map<String,Object>>();
        var routes=new ArrayList<Map<String,Object>>();var fleet=new ArrayList<Map<String,Object>>();
        // Keep already-read rows if a later native getter or receipt bound fails.
        facts.put("depots",depots);facts.put("sidings",sidings);facts.put("routes",routes);facts.put("fleet",fleet);
        var flightDepots=simulator.depotIdMap.values().stream().filter(d->d.getTransportMode()==TransportMode.AIRPLANE)
                .sorted(Comparator.comparingLong(Depot::getId)).toList();
        require(flightDepots.size()<=MAX_DEPOTS,"Native flight depots exceed the diagnostic bound");
        for(var depot:flightDepots){
            require(depot.getRouteIds().size()<=MAX_ROUTES&&depot.savedRails.size()<=MAX_SIDINGS,"Native flight depot references exceed the diagnostic bound");
            var row=new LinkedHashMap<String,Object>();row.put("depot",Long.toString(depot.getId()));row.put("mode",depot.getTransportMode().name());
            row.put("use_real_time",depot.getUseRealTime());row.put("repeat_infinitely",depot.getRepeatInfinitely());
            row.put("repeat_departures",NativeFields.DEPOT_REPEAT.invoke(depot));row.put("cruising_altitude",depot.getCruisingAltitude());
            row.put("routes",depot.getRouteIds().stream().map(id->Long.toString(id)).toList());
            row.put("sidings",depot.savedRails.stream().map(s->Long.toString(s.getId())).sorted().toList());depots.add(Map.copyOf(row));
        }
        int platforms=0;
        for(var route:simulator.routeIdMap.values().stream().filter(r->r.getTransportMode()==TransportMode.AIRPLANE).sorted(Comparator.comparingLong(Route::getId)).toList()){
            require(routes.size()<MAX_ROUTES,"Native flight routes exceed the diagnostic bound");
            platforms=Math.addExact(platforms,route.getRoutePlatforms().size());require(platforms<=MAX_PLATFORMS,"Native flight route platforms exceed the diagnostic bound");
            var stops=new ArrayList<String>();for(var stop:route.getRoutePlatforms())stops.add(stop.getPlatform()==null?"unresolved":Long.toString(stop.getPlatform().getId()));
            routes.add(Map.of("route",Long.toString(route.getId()),"mode",route.getTransportMode().name(),"platforms",List.copyOf(stops)));
        }
        int departures=0;
        for(var siding:simulator.sidingIdMap.values().stream().filter(s->s.getTransportMode()==TransportMode.AIRPLANE).sorted(Comparator.comparingLong(Siding::getId)).toList()){
            require(sidings.size()<MAX_SIDINGS,"Native flight sidings exceed the diagnostic bound");
            var row=new LinkedHashMap<String,Object>();row.put("siding",Long.toString(siding.getId()));row.put("mode",siding.getTransportMode().name());
            row.put("manual",siding.getIsManual());row.put("max_vehicles",siding.getMaxVehicles());
            var ends=new ObjectArraySet<Position>();if(siding.rail!=null)siding.rail.writePositions(ends);
            row.put("rail_endpoints",ends.stream().map(NativeFlightObservation::position).toList());
            var raw=(LongList)NativeFields.DEPARTURES.get(siding);departures=Math.addExact(departures,raw.size());
            require(departures<=MAX_DEPARTURES,"Native flight departures exceed the diagnostic bound");
            row.put("departures",List.copyOf(raw));row.put("circuit_millis",NativeFields.CIRCUIT.invoke(siding));
            row.put("repeat_millis",NativeFields.REPEAT.invoke(siding,0L));
            var ids=new ArrayList<String>();
            siding.iterateVehicles(vehicle->{
                require(fleet.size()<MAX_VEHICLES,"Native flight vehicles exceed the diagnostic bound");
                ids.add(Long.toString(vehicle.getId()));fleet.add(vehicle(vehicle,siding.getId()));
            });
            row.put("vehicles",List.copyOf(ids));sidings.add(Map.copyOf(row));
        }
        return List.copyOf(fleet);
    }

    private static Map<String,Object> vehicle(Vehicle vehicle,long observedSiding){
        var row=new LinkedHashMap<String,Object>();var extra=vehicle.vehicleExtraData;
        row.put("vehicle",Long.toString(vehicle.getId()));row.put("observed_siding",Long.toString(observedSiding));
        row.put("siding",Long.toString(extra.getSidingId()));row.put("valid",vehicle.isValid());row.put("mode",vehicle.getTransportMode().name());
        row.put("on_route",vehicle.getIsOnRoute());row.put("moving",vehicle.isMoving());row.put("path_sections",extra.immutablePath.size());
        row.put("current_platform",Long.toString(extra.getThisPlatformId()));row.put("next_platform",Long.toString(extra.getNextPlatformId()));
        row.put("current_route",Long.toString(extra.getThisRouteId()));row.put("next_route",Long.toString(extra.getNextRouteId()));
        row.put("door_multiplier",extra.getDoorMultiplier());
        // The native head-position getter refreshes PathData caches and may
        // consume its shared RNG. Read raw fields and existing segment bounds
        // instead; no inferred point is presented as an observed native head.
        row.put("head_available",false);row.put("head_unavailable_reason","Native head getter can update path caches; this probe reads existing fields only");
        try {
            var raw=new LinkedHashMap<String,Object>();
            for(var field:NativeFields.VEHICLE_FIELDS.entrySet())raw.put(field.getKey(),field.getValue().get(vehicle));
            row.put("raw_motion_fields",Map.copyOf(raw));
            require(extra.immutablePath.size()<=MAX_NATIVE_ENTRIES,"Native flight path scan exceeds the diagnostic bound");
            double progress=((Number)raw.get("railProgress")).doubleValue();var sections=new ArrayList<Map<String,Object>>();
            for(int index=0;index<extra.immutablePath.size()&&sections.size()<2;index++){
                var path=extra.immutablePath.get(index);
                if(progress>=path.getStartDistance()&&progress<=path.getEndDistance())sections.add(Map.of(
                        "index",index,"start_distance",path.getStartDistance(),"end_distance",path.getEndDistance(),
                        "ordered_position_1",position(path.getOrderedPosition1()),"ordered_position_2",position(path.getOrderedPosition2()),
                        "reverse_positions",path.reversePositions,"existing_rail_cache_present",NativeFields.CACHED_PATH_RAIL.get(path)!=null));
            }
            row.put("path_sections_at_progress",List.copyOf(sections));
        }catch(ReflectiveOperationException|RuntimeException failure){row.put("observation_error",error(failure));}
        return Map.copyOf(row);
    }

    private static Map<String,Object> clientVisibility(ServerPlayer player,Simulator simulator,List<Map<String,Object>> fleet)throws ReflectiveOperationException{
        require(simulator.clients.size()<=MAX_NATIVE_ENTRIES,"Native client scan exceeds the diagnostic bound");
        var matching=simulator.clients.stream().filter(c->c.uuid.equals(player.getUUID())).limit(3).toList();
        var rows=new ArrayList<Map<String,Object>>();
        for(Client client:matching){
            var position=client.getPosition();var existing=(LongSet)NativeFields.CLIENT_EXISTING.get(client);
            var kept=(LongSet)NativeFields.CLIENT_KEEP.get(client);var updates=(Long2ObjectMap<?>)NativeFields.CLIENT_UPDATES.get(client);
            var row=new LinkedHashMap<String,Object>();row.put("player",client.uuid.toString());row.put("position",List.of(position.getX(),position.getY(),position.getZ()));
            row.put("update_radius",client.getUpdateRadius());row.put("existing",viewIds(existing));row.put("kept",viewIds(kept));row.put("pending_updates",viewIds(updates.keySet()));
            row.put("airplane_visibility",fleet.stream().map(body->{long id=Long.parseLong((String)body.get("vehicle"));return Map.of(
                    "vehicle",Long.toString(id),"in_server_existing_view",existing.contains(id),"kept_this_native_frame",kept.contains(id),"pending_native_update",updates.containsKey(id));}).toList());
            rows.add(Map.copyOf(row));
        }
        return Map.of("registered",!matching.isEmpty(),"unique_registration",matching.size()==1,"matching_registration_count_up_to_3",matching.size(),
                "registrations",List.copyOf(rows),"view_id_limit",MAX_VIEW_IDS);
    }
    private static Map<String,Object> viewIds(LongSet values){
        return Map.of("count",values.size(),"truncated",values.size()>MAX_VIEW_IDS,"ids",values.stream().limit(MAX_VIEW_IDS).sorted().map(id->Long.toString(id)).toList());
    }
    private static List<Long> position(Position value){return List.of(value.getX(),value.getY(),value.getZ());}
    static String error(Throwable failure){String text=failure.toString();return text.substring(0,Math.min(1024,text.length()));}
    private static void require(boolean valid,String message){if(!valid)throw new IllegalStateException(message);}
}
