package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.*;
import org.mtr.core.operation.DeleteDataRequest;

/** Native simulator dispatch proof. Natural-water admission and physical quay
 * construction are separately exercised by the coastal rendered gate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportDispatchGameTests {
    private static final long RETURN_GRACE_MILLIS=10_000,MAX_TIMETABLE_BUDGET_MILLIS=540_000;
    @GameTest(template="empty",batch="huntersgates_native_ferry_dispatch",timeoutTicks=12000)
    public static void twoNativeFerryDepotsShareOneRouteAndEachReturnsWithoutOpposingTraffic(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper);int[] ticks={0};boolean[] closed={false};Set<Long> departed=new HashSet<>(),returned=new HashSet<>(),identities=new HashSet<>();
        Map<Long,Long> circuitMillis=new HashMap<>(),departureMillis=new HashMap<>();long[] completionDeadline={Long.MAX_VALUE};
        helper.onEachTick(()->{
            if(closed[0])return;
            try{
                ticks[0]++;var simulator=MtrNativeAdapter.simulator(fixture.level).orElseThrow();var fleet=MtrJourneyServer.fleet(simulator,fixture.plan);
                helper.assertTrue(fleet.values().stream().filter(Vehicle::getIsOnRoute).count()<=1,
                        "Native public ferry depots never place opposing boats on the same bidirectional route");
                if(RailInfrastructureServer.nativeReady(fixture.level)){
                    helper.assertTrue(fleet.size()==2,"Both real native ferry depots retain their finite vessel");
                    if(identities.isEmpty()){
                        identities.addAll(fleet.keySet());
                        var nativeSchedules=new ArrayList<NativeTimetableBound.Schedule>();
                        for(var vehicle:fleet.values()){
                            var schedule=fixture.nativeSchedule(vehicle);
                            circuitMillis.put(vehicle.getId(),schedule.circuitMillis());
                            nativeSchedules.add(schedule.boundSchedule());
                        }
                        helper.assertTrue(nativeSchedules.stream().mapToInt(s->s.departures().size()).sum()<=4096,
                                "Actual native departure rows fit the rendered receipt bound without truncation");
                        var bound=NativeTimetableBound.calculate(simulator.getCurrentMillis(),nativeSchedules);long budget=bound.budgetMillis();
                        // Finite max-one-vessel sidings retain their real native
                        // slots. Either vessel may depart first; each can wait
                        // at most its cyclic slot gap, then run its full circuit.
                        helper.assertTrue(budget>0&&budget<=MAX_TIMETABLE_BUDGET_MILLIS,"The real generated ferry timetable stays within the fixed native test budget");
                        completionDeadline[0]=bound.deadlineMillis();
                        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FERRY_TIMETABLE ready_tick={} budget_ms={} {}",ticks[0],budget,fixture.nativeTimetables());
                    }
                    helper.assertTrue(fleet.keySet().equals(identities),"Waiting and returning retain the same native ferry IDs");
                    for(var vehicle:fleet.values()){
                        if(vehicle.getIsOnRoute()){
                            if(departed.add(vehicle.getId())){
                                departureMillis.put(vehicle.getId(),simulator.getCurrentMillis());
                                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FERRY_TIMETABLE departed_tick={} vehicle={} {}",ticks[0],vehicle.getId(),fixture.nativeTimetables());
                            }
                            if(!returned.contains(vehicle.getId()))helper.assertTrue(simulator.getCurrentMillis()-departureMillis.get(vehicle.getId())<=circuitMillis.get(vehicle.getId())+RETURN_GRACE_MILLIS,
                                    "Each original ferry physically returns within its own native circuit duration and bounded stopping grace");
                        }
                        else if(departed.contains(vehicle.getId())){
                            var siding=simulator.sidingIdMap.get(vehicle.vehicleExtraData.getSidingId());
                            var stop=fixture.plan.stops().stream().filter(s->s.depot()&&siding.containsPos(s.inside())&&siding.containsPos(s.entrance())).findFirst().orElseThrow();
                            var head=vehicle.getHeadPositionAndTiltAngle().position();
                            helper.assertTrue(head.x()>=Math.min(stop.inside().getX(),stop.entrance().getX())-2
                                            &&head.x()<=Math.max(stop.inside().getX(),stop.entrance().getX())+2&&Math.abs(head.z()-stop.inside().getZ())<2,
                                    "Each original ferry completes its actual native roundtrip before returning to its own siding");
                            if(returned.add(vehicle.getId()))com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FERRY_TIMETABLE returned_tick={} vehicle={} {}",ticks[0],vehicle.getId(),fixture.nativeTimetables());
                        }
                    }
                    if(returned.size()==2){
                        helper.assertTrue(simulator.getCurrentMillis()<=completionDeadline[0],"Both actual native circuits finish inside the same frozen timetable bound used by rendered ferry boarding");
                        helper.assertTrue(fixture.level.getChunkSource().getChunkNow(Fixture.X>>4,Fixture.Z>>4)==null,
                                "Unobserved native ferry dispatch never loads remote world chunks");
                        closed[0]=true;fixture.close();helper.succeed();return;
                    }
                }
                if(ticks[0]%800==0)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FERRY_TIMETABLE observed_tick={} {}",ticks[0],fixture.nativeTimetables());
                if(identities.isEmpty()&&ticks[0]>=1000)helper.fail("Real native ferry paths and finite timetable did not initialize within 1000 ticks");
                if(simulator.getCurrentMillis()>=completionDeadline[0]||ticks[0]>=11900){
                    com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_FERRY_DIAGNOSTICS tick={} departed={} returned={} {}",ticks[0],departed,returned,fixture.nativeTimetables());
                    helper.fail("Native ferry dispatch did not complete: ready="+RailInfrastructureServer.status(fixture.level)+", departed="+departed.size()+", returned="+returned.size());
                }
            }catch(Exception|Error failure){closed[0]=true;fixture.close();if(failure instanceof RuntimeException r)throw r;if(failure instanceof Error e)throw e;throw new AssertionError(failure);}
        });
    }
    /** Diagnostic control for a legitimate wait beyond the rendered rail step's
     * unchanged 240-second limit. Real native registration builds the finite
     * circuits and timetable; production admission alone selects departures.
     * Remote synthetic track is deliberately not rendered boarding evidence. */
    @GameTest(template="empty",batch="huntersgates_native_train_rotation",timeoutTicks=60000)
    public static void actualNativeTrainRotationWaitsOver240SecondsThenReachesThePublicPlatform(GameTestHelper helper)throws Exception{
        var fixture=new TrainRotationFixture(helper);boolean[] closed={false},destinationSeen={false},returnSeen={false},longReturned={false};
        int[] ticks={0};long[] entryMillis={-1},entryTick={-1},longDeparture={-1},returnedMillis={-1};
        long[] entryDeadline={Long.MAX_VALUE},waitDeadline={Long.MAX_VALUE};
        Set<Long> identities=new HashSet<>();List<Map<String,Object>>[] frozen=new List[]{List.of()};
        helper.onEachTick(()->{
            if(closed[0])return;
            try{
                ticks[0]++;var simulator=MtrNativeAdapter.simulator(fixture.level).orElseThrow();long now=simulator.getCurrentMillis();
                var fleet=MtrJourneyServer.fleet(simulator,fixture.plan);
                helper.assertTrue(fleet.values().stream().filter(Vehicle::getIsOnRoute).count()<=1,
                        "The unchanged native single-track owner never admits opposing trains");
                if(!RailInfrastructureServer.nativeReady(fixture.level)){
                    if(ticks[0]>=1000)helper.fail("Native TRAIN rotation did not initialize: "+RailInfrastructureServer.status(fixture.level));return;
                }
                helper.assertTrue(fleet.size()==2,"Both finite native TRAIN depots retain one real vehicle");
                Vehicle shortTrain=fixture.vehicle(fixture.shortDepot),longTrain=fixture.vehicle(fixture.longDepot);
                if(identities.isEmpty()){
                    identities.addAll(fleet.keySet());frozen[0]=fixture.schedules();
                    entryDeadline[0]=NativeTimetableBound.calculate(now,fixture.boundSchedules()).deadlineMillis();
                    fixture.log("ready",ticks[0],Map.of("schedules",frozen[0],"entry_deadline_native_millis",entryDeadline[0]));
                }
                helper.assertTrue(fleet.keySet().equals(identities),"The native rotation retains both original train identities");
                if(ticks[0]%200==0){
                    helper.assertTrue(fixture.schedules().equals(frozen[0]),"Native routes, circuits, fleet and departure slots remain frozen");
                    fixture.log("observed",ticks[0],Map.of("entry_native_millis",entryMillis[0]));
                }
                var extra=longTrain.vehicleExtraData;
                if(entryMillis[0]<0){
                    if(longTrain.getIsOnRoute()&&!longTrain.isMoving()&&extra.getDoorMultiplier()>0
                            &&extra.getThisPlatformId()==fixture.destinationId()&&extra.getThisRouteId()==fixture.publicRoute)
                        destinationSeen[0]=true;
                    if(destinationSeen[0]&&longTrain.getIsOnRoute()&&!longTrain.isMoving()&&extra.getDoorMultiplier()>0
                            &&extra.getThisPlatformId()==fixture.originId())
                        returnSeen[0]=true;
                    if(returnSeen[0]&&longTrain.getIsOnRoute()&&longTrain.isMoving()&&extra.getDoorMultiplier()<=0
                            &&extra.getThisPlatformId()==fixture.originId()&&extra.getThisRouteId()!=fixture.publicRoute
                            &&extra.getNextRouteId()!=fixture.publicRoute){
                        helper.assertFalse(shortTrain.getIsOnRoute(),"The short public train is in its actual siding while the long circuit occupies the component");
                        entryMillis[0]=now;entryTick[0]=fixture.level.getGameTime();longDeparture[0]=longTrain.getDepartureIndex();
                        var bound=NativeTimetableBound.calculate(now,fixture.boundSchedules());waitDeadline[0]=bound.deadlineMillis();
                        fixture.log("wait_entry",ticks[0],Map.of("entry_native_millis",now,"entry_server_tick",entryTick[0],
                                "native_budget_millis",bound.budgetMillis(),"native_deadline_millis",bound.deadlineMillis(),
                                "scope","The requested public stop has already passed; no clock, vehicle, route or timetable mutation"));
                    }else if(now>=entryDeadline[0])helper.fail("The long native train did not complete its public visit within the frozen rotation bound");
                    return;
                }
                long elapsed=now-entryMillis[0];
                helper.assertTrue(Math.abs(elapsed-(fixture.level.getGameTime()-entryTick[0])*50)<=50,
                        "The observed wait advances only through actual 50ms Minecraft-owned native quanta");
                if(!longReturned[0]){
                    if(longTrain.getIsOnRoute()){
                        helper.assertTrue(longTrain.getDepartureIndex()==longDeparture[0],"The long train continues its same original native circuit");
                        helper.assertFalse(shortTrain.getIsOnRoute(),"The short train cannot depart into the occupied single-track component");
                    }else{
                        longReturned[0]=true;returnedMillis[0]=now;
                        fixture.assertAtSiding(helper,longTrain,fixture.longDepot);
                        fixture.log("long_returned",ticks[0],Map.of("elapsed_native_millis",elapsed,"entry_native_millis",entryMillis[0]));
                    }
                }
                if(fixture.publicStop(shortTrain)||fixture.publicStop(longTrain)){
                    helper.assertTrue(elapsed>240_000,"This control must observe a real valid wait longer than the unchanged rendered rail step limit");
                    helper.assertTrue(longReturned[0]&&fixture.publicStop(shortTrain),"After the long native return, the other original train must reach the requested public stop");
                    helper.assertTrue(now<=waitDeadline[0],"The real public stop occurs before the frozen finite timetable bound");
                    helper.assertTrue(fixture.schedules().equals(frozen[0]),"Success cannot change a timetable, route, fleet or path identity");
                    helper.assertTrue(fixture.level.getChunkSource().getChunkNow(TrainRotationFixture.X>>4,TrainRotationFixture.Z>>4)==null,
                            "Native timetable observation never loads the remote Minecraft track chunks");
                    fixture.log("public_stop",ticks[0],Map.of("elapsed_native_millis",elapsed,"entry_native_millis",entryMillis[0],
                            "long_returned_native_millis",returnedMillis[0],"public_vehicle",Long.toString(shortTrain.getId()),
                            "native_deadline_millis",waitDeadline[0],"unchanged_rendered_step_limit_millis",240_000));
                    closed[0]=true;fixture.close();helper.succeed();return;
                }
                if(now>=waitDeadline[0]||ticks[0]>=59900)helper.fail("The finite native TRAIN rotation failed to reach its public stop");
            }catch(Exception|Error failure){closed[0]=true;fixture.close();if(failure instanceof RuntimeException r)throw r;if(failure instanceof Error e)throw e;throw new AssertionError(failure);}
        });
    }
    private record NativeSchedule(long circuitMillis,long maximumGapMillis,NativeTimetableBound.Schedule boundSchedule){}

    /** Four real native platforms in a line. Country zero's short depot serves
     * A-B-A; country one's distant depot receives A-B-A, B-C-B and C-D-C plus
     * the same ordinary NativeServiceSequencer positioning routes as production. */
    private static final class TrainRotationFixture implements AutoCloseable {
        static final int X=1_312_000,Z=1_312_000,Y=160;
        final NativeSocietyCityLifeGameTests.Fixture society;final ServerLevel level;final RailInfrastructurePlan plan;
        final RailInfrastructurePlan.Stop origin,destination,shortDepot,longDepot;final long publicRoute;
        final Map<ServerLevel,Object> active;final Object previous;boolean closed;
        final java.lang.reflect.Field departures;final java.lang.reflect.Method duration,interval;
        @SuppressWarnings("unchecked") TrainRotationFixture(GameTestHelper helper)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;
            var a=stop(facility(0,81,X),X,false);var b=stop(facility(1,82,X+1200),X+1200,false);
            var c=stop(facility(1,83,X+2100),X+2100,false);var d=stop(facility(1,84,X+3000),X+3000,false);
            origin=a;destination=b;shortDepot=stop(a.facility(),X-64,true);longDepot=stop(d.facility(),X+3064,true);
            var stops=List.of(shortDepot,a,b,c,d,longDepot);var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();
            var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
            for(var stop:stops)put.invoke(null,tracks,stop.track());
            for(int index=1;index<stops.size();index++){
                Position start=stops.get(index-1).entrance(),end=stops.get(index).inside();
                // Preserve production's maximum 256m native span. Subdividing
                // a straight connection adds no stop or timetable operation.
                while(start.getX()<end.getX()){
                    Position next=new Position(Math.min(start.getX()+240,end.getX()),Y,Z);
                    put.invoke(null,tracks,MtrNativeAdapter.straight(start,next,TransportMode.TRAIN,false,false));start=next;
                }
            }
            var links=List.of(new RailInfrastructurePlan.Link("mtr/native_train_rotation/depot_a",shortDepot.id(),a.id(),64,List.of()),
                    new RailInfrastructurePlan.Link("mtr/native_train_rotation/ab",a.id(),b.id(),1200,List.of()),
                    new RailInfrastructurePlan.Link("mtr/native_train_rotation/bc",b.id(),c.id(),900,List.of()),
                    new RailInfrastructurePlan.Link("mtr/native_train_rotation/cd",c.id(),d.id(),900,List.of()),
                    new RailInfrastructurePlan.Link("mtr/native_train_rotation/depot_d",d.id(),longDepot.id(),64,List.of()));
            publicRoute=MtrNativeAdapter.stableId("route/"+links.get(1).id());
            var constructor=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);constructor.setAccessible(true);
            plan=(RailInfrastructurePlan)constructor.newInstance("e".repeat(64),stops,links,List.of(),tracks);
            var field=RailInfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,Object>)field.get(null);
            Class<?> checkpoint=Class.forName(RailInfrastructureServer.class.getName()+"$Checkpoint");var cc=checkpoint.getDeclaredConstructor(String.class,boolean.class,CompoundTag.class);cc.setAccessible(true);
            Class<?> holder=Class.forName(RailInfrastructureServer.class.getName()+"$Active");var ac=holder.getDeclaredConstructor(RailInfrastructurePlan.class,checkpoint);ac.setAccessible(true);
            previous=active.put(level,ac.newInstance(plan,cc.newInstance(plan.fingerprint(),false,null)));
            departures=Siding.class.getDeclaredField("departures");departures.setAccessible(true);
            duration=Siding.class.getDeclaredMethod("getJourneyTime");duration.setAccessible(true);
            interval=Siding.class.getDeclaredMethod("getRepeatInterval",long.class);interval.setAccessible(true);
        }
        private static InfrastructurePlan.Facility facility(int country,int index,int x){
            return new InfrastructurePlan.Facility("f/"+country+"/0/rail_station/"+index,new SiteKey(country,0),FacilityKind.RAIL_STATION,
                    new InfrastructurePlan.Footprint(x,Z,x+47,Z+47),Y-1,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of());
        }
        private static RailInfrastructurePlan.Stop stop(InfrastructurePlan.Facility facility,int x,boolean depot){
            Position a=new Position(x,Y,Z),b=a.offset(32,0,0);
            return new RailInfrastructurePlan.Stop((depot?"depot/":"")+facility.id(),facility,a,b,
                    MtrNativeAdapter.straight(a,b,TransportMode.TRAIN,!depot,depot),depot);
        }
        Vehicle vehicle(RailInfrastructurePlan.Stop stop){
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();var depot=simulator.depotIdMap.get(MtrNativeAdapter.stableId("depot/"+stop.id()));
            var vehicles=new ArrayList<Vehicle>();for(var siding:depot.savedRails)siding.iterateVehicles(vehicles::add);
            if(vehicles.size()!=1)throw new AssertionError("Finite native depot does not retain exactly one train");return vehicles.getFirst();
        }
        long originId(){return platform(origin).getId();}long destinationId(){return platform(destination).getId();}
        Platform platform(RailInfrastructurePlan.Stop stop){return MtrNativeAdapter.simulator(level).orElseThrow().platforms.stream()
                .filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).findFirst().orElseThrow();}
        boolean publicStop(Vehicle vehicle){var e=vehicle.vehicleExtraData;return vehicle.getIsOnRoute()&&!vehicle.isMoving()&&e.getDoorMultiplier()>0
                &&e.getThisPlatformId()==originId()&&e.getNextPlatformId()==destinationId()
                &&(e.getThisRouteId()==publicRoute||e.getNextRouteId()==publicRoute);}
        List<NativeTimetableBound.Schedule> boundSchedules()throws ReflectiveOperationException{
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();var result=new ArrayList<NativeTimetableBound.Schedule>();
            for(var stop:List.of(shortDepot,longDepot)){
                var vehicle=vehicle(stop);var siding=simulator.sidingIdMap.get(vehicle.vehicleExtraData.getSidingId());
                var raw=(org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList)departures.get(siding);var slots=new ArrayList<Long>();for(long value:raw)slots.add(value);
                result.add(new NativeTimetableBound.Schedule(siding.getId(),(Long)duration.invoke(siding),(Long)interval.invoke(siding,0L),slots,vehicle.getIsOnRoute(),true));
            }return List.copyOf(result);
        }
        List<Map<String,Object>> schedules()throws ReflectiveOperationException{
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();var result=new ArrayList<Map<String,Object>>();
            for(var schedule:boundSchedules()){
                var siding=simulator.sidingIdMap.get(schedule.siding());var depot=simulator.depots.stream().filter(d->d.savedRails.contains(siding)).findFirst().orElseThrow();
                if(depot.getRepeatInfinitely()||depot.getUseRealTime()||depot.savedRails.size()!=1||siding.getIsManual()||siding.getMaxVehicles()!=1
                        ||siding.getTransportMode()!=TransportMode.TRAIN||siding.getVehicleCars().isEmpty()||!depot.getRouteIds().contains(publicRoute))
                    throw new AssertionError("Native TRAIN control no longer has an unchanged finite shared timetable");
                var routes=new ArrayList<Map<String,Object>>();for(long routeId:depot.getRouteIds()){
                    var route=simulator.routeIdMap.get(routeId);var platforms=route.getRoutePlatforms().stream().map(p->Long.toString(p.getPlatform().getId())).toList();
                    routes.add(Map.of("route",Long.toString(routeId),"platforms",platforms));
                }
                var vehicles=new ArrayList<Vehicle>();siding.iterateVehicles(vehicles::add);if(vehicles.size()!=1)throw new AssertionError("Native TRAIN identity changed");
                result.add(Map.of("siding",Long.toString(siding.getId()),"vehicle",Long.toString(vehicles.getFirst().getId()),
                        "circuit_millis",schedule.circuitMillis(),"repeat_millis",schedule.repeatMillis(),"departures",schedule.departures(),
                        "routes",routes,"path",org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicles.getFirst().vehicleExtraData).get("path").toString()));
            }return List.copyOf(result);
        }
        void assertAtSiding(GameTestHelper helper,Vehicle vehicle,RailInfrastructurePlan.Stop stop){
            var p=vehicle.getHeadPositionAndTiltAngle().position();helper.assertTrue(!vehicle.getIsOnRoute()
                    &&p.x()>=stop.inside().getX()-2&&p.x()<=stop.entrance().getX()+2&&Math.abs(p.z()-Z)<2,
                    "The original long train physically returns to its own real native siding");
        }
        void log(String event,int tick,Map<String,Object> details){
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();var rows=new ArrayList<Map<String,Object>>();
            for(var vehicle:MtrJourneyServer.fleet(simulator,plan).values()){
                var e=vehicle.vehicleExtraData;var p=vehicle.getHeadPositionAndTiltAngle().position();var values=new LinkedHashMap<String,Object>();
                values.put("vehicle",Long.toString(vehicle.getId()));values.put("siding",Long.toString(e.getSidingId()));values.put("on_route",vehicle.getIsOnRoute());
                values.put("moving",vehicle.isMoving());values.put("head",List.of(p.x(),p.y(),p.z()));values.put("door_multiplier",e.getDoorMultiplier());
                values.put("current_platform",Long.toString(e.getThisPlatformId()));values.put("next_platform",Long.toString(e.getNextPlatformId()));
                values.put("current_route",Long.toString(e.getThisRouteId()));values.put("next_route",Long.toString(e.getNextRouteId()));
                values.put("departure_index",vehicle.getDepartureIndex());values.put("stop_index",e.getStopIndex());
                var serialized=org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicle);
                for(String key:List.of("railProgress","speed","elapsedDwellTime","sidingDepartureTime"))values.put(key,serialized.get(key).getAsString());rows.add(values);
            }
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_TRAIN_ROTATION {}",new com.google.gson.Gson().toJson(Map.of(
                    "event",event,"tick",tick,"server_tick",level.getGameTime(),"native_millis",simulator.getCurrentMillis(),"fleet",rows,"details",details)));
        }
        public void close(){
            if(closed)return;closed=true;active.remove(level);MtrNpcPassengers.stopped(level);
            MtrNativeAdapter.simulator(level).ifPresent(simulator->{
                var remove=new DeleteDataRequest();for(var stop:plan.stops())if(stop.depot()){
                    long id=MtrNativeAdapter.stableId("depot/"+stop.id());var depot=simulator.depotIdMap.get(id);
                    if(depot!=null)for(long routeId:depot.getRouteIds())remove.addRouteId(routeId);remove.addDepotId(id);
                    simulator.sidings.stream().filter(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance())).forEach(s->remove.addSidingId(s.getId()));
                }else{remove.addStationId(MtrNativeAdapter.stableId("station/"+stop.id()));simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).forEach(p->remove.addPlatformId(p.getId()));}
                plan.links().forEach(link->remove.addRouteId(MtrNativeAdapter.stableId("route/"+link.id())));plan.tracks().forEach(track->remove.addRailId(track.rail().getHexId()));remove.delete(simulator);
            });if(previous!=null)active.put(level,previous);society.close();
        }
    }
    private static final class Fixture implements AutoCloseable {
        static final int X=1_216_000,Z=1_216_000,Y=160;
        final NativeSocietyCityLifeGameTests.Fixture society;final ServerLevel level;final RailInfrastructurePlan plan;
        final Map<ServerLevel,Object> active;final Object previous;boolean closed;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;
            var a=facility(91,X);var b=facility(92,X+160);
            Position a1=new Position(X,Y,Z),a2=a1.offset(24,0,0),s1=a1.offset(-32,0,0),s2=a1.offset(-8,0,0);
            Position b1=a1.offset(160,0,0),b2=b1.offset(24,0,0),t1=b2.offset(32,0,0),t2=b2.offset(8,0,0);
            var sa=new RailInfrastructurePlan.Stop(a.id(),a,a1,a2,MtrNativeAdapter.straight(a1,a2,TransportMode.BOAT,true,false),false);
            var sb=new RailInfrastructurePlan.Stop(b.id(),b,b1,b2,MtrNativeAdapter.straight(b1,b2,TransportMode.BOAT,true,false),false);
            var da=new RailInfrastructurePlan.Stop("depot/"+a.id(),a,s1,s2,MtrNativeAdapter.straight(s1,s2,TransportMode.BOAT,false,true),true);
            var db=new RailInfrastructurePlan.Stop("depot/"+b.id(),b,t1,t2,MtrNativeAdapter.straight(t1,t2,TransportMode.BOAT,false,true),true);
            var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
            for(Rail rail:List.of(sa.track(),sb.track(),da.track(),db.track(),MtrNativeAdapter.straight(s2,a1,TransportMode.BOAT,false,false),
                    MtrNativeAdapter.straight(a2,b1,TransportMode.BOAT,false,false),MtrNativeAdapter.straight(b2,t2,TransportMode.BOAT,false,false)))put.invoke(null,tracks,rail);
            var link=new RailInfrastructurePlan.Link("mtr/native_ferry_dispatch",a.id(),b.id(),160,List.of());
            var constructor=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);constructor.setAccessible(true);
            plan=(RailInfrastructurePlan)constructor.newInstance("d".repeat(64),List.of(sa,sb,da,db),List.of(link),List.of(),tracks);
            var field=RailInfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,Object>)field.get(null);
            Class<?> checkpoint=Class.forName(RailInfrastructureServer.class.getName()+"$Checkpoint");var cc=checkpoint.getDeclaredConstructor(String.class,boolean.class,CompoundTag.class);cc.setAccessible(true);
            Class<?> holder=Class.forName(RailInfrastructureServer.class.getName()+"$Active");var ac=holder.getDeclaredConstructor(RailInfrastructurePlan.class,checkpoint);ac.setAccessible(true);
            previous=active.put(level,ac.newInstance(plan,cc.newInstance(plan.fingerprint(),false,null)));
        }
        private static InfrastructurePlan.Facility facility(int index,int x){
            var box=new InfrastructurePlan.Footprint(x,Z,x+47,Z+47);
            return new InfrastructurePlan.Facility("f/0/0/port/"+index,new SiteKey(0,0),FacilityKind.PORT,box,Y-1,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of());
        }
        NativeSchedule nativeSchedule(Vehicle vehicle)throws ReflectiveOperationException{
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();var siding=simulator.sidingIdMap.get(vehicle.vehicleExtraData.getSidingId());
            var times=Siding.class.getDeclaredField("departures");times.setAccessible(true);
            var duration=Siding.class.getDeclaredMethod("getJourneyTime");duration.setAccessible(true);
            var interval=Siding.class.getDeclaredMethod("getRepeatInterval",long.class);interval.setAccessible(true);
            var departures=(org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList)times.get(siding);
            long circuit=(Long)duration.invoke(siding),repeat=(Long)interval.invoke(siding,0L);
            if(circuit<=0||repeat<=0||departures.isEmpty()||departures.size()>65536)throw new AssertionError("Missing or unbounded native finite ferry schedule");
            long gap=Math.addExact(departures.getLong(0),repeat)-departures.getLong(departures.size()-1);
            if(gap<=0)throw new AssertionError("Native ferry timetable does not form one finite cycle");
            for(int index=1;index<departures.size();index++){
                long distance=departures.getLong(index)-departures.getLong(index-1);
                if(distance<=0)throw new AssertionError("Native ferry slots are not strictly ordered");
                gap=Math.max(gap,distance);
            }
            var slots=new ArrayList<Long>();for(long departure:departures)slots.add(departure);
            var depot=simulator.depots.stream().filter(d->d.savedRails.contains(siding)).findFirst().orElseThrow();
            if(depot.getRepeatInfinitely()||depot.getUseRealTime()||depot.savedRails.size()!=1||siding.getIsManual()||siding.getMaxVehicles()!=1
                    ||siding.getTransportMode()!=TransportMode.BOAT||siding.getVehicleCars().isEmpty()||!vehicle.isValid()||vehicle.vehicleExtraData.immutablePath.size()<=1
                    ||!depot.getRouteIds().contains(MtrNativeAdapter.stableId("route/mtr/native_ferry_dispatch")))throw new AssertionError("Native fixture no longer has the finite shared passenger service");
            var schedule=new NativeTimetableBound.Schedule(siding.getId(),circuit,repeat,slots,vehicle.getIsOnRoute(),true);
            if(NativeTimetableBound.maximumGap(schedule)!=gap)throw new AssertionError("Rendered timetable calculator differs from the actual native finite schedule");
            return new NativeSchedule(circuit,gap,schedule);
        }
        String nativeTimetables()throws ReflectiveOperationException{
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();long now=simulator.getCurrentMillis();List<String> values=new ArrayList<>();
            var times=Siding.class.getDeclaredField("departures");times.setAccessible(true);
            var duration=Siding.class.getDeclaredMethod("getJourneyTime");duration.setAccessible(true);
            var interval=Siding.class.getDeclaredMethod("getRepeatInterval",long.class);interval.setAccessible(true);
            for(var vehicle:MtrJourneyServer.fleet(simulator,plan).values()){
                var siding=simulator.sidingIdMap.get(vehicle.vehicleExtraData.getSidingId());
                var departures=(org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList)times.get(siding);
                long repeat=(Long)interval.invoke(siding,0L),next=Long.MAX_VALUE;
                long offset=departures.isEmpty()||repeat==0?0:(now-departures.getLong(0))/repeat*repeat;
                for(long departure:departures){long candidate=departure+offset;if(candidate<now&&repeat>0)candidate+=repeat;if(candidate>=now)next=Math.min(next,candidate);}
                var head=vehicle.getHeadPositionAndTiltAngle();
                values.add("siding="+siding.getId()+"/vehicle="+vehicle.getId()+"/on_route="+vehicle.getIsOnRoute()
                        +"/head="+(head==null?"absent":head.position())+"/journey_ms="+duration.invoke(siding)
                        +"/next_slot_ms="+(next==Long.MAX_VALUE?"none":next-now)+"/slots="+departures.size());
            }
            return "native_clock="+now+" "+values;
        }
        public void close(){
            if(closed)return;closed=true;active.remove(level);MtrNpcPassengers.stopped(level);
            MtrNativeAdapter.simulator(level).ifPresent(simulator->{
                var remove=new DeleteDataRequest();
                for(var stop:plan.stops())if(stop.depot()){
                    long id=MtrNativeAdapter.stableId("depot/"+stop.id());var depot=simulator.depotIdMap.get(id);
                    if(depot!=null)for(long routeId:depot.getRouteIds())remove.addRouteId(routeId);remove.addDepotId(id);
                    simulator.sidings.stream().filter(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance())).forEach(s->remove.addSidingId(s.getId()));
                }else{remove.addStationId(MtrNativeAdapter.stableId("station/"+stop.id()));simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).forEach(p->remove.addPlatformId(p.getId()));}
                plan.links().forEach(link->remove.addRouteId(MtrNativeAdapter.stableId("route/"+link.id())));plan.tracks().forEach(track->remove.addRailId(track.rail().getHexId()));remove.delete(simulator);
            });
            if(previous!=null)active.put(level,previous);society.close();
        }
    }
}
