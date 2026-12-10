package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.test.NativeSocietyCityLifeGameTests.load;
import static com.huntersandgates.test.NativeSocietyCityLifeGameTests.whenResidenceReady;

/** Actual native vehicle boarding is loaded only with its optional transport runtime. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCityLifeGameTests {
    private NativeTransportCityLifeGameTests() {}

    @GameTest(template="empty",batch="huntersgates_citylife_ready_passengers",timeoutTicks=260)
    public static void actualCivilianTripBoardsItsExistingViewAndSurvivesTheRoutineAndNativeReload(GameTestHelper helper)throws Exception{
        whenResidenceReady(helper,(fixture,observer)->{
            fixture.state.density(24);
            var server=fixture.level.getServer();var person=fixture.state.civilians().iterator().next();
            BlockPos origin=fixture.apartment.entrance();
            for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
                var at=origin.offset(dx,0,dz);fixture.level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int dy=0;dy<4;dy++)fixture.level.setBlock(at.above(dy),Blocks.AIR.defaultBlockState(),3);
            }
            observer.player.setPos(Vec3.atBottomCenterOf(origin).add(-4,0,0));
            var original=EntityType.VILLAGER.create(fixture.level);original.setUUID(person.id());original.setPos(Vec3.atBottomCenterOf(origin));
            original.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);original.setNoAi(true);fixture.level.addFreshEntity(original);
            var transport=SocietyServices.state(server).transport();
            transport.register(new TransportState.Route("civilian/actual_boarding",fixture.apartment.id(),fixture.hotel.id(),TransportState.Mode.BUS,0,160,9,2,1,
                    TransportState.ServiceStatus.READY,"Explicit native passenger fixture",List.of()));
            var travel=CityLifeService.class.getDeclaredMethod("travel",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class);travel.setAccessible(true);
            travel.invoke(null,server,fixture.state,person,fixture.hotel.id());UUID tripId=person.trip();
            helper.assertTrue(tripId!=null&&!original.isRemoved()&&fixture.level.getEntity(person.id())==original,
                    "Committing the actual paid civilian commute retains the existing visible person");
            var routine=CityLifeService.class.getDeclaredMethod("materialize",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,InfrastructurePlan.class);routine.setAccessible(true);
            routine.invoke(null,server,fixture.state,person,InfrastructureServer.planFor(fixture.level).orElseThrow());
            helper.assertTrue(!original.isRemoved(),"The ordinary civilian routine retains its waiting traveler instead of discarding the boarding approach");
            UUID vehicleId=UUID.randomUUID(),entityId=UUID.randomUUID();
            transport.registerVehicle(new TransportState.Vehicle(vehicleId,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_bus",fixture.apartment.id(),
                    TransportState.VehicleStatus.STORED,entityId,null,null,-1,0,true,java.util.Set.of(),0,100,""));
            helper.assertTrue(transport.materialize(tripId,vehicleId,com.huntersandgates.transport.service.TransportService.clock(server)),"The real transport owner reserves the exact civilian ticket");
            var bus=com.huntersandgates.transport.vehicle.AutomobilityAdapter.create(fixture.level,entityId,"huntersgates:city_bus",Vec3.atBottomCenterOf(origin).add(2,0,0),0,true);fixture.level.addFreshEntity(bus);
            try{
                var board=com.huntersandgates.transport.vehicle.RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,TransportState.Trip.class,io.github.foundationgames.automobility.entity.AutomobileEntity.class);board.setAccessible(true);
                helper.assertTrue((boolean)board.invoke(null,fixture.level,transport.trip(tripId),bus)&&original.getVehicle()==bus,
                        "The production RoadTraffic materializer boards the same actual villager into the native bus");
                routine.invoke(null,server,fixture.state,person,InfrastructureServer.planFor(fixture.level).orElseThrow());
                helper.assertTrue(!original.isRemoved()&&fixture.level.getEntity(person.id())==original&&fixture.data.getHunterProfile(person.id())==null,
                        "A boarded civilian survives the next ordinary routine without duplication or a fake Hunter biography");
                var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());fixture.carrier.hg$setServices(restored.hg$getServices());
                var current=CityLifeService.state(server);routine.invoke(null,server,current,current.civilian(person.id()),InfrastructureServer.planFor(fixture.level).orElseThrow());
                helper.assertTrue(!original.isRemoved()&&current.civilian(person.id()).trip().equals(tripId)&&original.getVehicle()==bus,
                        "The authoritative native checkpoint reload reconnects the same physical civilian and its unchanged ticket");
                helper.assertTrue(!CityLifeService.mayAdvanceOffscreen(server,tripId),"Visible passengers cannot complete a waiting journey through abstract movement");
                SocietyServices.state(server).transport().configure(new TransportState.Options(0,true,false,false,false,false,false));
                helper.assertTrue(CityLifeService.mayAdvanceOffscreen(server,tripId),"Explicitly disabled traffic preserves the user's choice without freezing the civilian economy");
            }finally{original.stopRiding();original.discard();bus.destroyAutomobile(false,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
        });
    }

    /** A saved-ticket fixture with deliberately unavailable native road evidence.
     * It proves body/escrow preservation and bounded retry fairness, never road
     * commissioning, a paid booking flow or a successful native journey. */
    @GameTest(template="empty",batch="huntersgates_native_pending_road",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeRoadRejoinPreservesOriginalBodiesCargoAndTicketsWhileEvidenceIsUnavailable(GameTestHelper helper)throws Exception{
        var fixture=new PendingRoadFixture(helper);
        NativeFixtureReadiness.run(helper,"native_pending_road_rejoin",fixture::ready,160,()->{
            try {
                if(!fixture.published){fixture.publish(helper);return;}
                fixture.verify(helper);
                if(fixture.level.getGameTime()-fixture.publishedAt>=50){
                    for(var body:fixture.bodies)helper.assertTrue(fixture.retryAfter(body.getUUID())>0,
                            "Every one of 32 original pending bodies receives a bounded retry; early unavailable views cannot starve later ones");
                    helper.assertTrue(fixture.bodies.stream().allMatch(body->body.tickCount>0),
                            "The retained Automobility bodies actually tick in the native entity system");
                    System.out.println("HG_NATIVE_PENDING_ROAD_REJOIN_PASSED bodies=32 wrong_generation_rejected=true native_save_reload=true escrow_unchanged=true cargo_unchanged=true retries_fair=true");
                    fixture.close();helper.succeed();
                }
            }catch(Exception failure){throw new IllegalStateException("Native pending-road fixture failed",failure);}
        },fixture::close,()->"published="+fixture.published+" bodies="+fixture.bodies.size());
    }

    private static final class PendingRoadFixture implements AutoCloseable {
        private static final int X=1_493_760,Z=1_493_760,Y=200,COUNT=32;
        private static final String GENERATION="huntersgates_generation";
        private final NativeSocietyCityLifeGameTests.Fixture society;
        private final ServerLevel level;
        private final Set<Long> previousForced;
        private final List<Long> chunks=new ArrayList<>();
        private final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        private final List<AutomobileEntity> bodies=new ArrayList<>();
        private final List<UUID> registrations=new ArrayList<>();
        private final List<Vec3> positions=new ArrayList<>();
        private final List<ItemStack> cargo=new ArrayList<>();
        private final ChunkPos absent=new ChunkPos(1_900_064>>4,1_900_000>>4);
        private CompoundTag ledger;
        private boolean published,closed;
        private long publishedAt;

        private PendingRoadFixture(GameTestHelper helper)throws Exception {
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;
            previousForced=Set.copyOf(level.getForcedChunks());
            for(int cx=X>>4;cx<=(X+63)>>4;cx++)for(int cz=Z>>4;cz<=(Z+31)>>4;cz++){
                chunks.add(ChunkPos.asLong(cx,cz));level.setChunkForced(cx,cz,true);level.getChunk(cx,cz);
            }
            for(int x=X;x<X+64;x++)for(int z=Z;z<Z+32;z++)for(int y=Y-1;y<Y+5;y++){
                var at=new BlockPos(x,y,z);blocks.put(at,level.getBlockState(at));
                helper.assertTrue(level.getBlockEntity(at)==null,"The disposable parking fixture does not replace an owned block entity");
                level.setBlock(at,(y==Y-1?Blocks.STONE:Blocks.AIR).defaultBlockState(),2);
            }
        }

        private boolean ready(){return NativeFixtureReadiness.ready(level,chunks,Y);}

        private void publish(GameTestHelper helper)throws Exception {
            helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                    "The distant route endpoint is genuinely unavailable before any rejoin request");
            var state=TransportService.state(level.getServer());
            state.configure(new TransportState.Options(0,true,false,false,false,false,false));
            // This is only a canonical saved-source fixture. No live provider,
            // facility receipt or physical road observation is installed.
            var snapshot=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(1_900_000,1_900_000),
                    new NativeStreetStrip.Point(1_900_064,1_900_000)),3,
                    (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
            var path=RoadVehicleRoute.observed("e".repeat(64),snapshot,3).orElseThrow();
            var route=new TransportState.Route("road/pending_native_fixture","pending/origin","pending/destination",
                    TransportState.Mode.TAXI,0,path.distance(),7,20,1,TransportState.ServiceStatus.READY,path.fingerprint(),path.references());
            state.register(route);
            helper.assertTrue(RoadVehicleRoute.nativeReference(route.roadEdges()).isPresent()
                            &&TransportService.roadPath(level,route)==null,
                    "Canonical native references never substitute for missing live provider/facility evidence");
            long cycle=TransportService.clock(level.getServer());
            for(int i=0;i<COUNT;i++){
                UUID registration=UUID.randomUUID(),entity=UUID.randomUUID();
                var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,UUID.randomUUID());
                var trip=state.book(UUID.randomUUID(),actor,TransportState.Purpose.PERSONAL,List.of(route),cycle,"retained_manifest/"+i);
                Vec3 position=new Vec3(X+4+(i%8)*8,Y,Z+4+(i/8)*8);
                var body=AutomobilityAdapter.create(level,entity,"huntersgates:city_taxi",position,0,true);
                body.setRearAttachment(RearAttachmentType.CHEST);
                var stack=new ItemStack(Items.DIAMOND,i+1);
                stack.set(DataComponents.CUSTOM_NAME,Component.literal("Original pending cargo "+i));
                ((Container)body.getRearAttachment()).setItem(0,stack.copy());
                body.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,registration);
                body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip.id());
                body.getPersistentData().putLong(GENERATION,7);
                var saved=AutomobilityAdapter.capture(body);
                state.registerVehicle(new TransportState.Vehicle(registration,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),
                        "huntersgates:city_taxi",route.origin(),TransportState.VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),120,83,saved.toString()));
                helper.assertTrue(state.materialize(trip.id(),registration,cycle),"The authoritative transport owner retains the exact saved ticket/body association");
                if(i==0){
                    var stale=AutomobilityAdapter.restore(level,entity,saved,position);
                    stale.getPersistentData().putLong(GENERATION,6);
                    CompoundTag before=TransportCodec.encode(state);
                    helper.assertTrue(!RoadTrafficServer.joined(level,stale)&&!level.addFreshEntity(stale)
                                    &&level.getEntity(entity)==null&&before.equals(TransportCodec.encode(state)),
                            "A stale native generation is still rejected by the actual join event without modifying escrow or registration");
                    stale.hitboxes.forEach(Entity::discard);stale.discard();
                }
                AutomobilityAdapter.steer(body,position.add(0,0,10),false);body.input.accelerating=true;
                registrations.add(registration);bodies.add(body);positions.add(position);cargo.add(stack);
                helper.assertTrue(level.addFreshEntity(body)&&level.getEntity(entity)==body&&!body.isRemoved(),
                        "Unavailable distant road evidence cannot cancel the authoritative native body joining");
                helper.assertTrue(!body.input.accelerating&&body.getFrontAttachment() instanceof CityAutopilotAttachment driver
                                &&driver.commandDescription().contains("/stop=true/"),
                        "The original native driver is commanded to halt before pending evidence is retried");
            }
            ledger=TransportCodec.encode(state);
            var reloaded=(SocietyServicesCarrier)(Object)load(society.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(ledger.equals(TransportCodec.encode(reloaded.hg$getServices().transport())),
                    "The actual native Society save/load preserves all pending trip escrow, route references, cargo manifests and vehicle generations");
            society.carrier.hg$setServices(reloaded.hg$getServices());
            publishedAt=level.getGameTime();published=true;
        }

        private void verify(GameTestHelper helper){
            var state=TransportService.state(level.getServer());
            helper.assertTrue(ledger.equals(TransportCodec.encode(state)),
                    "Waiting and bounded native retries cannot settle tickets, issue refunds, replace generations or alter serialized cargo");
            helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                    "Pending route retries and diagnostics cannot load the missing distant endpoint");
            for(int i=0;i<bodies.size();i++){
                var body=bodies.get(i);var item=((Container)body.getRearAttachment()).getItem(0);
                helper.assertTrue(level.getEntity(body.getUUID())==body&&!body.isRemoved()
                                &&state.vehicle(registrations.get(i)).entityId().equals(body.getUUID()),
                        "The same ledger-authorized native body remains present; no replacement or duplicate is manufactured");
                helper.assertTrue(ItemStack.isSameItemSameComponents(cargo.get(i),item)&&cargo.get(i).getCount()==item.getCount(),
                        "The native chest retains the exact original stack and components");
                helper.assertTrue("waiting_for_native_road_evidence".equals(RoadTrafficServer.diagnostics(level,registrations.get(i)).get("state")),
                        "Read-only diagnostics identify the pending native route without dereferencing an unavailable path");
                helper.assertTrue(!body.input.accelerating&&body.position().subtract(positions.get(i)).horizontalDistanceSqr()<.01,
                        "Unavailable evidence keeps the native body stopped instead of manufacturing journey progress");
            }
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,new AABB(X-4,Y-4,Z-4,X+68,Y+8,Z+36)).isEmpty(),
                    "Rejected generations and retained native chests do not drop duplicate cargo");
        }

        private long retryAfter(UUID entity)throws Exception {
            // Read only the existing production owner to verify its retry
            // schedule. No view, path, clock or admission is injected here.
            var field=RoadTrafficServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            @SuppressWarnings("unchecked") var active=(Map<ServerLevel,Map<UUID,?>>)field.get(null);
            var drive=active.get(level).get(entity);var retry=drive.getClass().getDeclaredMethod("retryAfter");retry.setAccessible(true);
            return (long)retry.invoke(drive);
        }

        @Override public void close(){
            if(closed)return;closed=true;
            for(var body:bodies){body.hitboxes.forEach(Entity::discard);body.discard();}
            blocks.forEach((at,state)->level.setBlock(at,state,2));
            for(long chunk:chunks)if(!previousForced.contains(chunk))level.setChunkForced(ChunkPos.getX(chunk),ChunkPos.getZ(chunk),false);
            society.close();
        }
    }

}
