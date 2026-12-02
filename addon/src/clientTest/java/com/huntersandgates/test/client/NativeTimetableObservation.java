package com.huntersandgates.test.client;

import com.huntersandgates.test.NativeTimetableBound;
import com.huntersandgates.transport.service.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.*;
import org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet;

/** Read-only, server-thread observer of the pinned native finite ferry service.
 * No admission method, native operation, chunk query, or passenger mutation is called. */
final class NativeTimetableObservation {
    private static final int MAX_RECEIPT_DEPARTURES=4096,MAX_ROUTES=256,MAX_PLATFORMS=4096;
    private static final Field DEPARTURES;
    private static final Method CIRCUIT,REPEAT;
    static {
        try {
            DEPARTURES=Siding.class.getDeclaredField("departures");DEPARTURES.setAccessible(true);
            CIRCUIT=Siding.class.getDeclaredMethod("getJourneyTime");CIRCUIT.setAccessible(true);
            REPEAT=Siding.class.getDeclaredMethod("getRepeatInterval",long.class);REPEAT.setAccessible(true);
        }catch(ReflectiveOperationException failure){throw new ExceptionInInitializerError(failure);}
    }
    record Reading(long serverTick,long nativeMillis,long observedAtNanos,NativeTimetableBound.Bound bound,
                   Map<String,Object> entry,List<Map<String,Object>> schedules,
                   List<Map<String,Object>> fleet,String ridingVehicle){}
    private final long origin,destination,route;
    private final String fingerprint;
    private final List<Long> depots;
    private final Map<Long,String> sidingRails;
    private final int sectionCount;
    private List<Map<String,Object>> frozen;
    private Map<String,Object> entry;
    private NativeTimetableBound.Bound bound;

    NativeTimetableObservation(ServerPlayer player,long origin,long destination,long route){
        this.origin=origin;this.destination=destination;this.route=route;
        var level=player.serverLevel();var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
        var plan=RailInfrastructureServer.planFor(level).orElseThrow();fingerprint=plan.fingerprint();
        var platform=simulator.platformIdMap.get(origin);
        require(platform!=null&&platform.rail!=null&&platform.rail.getTransportMode()==TransportMode.BOAT,"Missing native ferry platform");
        // Match production's physical component definition without calling its
        // stateful admission/claim method. This graph is built once per wait.
        var sections=new ArrayList<SingleTrackDispatch.Section>();
        require(plan.tracks().size()<=SingleTrackDispatch.MAX_SECTIONS,"Native track observation bound exceeded");
        for(var track:plan.tracks())if(track.rail().getTransportMode()==TransportMode.BOAT||track.rail().getTransportMode()==TransportMode.TRAIN){
            var positions=new ObjectArraySet<Position>();track.rail().writePositions(positions);
            require(positions.size()==2,"Invalid native track endpoints");var ends=new ArrayList<>(positions);var a=ends.get(0);var b=ends.get(1);
            sections.add(new SingleTrackDispatch.Section(track.rail().getHexId(),new SingleTrackDispatch.Node(a.getX(),a.getY(),a.getZ()),new SingleTrackDispatch.Node(b.getX(),b.getY(),b.getZ())));
        }
        var components=new SingleTrackDispatch(sections);int component=components.component(platform.rail.getHexId());
        require(component>=0,"Ferry platform is outside the generated native component");
        sectionCount=(int)sections.stream().filter(s->components.component(s.id())==component).count();
        var expected=new TreeMap<Long,String>();
        for(var stop:plan.stops())if(stop.depot()&&components.component(stop.track().getHexId())==component)
            require(expected.put(MtrNativeAdapter.stableId("depot/"+stop.id()),stop.track().getHexId())==null,"Duplicate generated ferry depot");
        sidingRails=Map.copyOf(expected);depots=List.copyOf(expected.keySet());
        require(!depots.isEmpty()&&depots.size()<=NativeTimetableBound.MAX_SIDINGS,"Missing or oversized native ferry component");
    }

    Reading read(ServerPlayer player,long requestedVehicle){
        try {
            var level=player.serverLevel();var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
            require(RailInfrastructureServer.planFor(level).orElseThrow().fingerprint().equals(fingerprint),"Native component changed during boarding wait");
            long now=simulator.getCurrentMillis();var schedules=new ArrayList<NativeTimetableBound.Schedule>();
            var rows=new ArrayList<Map<String,Object>>();var fleet=new ArrayList<Map<String,Object>>();
            int slotCount=0,routeCount=0,platformCount=0,active=0;
            for(long id:depots){
                var depot=simulator.depotIdMap.get(id);
                require(depot!=null&&!depot.getRepeatInfinitely()&&!depot.getUseRealTime()
                        &&depot.savedRails.size()==1,"Ferry depot no longer has one finite automatic siding");
                var siding=depot.savedRails.iterator().next();
                require(siding.rail!=null&&sidingRails.get(id).equals(siding.rail.getHexId())&&simulator.sidingIdMap.get(siding.getId())==siding
                        &&siding.getTransportMode()==TransportMode.BOAT&&!siding.getIsManual()&&siding.getMaxVehicles()==1
                        &&!siding.getVehicleCars().isEmpty(),"Native ferry siding is not finite and eligible");
                var vehicles=new ArrayList<Vehicle>();siding.iterateVehicles(v->{require(vehicles.size()<2,"Native ferry fleet exceeds its one-vehicle bound");vehicles.add(v);});
                require(vehicles.size()==1,"Native ferry disappeared from its original siding");var vehicle=vehicles.getFirst();
                require(vehicle.isValid()&&vehicle.vehicleExtraData.getSidingId()==siding.getId()&&vehicle.vehicleExtraData.immutablePath.size()>1,"Native ferry has no valid generated circuit");
                if(vehicle.getIsOnRoute())active++;
                var raw=(LongList)DEPARTURES.get(siding);slotCount=Math.addExact(slotCount,raw.size());
                require(!raw.isEmpty()&&slotCount<=MAX_RECEIPT_DEPARTURES,"Native ferry receipt departure bound exceeded");
                var slots=new ArrayList<Long>(raw.size());for(long value:raw)slots.add(value);
                long circuit=(Long)CIRCUIT.invoke(siding),repeat=(Long)REPEAT.invoke(siding,0L);
                var routes=new ArrayList<Map<String,Object>>();boolean serves=false;
                for(long routeId:depot.getRouteIds()){
                    require(++routeCount<=MAX_ROUTES,"Native route observation bound exceeded");
                    var nativeRoute=simulator.routeIdMap.get(routeId);require(nativeRoute!=null,"Native depot route disappeared");
                    var platforms=new ArrayList<String>();
                    for(var stop:nativeRoute.getRoutePlatforms()){
                        require(++platformCount<=MAX_PLATFORMS&&stop.getPlatform()!=null,"Native platform observation invalid");
                        platforms.add(Long.toString(stop.getPlatform().getId()));
                    }
                    if(routeId==route)for(int i=1;i<platforms.size();i++)
                        if(platforms.get(i-1).equals(Long.toString(origin))&&platforms.get(i).equals(Long.toString(destination)))serves=true;
                    routes.add(Map.of("route",Long.toString(routeId),"platforms",List.copyOf(platforms)));
                }
                var schedule=new NativeTimetableBound.Schedule(siding.getId(),circuit,repeat,slots,vehicle.getIsOnRoute(),serves);schedules.add(schedule);
                var row=new LinkedHashMap<String,Object>();row.put("siding",Long.toString(siding.getId()));row.put("vehicle",Long.toString(vehicle.getId()));row.put("depot",Long.toString(id));
                row.put("circuit_millis",circuit);row.put("repeat_millis",repeat);row.put("departures",List.copyOf(slots));row.put("maximum_gap_millis",NativeTimetableBound.maximumGap(schedule));
                row.put("active_at_capture",vehicle.getIsOnRoute());row.put("serves_itinerary",serves);row.put("manual",false);row.put("max_vehicles",1);
                row.put("repeat_infinitely",false);row.put("use_real_time",false);row.put("path_sections",vehicle.vehicleExtraData.immutablePath.size());row.put("routes",List.copyOf(routes));rows.add(Map.copyOf(row));
                var extra=vehicle.vehicleExtraData;var head=vehicle.getHeadPositionAndTiltAngle().position();var body=new LinkedHashMap<String,Object>();
                body.put("vehicle",Long.toString(vehicle.getId()));body.put("siding",Long.toString(siding.getId()));body.put("on_route",vehicle.getIsOnRoute());
                body.put("head",List.of(head.x(),head.y(),head.z()));body.put("current_platform",Long.toString(extra.getThisPlatformId()));body.put("next_platform",Long.toString(extra.getNextPlatformId()));
                body.put("current_route",Long.toString(extra.getThisRouteId()));body.put("next_route",Long.toString(extra.getNextRouteId()));body.put("door_multiplier",extra.getDoorMultiplier());fleet.add(Map.copyOf(body));
            }
            require(active<=1,"Opposing native ferries occupy the same single-track component");
            rows.sort(Comparator.comparingLong(r->Long.parseLong((String)r.get("siding"))));
            var normalized=rows.stream().map(row->{var value=new LinkedHashMap<>(row);value.remove("active_at_capture");return Map.copyOf(value);}).toList();
            if(bound==null){
                frozen=normalized;bound=NativeTimetableBound.calculate(now,schedules);
                var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("policy",NativeTimetableBound.POLICY);
                facts.put("quantum_millis",50);facts.put("stop_grace_millis",10_000);facts.put("stall_wall_limit_millis",240_000);facts.put("fixture_total_limit_millis",2_700_000);
                facts.put("origin_platform",Long.toString(origin));facts.put("destination_platform",Long.toString(destination));facts.put("native_route",Long.toString(route));
                facts.put("entry_server_tick",level.getGameTime());facts.put("entry_native_millis",now);facts.put("component_section_count",sectionCount);
                facts.put("schedules",rows.stream().map(row->{var value=new LinkedHashMap<>(row);value.put("active_at_entry",value.remove("active_at_capture"));return Map.copyOf(value);}).toList());
                facts.put("rotation_millis",bound.rotationMillis());facts.put("residual_millis",bound.residualMillis());facts.put("budget_millis",bound.budgetMillis());facts.put("budget_ticks",bound.budgetTicks());facts.put("deadline_native_millis",bound.deadlineMillis());
                facts.put("entry_fleet",List.copyOf(fleet));entry=Map.copyOf(facts);
            }else require(frozen.equals(normalized),"Frozen native sidings, schedules, routes or fleet changed during boarding wait");
            String riding=requestedVehicle!=0&&simulator.isRiding(player.getUUID(),requestedVehicle)?Long.toString(requestedVehicle):"";
            return new Reading(level.getGameTime(),now,System.nanoTime(),bound,entry,List.copyOf(rows),List.copyOf(fleet),riding);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native timetable cannot be read",failure);}
    }
    private static void require(boolean valid,String message){if(!valid)throw new IllegalStateException(message);}
}
