package com.huntersandgates.test.client;

import com.huntersandgates.test.NativeTimetableBound;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.*;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet;

/** Approved AIR-only observation. Reads original max-two native pools without
 * spawning, registering, moving, reserving or scheduling anything. */
final class NativeAirTimetableObservation {
    static final String POLICY="finite_native_air_rotation_v1";
    private final long origin,destination,route;
    private final String fingerprint;
    private final Map<Long,String> depots;
    private final int sectionCount;
    private final Map<String,String> knownVehicles=new HashMap<>();
    private List<Map<String,Object>> frozen;
    private Map<String,Object> entry;
    private NativeTimetableBound.Bound bound;

    NativeAirTimetableObservation(ServerPlayer player,long origin,long destination,long route){
        this.origin=origin;this.destination=destination;this.route=route;
        var plan=RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow();fingerprint=plan.fingerprint();
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        var platform=simulator.platformIdMap.get(origin);
        require(platform!=null&&platform.rail!=null&&platform.rail.getTransportMode()==TransportMode.AIRPLANE,"Missing original AIR boarding platform");
        var sections=new ArrayList<SingleTrackDispatch.Section>();
        require(plan.tracks().size()<=SingleTrackDispatch.MAX_SECTIONS,"AIR topology exceeds native bound");
        for(var track:plan.tracks()){
            var mode=track.rail().getTransportMode();
            if(mode!=TransportMode.TRAIN&&mode!=TransportMode.BOAT&&mode!=TransportMode.AIRPLANE)continue;
            var positions=new ObjectArraySet<Position>();track.rail().writePositions(positions);
            require(positions.size()==2,"Native track has invalid endpoints");var ends=new ArrayList<>(positions);var a=ends.get(0);var b=ends.get(1);
            sections.add(new SingleTrackDispatch.Section(track.rail().getHexId(),new SingleTrackDispatch.Node(a.getX(),a.getY(),a.getZ()),new SingleTrackDispatch.Node(b.getX(),b.getY(),b.getZ())));
        }
        // Same read-only topology edges as production NativeTrainDispatch. They
        // reference native airport endpoints; no world/native path is created.
        for(var link:plan.links()){
            var from=plan.stop(link.from()).orElseThrow();var to=plan.stop(link.to()).orElseThrow();
            if(from.depot()||to.depot()||from.track().getTransportMode()!=TransportMode.AIRPLANE||to.track().getTransportMode()!=TransportMode.AIRPLANE)continue;
            var a=from.inside();var b=to.inside();sections.add(new SingleTrackDispatch.Section("native_air_service/"+link.id(),new SingleTrackDispatch.Node(a.getX(),a.getY(),a.getZ()),new SingleTrackDispatch.Node(b.getX(),b.getY(),b.getZ())));
        }
        var topology=new SingleTrackDispatch(sections);int component=topology.component(platform.rail.getHexId());require(component>=0,"AIR platform outside original component");
        sectionCount=(int)sections.stream().filter(s->topology.component(s.id())==component).count();
        var expected=new TreeMap<Long,String>();
        for(var stop:plan.stops())if(stop.depot()&&topology.component(stop.track().getHexId())==component){
            require(stop.track().getTransportMode()==TransportMode.AIRPLANE,"Mixed native component needs a separately reviewed observer");
            require(expected.put(MtrNativeAdapter.stableId("depot/"+stop.id()),stop.track().getHexId())==null,"Duplicate AIR depot");
        }
        require(!expected.isEmpty()&&expected.size()<=NativeTimetableBound.MAX_SIDINGS,"AIR component is missing or oversized");depots=Map.copyOf(expected);
    }

    @SuppressWarnings("unchecked")
    NativeTimetableObservation.Reading read(ServerPlayer player,long requestedVehicle){
        var snapshot=NativeAirBoardingObservation.read(player,origin,destination,route);
        require(fingerprint.equals(snapshot.get("plan_fingerprint")),"Original AIR plan changed during boarding");
        var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
        long now=((Number)snapshot.get("native_millis")).longValue();
        var schedules=new ArrayList<NativeTimetableBound.Schedule>();var rows=new ArrayList<Map<String,Object>>();var fleet=new ArrayList<Map<String,Object>>();
        var found=new HashSet<Long>();var currentIds=new HashSet<String>();int active=0,slotCount=0,routeCount=0,platformCount=0;
        for(var depot:(List<Map<String,Object>>)snapshot.get("depots")){
            long depotId=Long.parseLong((String)depot.get("depot"));if(!depots.containsKey(depotId))continue;
            require(found.add(depotId)&&Boolean.TRUE.equals(depot.get("registered"))&&Boolean.FALSE.equals(depot.get("repeat_infinitely"))&&Boolean.FALSE.equals(depot.get("use_real_time"))
                    &&((Number)depot.get("saved_rail_count")).intValue()==1,"Original finite AIR depot changed");
            var nativeDepot=simulator.depotIdMap.get(depotId);require(nativeDepot!=null&&nativeDepot.savedRails.size()==1,"Original AIR siding disappeared");
            var nativeSiding=nativeDepot.savedRails.iterator().next();
            require(nativeSiding.rail!=null&&depots.get(depotId).equals(nativeSiding.rail.getHexId())&&simulator.sidingIdMap.get(nativeSiding.getId())==nativeSiding,"Native AIR siding replaced");
            var models=nativeSiding.getVehicleCars().stream().map(car->car.getVehicleId()).toList();require(!models.isEmpty()&&models.size()<=16,"AIR car definition missing or oversized");
            var routes=new ArrayList<Map<String,Object>>();boolean serves=false;
            for(var definition:(List<Map<String,Object>>)depot.get("routes")){
                require(++routeCount<=256&&Boolean.TRUE.equals(definition.get("registered")),"Original AIR route disappeared or exceeded bound");
                var platforms=(List<String>)definition.get("platforms");platformCount+=platforms.size();require(platformCount<=4096,"AIR platform bound exceeded");
                String routeId=(String)definition.get("route");
                if(routeId.equals(Long.toString(route)))for(int i=1;i<platforms.size();i++)if(platforms.get(i-1).equals(Long.toString(origin))&&platforms.get(i).equals(Long.toString(destination)))serves=true;
                routes.add(Map.of("route",routeId,"platforms",List.copyOf(platforms)));
            }
            var sidings=(List<Map<String,Object>>)depot.get("sidings");require(sidings.size()==1,"Original AIR depot no longer has one siding");var siding=sidings.getFirst();
            long sidingId=Long.parseLong((String)siding.get("siding"));
            require(sidingId==nativeSiding.getId()&&"AIRPLANE".equals(siding.get("mode"))&&Boolean.FALSE.equals(siding.get("manual"))&&((Number)siding.get("max_vehicles")).intValue()==2,"AIR mode/capacity changed");
            var vehicles=(List<Map<String,Object>>)siding.get("vehicles");require(!vehicles.isEmpty()&&vehicles.size()<=2,"Native AIR pool exceeded original max-two capacity");
            var actual=new HashMap<String,Vehicle>();nativeSiding.iterateVehicles(v->actual.put(Long.toString(v.getId()),v));require(actual.size()==vehicles.size(),"Native AIR pool read changed");
            int sidingActive=0;
            for(var body:vehicles){
                String id=(String)body.get("vehicle");var vehicle=actual.get(id);
                require(vehicle!=null&&vehicle.isValid()&&vehicle.getTransportMode()==TransportMode.AIRPLANE&&vehicle.vehicleExtraData.getSidingId()==sidingId&&currentIds.add(id)
                        &&vehicle.vehicleExtraData.immutablePath.size()>1&&models.equals(vehicle.vehicleExtraData.immutableVehicleCars.stream().map(car->car.getVehicleId()).toList()),"AIR body/definition/ownership changed");
                String old=knownVehicles.putIfAbsent(id,Long.toString(sidingId));require((old==null||old.equals(Long.toString(sidingId)))&&knownVehicles.size()<=4096,"AIR native identity moved between sidings or exceeded bound");
                if(vehicle.getIsOnRoute())sidingActive++;
                var record=new LinkedHashMap<String,Object>();
                for(String key:List.of("vehicle","on_route","head","current_platform","next_platform","current_route","next_route","door_multiplier","path_sections"))record.put(key,body.get(key));
                record.put("siding",Long.toString(sidingId));record.put("models",models);fleet.add(Map.copyOf(record));
            }
            active+=sidingActive;require(sidingActive<=1&&active<=1,"Opposing native aircraft active in one component");
            var slots=((List<Number>)siding.get("departures")).stream().map(Number::longValue).toList();slotCount+=slots.size();require(slotCount<=4096,"AIR departure evidence exceeds bound");
            long circuit=((Number)siding.get("circuit_millis")).longValue(),repeat=((Number)siding.get("repeat_millis")).longValue();
            var schedule=new NativeTimetableBound.Schedule(sidingId,circuit,repeat,slots,sidingActive==1,serves);schedules.add(schedule);
            var row=new LinkedHashMap<String,Object>();row.put("siding",Long.toString(sidingId));row.put("depot",Long.toString(depotId));row.put("native_transport_mode","AIRPLANE");
            row.put("manual",false);row.put("max_vehicles",2);row.put("repeat_infinitely",false);row.put("use_real_time",false);row.put("models",models);
            row.put("circuit_millis",circuit);row.put("repeat_millis",repeat);row.put("departures",slots);row.put("maximum_gap_millis",NativeTimetableBound.maximumGap(schedule));
            row.put("serves_itinerary",serves);row.put("active_at_capture",sidingActive==1);row.put("routes",List.copyOf(routes));rows.add(Map.copyOf(row));
        }
        require(found.equals(depots.keySet()),"Complete original AIR component is not present");
        rows.sort(Comparator.comparingLong(row->Long.parseLong((String)row.get("siding"))));fleet.sort(Comparator.comparingLong(row->Long.parseLong((String)row.get("vehicle"))));
        var normalized=rows.stream().map(row->{var value=new LinkedHashMap<>(row);value.remove("active_at_capture");return Map.copyOf(value);}).toList();
        if(bound==null){
            frozen=normalized;bound=NativeTimetableBound.calculate(now,schedules);var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("policy",POLICY);facts.put("native_transport_mode","AIRPLANE");
            facts.put("quantum_millis",50);facts.put("stop_grace_millis",10000);facts.put("stall_wall_limit_millis",240000);facts.put("fixture_total_limit_millis",2700000);
            facts.put("origin_platform",Long.toString(origin));facts.put("destination_platform",Long.toString(destination));facts.put("native_route",Long.toString(route));facts.put("plan_fingerprint",fingerprint);
            facts.put("entry_server_tick",snapshot.get("server_tick"));facts.put("entry_native_millis",now);facts.put("component_section_count",sectionCount);
            facts.put("schedules",rows.stream().map(row->{var value=new LinkedHashMap<>(row);value.put("active_at_entry",value.remove("active_at_capture"));return Map.copyOf(value);}).toList());
            facts.put("rotation_millis",bound.rotationMillis());facts.put("residual_millis",bound.residualMillis());facts.put("budget_millis",bound.budgetMillis());facts.put("budget_ticks",bound.budgetTicks());facts.put("deadline_native_millis",bound.deadlineMillis());facts.put("entry_fleet",List.copyOf(fleet));entry=Map.copyOf(facts);
        }else require(frozen.equals(normalized),"Frozen AIR schedules, model definitions, topology or capacities changed");
        String riding=requestedVehicle!=0&&simulator.isRiding(player.getUUID(),requestedVehicle)?Long.toString(requestedVehicle):"";
        if(!riding.isEmpty()){
            require(currentIds.contains(riding),"Boarded aircraft not in actual native component");
            var boarded=fleet.stream().filter(body->riding.equals(body.get("vehicle"))).findFirst().orElseThrow();
            require(Long.toString(destination).equals(boarded.get("next_platform"))
                    &&(Long.toString(route).equals(boarded.get("current_route"))||Long.toString(route).equals(boarded.get("next_route"))),"Boarded AIR body differs from paid native route/destination");
        }
        return new NativeTimetableObservation.Reading(((Number)snapshot.get("server_tick")).longValue(),now,System.nanoTime(),bound,entry,List.copyOf(rows),List.copyOf(fleet),Map.of(),riding);
    }
    private static void require(boolean valid,String message){if(!valid)throw new IllegalStateException(message);}
}
