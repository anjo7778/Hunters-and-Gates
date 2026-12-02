package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.MtrNativeAdapter;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.data.Siding;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.Vehicle;
import org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList;

/** Diagnostic-only reads of the original air fleet. Never schedules a flight,
 * requests a chunk, admits a passenger, changes native time or extends a wait. */
final class NativeAirBoardingObservation {
    private static final Field DEPARTURES;
    private static final Method CIRCUIT,REPEAT;
    static {
        try {
            DEPARTURES=Siding.class.getDeclaredField("departures");DEPARTURES.setAccessible(true);
            CIRCUIT=Siding.class.getDeclaredMethod("getJourneyTime");CIRCUIT.setAccessible(true);
            REPEAT=Siding.class.getDeclaredMethod("getRepeatInterval",long.class);REPEAT.setAccessible(true);
        }catch(ReflectiveOperationException failure){throw new ExceptionInInitializerError(failure);}
    }
    private NativeAirBoardingObservation(){}
    static Map<String,Object> read(ServerPlayer player,long origin,long destination,long route) {
        CountryServer.requireThread(player.server);
        try {
            var level=player.serverLevel();var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
            var plan=RailInfrastructureServer.planFor(level).orElseThrow();
            var rows=new ArrayList<Map<String,Object>>();
            for(var stop:plan.stops())if(stop.depot()&&stop.track().getTransportMode()==TransportMode.AIRPLANE){
                require(rows.size()<64,"Air depot observation exceeded its bound");
                long id=MtrNativeAdapter.stableId("depot/"+stop.id());
                var row=new LinkedHashMap<String,Object>();row.put("depot",Long.toString(id));row.put("stop",stop.id());
                var depot=simulator.depotIdMap.get(id);row.put("registered",depot!=null);
                if(depot!=null){
                    row.put("repeat_infinitely",depot.getRepeatInfinitely());row.put("use_real_time",depot.getUseRealTime());
                    row.put("saved_rail_count",depot.savedRails.size());require(depot.savedRails.size()<=2,"Air siding observation exceeded its bound");
                    var sidings=new ArrayList<Map<String,Object>>();
                    for(var siding:depot.savedRails){
                        var facts=new LinkedHashMap<String,Object>();facts.put("siding",Long.toString(siding.getId()));
                        facts.put("mode",siding.getTransportMode().name());facts.put("manual",siding.getIsManual());facts.put("max_vehicles",siding.getMaxVehicles());
                        facts.put("circuit_millis",(Long)CIRCUIT.invoke(siding));facts.put("repeat_millis",(Long)REPEAT.invoke(siding,0L));
                        var raw=(LongList)DEPARTURES.get(siding);require(raw.size()<=128,"Air departure observation exceeded its bound");
                        var slots=new ArrayList<Long>();for(long value:raw)slots.add(value);facts.put("departures",List.copyOf(slots));
                        var vehicles=new ArrayList<Vehicle>();siding.iterateVehicles(v->{require(vehicles.size()<4,"Air vehicle observation exceeded its bound");vehicles.add(v);});
                        var bodies=new ArrayList<Map<String,Object>>();
                        for(var vehicle:vehicles){
                            var extra=vehicle.vehicleExtraData;var head=vehicle.getHeadPositionAndTiltAngle().position();
                            require(Double.isFinite(head.x())&&Double.isFinite(head.y())&&Double.isFinite(head.z()),"Nonfinite native air position");
                            var body=new LinkedHashMap<String,Object>();body.put("vehicle",Long.toString(vehicle.getId()));body.put("valid",vehicle.isValid());
                            body.put("on_route",vehicle.getIsOnRoute());body.put("head",List.of(head.x(),head.y(),head.z()));
                            body.put("current_platform",Long.toString(extra.getThisPlatformId()));body.put("next_platform",Long.toString(extra.getNextPlatformId()));
                            body.put("current_route",Long.toString(extra.getThisRouteId()));body.put("next_route",Long.toString(extra.getNextRouteId()));
                            body.put("door_multiplier",extra.getDoorMultiplier());body.put("path_sections",extra.immutablePath.size());
                            var serialized=org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicle);var state=new LinkedHashMap<String,Object>();
                            for(String key:List.of("speed","railProgress","elapsedDwellTime","nextStoppingIndexAto","sidingDepartureTime"))
                                if(serialized.has(key)){if(key.equals("speed")||key.equals("railProgress"))state.put(key,serialized.get(key).getAsDouble());else state.put(key,serialized.get(key).getAsLong());}
                            body.put("native_serialized_state",Map.copyOf(state));
                            body.put("at_booked_origin",extra.getThisPlatformId()==origin);body.put("booked_destination",extra.getNextPlatformId()==destination);
                            body.put("booked_route",extra.getThisRouteId()==route||extra.getNextRouteId()==route);bodies.add(Map.copyOf(body));
                        }
                        facts.put("vehicles",List.copyOf(bodies));sidings.add(Map.copyOf(facts));
                    }
                    row.put("sidings",List.copyOf(sidings));
                    var routes=new ArrayList<Map<String,Object>>();
                    require(depot.getRouteIds().size()<=64,"Air route observation exceeded its bound");
                    for(long routeId:depot.getRouteIds()){
                        var nativeRoute=simulator.routeIdMap.get(routeId);var ids=new ArrayList<String>();
                        if(nativeRoute!=null)for(var target:nativeRoute.getRoutePlatforms()){
                            require(ids.size()<64&&target.getPlatform()!=null,"Air platform observation exceeded its bound");
                            ids.add(Long.toString(target.getPlatform().getId()));
                        }
                        routes.add(Map.of("route",Long.toString(routeId),"registered",nativeRoute!=null,"platforms",List.copyOf(ids)));
                    }
                    row.put("routes",List.copyOf(routes));
                }
                rows.add(Map.copyOf(row));
            }
            return Map.of("server_tick",level.getGameTime(),"native_millis",simulator.getCurrentMillis(),
                    "plan_fingerprint",plan.fingerprint(),"origin_platform",Long.toString(origin),
                    "destination_platform",Long.toString(destination),"native_route",Long.toString(route),"depots",List.copyOf(rows));
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native air schedule cannot be read",failure);}
    }
    private static void require(boolean valid,String message){if(!valid)throw new IllegalStateException(message);}
}
