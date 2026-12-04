package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleRidingEntity;

/** Production platform/building transactions and automatic native MTR depot,
 * followed by one actual paid civilian. No substituted readiness or vehicle
 * movement is used; the explicit short route keeps this integration bounded. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportNpcMtrGameTests {
    private NativeTransportNpcMtrGameTests() {}

    @GameTest(template="empty",batch="huntersgates_native_npc_mtr",timeoutTicks=12000)
    public static void civilianWalksBoardsActualTrainRejoinsSavedNativeRideAndLeavesAtItsRealPlatform(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper);int[] ticks={0},phase={0},reopenedAt={0};UUID[] ticket={null};
        long[] balance={0},paid={0},nativeId={0};Vec3[] firstPose={null};Villager[] view={null};boolean[] finished={false};
        List<String> nativeSnapshots=new ArrayList<>();Set<Long> departedSidings=new HashSet<>();boolean[] returnedToDepot={false};
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
                ticks[0]++;
                var level=fixture.level;var server=level.getServer();var state=TransportService.state(server);
                var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
                var fleet=MtrJourneyServer.fleet(simulator,fixture.rail);
                helper.assertTrue(fleet.values().stream().filter(Vehicle::getIsOnRoute).count()<=1,
                        "Two native depots sharing a physical single-track component never launch opposing trains together");
                fleet.values().stream().filter(Vehicle::getIsOnRoute).forEach(v->departedSidings.add(v.vehicleExtraData.getSidingId()));
                if(phase[0]==0){
                    if(!RailInfrastructureServer.nativeReady(level)||!CityLifeService.mayPublishView(level,fixture.civilian,fixture.start)){
                        if(ticks[0]>1200)helper.fail("Actual native depot/platform not ready: "+RailInfrastructureServer.status(level));return;
                    }
                    helper.assertTrue(fleet.size()==2,"Both ordinary native depots supply their own finite train, including the waiting train");
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_NPC_MTR_TIMETABLE ready_tick={} {}",ticks[0],fixture.nativeTimetables());
                    var person=CityLifeService.state(server).civilian(fixture.civilian);
                    CityLifeService.state(server).density(4);
                    balance[0]=person.gold();view[0]=EntityType.VILLAGER.create(level);
                    helper.assertTrue(view[0]!=null,"Native civilian entity type is available");
                    view[0].setUUID(person.id());view[0].setPos(Vec3.atBottomCenterOf(fixture.start));view[0].setPersistenceRequired();
                    view[0].getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                    helper.assertTrue(level.addFreshEntity(view[0]),"The existing civilian view enters a genuinely ticking native section");
                    fixture.travel(person);ticket[0]=person.trip();
                    helper.assertTrue(ticket[0]!=null&&level.getEntity(person.id())==view[0],"The ordinary city routine buys the native rail ticket without replacing its existing person");
                    var trip=state.trip(ticket[0]);paid[0]=trip.paid();
                    helper.assertTrue(paid[0]>0&&person.gold()==balance[0]-paid[0]&&state.route(trip.currentRoute()).mode()==TransportState.Mode.METRO,
                            "The real civilian wallet pays the real native route exactly once");
                    helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(server,ticket[0]),"Observed platform approach cannot be completed offscreen");
                    phase[0]=1;
                }else{
                    var trip=state.trip(ticket[0]);
                    if(phase[0]==1&&trip.materialized()){
                        helper.assertTrue(view[0].position().distanceToSqr(Vec3.atBottomCenterOf(fixture.start))>16,
                                "Native navigation moved the original villager to boarding before it entered a native seat");
                        var record=state.vehicle(trip.vehicle());nativeId[0]=Long.parseLong(record.nativeData().substring(record.nativeData().lastIndexOf('/')+1));
                        helper.assertTrue(simulator.isRiding(fixture.civilian,nativeId[0]),"The real simulator riding registry owns this civilian UUID");
                        helper.assertTrue(level.getEntity(fixture.civilian)==view[0]&&view[0].getPersistentData().contains(MtrNpcPassengers.RIDING),
                                "The original live person is the native car's visible passenger");
                        firstPose[0]=view[0].position();phase[0]=2;
                    }
                    if(phase[0]>=2){
                        // Move only the test observer so that the real passenger
                        // remains visible as the native engine drives the train.
                        if(view[0]!=null&&!view[0].isRemoved())fixture.observer.player.setPos(view[0].position().add(0,3,7));
                        Vehicle nativeVehicle=MtrJourneyServer.fleet(simulator,fixture.rail).get(nativeId[0]);
                        if(!trip.terminal()){
                            helper.assertTrue(nativeVehicle!=null&&trip.materialized(),"The same native vehicle remains authoritative throughout this ride");
                            VehicleRidingEntity[] seat={null};nativeVehicle.vehicleExtraData.iterateRidingEntities(r->{if(r.uuid.equals(fixture.civilian))seat[0]=r;});
                            if(seat[0]!=null){var pose=MtrNpcPassengers.pose(nativeVehicle,seat[0]);
                                helper.assertTrue(pose!=null&&view[0].position().distanceToSqr(pose.position())<16,
                                        "Visible passenger follows the actual moving native bogies, never an elapsed-time route substitute");}
                        }
                        if(phase[0]==2&&view[0].position().distanceToSqr(firstPose[0])>64){
                            CompoundTag nativeBody=new CompoundTag();view[0].saveWithoutId(nativeBody);
                            var saved=fixture.society.data.save(new CompoundTag(),level.registryAccess());
                            var reopened=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(saved,level.registryAccess());
                            helper.assertTrue(reopened.hg$getServices()!=null&&reopened.hg$getQuarantinedServices()==null
                                            &&reopened.hg$getServices().transport().trip(ticket[0]).vehicle().equals(trip.vehicle())
                                            &&reopened.hg$getServices().cityLife().civilian(fixture.civilian).trip().equals(ticket[0]),
                                    "Native saved data retains the same paid civilian ticket and exact native fleet binding");
                            fixture.society.carrier.hg$setServices(reopened.hg$getServices());
                            view[0].discard();var restored=EntityType.VILLAGER.create(level);restored.load(nativeBody);
                            helper.assertTrue(level.addFreshEntity(restored),"Native entity loading restores the same passenger UUID after its original body retires");
                            view[0]=restored;
                            simulator.stopRiding(fixture.civilian); // MTR's documented transient UUID index is empty after reopen.
                            reopenedAt[0]=ticks[0];phase[0]=3;
                        }
                        if(phase[0]==3&&ticks[0]>reopenedAt[0]+2){
                            helper.assertTrue(simulator.isRiding(fixture.civilian,nativeId[0])
                                            &&CityLifeService.state(server).civilian(fixture.civilian).gold()==balance[0]-paid[0]
                                            &&state.trip(ticket[0]).materialized(),
                                    "The saved ticket restores its exact native rider without another departure, fare, or biography");
                            phase[0]=4;
                        }
                        if(trip.status()==TransportState.Status.ARRIVED&&phase[0]==4){
                            helper.assertTrue(phase[0]==4&&view[0].position().distanceToSqr(firstPose[0])>128*128,
                                    "Arrival follows the train's real native journey and the restored ride");
                            helper.assertTrue(!simulator.isRiding(fixture.civilian,nativeId[0])
                                            &&view[0].position().distanceToSqr(Vec3.atBottomCenterOf(fixture.destination.boarding()))<4
                                            &&!view[0].getPersistentData().contains(MtrNpcPassengers.RIDING)
                                            &&!view[0].isNoAi()&&!view[0].isNoGravity()&&!view[0].noPhysics,
                                    "Actual open destination doors release the same civilian onto the generated platform with normal native movement restored");
                            helper.assertTrue(level.getEntitiesOfClass(Villager.class,view[0].getBoundingBox().inflate(32)).stream().filter(v->v.getUUID().equals(fixture.civilian)).count()==1
                                            &&CityLifeService.state(server).civilian(fixture.civilian).gold()==balance[0]-paid[0],
                                    "Native checkpoint and disembarking leave exactly one person and one fare");
                            phase[0]=5;
                        }
                        if(phase[0]==5){
                            helper.assertTrue(nativeVehicle!=null,"The original native train remains present after passenger arrival");
                            if(!nativeVehicle.getIsOnRoute()){
                                var nativeSiding=simulator.sidingIdMap.get(nativeVehicle.vehicleExtraData.getSidingId());
                                var home=fixture.rail.stops().stream().filter(s->s.depot()&&nativeSiding.containsPos(s.inside())&&nativeSiding.containsPos(s.entrance())).findFirst().orElseThrow();
                                var head=nativeVehicle.getHeadPositionAndTiltAngle().position();
                                helper.assertTrue(head.x()>=Math.min(home.inside().getX(),home.entrance().getX())-2
                                                &&head.x()<=Math.max(home.inside().getX(),home.entrance().getX())+2
                                                &&Math.abs(head.z()-home.inside().getZ())<2,
                                        "The same native train physically returns to its original siding after the real outbound and return journey");
                                if(!returnedToDepot[0])com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_NPC_MTR_TIMETABLE returned_tick={} {}",ticks[0],fixture.nativeTimetables());
                                returnedToDepot[0]=true;
                            }
                            if(returnedToDepot[0]&&departedSidings.size()==2){
                                helper.assertTrue(state.trip(ticket[0]).status()==TransportState.Status.ARRIVED
                                                &&CityLifeService.state(server).civilian(fixture.civilian).gold()==balance[0]-paid[0],
                                        "The other depot receives a real timetable departure after the first returns, with no repeated civilian fare or arrival");
                                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_NPC_MTR_ROUNDTRIP_PASSED tick={} departed_depots={} {}",ticks[0],departedSidings.size(),fixture.nativeTimetables());
                                finished[0]=true;fixture.close();helper.succeed();return;
                            }
                        }
                    }
                }
                if(ticks[0]%1000==0)nativeSnapshots.add("tick="+ticks[0]+" "+fixture.nativeStatus(ticket[0]));
                // Finite native timetables space departures by each siding's
                // complete circuit. The second depot may have just missed its
                // slot while the first was still returning, so two real circuits
                // require a separate bound from the passenger's one-way ride.
                if(ticks[0]>11900){
                    com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_NPC_MTR_DIAGNOSTICS phase={} trip={} current={} history={}",
                            phase[0],ticket[0]==null?"none":state.trip(ticket[0]),fixture.nativeStatus(ticket[0])+" timetables="+fixture.nativeTimetables(),nativeSnapshots);
                    helper.fail("Actual civilian MTR journey timed out: phase="+phase[0]+", returned="+returnedToDepot[0]
                            +", departed_depots="+departedSidings.size()+"; see HG_NATIVE_NPC_MTR_DIAGNOSTICS for native fleet history");
                }
            }catch(Exception|Error failure){finished[0]=true;fixture.close();if(failure instanceof RuntimeException r)throw r;if(failure instanceof Error e)throw e;throw new AssertionError(failure);}
        });
    }

    @GameTest(template="empty",batch="huntersgates_native_player_mtr_mode",timeoutTicks=4000)
    public static void paidNativePassengerModeSurvivesVanillaResetAndNativeDismountRestoresCollision(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper);
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener(){
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info){}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){fixture.close();}
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){fixture.close();}
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo a,net.minecraft.gametest.framework.GameTestInfo b,net.minecraft.gametest.framework.GameTestRunner runner){fixture.close();}
        });
        var player=fixture.observer.player;
        // Ordinary supported Survival body, before any ticket or native admission.
        player.setNoGravity(false);fixture.observer.state().golds=100_000;
        player.doTick();helper.assertTrue(!player.noPhysics&&!player.isNoGravity(),"An ordinary player retains vanilla collision and gravity");
        org.mtr.MTR.updateRidingEntity(player,false);
        player.doTick();helper.assertTrue(!player.noPhysics,"A native registry entry alone cannot regrant collision bypass without an admitted ticket");
        org.mtr.MTR.updateRidingEntity(player,true);
        int[] phase={0},ticks={0},observed={0};UUID[] ticket={null};long[] nativeId={0},sidingId={0},balance={0};
        helper.startSequence().thenExecuteFor(3900,()->{
            if(fixture.closed)return;
            ticks[0]++;
            try {
                var state=TransportService.state(fixture.level.getServer());
                var simulator=MtrNativeAdapter.simulator(fixture.level).orElseThrow();
                if(phase[0]==0){
                    if(!RailInfrastructureServer.nativeReady(fixture.level))return;
                    var quote=TransportService.quote(player.server,fixture.origin.id(),fixture.destination.id(),100_000,Set.of(TransportState.Mode.METRO));
                    if(!quote.available())return;
                    balance[0]=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(player);
                    var purchase=TransportService.requestPassengerTrip(player,fixture.origin.id(),fixture.destination.id(),Set.of(TransportState.Mode.METRO),100_000);
                    helper.assertTrue(purchase.ok(),"Actual passenger ticket purchase succeeds: "+purchase.message());ticket[0]=purchase.tripId();
                    var trip=state.trip(ticket[0]);
                    helper.assertTrue(trip.paid()>0&&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(player)==balance[0]-trip.paid(),"The original native wallet pays the canonical ticket once");
                    phase[0]=1;
                } else if(phase[0]==1){
                    var from=simulator.platforms.stream().filter(p->p.containsPos(fixture.origin.inside())&&p.containsPos(fixture.origin.entrance())).findFirst().orElseThrow();
                    var to=simulator.platforms.stream().filter(p->p.containsPos(fixture.destination.inside())&&p.containsPos(fixture.destination.entrance())).findFirst().orElseThrow();
                    var vehicle=MtrJourneyServer.fleet(simulator,fixture.rail).values().stream().filter(v->v.vehicleExtraData.getThisPlatformId()==from.getId()
                            &&v.vehicleExtraData.getNextPlatformId()==to.getId()&&v.vehicleExtraData.getDoorMultiplier()>0).findFirst().orElse(null);
                    if(vehicle==null)return;
                    nativeId[0]=vehicle.getId();sidingId[0]=vehicle.vehicleExtraData.getSidingId();
                    nativePlayerRidingPacket(player,sidingId[0],nativeId[0],0);
                    helper.assertTrue(state.trip(ticket[0]).materialized(),"The original authenticated native packet binds the paid ticket before rider mode is restored");
                    phase[0]=2;
                } else if(phase[0]==2){
                    if(!simulator.isRiding(player.getUUID(),nativeId[0]))return;
                    helper.assertTrue(com.huntersandgates.transport.service.mixin.MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID()),"MTR owns the actual current rider registry");
                    // This is the ordinary server connection body path, including
                    // vanilla Player.tick's reset, not a direct compatibility call.
                    player.doTick();
                    helper.assertTrue(player.noPhysics&&player.isNoGravity(),"Paid native passenger mode survives the real vanilla Player.tick reset");
                    helper.assertTrue(com.nexshey.huntersociety.market.PlayerGuildFunds.balance(player)==balance[0]-state.trip(ticket[0]).paid(),"Body ticks cannot debit another fare");
                    if(++observed[0]<8)return;
                    nativePlayerRidingPacket(player,sidingId[0],nativeId[0],-1);phase[0]=3;
                } else {
                    if(simulator.isRiding(player.getUUID(),nativeId[0]))return;
                    player.doTick();
                    helper.assertTrue(!player.noPhysics&&!player.isNoGravity()
                                    &&!com.huntersandgates.transport.service.mixin.MtrMainAccessor.huntersgates$ridingPlayers().containsKey(player.getUUID()),
                            "Original native dismount removes its registry and restores ordinary collision/gravity");
                    helper.succeed();return;
                }
            } catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
        }).thenExecute(()->helper.fail("Paid native rider lifecycle not completed in bounded real ticks; phase="+phase[0]+" ticks="+ticks[0]));
    }

    private static void nativePlayerRidingPacket(net.minecraft.server.level.ServerPlayer player,long siding,long vehicle,int car)throws ReflectiveOperationException {
        var update=new org.mtr.core.operation.UpdateVehicleRidingEntities(siding,vehicle);
        update.add(new VehicleRidingEntity(player.getUUID(),car,0,0,0,false,false,false,false,false,false,false));
        String content=org.mtr.core.tool.Utilities.getJsonObjectFromData(update).toString();
        // Pinned server-side packet constructor; create() itself is client-only.
        var constructor=org.mtr.packet.PacketUpdateVehicleRidingEntities.class.getDeclaredConstructor(String.class,boolean.class);constructor.setAccessible(true);
        var packet=constructor.newInstance(content,car<0);
        packet.runServer(player.server,player);
    }

    private static final class Fixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture society;final ServerLevel level;final TestHunters observer;
        final RailInfrastructurePlan rail;final RailInfrastructurePlan.Stop origin,destination;final UUID civilian;final BlockPos start;
        final Map<ServerLevel,Object> active;final Object previous;final Set<Long> chunks=new HashSet<>();boolean closed;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;observer=TestHunters.unawakened(helper);
            int x=1_214_016,z=1_214_016;
            var depot=facility(FacilityKind.RAIL_DEPOT,89,x,z);var a=facility(FacilityKind.RAIL_STATION,88,x+128,z);var b=facility(FacilityKind.RAIL_STATION,89,x+384,z);
            var otherDepot=facility(FacilityKind.RAIL_DEPOT,90,x+544,z);
            var home=facility(FacilityKind.HOUSE,1,x+80,z+64);
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var infrastructure=(InfrastructurePlan)constructor.newInstance(37L,"a".repeat(64),"b".repeat(64),List.of(depot,a,b,otherDepot,home),List.of(),List.of());
            var stopDepot=stop(depot,true);var stopOtherDepot=stop(otherDepot,true);origin=stop(a,false);destination=stop(b,false);
            var link=new RailInfrastructurePlan.Link("mtr/native_npc_passengers",origin.id(),destination.id(),256,List.of());
            var depotLink=new RailInfrastructurePlan.Link("mtr/native_npc_depot",stopDepot.id(),origin.id(),128,List.of());
            var otherDepotLink=new RailInfrastructurePlan.Link("mtr/native_npc_other_depot",destination.id(),stopOtherDepot.id(),160,List.of());
            var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();
            var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
            for(Rail track:List.of(stopDepot.track(),origin.track(),destination.track(),stopOtherDepot.track(),
                    MtrNativeAdapter.straight(stopDepot.inside(),origin.entrance(),TransportMode.TRAIN,false,false),
                    MtrNativeAdapter.straight(origin.inside(),destination.entrance(),TransportMode.TRAIN,false,false),
                    MtrNativeAdapter.straight(destination.inside(),stopOtherDepot.entrance(),TransportMode.TRAIN,false,false)))put.invoke(null,tracks,track);
            var rc=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);rc.setAccessible(true);
            rail=(RailInfrastructurePlan)rc.newInstance("c".repeat(64),List.of(stopDepot,origin,destination,stopOtherDepot),List.of(depotLink,link,otherDepotLink),List.of(),tracks);
            var saved=InfrastructureSavedData.create(infrastructure);
            for(int cx=(x-16)>>4;cx<=(x+640)>>4;cx++)for(int cz=(z-16)>>4;cz<=(z+96)>>4;cz++){
                if(!rail.reservesChunk(cx,cz)&&!infrastructure.reservesChunk(cx,cz))continue;
                level.setChunkForced(cx,cz,true);chunks.add(ChunkPos.asLong(cx,cz));var proto=RoadFurnitureGameTests.chunk(level,new ChunkPos(cx,cz));
                for(int xx=cx*16;xx<cx*16+16;xx++)for(int zz=cz*16;zz<cz*16+16;zz++)for(int y=64;y<70;y++)proto.setBlockState(new BlockPos(xx,y,zz),Blocks.STONE.defaultBlockState(),false);
                InfrastructureGeneration.build(proto,infrastructure);RailInfrastructureGeneration.build(proto,rail);
                for(int xx=cx*16;xx<cx*16+16;xx++)for(int zz=cz*16;zz<cz*16+16;zz++)for(int y=64;y<=104;y++){
                    BlockPos at=new BlockPos(xx,y,zz);level.setBlock(at,proto.getBlockState(at),2);
                    var source=proto.getBlockEntity(at);var live=level.getBlockEntity(at);
                    if(source!=null&&live!=null)live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                }
                if(infrastructure.reservesChunk(cx,cz))saved.markComplete(cx,cz);
            }
            society.active.put(level,saved);society.state.bind(infrastructure.fingerprint());society.state.density(0);
            for(var f:infrastructure.facilities())society.state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
            helper.assertTrue(!society.state.civilians().isEmpty(),"The ordinary occupied-house policy creates real funded residents for this native journey");
            for(var person:society.state.civilians())set(person,"routine",CityLifeState.Routine.SHELTERED);
            civilian=society.state.civilians().iterator().next().id();var person=society.state.civilian(civilian);start=origin.boarding().offset(8,0,0);
            set(person,"location",origin.id());set(person,"position",new CityLifeState.Position(start.getX(),start.getY(),start.getZ()));
            var field=RailInfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,Object>)field.get(null);
            Class<?> checkpointType=Class.forName(RailInfrastructureServer.class.getName()+"$Checkpoint");
            var cc=checkpointType.getDeclaredConstructor(String.class,boolean.class,CompoundTag.class);cc.setAccessible(true);
            Class<?> activeType=Class.forName(RailInfrastructureServer.class.getName()+"$Active");var ac=activeType.getDeclaredConstructor(RailInfrastructurePlan.class,checkpointType);ac.setAccessible(true);
            previous=active.put(level,ac.newInstance(rail,cc.newInstance(rail.fingerprint(),false,null)));
            observer.player.setPos(Vec3.atBottomCenterOf(origin.boarding()).add(-4,0,0));observer.player.setNoGravity(true);
            observer.player.getAbilities().invulnerable=true;level.addNewPlayer(observer.player);society.registerPlayer(observer.player);
            helper.assertTrue(InfrastructureServer.isReady(level,a.id())&&InfrastructureServer.isReady(level,b.id())
                            &&!level.getBlockState(origin.boarding().below()).getCollisionShape(level,origin.boarding().below()).isEmpty(),
                    "Both real production station transactions and actual boarding floors exist before the native service is started");
        }
        private static InfrastructurePlan.Facility facility(FacilityKind kind,int index,int x,int z){
            var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
            return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/"+index,new SiteKey(0,0),kind,box,71,Direction.WEST,
                    InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,71));
        }
        private static RailInfrastructurePlan.Stop stop(InfrastructurePlan.Facility f,boolean depot){
            var e=f.entrance();Position entrance=new Position(e.getX(),f.groundY()+RailInfrastructurePlan.HEIGHT,e.getZ()),inside=entrance.offset(28,0,0);
            return new RailInfrastructurePlan.Stop(f.id(),f,inside,entrance,MtrNativeAdapter.straight(inside,entrance,TransportMode.TRAIN,!depot,depot),depot);
        }
        private static void set(Object object,String name,Object value)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}
        void travel(CityLifeState.Civilian person)throws Exception{
            var method=CityLifeService.class.getDeclaredMethod("travel",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class);method.setAccessible(true);
            method.invoke(null,level.getServer(),CityLifeService.state(level.getServer()),person,destination.id());
        }
        String nativeTimetables()throws ReflectiveOperationException{
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();long now=simulator.getCurrentMillis();List<String> values=new ArrayList<>();
            var times=org.mtr.core.data.Siding.class.getDeclaredField("departures");times.setAccessible(true);
            var duration=org.mtr.core.data.Siding.class.getDeclaredMethod("getJourneyTime");duration.setAccessible(true);
            var interval=org.mtr.core.data.Siding.class.getDeclaredMethod("getRepeatInterval",long.class);interval.setAccessible(true);
            for(var vehicle:MtrJourneyServer.fleet(simulator,rail).values()){
                var siding=simulator.sidingIdMap.get(vehicle.vehicleExtraData.getSidingId());
                var departures=(org.mtr.libraries.it.unimi.dsi.fastutil.longs.LongList)times.get(siding);
                long repeat=(Long)interval.invoke(siding,0L),next=Long.MAX_VALUE;
                long offset=departures.isEmpty()||repeat==0?0:(now-departures.getLong(0))/repeat*repeat;
                for(long departure:departures){long candidate=departure+offset;if(candidate<now&&repeat>0)candidate+=repeat;if(candidate>=now)next=Math.min(next,candidate);}
                values.add("siding="+siding.getId()+"/vehicle="+vehicle.getId()+"/on_route="+vehicle.getIsOnRoute()
                        +"/journey_ms="+duration.invoke(siding)+"/next_slot_ms="+(next==Long.MAX_VALUE?"none":next-now)+"/slots="+departures.size());
            }
            return "native_clock="+now+" "+values;
        }
        String nativeStatus(UUID ticket){
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow();var state=TransportService.state(level.getServer());
            var trip=ticket==null?null:state.trip(ticket);var route=trip==null?null:state.route(trip.currentRoute());
            var body=level.getEntity(civilian);var person=CityLifeService.state(level.getServer()).civilian(civilian);
            long from=simulator.platforms.stream().filter(p->p.containsPos(origin.inside())&&p.containsPos(origin.entrance())).mapToLong(p->p.getId()).findFirst().orElse(0);
            long to=simulator.platforms.stream().filter(p->p.containsPos(destination.inside())&&p.containsPos(destination.entrance())).mapToLong(p->p.getId()).findFirst().orElse(0);
            long wanted=MtrNativeAdapter.stableId("route/mtr/native_npc_passengers");
            return "clock="+simulator.getCurrentMillis()+", game_tick="+level.getGameTime()+", ready="+RailInfrastructureServer.nativeReady(level)
                    +", route_available="+state.available(route)+", density="+CityLifeService.state(level.getServer()).density()
                    +", person="+(person==null?"absent":person.health()+"/"+person.trip())
                    +", live_body="+(body==null?"absent":body.position()+"/alive="+body.isAlive()+"/ticking="+level.isPositionEntityTicking(body.blockPosition())
                        +"/boarding_distance="+body.distanceToSqr(Vec3.atBottomCenterOf(origin.boarding()))+"/tags="+body.getPersistentData())
                    +", expected="+from+"->"+to+"/route="+wanted+", fleet="+MtrJourneyServer.fleet(simulator,rail).values().stream().limit(4).map(vehicle->{
                        var head=vehicle.getHeadPositionAndTiltAngle();var data=vehicle.vehicleExtraData;
                        return vehicle.getId()+"/on_route="+vehicle.getIsOnRoute()+"/head="+(head==null?"absent":head.position())
                                +"/platform="+data.getThisPlatformId()+"->"+data.getNextPlatformId()+"/route="+data.getThisRouteId()+"->"+data.getNextRouteId()
                                +"/doors="+data.getDoorMultiplier();
                    }).toList();
        }
        @Override public void close(){
            if(closed)return;closed=true;org.mtr.MTR.updateRidingEntity(observer.player,true);Entity body=level.getEntity(civilian);if(body!=null)body.discard();observer.close();
            MtrNpcPassengers.stopped(level);active.remove(level);
            MtrNativeAdapter.simulator(level).ifPresent(simulator->{
                simulator.stopRiding(civilian);
                var remove=new org.mtr.core.operation.DeleteDataRequest();
                for(var stop:rail.stops()){
                    if(stop.depot()){
                        long id=MtrNativeAdapter.stableId("depot/"+stop.id());var depot=simulator.depotIdMap.get(id);
                        if(depot!=null)for(long routeId:depot.getRouteIds())remove.addRouteId(routeId);
                        remove.addDepotId(id);
                        simulator.sidings.stream().filter(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance())).forEach(s->remove.addSidingId(s.getId()));
                    }else{
                        remove.addStationId(MtrNativeAdapter.stableId("station/"+stop.id()));
                        simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).forEach(p->remove.addPlatformId(p.getId()));
                    }
                }
                rail.links().forEach(link->remove.addRouteId(MtrNativeAdapter.stableId("route/"+link.id())));
                rail.tracks().forEach(track->remove.addRailId(track.rail().getHexId()));remove.delete(simulator);
            });
            if(previous!=null)active.put(level,previous);
            for(long key:chunks){var chunk=new ChunkPos(key);level.setChunkForced(chunk.x,chunk.z,false);}society.close();
        }
    }
}
