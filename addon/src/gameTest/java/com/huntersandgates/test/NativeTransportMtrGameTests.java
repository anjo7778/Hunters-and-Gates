package com.huntersandgates.test;

import com.huntersandgates.transport.service.MtrNativeAdapter;
import com.huntersandgates.transport.service.NativePlatformArrival;
import java.util.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.MTR;
import org.mtr.config.Config;
import org.mtr.core.data.*;
import org.mtr.core.operation.*;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.servlet.OperationProcessor;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** Real pinned simulator registration, pathfinding, timetable and vehicle travel; no handcrafted substitute physics. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportMtrGameTests {
    private static final String BATCH="huntersgates_native_mtr";
    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void nativeClockAdvancesOnlyOneMinecraftQuantumAndOpensNoWebserver(GameTestHelper helper){
        var simulator=MtrNativeAdapter.simulator(helper.getLevel()).orElseThrow();
        helper.assertFalse(Config.getServer().getUseThreadedSimulation(),"No duplicate native background scheduler");
        helper.assertTrue(MTR.getServerPort()==-1,"No unrequested native web listener");
        long before=simulator.getCurrentMillis();int[] ticks={0};
        helper.onEachTick(()->{if(++ticks[0]==10){long elapsed=simulator.getCurrentMillis()-before;helper.assertTrue(elapsed>=450&&elapsed<=550,"Native simulation follows ten 50ms game ticks: "+elapsed);helper.succeed();}});
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=4000)
    public static void automaticNativeDepotRunsARealTrainBetweenTwoPlatforms(GameTestHelper helper){run(helper,TransportMode.TRAIN,1_210_000);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void nativeVehicleSnapshotClockSurvivesTheActualUpdateAndClientCopyPath(GameTestHelper helper){
        var simulator=MtrNativeAdapter.simulator(helper.getLevel()).orElseThrow();long before=simulator.getCurrentMillis();
        var extra=new VehicleExtraData(new JsonReader(new org.mtr.libraries.com.google.gson.JsonObject()));
        var vehicle=new Vehicle(extra,null,TransportMode.BOAT,simulator);
        var encoded=Utilities.getJsonObjectFromData(new VehicleUpdate(vehicle,extra));
        helper.assertTrue(encoded.getAsJsonObject("vehicle").get("huntersGatesNativeMillis").getAsLong()==before,"The original native vehicle snapshot carries its actual completed clock");
        var decoded=new VehicleUpdate(new JsonReader(encoded));
        var copy=new Vehicle(decoded.getVehicleExtraData(),null,new JsonReader(Utilities.getJsonObjectFromData(decoded.getVehicle())),new ClientData());
        long stamp=((com.huntersandgates.transport.service.NativeVehicleClockSample)copy).huntersgates$nativeSnapshotMillis();
        helper.assertTrue(stamp==before&&copy.getId()==vehicle.getId(),"The native network read and client copy preserve the exact original vehicle and timestamp");
        var cursor=new com.huntersandgates.transport.service.NativeTransportClock.VehicleCursor(stamp);
        helper.assertTrue(cursor.elapsed(stamp,8_000)==0&&cursor.elapsed(stamp+50,50)==50,"A fresh native snapshot consumes only time following its own position");
        helper.assertTrue(simulator.getCurrentMillis()==before,"Clock observation and native serialization never advance the live simulator");
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=4000)
    public static void nativeBoatFleetUsesActualBoatModeAndCompletesItsRoute(GameTestHelper helper){run(helper,TransportMode.BOAT,1_211_000);}
    @GameTest(template="empty",batch=BATCH,timeoutTicks=7000)
    public static void nativeAirplaneTakesOffFliesBetweenRunwaysAndReturnsToItsOrigin(GameTestHelper helper){run(helper,TransportMode.AIRPLANE,1_212_000);}
    private static void run(GameTestHelper helper,TransportMode mode,int x){
        var level=helper.getLevel();var simulator=MtrNativeAdapter.simulator(level).orElseThrow();int z=1_210_000,y=160;
        Position s1=new Position(x,y,z),s2=new Position(x+32,y,z),a1=new Position(x+64,y,z),a2=new Position(x+96,y,z),b1=new Position(x+(mode==TransportMode.AIRPLANE?1200:256),y,z+(mode==TransportMode.AIRPLANE?512:0)),b2=b1.offset(32,0,0);
        ClientData data=new ClientData();UpdateDataRequest tracks=new UpdateDataRequest(data);
        tracks.addRail(MtrNativeAdapter.straight(s1,s2,mode,false,true));tracks.addRail(MtrNativeAdapter.straight(s2,a1,mode,false,false));
        tracks.addRail(MtrNativeAdapter.straight(a1,a2,mode,true,false));tracks.addRail(MtrNativeAdapter.straight(b1,b2,mode,true,false));
        if(mode==TransportMode.AIRPLANE){
            tracks.addRail(MtrNativeAdapter.rail(a2,org.mtr.core.tool.Angle.E,a2.offset(160,0,0),org.mtr.core.tool.Angle.W,mode,false,false,true));
            tracks.addRail(MtrNativeAdapter.rail(b2,org.mtr.core.tool.Angle.E,b2.offset(160,0,0),org.mtr.core.tool.Angle.W,mode,false,false,true));
        }else tracks.addRail(MtrNativeAdapter.straight(a2,b1,mode,false,false));
        String key="proof/"+mode;long depotId=MtrNativeAdapter.stableId("depot/"+key);int[] stage={0},ticks={0};double[] min={Double.POSITIVE_INFINITY},max={Double.NEGATIVE_INFINITY};boolean[] departed={false},reached={false},returned={false},airborne={false};long[] firstPlatform={0},lastPlatform={0};
        var flight=mode==TransportMode.AIRPLANE?new FlightTrace():null;
        if(flight!=null)flight.mark("submitted",ticks[0],level,simulator);
        MTR.sendMessageC2S(OperationProcessor.UPDATE_DATA,level.getServer(),level,tracks,response->{
            if(flight!=null)flight.mark("tracks_registered",ticks[0],level,simulator);
            var pa=simulator.platforms.stream().filter(p->p.containsPos(a1)&&p.containsPos(a2)).findFirst().orElseThrow();
            var pb=simulator.platforms.stream().filter(p->p.containsPos(b1)&&p.containsPos(b2)).findFirst().orElseThrow();
            firstPlatform[0]=pa.getId();lastPlatform[0]=pb.getId();
            var existing=simulator.sidings.stream().filter(s->s.containsPos(s1)&&s.containsPos(s2)).findFirst().orElseThrow();
            var siding=new Siding(new JsonReader(Utilities.getJsonObjectFromData(existing)),data);siding.setVehicleCars(ObjectArrayList.of(MtrNativeAdapter.car(mode)));siding.setMaxVehicles(1);siding.setUnlimitedVehicles(false);siding.setIsManual(false);
            var a=new Platform(new JsonReader(Utilities.getJsonObjectFromData(pa)),data);var b=new Platform(new JsonReader(Utilities.getJsonObjectFromData(pb)),data);a.setDwellTime(10000);b.setDwellTime(10000);
            var route=new Route(MtrNativeAdapter.identity(key+"/route",mode),data);route.setName("Native transport proof "+mode);
            route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));route.getRoutePlatforms().add(new RoutePlatformData(b.getId()));route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));
            var depot=new Depot(MtrNativeAdapter.identity("depot/"+key,mode),data);depot.setName("Native proof depot "+mode);depot.setCorners(s1.offset(-3,-3,-3),s2.offset(3,3,3));depot.getRouteIds().add(route.getId());depot.setUseRealTime(false);depot.setRepeatInfinitely(false);depot.setCruisingAltitude(384);for(int h=0;h<24;h++)depot.setFrequency(h,48);
            var config=new UpdateDataRequest(data).addPlatform(a).addPlatform(b).addSiding(siding).addRoute(route).addDepot(depot);
            MTR.sendMessageC2S(OperationProcessor.UPDATE_DATA,level.getServer(),level,config,configured->{
                var generate=new DepotOperationByIds();generate.addDepotId(depotId);MTR.sendMessageC2S(OperationProcessor.GENERATE_BY_DEPOT_IDS,level.getServer(),level,generate,null,null);stage[0]=1;
                if(flight!=null)flight.mark("generation_requested",ticks[0],level,simulator);
            },UpdateDataResponse.class);
        },UpdateDataResponse.class);
        var routeObservation=mode==TransportMode.AIRPLANE?new AirplaneRouteObservation(level,simulator):null;
        helper.onEachTick(()->{
            ticks[0]++;var depot=simulator.depotIdMap.get(depotId);
            if(stage[0]==1&&depot!=null&&depot.getLastGeneratedStatus().toString().equals("SUCCESSFUL")&&!depot.getPath().isEmpty()){
                if(routeObservation!=null)routeObservation.pathReadyForDeploy(ticks[0]);
                var deploy=new DepotOperationByIds();deploy.addDepotId(depotId);MTR.sendMessageC2S(OperationProcessor.INSTANT_DEPLOY_BY_DEPOT_IDS,level.getServer(),level,deploy,null,null);stage[0]=2;
                if(flight!=null)flight.mark("deployment_requested",ticks[0],level,simulator);
                if(routeObservation!=null)routeObservation.instantDeployRequestReturned(ticks[0]);
            }
            if(stage[0]>=2&&depot!=null)for(var siding:depot.savedRails)siding.iterateVehicles(vehicle->{
                if(vehicle.getIsOnRoute())departed[0]=true;var head=vehicle.getHeadPositionAndTiltAngle();
                // Finite native routes may clear display IDs while opening
                // the actual final platform. Use the existing production
                // arrival observer, which also requires stopped motion and
                // the exact completed path, stop index and platform geometry.
                boolean atDestination=NativePlatformArrival.matches(vehicle,simulator.platformIdMap.get(lastPlatform[0]));
                if(atDestination)reached[0]=true;
                boolean atOrigin=reached[0]&&NativePlatformArrival.matches(vehicle,simulator.platformIdMap.get(firstPlatform[0]));
                if(atOrigin)returned[0]=true;
                if(routeObservation!=null)routeObservation.observe(vehicle,head,ticks[0],firstPlatform[0],lastPlatform[0],atDestination,atOrigin,reached[0],returned[0]);
                if(head!=null&&head.position().y()>380)airborne[0]=true;
                if(head!=null&&vehicle.getIsOnRoute()){min[0]=Math.min(min[0],head.position().x());max[0]=Math.max(max[0],head.position().x());}
            });
            if(flight!=null)flight.observe(ticks[0],level,simulator,depot,firstPlatform[0],lastPlatform[0],departed[0],reached[0],returned[0],airborne[0],min[0],max[0]);
            if(departed[0]&&returned[0]&&max[0]-min[0]>180&&(mode!=TransportMode.AIRPLANE||airborne[0])){
                helper.assertTrue(depot.getPath().size()>=3,"Native generated path includes both real platforms");
                helper.assertTrue(level.getChunkSource().getChunkNow(x>>4,z>>4)==null,"Unobserved native fleet does not load world chunks");
                if(mode==TransportMode.TRAIN){
                    try{verifyPacketAuthorityAndNativeDiskReopen(helper,simulator,depot,key,s1,s2);}
                    catch(Exception failure){throw new RuntimeException(failure);}
                }
                if(routeObservation!=null)routeObservation.finish("original_success",ticks[0],stage[0],departed[0],reached[0],returned[0],airborne[0]);
                helper.succeed();
            }
            // The boat's 576m native path at 30km/h plus three ten-second
            // platform dwells already exceeds the former 87.5-second window.
            // Preserve the actual timetable and observe the complete return.
            if(routeObservation!=null&&ticks[0]==6900)routeObservation.finish("original_return_deadline",ticks[0],stage[0],departed[0],reached[0],returned[0],airborne[0]);
            if(ticks[0]==(mode==TransportMode.AIRPLANE?6900:3900)){
                if(flight!=null)flight.failure(ticks[0],stage[0],departed[0],reached[0],returned[0],airborne[0],min[0],max[0]);
                helper.fail("Native "+mode+" did not traverse path: stage="+stage[0]+", depot="+(depot==null?"absent":depot.getLastGeneratedStatus()+"/"+depot.getPath().size()+"/sidings"+depot.savedRails.size())+", progress="+min[0]+".."+max[0]+", destination="+reached[0]+", returned="+returned[0]+", airborne="+airborne[0]);
            }
        });
    }
    /** Failure-only bounded observations of this original native depot; never a transport owner. */
    private static final class FlightTrace {
        private static final int MAX_SAMPLES=32,SAMPLE_SPACING=250,MAX_MARKS=8,MAX_VEHICLES=2,MAX_BYTES=64*1024;
        private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
        private final Map<String,Map<String,Object>> marks=new LinkedHashMap<>();
        private final List<Map<String,Object>> samples=new ArrayList<>();
        private String observationError="none";private boolean disabled,written;private int lastSample;
        private void error(Throwable failure){if(observationError.equals("none"))observationError=failure.getClass().getSimpleName();disabled=true;}
        void mark(String name,int tick,net.minecraft.server.level.ServerLevel level,org.mtr.core.simulation.Simulator simulator){
            if(disabled||marks.containsKey(name)||marks.size()>=MAX_MARKS)return;
            try{marks.put(name,Map.of("fixture_tick",tick,"native_game_time",level.getGameTime(),"native_millis",simulator.getCurrentMillis()));}
            catch(RuntimeException|LinkageError failure){error(failure);}
        }
        void observe(int tick,net.minecraft.server.level.ServerLevel level,org.mtr.core.simulation.Simulator simulator,Depot depot,
                     long origin,long destination,boolean departed,boolean reached,boolean returned,boolean airborne,double min,double max){
            if(disabled)return;
            try{
                if(departed)mark("first_departure",tick,level,simulator);if(reached)mark("first_destination",tick,level,simulator);
                if(returned)mark("first_return",tick,level,simulator);if(airborne)mark("first_airborne",tick,level,simulator);
                if(disabled||samples.size()>=MAX_SAMPLES||!samples.isEmpty()&&tick-lastSample<SAMPLE_SPACING&&tick!=6900)return;
                var row=new LinkedHashMap<String,Object>();row.put("fixture_tick",tick);row.put("native_game_time",level.getGameTime());row.put("native_millis",simulator.getCurrentMillis());
                row.put("departed",departed);row.put("destination",reached);row.put("returned",returned);row.put("airborne",airborne);
                row.put("minimum_on_route_x",finite(min));row.put("maximum_on_route_x",finite(max));row.put("depot_present",depot!=null);
                var vehicles=new ArrayList<Map<String,Object>>();row.put("vehicles",vehicles);
                if(depot!=null){
                    row.put("depot_id",depot.getId());row.put("generated_status",depot.getLastGeneratedStatus().toString());
                    row.put("depot_path_size",depot.getPath().size());row.put("siding_count",depot.savedRails.size());
                    int sidings=0;
                    for(var siding:depot.savedRails){
                        if(sidings++>=MAX_VEHICLES)break;
                        siding.iterateVehicles(vehicle->{if(vehicles.size()<MAX_VEHICLES)vehicles.add(vehicle(siding,vehicle,
                                simulator.platformIdMap.get(origin),simulator.platformIdMap.get(destination)));});
                    }
                }
                samples.add(row);lastSample=tick;
            }catch(RuntimeException|LinkageError failure){error(failure);}
        }
        private static Object finite(double value){return Double.isFinite(value)?value:Double.toString(value);}
        private static List<Long> position(Position point){return List.of(point.getX(),point.getY(),point.getZ());}
        private static Map<String,Object> segment(PathData path){
            var row=new LinkedHashMap<String,Object>();row.put("saved_rail_id",path.getSavedRailBaseId());row.put("dwell_time",path.getDwellTime());
            row.put("start_distance",finite(path.getStartDistance()));row.put("end_distance",finite(path.getEndDistance()));row.put("stop_index",path.getStopIndex());
            row.put("position1",position(path.getOrderedPosition1()));row.put("position2",position(path.getOrderedPosition2()));return row;
        }
        private static Map<String,Object> platform(Vehicle vehicle,Platform platform,PathData completed){
            var row=new LinkedHashMap<String,Object>();row.put("present",platform!=null);
            if(platform!=null){row.put("id",platform.getId());row.put("existing_arrival_observer",NativePlatformArrival.matches(vehicle,platform));
                if(completed!=null){row.put("contains_completed_position1",platform.containsPos(completed.getOrderedPosition1()));row.put("contains_completed_position2",platform.containsPos(completed.getOrderedPosition2()));}}
            return row;
        }
        private static Map<String,Object> vehicle(Siding siding,Vehicle vehicle,Platform origin,Platform destination){
            var row=new LinkedHashMap<String,Object>();var extra=vehicle.vehicleExtraData;
            row.put("siding_id",siding.getId());row.put("vehicle_id",vehicle.getId());row.put("on_route",vehicle.getIsOnRoute());row.put("moving",vehicle.isMoving());
            // The original loop already reads the head once for its movement
            // predicates. That native getter updates a path cache; diagnostics
            // retain the original min/max/airborne observations without rereading it.
            row.put("door_multiplier",extra.getDoorMultiplier());row.put("this_platform_id",extra.getThisPlatformId());row.put("next_platform_id",extra.getNextPlatformId());
            row.put("previous_platform_id",extra.getPreviousPlatformId());row.put("this_route_id",extra.getThisRouteId());row.put("next_route_id",extra.getNextRouteId());
            row.put("stopping_point",finite(extra.getStoppingPoint()));row.put("stop_index",extra.getStopIndex());row.put("immutable_path_size",extra.immutablePath.size());
            PathData completed=null;
            if(Double.isFinite(extra.getStoppingPoint())&&!extra.immutablePath.isEmpty()){
                int index=Utilities.getIndexFromConditionalList(extra.immutablePath,extra.getStoppingPoint());row.put("stopping_path_index",index);
                if(index>=1&&index<extra.immutablePath.size()){completed=extra.immutablePath.get(index-1);row.put("completed_segment",segment(completed));row.put("outgoing_segment",segment(extra.immutablePath.get(index)));}
            }
            row.put("origin",platform(vehicle,origin,completed));row.put("destination",platform(vehicle,destination,completed));return row;
        }
        void failure(int tick,int stage,boolean departed,boolean reached,boolean returned,boolean airborne,double min,double max){
            if(written)return;written=true;
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("kind","native_airplane_return_failure");
                row.put("source_commit",System.getProperty("huntersgates.roadHandlingSource",System.getenv().getOrDefault("GITHUB_SHA","local")));
                row.put("scope","Passive original-depot snapshots only; original arrival predicate and 6900/7000-tick limits remain authoritative");
                row.put("fixture_tick",tick);row.put("stage",stage);row.put("departed",departed);row.put("destination",reached);row.put("returned",returned);row.put("airborne",airborne);
                row.put("minimum_on_route_x",finite(min));row.put("maximum_on_route_x",finite(max));row.put("maximum_samples",MAX_SAMPLES);row.put("sample_spacing",SAMPLE_SPACING);
                row.put("terminal_sample_exception",6900);row.put("maximum_marks",MAX_MARKS);row.put("maximum_vehicles_per_sample",MAX_VEHICLES);
                row.put("observation_error",observationError);row.put("marks",marks);row.put("samples",samples);row.put("truncated_for_byte_limit",false);
                var gson=new com.google.gson.Gson();String json=gson.toJson(row);byte[] bytes=(json+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                while(bytes.length>MAX_BYTES&&samples.size()>2){samples.remove(1);row.put("truncated_for_byte_limit",true);json=gson.toJson(row);bytes=(json+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);}
                if(bytes.length>MAX_BYTES){LOGGER.warn("HG_NATIVE_AIRPLANE_TRACE_UNAVAILABLE reason=byte_limit");return;}
                LOGGER.warn("HG_NATIVE_AIRPLANE_RETURN_FAILURE {}",json);
                java.nio.file.Files.write(java.nio.file.Path.of("native-airplane-failure.json"),bytes,java.nio.file.StandardOpenOption.CREATE_NEW,java.nio.file.StandardOpenOption.WRITE);
            }catch(java.io.IOException|RuntimeException|LinkageError failure){LOGGER.warn("HG_NATIVE_AIRPLANE_TRACE_UNAVAILABLE reason={}",failure.getClass().getSimpleName());}
        }
    }
    /** Bounded read-only AIRPLANE observation. Uses the original head and arrival results;
     * never calls a simulation, path-cache, serialization or arrival operation again. */
    private static final class AirplaneRouteObservation {
        private static final int MAX_SAMPLES=64,FIRST_SAMPLES=4,MAX_PATHS=4,MAX_PATH_SEGMENTS=48,MAX_BYTES=64*1024;
        private static final String[] VEHICLE_FIELDS={"speed","railProgress","elapsedDwellTime","nextStoppingIndexAto",
                "nextStoppingIndexManual","departureIndex","sidingDepartureTime","stoppingCooldown","doorCooldown",
                "lastMovementMillis","deviation","deviationSpeedAdjustment"};
        final net.minecraft.server.level.ServerLevel level;final org.mtr.core.simulation.Simulator simulator;
        final long startedMillis,startedTick;final List<Map<String,Object>> samples=new ArrayList<>();
        final Map<String,Object> paths=new LinkedHashMap<>();final Map<String,java.lang.reflect.Field> fields=new HashMap<>();
        Map<String,Object> firstPathReady,firstDeployRequestReturned,firstVehicleObserved;
        String previousKey="";int observations,droppedSamples,errors,omittedPaths;boolean finished;
        AirplaneRouteObservation(net.minecraft.server.level.ServerLevel level,org.mtr.core.simulation.Simulator simulator){
            this.level=level;this.simulator=simulator;startedMillis=simulator.getCurrentMillis();startedTick=level.getGameTime();
        }
        Map<String,Object> timing(int tick){
            var row=new LinkedHashMap<String,Object>();row.put("fixture_tick",tick);
            row.put("game_tick",level.getGameTime());row.put("native_millis",simulator.getCurrentMillis());return row;
        }
        void pathReadyForDeploy(int tick){
            if(finished||firstPathReady!=null)return;
            try{firstPathReady=timing(tick);}catch(RuntimeException|LinkageError unavailable){errors++;}
        }
        void instantDeployRequestReturned(int tick){
            if(finished||firstDeployRequestReturned!=null)return;
            // The existing request returned; this is not a native deployment acknowledgement.
            try{firstDeployRequestReturned=timing(tick);}catch(RuntimeException|LinkageError unavailable){errors++;}
        }
        void observe(Vehicle vehicle,Vehicle.PositionAndTiltAngle head,int tick,long origin,long destination,
                boolean atDestination,boolean atOrigin,boolean reached,boolean returned){
            if(finished)return;observations++;
            try{
                if(firstVehicleObserved==null)firstVehicleObserved=timing(tick);
                var extra=vehicle.vehicleExtraData;
                String key=vehicle.getId()+":"+vehicle.getIsOnRoute()+":"+vehicle.isMoving()+":"+extra.getStopIndex()+":"
                        +extra.getDoorMultiplier()+":"+extra.getPreviousPlatformId()+":"+extra.getThisPlatformId()+":"
                        +extra.getNextPlatformId()+":"+reached+":"+returned;
                if(key.equals(previousKey)&&tick%200!=0&&tick!=6900)return;
                previousKey=key;
                String identity=Long.toString(vehicle.getId());
                if(!paths.containsKey(identity)){
                    if(paths.size()<MAX_PATHS){
                        var segments=new ArrayList<Map<String,Object>>();
                        for(int i=0;i<Math.min(MAX_PATH_SEGMENTS,extra.immutablePath.size());i++){
                            var p=extra.immutablePath.get(i);var segment=new LinkedHashMap<String,Object>();
                            segment.put("index",i);segment.put("saved_rail_id",Long.toString(p.getSavedRailBaseId()));
                            segment.put("start_distance",p.getStartDistance());segment.put("end_distance",p.getEndDistance());
                            segment.put("dwell_millis",p.getDwellTime());segment.put("stop_index",p.getStopIndex());
                            segment.put("ordered_position_1",position(p.getOrderedPosition1()));segment.put("ordered_position_2",position(p.getOrderedPosition2()));
                            segments.add(segment);
                        }
                        paths.put(identity,Map.of("native_path_size",extra.immutablePath.size(),"segments",segments,
                                "omitted_segments",Math.max(0,extra.immutablePath.size()-MAX_PATH_SEGMENTS)));
                    }else omittedPaths++;
                }
                var row=new LinkedHashMap<String,Object>();row.put("fixture_tick",tick);row.put("game_tick",level.getGameTime());
                row.put("day_time",level.getDayTime());row.put("native_millis",simulator.getCurrentMillis());row.put("vehicle",identity);
                row.put("origin_platform",Long.toString(origin));row.put("destination_platform",Long.toString(destination));
                row.put("on_route",vehicle.getIsOnRoute());row.put("moving",vehicle.isMoving());row.put("reversed",vehicle.getReversed());
                row.put("original_destination_match",atDestination);row.put("original_origin_match",atOrigin);
                row.put("destination_seen",reached);row.put("origin_return_seen",returned);
                row.put("head",head==null?null:List.of(head.position().x(),head.position().y(),head.position().z()));
                row.put("door_multiplier",extra.getDoorMultiplier());row.put("stopping_point",extra.getStoppingPoint());row.put("stop_index",extra.getStopIndex());
                row.put("previous_platform",Long.toString(extra.getPreviousPlatformId()));row.put("this_platform",Long.toString(extra.getThisPlatformId()));row.put("next_platform",Long.toString(extra.getNextPlatformId()));
                row.put("previous_route",Long.toString(extra.getPreviousRouteId()));row.put("this_route",Long.toString(extra.getThisRouteId()));row.put("next_route",Long.toString(extra.getNextRouteId()));
                row.put("speed_target",extra.getSpeedTarget());row.put("power_level",extra.getPowerLevel());
                var raw=new LinkedHashMap<String,Object>();for(String name:VEHICLE_FIELDS)raw.put(name,field(vehicle,name));row.put("native_scalar_fields",raw);
                if(samples.size()==MAX_SAMPLES){samples.remove(FIRST_SAMPLES);droppedSamples++;}samples.add(row);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){errors++;}
        }
        Object field(Vehicle vehicle,String name)throws ReflectiveOperationException{
            var field=fields.get(name);
            if(field==null){
                Class<?> type=Vehicle.class;
                while(type!=null){try{field=type.getDeclaredField(name);break;}catch(NoSuchFieldException missing){type=type.getSuperclass();}}
                if(field==null)throw new NoSuchFieldException(name);field.setAccessible(true);fields.put(name,field);
            }
            return field.get(vehicle);
        }
        void finish(String outcome,int tick,int stage,boolean departed,boolean reached,boolean returned,boolean airborne){
            if(finished)return;finished=true;
            try{
                var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("kind","original_native_airplane_route_observation");
                result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));result.put("outcome",outcome);
                result.put("scope","Original native AIRPLANE route; immutable path/scalar reads and already-invoked arrival predicates only. No deadline or acceptance change.");
                result.put("fixture_tick",tick);result.put("stage",stage);result.put("departed",departed);result.put("destination_seen",reached);
                result.put("origin_return_seen",returned);result.put("airborne",airborne);result.put("original_return_bound_ticks",6900);
                result.put("start_native_millis",startedMillis);result.put("end_native_millis",simulator.getCurrentMillis());
                result.put("start_game_tick",startedTick);result.put("end_game_tick",level.getGameTime());result.put("observations",observations);
                result.put("first_path_ready_callback",firstPathReady);
                result.put("first_instant_deploy_request_returned",firstDeployRequestReturned);
                result.put("first_vehicle_observed",firstVehicleObserved);
                result.put("deploy_timing_scope","Existing request return only; no native deployment acknowledgement.");
                result.put("sample_limit",MAX_SAMPLES);result.put("first_sample_limit",FIRST_SAMPLES);result.put("tail_sample_limit",MAX_SAMPLES-FIRST_SAMPLES);
                result.put("observer_errors",errors);result.put("omitted_vehicle_paths",omittedPaths);
                result.put("paths",paths);result.put("samples",samples);result.put("dropped_samples",droppedSamples);
                byte[] bytes=encode(result);
                while(bytes.length>MAX_BYTES&&samples.size()>FIRST_SAMPLES+1){
                    samples.remove(FIRST_SAMPLES);droppedSamples++;result.put("dropped_samples",droppedSamples);bytes=encode(result);
                }
                if(bytes.length>MAX_BYTES){unavailable("byte_limit");return;}
                var directory=java.nio.file.Path.of("").toAbsolutePath().normalize().getFileName().toString();
                var path=java.nio.file.Path.of("..","modern-native-evidence",directory+"-airplane-route-observation.json");
                java.nio.file.Files.createDirectories(path.getParent());java.nio.file.Files.write(path,bytes);
                System.getLogger(NativeTransportMtrGameTests.class.getName()).log(System.Logger.Level.WARNING,
                        "HG_NATIVE_AIRPLANE_ROUTE_OBSERVATION "+new String(bytes,java.nio.charset.StandardCharsets.UTF_8).trim());
            }catch(java.io.IOException|RuntimeException|LinkageError failure){unavailable(failure.getClass().getSimpleName());}
        }
        static byte[] encode(Map<String,Object> value){return (new com.google.gson.Gson().toJson(value)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);}
        static List<Long> position(Position p){return List.of(p.getX(),p.getY(),p.getZ());}
        static void unavailable(String reason){System.getLogger(NativeTransportMtrGameTests.class.getName()).log(System.Logger.Level.WARNING,"HG_NATIVE_AIRPLANE_ROUTE_OBSERVATION_UNAVAILABLE "+reason);}
    }
    @SuppressWarnings("unchecked")
    private static void verifyPacketAuthorityAndNativeDiskReopen(GameTestHelper helper,org.mtr.core.simulation.Simulator simulator,Depot depot,String key,Position s1,Position s2)throws Exception{
        // A native server packet is tested against one owned depot, without pretending this isolated fixture proves world generation.
        var box=new com.huntersandgates.city.infrastructure.InfrastructurePlan.Footprint((int)s1.getX(),(int)s1.getZ()-8,(int)s1.getX()+63,(int)s1.getZ()+23);
        var facility=new com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility("f/0/0/rail_depot/0",new com.huntersandgates.transport.RoadNetworkPlan.SiteKey(0,0),com.huntersandgates.city.infrastructure.FacilityKind.RAIL_DEPOT,box,147,net.minecraft.core.Direction.WEST,com.huntersandgates.city.infrastructure.InfrastructurePlan.TEMPLATE_POLICY,List.of());
        var rail=MtrNativeAdapter.straight(s1,s2,TransportMode.TRAIN,false,true);
        var stop=new com.huntersandgates.transport.service.RailInfrastructurePlan.Stop(key,facility,s1,s2,rail,true);
        var pc=com.huntersandgates.transport.service.RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);pc.setAccessible(true);
        var plan=(com.huntersandgates.transport.service.RailInfrastructurePlan)pc.newInstance("a".repeat(64),List.of(stop),List.of(),List.of(),Map.of());
        Class<?> checkpointType=Class.forName("com.huntersandgates.transport.service.RailInfrastructureServer$Checkpoint");
        var cc=checkpointType.getDeclaredConstructor(String.class,boolean.class,net.minecraft.nbt.CompoundTag.class);cc.setAccessible(true);Object checkpoint=cc.newInstance(plan.fingerprint(),false,null);
        Class<?> activeType=Class.forName("com.huntersandgates.transport.service.RailInfrastructureServer$Active");var ac=activeType.getDeclaredConstructor(com.huntersandgates.transport.service.RailInfrastructurePlan.class,checkpointType);ac.setAccessible(true);
        var field=com.huntersandgates.transport.service.RailInfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);Map<Object,Object> active=(Map<Object,Object>)field.get(null);
        Object previous=active.put(helper.getLevel(),ac.newInstance(plan,checkpoint));
        try(var player=TestHunters.unawakened(helper)){
            Siding siding=depot.savedRails.iterator().next();List<Vehicle> fleet=new ArrayList<>();siding.iterateVehicles(fleet::add);Vehicle vehicle=fleet.getFirst();
            var update=new UpdateVehicleRidingEntities(siding.getId(),vehicle.getId());update.add(new VehicleRidingEntity(player.player.getUUID(),0,0,0,0,false,false,false,false,false,false,false));
            String json=Utilities.getJsonObjectFromData(update).toString();
            player.drainOutboundPackets();
            var authoritative=player.player.position();
            helper.assertFalse(com.huntersandgates.transport.service.MtrTicketGuard.allowPacket(player.player,json),"A player without a paid current ticket cannot board an owned native fleet");
            var denial=player.drainOutboundPackets();
            var corrections=denial.stream().filter(packet->packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket)
                    .map(packet->(net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket)packet).toList();
            helper.assertTrue(corrections.size()==1&&corrections.getFirst().getX()==authoritative.x
                    &&corrections.getFirst().getY()==authoritative.y&&corrections.getFirst().getZ()==authoritative.z,
                    "An unauthenticated native boarding is corrected only to its current authoritative position");
            helper.assertTrue(denial.stream().anyMatch(packet->packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload
                    &&payload.payload() instanceof com.huntersandgates.transport.service.TransportPassengerNetwork.Rejected rejected
                    &&rejected.vehicle()==vehicle.getId()),"The rejected exact native vehicle receives a remount denial, not a normal destination exit");
            helper.assertTrue(player.player.position().equals(authoritative),"Rejected boarding cannot grant travel to another destination");
            player.player.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(corrections.getFirst().getId()));
            var forged=new UpdateVehicleRidingEntities(siding.getId(),vehicle.getId());forged.add(new VehicleRidingEntity(UUID.randomUUID(),0,0,0,0,false,false,false,false,false,false,false));
            helper.assertFalse(com.huntersandgates.transport.service.MtrTicketGuard.allowPacket(player.player,Utilities.getJsonObjectFromData(forged).toString()),"Native passenger packets cannot name another identity");
            var sender=new org.mtr.packet.PacketBufferSender();sender.writeString(json);sender.writeBoolean(false);int[] received={0};
            sender.send(bytes->org.mtr.packet.PacketBufferReceiver.receive(bytes,buffer->{received[0]++;new org.mtr.packet.PacketUpdateVehicleRidingEntities(buffer).runServer(player.player.server,player.player);},Runnable::run),Runnable::run);
            var ridersField=MTR.class.getDeclaredField("RIDING_PLAYERS");ridersField.setAccessible(true);
            // An existing native rider is a separate source. Rejecting another
            // vehicle cannot revoke its registry, flags or position protocol.
            MTR.updateRidingEntity(player.player,false);
            com.huntersandgates.transport.service.mixin.MtrMainAccessor.huntersgates$updatePlayer(player.player,true);
            player.drainOutboundPackets();
            try{
                helper.assertFalse(com.huntersandgates.transport.service.MtrTicketGuard.allowPacket(player.player,json),"The stale request is still denied");
                helper.assertTrue(((Map<?,?>)ridersField.get(null)).containsKey(player.player.getUUID())
                        &&player.player.isNoGravity()&&player.player.noPhysics,"A different existing native passenger retains its source-owned movement mode");
                helper.assertTrue(player.drainOutboundPackets().stream().noneMatch(packet->packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
                        ||packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload
                        &&payload.payload() instanceof com.huntersandgates.transport.service.TransportPassengerNetwork.Rejected),
                        "A stale foreign-body denial sends no position correction or revocation to the existing native passenger");
            }finally{MTR.updateRidingEntity(player.player,true);}

            helper.assertTrue(received[0]==1&&!((Map<?,?>)ridersField.get(null)).containsKey(player.player.getUUID()),"The actual native packet mixin rejects unpaid boarding before native no-physics riding is enabled");
            // An existing native rider is a separate source. Rejecting another
            // vehicle cannot revoke its registry, flags or position protocol.
            MTR.updateRidingEntity(player.player,false);
            com.huntersandgates.transport.service.mixin.MtrMainAccessor.huntersgates$updatePlayer(player.player,true);
            player.drainOutboundPackets();
            try{
                helper.assertFalse(com.huntersandgates.transport.service.MtrTicketGuard.allowPacket(player.player,json),"The stale request is still denied");
                helper.assertTrue(((Map<?,?>)ridersField.get(null)).containsKey(player.player.getUUID())
                        &&player.player.isNoGravity()&&player.player.noPhysics,"A different existing native passenger retains its source-owned movement mode");
                helper.assertTrue(player.drainOutboundPackets().stream().noneMatch(packet->packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
                        ||packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload
                        &&payload.payload() instanceof com.huntersandgates.transport.service.TransportPassengerNetwork.Rejected),
                        "A stale foreign-body denial sends no position correction or revocation to the existing native passenger");
            }finally{MTR.updateRidingEntity(player.player,true);}

        }finally{active.remove(helper.getLevel());if(previous!=null)active.put(helper.getLevel(),previous);}
        Map<Long,String> before=new TreeMap<>();for(Siding siding:depot.savedRails)siding.iterateVehicles(v->before.put(v.getId(),Utilities.getJsonObjectFromData(v).toString()));
        long clock=simulator.getCurrentMillis();simulator.stop();
        var reopened=new org.mtr.core.simulation.Simulator(simulator.dimension,simulator.dimensions,helper.getLevel().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("mtr"),false);
        Map<Long,String> after=new TreeMap<>();var savedDepot=reopened.depotIdMap.get(depot.getId());for(Siding siding:savedDepot.savedRails)siding.iterateVehicles(v->after.put(v.getId(),Utilities.getJsonObjectFromData(v).toString()));
        helper.assertTrue(!before.isEmpty()&&before.equals(after),"Real native disk save and constructor reload preserve every fleet ID, position, speed and dwell counter");
        helper.assertTrue(reopened.getCurrentMillis()==clock,"Closed-world native time is restored unchanged by the constructor");
        reopened.tick();helper.assertTrue(reopened.getCurrentMillis()==clock+50,"A reopened native fleet advances one game quantum, never wall-time catch-up");
        helper.assertTrue(simulator.getCurrentMillis()==clock,"The test reload is unscheduled and cannot tick the live authoritative simulator");
    }

}
