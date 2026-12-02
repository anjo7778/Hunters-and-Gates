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

    @GameTest(template="empty",batch="huntersgates_native_npc_mtr",timeoutTicks=4000)
    public static void civilianWalksBoardsActualTrainRejoinsSavedNativeRideAndLeavesAtItsRealPlatform(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper);int[] ticks={0},phase={0},reopenedAt={0};UUID[] ticket={null};
        long[] balance={0},paid={0},nativeId={0};Vec3[] firstPose={null};Villager[] view={null};boolean[] finished={false};
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
                ticks[0]++;
                var level=fixture.level;var server=level.getServer();var state=TransportService.state(server);
                var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
                if(phase[0]==0){
                    if(!RailInfrastructureServer.nativeReady(level)||!CityLifeService.mayPublishView(level,fixture.civilian,fixture.start)){
                        if(ticks[0]>1200)helper.fail("Actual native depot/platform not ready: "+RailInfrastructureServer.status(level));return;
                    }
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
                        if(trip.status()==TransportState.Status.ARRIVED){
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
                            finished[0]=true;fixture.close();helper.succeed();return;
                        }
                    }
                }
                if(ticks[0]>3900)helper.fail("Actual civilian MTR journey timed out: phase="+phase[0]+", native="+RailInfrastructureServer.status(level)
                        +", trip="+(ticket[0]==null?"none":state.trip(ticket[0]))+", body="+(view[0]==null?"none":view[0].position()));
            }catch(Exception|Error failure){finished[0]=true;fixture.close();if(failure instanceof RuntimeException r)throw r;if(failure instanceof Error e)throw e;throw new AssertionError(failure);}
        });
    }

    private static final class Fixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture society;final ServerLevel level;final TestHunters observer;
        final RailInfrastructurePlan rail;final RailInfrastructurePlan.Stop origin,destination;final UUID civilian;final BlockPos start;
        final Map<ServerLevel,Object> active;final Object previous;final Set<Long> chunks=new HashSet<>();boolean closed;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper)throws Exception{
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;observer=TestHunters.unawakened(helper);
            int x=1_214_016,z=1_214_016;
            var depot=facility(FacilityKind.RAIL_DEPOT,89,x,z);var a=facility(FacilityKind.RAIL_STATION,88,x+128,z);var b=facility(FacilityKind.RAIL_STATION,89,x+384,z);
            var home=facility(FacilityKind.HOUSE,1,x+80,z+64);
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var infrastructure=(InfrastructurePlan)constructor.newInstance(37L,"a".repeat(64),"b".repeat(64),List.of(depot,a,b,home),List.of(),List.of());
            var stopDepot=stop(depot,true);origin=stop(a,false);destination=stop(b,false);
            var link=new RailInfrastructurePlan.Link("mtr/native_npc_passengers",origin.id(),destination.id(),256,List.of());
            var depotLink=new RailInfrastructurePlan.Link("mtr/native_npc_depot",stopDepot.id(),origin.id(),128,List.of());
            var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();
            var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
            for(Rail track:List.of(stopDepot.track(),origin.track(),destination.track(),
                    MtrNativeAdapter.straight(stopDepot.inside(),origin.entrance(),TransportMode.TRAIN,false,false),
                    MtrNativeAdapter.straight(origin.inside(),destination.entrance(),TransportMode.TRAIN,false,false)))put.invoke(null,tracks,track);
            var rc=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);rc.setAccessible(true);
            rail=(RailInfrastructurePlan)rc.newInstance("c".repeat(64),List.of(stopDepot,origin,destination),List.of(depotLink,link),List.of(),tracks);
            var saved=InfrastructureSavedData.create(infrastructure);
            for(int cx=(x-16)>>4;cx<=(x+448)>>4;cx++)for(int cz=(z-16)>>4;cz<=(z+96)>>4;cz++){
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
        @Override public void close(){
            if(closed)return;closed=true;Entity body=level.getEntity(civilian);if(body!=null)body.discard();observer.close();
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
