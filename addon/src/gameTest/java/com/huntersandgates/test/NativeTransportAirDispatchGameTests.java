package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.*;
import org.mtr.core.data.*;
import org.mtr.core.operation.DeleteDataRequest;
import org.mtr.core.operation.DeleteDataResponse;
import org.mtr.core.servlet.OperationProcessor;

/** Real generated two-airport configuration and native physics only.
 * Actual generated terrain, paid boarding and passenger motion remain client gates. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportAirDispatchGameTests {
    @GameTest(template="empty",batch="huntersgates_native_air_start",timeoutTicks=65000)
    public static void bothOriginalAirSidingsSustainNativeRoundtripsWithoutOpposingDeadlock(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo test) {}
            public void testPassed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            public void testFailed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){fixture.close();}
        });
        int[] ticks={0},maximumActive={0},rejectedFinalApproaches={0};Map<Long,Progress> progress=new HashMap<>();Map<Long,Integer> completed=new HashMap<>();
        long entryTick=fixture.level.getGameTime();
        long entryMillis=MtrNativeAdapter.simulator(fixture.level).orElseThrow().getCurrentMillis();
        helper.startSequence().thenExecuteFor(64001,()->{
            if(fixture.closed)return;
            try {
                ticks[0]++;
                var simulator=MtrNativeAdapter.simulator(fixture.level).orElseThrow();
                helper.assertTrue(Math.abs(simulator.getCurrentMillis()-entryMillis
                                -(fixture.level.getGameTime()-entryTick)*50)<=50,
                        "Original aircraft advance only through completed native Minecraft quanta");
                var fleet=MtrJourneyServer.fleet(simulator,fixture.plan);
                maximumActive[0]=Math.max(maximumActive[0],(int)fleet.values().stream().filter(Vehicle::getIsOnRoute).count());
                helper.assertTrue(fleet.size()<=4,"Two original max-two-aircraft sidings retain the authored fleet bound");
                if(RailInfrastructureServer.nativeReady(fixture.level)) {
                    var origin=simulator.platforms.stream().filter(x->x.containsPos(fixture.origin.inside())&&x.containsPos(fixture.origin.entrance())).findFirst().orElseThrow();
                    var destination=simulator.platforms.stream().filter(x->x.containsPos(fixture.destination.inside())&&x.containsPos(fixture.destination.entrance())).findFirst().orElseThrow();
                    for(var stop:fixture.plan.stops())if(stop.depot()) {
                        var depot=simulator.depotIdMap.get(MtrNativeAdapter.stableId("depot/"+stop.id()));
                        helper.assertTrue(depot!=null&&!depot.getUseRealTime()&&!depot.getRepeatInfinitely(),"Original native finite timetable remains configured");
                        helper.assertTrue(depot.savedRails.size()==1,"Each original airport retains its one native siding");
                        for(var siding:depot.savedRails)helper.assertTrue(siding.getMaxVehicles()==2&&!siding.getIsManual()
                                        &&siding.getVehicleCars().size()==1&&siding.getVehicleCars().getFirst().getVehicleId().equals("a320"),
                                "Same original A320 model and max-two fleet capacity remain unchanged");
                    }
                    for(var vehicle:fleet.values()) {
                        var track=progress.computeIfAbsent(vehicle.getId(),ignored->new Progress());
                        var head=vehicle.getHeadPositionAndTiltAngle().position();
                        track.minX=Math.min(track.minX,head.x());track.maxX=Math.max(track.maxX,head.x());track.maxY=Math.max(track.maxY,head.y());
                        var extra=vehicle.vehicleExtraData;
                        if(track.stage==2&&vehicle.isMoving()&&extra.getNextPlatformId()==origin.getId()){
                            helper.assertTrue(!NativeAirArrivalPreview.servesNextStop(vehicle,origin.getId(),
                                            simulator.routeIdMap.get(fixture.publicRoute),simulator.depotIdMap.get(extra.getDepotId())),
                                    "A proven A-B final return cannot become another outbound pickup; previous="+extra.getPreviousRouteId()+" this="+extra.getThisRouteId()+" next="+extra.getNextRouteId());
                            rejectedFinalApproaches[0]++;
                        }
                        boolean atOrigin=NativePlatformArrival.matches(vehicle,origin);
                        boolean atDestination=NativePlatformArrival.matches(vehicle,destination);
                        if(atOrigin||atDestination) {
                            // The native connector can expose the public service as nextRoute at its first open origin.
                            boolean publicBoarding=extra.getThisRouteId()==fixture.publicRoute||extra.getNextRouteId()==fixture.publicRoute;
                            if(track.stage==0&&atOrigin&&publicBoarding)track.stage=1;
                            else if(track.stage==1&&atDestination&&extra.getThisRouteId()==fixture.publicRoute)track.stage=2;
                            else if(track.stage==2&&atOrigin)track.stage=3;
                        }
                        if(track.stage==3) {
                            helper.assertTrue(track.maxY>380&&track.maxX-track.minX>1000,"One original native aircraft physically flies the full A-B-A route");
                            helper.assertTrue(fixture.level.getChunkSource().getChunkNow(fixture.x>>4,fixture.z>>4)==null,
                                    "Unobserved native aircraft do not load remote world chunks");
                            completed.merge(extra.getSidingId(),1,Integer::sum);track.stage=0;
                            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_AIR_ROUNDTRIP tick={} vehicle={} siding={} completed={}",
                                    ticks[0],vehicle.getId(),extra.getSidingId(),completed);
                            if(completed.size()==2&&completed.values().stream().allMatch(count->count>=2)){
                                helper.assertTrue(maximumActive[0]<=1,"Native departures reserve the shared service while both original max-two fleets remain available");
                                helper.assertTrue(rejectedFinalApproaches[0]>0,
                                        "The actual ending approach must exercise the no-onward-service guidance counter");
                                fixture.log(ticks[0],progress);fixture.succeedAfterCleanup(helper);return;
                            }
                        }
                    }
                }
                if(ticks[0]%1000==0)fixture.log(ticks[0],progress);
                if(ticks[0]>=64000) {
                    fixture.log(ticks[0],progress);
                    helper.fail("Original paired native aircraft did not sustain A-B-A service from both unchanged max-two sidings");
                }
            } catch(RuntimeException|Error failure) {fixture.close();throw failure;}
        });
    }
    @GameTest(template="empty",batch="huntersgates_native_air_arrival_preview",timeoutTicks=65000)
    public static void nativeAirArrivalPreviewMatchesActualBogieArrivalWithoutAdvancingOrMutatingTheVehicle(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper);int[] ticks={0};boolean[] done={false};
        Map<PreviewKey,NativeAirArrivalPreview.Reading> predictions=new HashMap<>();Map<PreviewKey,Integer> predictedAt=new HashMap<>();
        Set<PreviewKey> validated=new HashSet<>();Set<Long> validatedSidings=new HashSet<>(),validatedPlatforms=new HashSet<>();
        int[] readySamples={0},eligibleSamples={0},readSamples={0};
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener(){
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info){}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){fixture.close();}
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){fixture.close();}
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo a,net.minecraft.gametest.framework.GameTestInfo b,net.minecraft.gametest.framework.GameTestRunner runner){fixture.close();}
        });
        // Same reviewed native-system bound as the existing two-siding service
        // case. This is not an extension of any ordinary client boarding wait.
        helper.startSequence().thenExecuteFor(64001,()->{
            if(done[0])return;ticks[0]++;
            var simulator=MtrNativeAdapter.simulator(fixture.level).orElseThrow();
            if(RailInfrastructureServer.nativeReady(fixture.level))readySamples[0]++;
            if(ticks[0]%1000==0)fixture.log(ticks[0],Map.of());
            var fleet=MtrJourneyServer.fleet(simulator,fixture.plan);
            var origin=simulator.platforms.stream().filter(platform->platform.containsPos(fixture.origin.inside())&&platform.containsPos(fixture.origin.entrance())).findFirst().orElse(null);
            var destination=simulator.platforms.stream().filter(platform->platform.containsPos(fixture.destination.inside())&&platform.containsPos(fixture.destination.entrance())).findFirst().orElse(null);
            if(origin==null||destination==null)return;
            for(var vehicle:fleet.values()){
                var extra=vehicle.vehicleExtraData;long siding=extra.getSidingId();
                // Bind both exact original sidings, but sample whichever actual onward
                // stop each is approaching. The route-start siding begins at A, so
                // requiring its moving approach to A mistakes the final return for
                // another departure. Require both sidings AND both airport stops.
                var nativeSiding=simulator.sidings.stream().filter(value->value.getId()==siding).findFirst().orElse(null);
                if(nativeSiding==null)continue;
                var home=fixture.plan.stops().stream().filter(stop->stop.depot()
                        &&nativeSiding.containsPos(stop.inside())&&nativeSiding.containsPos(stop.entrance())).findFirst().orElse(null);
                if(home==null)continue;
                boolean fromOrigin=home.facility().id().equals(fixture.origin.facility().id());
                boolean fromDestination=home.facility().id().equals(fixture.destination.facility().id());
                helper.assertTrue(fromOrigin!=fromDestination,"Each original native siding has exactly one reviewed home airport");
                for(var target:List.of(origin,destination)){
                    var onward=target.getId()==origin.getId()?destination:origin;
                    var key=new PreviewKey(siding,target.getId());if(validated.contains(key))continue;
                    if(!predictions.containsKey(key)&&vehicle.isMoving()
                            &&NativeAirArrivalPreview.servesNextStop(vehicle,target.getId(),simulator.routeIdMap.get(fixture.publicRoute),
                                    simulator.depotIdMap.get(extra.getDepotId()))){
                        eligibleSamples[0]++;
                        String before=org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicle).toString();
                        String extraBefore=org.mtr.core.tool.Utilities.getJsonObjectFromData(extra).toString();
                        long clock=simulator.getCurrentMillis();var read=NativeAirArrivalPreview.read(vehicle,target);
                        helper.assertTrue(clock==simulator.getCurrentMillis()
                                        &&before.equals(org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicle).toString())
                                        &&extraBefore.equals(org.mtr.core.tool.Utilities.getJsonObjectFromData(extra).toString()),
                                "Arrival guidance cannot advance native time or mutate original movement/path/door state");
                        if(read!=null)readSamples[0]++;
                        if(read!=null&&read.remaining()>1){
                            predictions.put(key,read);predictedAt.put(key,ticks[0]);
                            System.out.println("HG_NATIVE_AIR_PREVIEW_PLAN vehicle="+vehicle.getId()+" siding="+siding+" target="+target.getId()+" tick="+ticks[0]+" remaining="+read.remaining()+" reversed="+read.reversed());
                        }
                    }
                    var prediction=predictions.get(key);
                    if(prediction!=null&&prediction.vehicle()==vehicle.getId()&&!vehicle.isMoving()&&extra.getDoorMultiplier()>0
                            &&NativePlatformArrival.matches(vehicle,target)&&extra.getNextPlatformId()==onward.getId()
                            &&(extra.getThisRouteId()==fixture.publicRoute||extra.getNextRouteId()==fixture.publicRoute)){
                        helper.assertTrue(prediction.reversed()==vehicle.getReversed(),
                                "Preview must retain actual arrival orientation; forecast="+prediction.reversed()+" actual="+vehicle.getReversed());
                        var actual=vehicle.getVehicleCarsAndPositions();helper.assertTrue(actual.size()==prediction.cars().size(),"Original native consist is unchanged");
                        for(int i=0;i<actual.size();i++){
                            var expected=prediction.cars().get(i);var current=actual.get(i);
                            helper.assertTrue(current.left().getVehicleId().equals(expected.definition().getVehicleId())&&current.right().size()==expected.bogies().size(),"Preview retains the exact native model/bogies");
                            for(int b=0;b<current.right().size();b++){
                                var a=current.right().get(b);var e=expected.bogies().get(b);
                                var av=a.positionAndTiltAngle1().position();var ev=e.positionAndTiltAngle1().position();
                                var bv=a.positionAndTiltAngle2().position();var fv=e.positionAndTiltAngle2().position();
                                double error=Math.max(Math.sqrt((av.x()-ev.x())*(av.x()-ev.x())+(av.y()-ev.y())*(av.y()-ev.y())+(av.z()-ev.z())*(av.z()-ev.z())),
                                        Math.sqrt((bv.x()-fv.x())*(bv.x()-fv.x())+(bv.y()-fv.y())*(bv.y()-fv.y())+(bv.z()-fv.z())*(bv.z()-fv.z())));
                                helper.assertTrue(error<.25,"Native arrival guidance differs from actual original open stop by "+error+"m; forecast_reversed="+prediction.reversed()+" actual_reversed="+vehicle.getReversed()+" native_stop="+extra.getStoppingPoint()+" native_progress="+org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicle).get("railProgress"));
                            }
                        }
                        helper.assertTrue(fixture.level.getChunkSource().getChunkNow(fixture.x>>4,fixture.z>>4)==null
                                &&fixture.level.getChunkSource().getChunkNow(Math.toIntExact(fixture.origin.inside().getX()>>4),Math.toIntExact(fixture.origin.inside().getZ()>>4))==null
                                &&fixture.level.getChunkSource().getChunkNow(Math.toIntExact(fixture.destination.inside().getX()>>4),Math.toIntExact(fixture.destination.inside().getZ()>>4))==null,
                                "Read-only guidance cannot load either native airport's route chunks");
                        validated.add(key);validatedSidings.add(siding);validatedPlatforms.add(target.getId());
                        System.out.println("HG_NATIVE_AIR_PREVIEW vehicle="+vehicle.getId()+" siding="+siding+" target="+target.getId()+" forecastTick="+predictedAt.get(key)+" actualOpenStopTick="+ticks[0]+" originalRemaining="+prediction.remaining());
                        if(validatedSidings.size()==2&&validatedPlatforms.size()==2){done[0]=true;fixture.succeedAfterCleanup(helper);return;}
                    }
                }
            }
            if(ticks[0]>=64000){fixture.log(ticks[0],Map.of());helper.fail("Native usable arrival not validated; ready="+readySamples[0]+" eligible="+eligibleSamples[0]+" read="+readSamples[0]+" validatedSidings="+validatedSidings.size()+" validatedPlatforms="+validatedPlatforms.size()+" validatedReads="+validated.size());}
        });
    }
    private record PreviewKey(long siding,long platform) {}
    private static final class Progress {int stage;double minX=Double.POSITIVE_INFINITY,maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;}
    @GameTest(template="empty",batch="huntersgates_native_air_rider_denial",timeoutTicks=2000)
    @SuppressWarnings("unchecked")
    public static void nativeRiderRegistryWithoutPassengerRecordsCannotOverrideVanillaCollision(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper);var observer=TestHunters.unawakened(helper);var player=observer.player;
        var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);
        var players=(Map<UUID,net.minecraft.server.level.ServerPlayer>)field.get(player.server.getPlayerList());
        helper.assertTrue(!players.containsKey(player.getUUID()),"The independent current-player identity is unused");
        players.put(player.getUUID(),player);fixture.level.addNewPlayer(player);
        boolean[] closed={false};Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            org.mtr.MTR.updateRidingEntity(player,true);players.remove(player.getUUID(),player);observer.close();fixture.close();
        };
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){cleanup.run();}
            public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner runner){cleanup.run();}
        });
        org.mtr.MTR.updateRidingEntity(player,false);
        // MTR processes registration asynchronously. Closing while UPDATE_DATA
        // is queued can install these exact depot identities after deletion.
        // Observe completion through the original owner before testing/retiring it.
        helper.startSequence().thenWaitUntil(()->helper.assertTrue(
                RailInfrastructureServer.nativeReady(fixture.level),
                "The original managed native registration must complete before rider denial"))
                .thenExecute(()->{
            helper.assertTrue(RailInfrastructureServer.planFor(fixture.level).isPresent()
                            &&com.huntersandgates.transport.service.mixin.MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID()),
                    "The real managed native network and MTR rider registry exist before testing denial");
            if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
                helper.assertTrue(TransportService.state(player.server)==null,"Absent Society provides no substitute passenger ledger");
            player.doTick();
            helper.assertTrue(!player.noPhysics,"A current native registry entry without an admitted canonical passenger record cannot override vanilla collision");
            org.mtr.MTR.updateRidingEntity(player,true);player.doTick();
            helper.assertTrue(!player.noPhysics&&!player.isNoGravity(),"Original native dismissal restores ordinary movement without a private cleanup owner");
            long nativeClock=MtrNativeAdapter.simulator(fixture.level).orElseThrow().getCurrentMillis();
            cleanup.run();
            helper.assertTrue(nativeClock==MtrNativeAdapter.simulator(fixture.level).orElseThrow().getCurrentMillis(),
                    "Exact native cleanup cannot advance the simulator clock");
        }).thenWaitUntil(()->fixture.assertCleaned(helper))
                .thenExecute(()->fixture.assertRetired(helper)).thenIdle(2)
                .thenExecute(()->fixture.assertRetired(helper)).thenSucceed();
    }

    private static final class Fixture implements AutoCloseable {
        private static final AtomicInteger NEXT_SCOPE=new AtomicInteger();
        static final int BASE_X=1_225_000,BASE_Z=1_225_000,Y=72;
        final int scope,x,z;
        final ServerLevel level;final RailInfrastructurePlan plan;
        final RailInfrastructurePlan.Stop origin,destination;
        final String linkId;final long publicRoute;
        final Map<ServerLevel,Object> active;final Object previous,installed;
        final Map<ServerLevel,Map<Long,Vehicle>> fleetCache;final Map<Long,Vehicle> previousFleet;
        final Map<String,TransportState.Route> routes;boolean closed,cleanupComplete,cleanupClockUnchanged;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper)throws Exception {
            // Every invocation owns separate real native geometry and IDs,
            // including reruns. A previous operation may still be in MTR's
            // queue; another test must never adopt or remove that owner's data.
            scope=NEXT_SCOPE.incrementAndGet();
            if(scope<1||scope>1024)throw new IllegalStateException("Native aircraft fixture scope bound exceeded");
            x=BASE_X+scope*8192;z=BASE_Z;
            linkId="mtr/native_air_start_regression/"+scope;
            publicRoute=MtrNativeAdapter.stableId("route/"+linkId);
            level=helper.getLevel();
            var a=facility(0,1,91+scope*2,x,z);var b=facility(1,0,92+scope*2,x+1472,z+320);
            var first=AirportGeometry.layout(a,-1);var second=AirportGeometry.layout(b,1);
            origin=stop(first,false);destination=stop(second,false);
            var stops=List.of(origin,destination,stop(first,true),stop(second,true));
            var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();
            var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
            for(var layout:List.of(first,second))for(var rail:List.of(
                    MtrNativeAdapter.straight(layout.sidingStart(),layout.sidingEnd(),TransportMode.AIRPLANE,false,true),
                    MtrNativeAdapter.straight(layout.sidingEnd(),layout.gateStart(),TransportMode.AIRPLANE,false,false),
                    MtrNativeAdapter.straight(layout.gateStart(),layout.gateEnd(),TransportMode.AIRPLANE,true,false),layout.runway()))
                put.invoke(null,tracks,rail);
            var constructor=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);constructor.setAccessible(true);
            plan=(RailInfrastructurePlan)constructor.newInstance(String.format(Locale.ROOT,"%064x",scope),stops,
                    List.of(new RailInfrastructurePlan.Link(linkId,origin.id(),destination.id(),Math.round(Math.hypot(1472,320)),List.of())),List.of(),tracks);
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
            for(var track:plan.tracks())if(simulator.railIdMap.containsKey(track.rail().getHexId()))
                throw new IllegalStateException("Native aircraft fixture geometry already exists");
            for(var stop:stops)if(stop.depot()) {
                if(simulator.depotIdMap.containsKey(MtrNativeAdapter.stableId("depot/"+stop.id())))throw new IllegalStateException("Native aircraft fixture identity already exists");
            }else if(simulator.stationIdMap.containsKey(MtrNativeAdapter.stableId("station/"+stop.id()))) {
                throw new IllegalStateException("Native aircraft fixture station already exists");
            }
            if(simulator.routeIdMap.containsKey(publicRoute))throw new IllegalStateException("Native aircraft fixture route already exists");
            var state=TransportService.state(level.getServer());
            if(state==null)routes=null;
            else {
                var field=TransportState.class.getDeclaredField("routes");field.setAccessible(true);routes=(Map<String,TransportState.Route>)field.get(state);
                if(routes.containsKey(linkId+"/0")||routes.containsKey(linkId+"/1"))throw new IllegalStateException("Aircraft fixture route already exists");
            }
            var field=RailInfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,Object>)field.get(null);
            Class<?> checkpoint=Class.forName(RailInfrastructureServer.class.getName()+"$Checkpoint");
            var cc=checkpoint.getDeclaredConstructor(String.class,boolean.class,CompoundTag.class);cc.setAccessible(true);
            Class<?> holder=Class.forName(RailInfrastructureServer.class.getName()+"$Active");
            var ac=holder.getDeclaredConstructor(RailInfrastructurePlan.class,checkpoint);ac.setAccessible(true);
            var cacheField=MtrJourneyServer.class.getDeclaredField("FLEET_CACHE");cacheField.setAccessible(true);
            fleetCache=(Map<ServerLevel,Map<Long,Vehicle>>)cacheField.get(null);previousFleet=fleetCache.get(level);
            installed=ac.newInstance(plan,cc.newInstance(plan.fingerprint(),false,null));previous=active.put(level,installed);
        }
        static InfrastructurePlan.Facility facility(int country,int city,int index,int x,int z) {
            return new InfrastructurePlan.Facility("f/"+country+"/"+city+"/airport/"+index,new SiteKey(country,city),FacilityKind.AIRPORT,
                    new InfrastructurePlan.Footprint(x,z,x+191,z+95),Y-1,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of());
        }
        static RailInfrastructurePlan.Stop stop(AirportGeometry.Layout layout,boolean depot) {
            var a=depot?layout.sidingStart():layout.gateStart();var b=depot?layout.sidingEnd():layout.gateEnd();
            return new RailInfrastructurePlan.Stop((depot?"depot/":"")+layout.facility().id(),layout.facility(),a,b,
                    MtrNativeAdapter.straight(a,b,TransportMode.AIRPLANE,!depot,depot),depot);
        }
        void log(int tick,Map<Long,Progress> progress) {
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
            var values=new ArrayList<Map<String,Object>>();
            for(var vehicle:MtrJourneyServer.fleet(simulator,plan).values()) {
                var head=vehicle.getHeadPositionAndTiltAngle().position();var p=progress.get(vehicle.getId());
                values.add(Map.of("id",Long.toString(vehicle.getId()),"on_route",vehicle.getIsOnRoute(),"moving",vehicle.isMoving(),
                        "head",List.of(head.x(),head.y(),head.z()),"stage",p==null?0:p.stage,
                        "platform",Long.toString(vehicle.vehicleExtraData.getThisPlatformId()),"doors",vehicle.vehicleExtraData.getDoorMultiplier(),
                        "siding",Long.toString(vehicle.vehicleExtraData.getSidingId()),"this_route",Long.toString(vehicle.vehicleExtraData.getThisRouteId()),
                        "next_route",Long.toString(vehicle.vehicleExtraData.getNextRouteId())));
            }
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_AIR_START tick={} native_millis={} registration={} fleet={}",
                    tick,simulator.getCurrentMillis(),RailInfrastructureServer.status(level),values);
        }
        void succeedAfterCleanup(GameTestHelper helper) {
            close();
            helper.startSequence().thenWaitUntil(()->assertCleaned(helper)).thenSucceed();
        }
        void assertRetired(GameTestHelper helper) {
            helper.assertTrue(closed&&active.get(level)==previous,
                    "Cleanup restores the exact previous managed network owner");
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
            for(var stop:plan.stops())if(stop.depot()) {
                long id=MtrNativeAdapter.stableId("depot/"+stop.id());
                helper.assertTrue(!simulator.depotIdMap.containsKey(id)
                                &&simulator.depots.stream().noneMatch(depot->depot.getId()==id),
                        "Retired fixture depots stay absent from native storage and its index");
                helper.assertTrue(simulator.sidings.stream().noneMatch(siding->siding.containsPos(stop.inside())&&siding.containsPos(stop.entrance())),
                        "Retired fixture sidings cannot remain in the native simulator");
            }
            helper.assertTrue(!simulator.routeIdMap.containsKey(publicRoute),
                    "Retired fixture passenger route stays absent");
        }
        void assertCleaned(GameTestHelper helper) {
            helper.assertTrue(cleanupComplete,"Original queued native registration and owned cleanup must complete");
            helper.assertTrue(cleanupClockUnchanged,"Exact native cleanup cannot advance the simulator clock");
            helper.assertTrue(active.get(level)==previous,"Cleanup restores the exact previous managed network owner");
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
            helper.assertTrue(!simulator.routeIdMap.containsKey(publicRoute)
                            &&plan.tracks().stream().noneMatch(t->simulator.railIdMap.containsKey(t.rail().getHexId())),
                    "Only this invocation's exact native route and rails have been removed");
            for(var stop:plan.stops()) {
                helper.assertTrue(!simulator.depotIdMap.containsKey(MtrNativeAdapter.stableId("depot/"+stop.id()))
                                &&!simulator.stationIdMap.containsKey(MtrNativeAdapter.stableId("station/"+stop.id()))
                                &&simulator.sidings.stream().noneMatch(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance()))
                                &&simulator.platforms.stream().noneMatch(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())),
                        "This invocation leaves no native depot, station, siding or platform behind");
            }
        }
        public void close() {
            if(closed)return;closed=true;
            if(active.get(level)==installed) {
                active.remove(level);if(previous!=null)active.put(level,previous);
                if(previousFleet==null)fleetCache.remove(level);else fleetCache.put(level,previousFleet);
            }
            MtrNativeAdapter.simulator(level).ifPresent(simulator->org.mtr.MTR.sendMessageC2S(
                    OperationProcessor.DELETE_DATA,level.getServer(),level,new DeleteDataRequest(),ignored->{
                // Deleting directly before MTR processes an already queued
                // UPDATE_DATA lets that update recreate the just-deleted IDs.
                // This empty original native operation is an ordering barrier,
                // not a tick/clock advance. At its response, capture and delete
                // only the exact objects in our previously empty owned region.
                long nativeClock=simulator.getCurrentMillis();
                var remove=new DeleteDataRequest();
                for(var stop:plan.stops())if(stop.depot()) {
                    long id=MtrNativeAdapter.stableId("depot/"+stop.id());var depot=simulator.depotIdMap.get(id);
                    if(depot!=null)for(long route:depot.getRouteIds())remove.addRouteId(route);
                    remove.addDepotId(id);
                    simulator.sidings.stream().filter(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance())).forEach(s->remove.addSidingId(s.getId()));
                } else {
                    remove.addStationId(MtrNativeAdapter.stableId("station/"+stop.id()));
                    simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).forEach(p->remove.addPlatformId(p.getId()));
                }
                remove.addRouteId(publicRoute);plan.tracks().forEach(t->remove.addRailId(t.rail().getHexId()));remove.delete(simulator);
                cleanupClockUnchanged=nativeClock==simulator.getCurrentMillis();
                cleanupComplete=true;
            },DeleteDataResponse.class));
            if(routes!=null)for(var id:List.of(linkId+"/0",linkId+"/1")) {
                var route=routes.get(id);if(route!=null&&route.verification().equals(plan.fingerprint()))routes.remove(id);
            }
        }
    }
}
