package com.huntersandgates.test;

import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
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
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native saved-owner lifecycle controls. The distant road is intentionally
 * unavailable: these cases prove identity, escrow and driver retention, not
 * paid booking, commissioned roads or a completed physical journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportDriverVisibilityGameTests {
    private NativeTransportDriverVisibilityGameTests() {}

    @GameTest(template="empty",batch="huntersgates_native_driver_retracking",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeRoadDriverRetainsTheSameBodyAcrossHiddenRetracking(GameTestHelper helper)throws Exception {
        run(helper, Scenario.RETRACK);
    }

    @GameTest(template="empty",batch="huntersgates_native_driver_hidden_join",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeRoadDriverRetainsAnInitiallyHiddenRegisteredBody(GameTestHelper helper)throws Exception {
        run(helper, Scenario.HIDDEN_JOIN);
    }

    @GameTest(template="empty",batch="huntersgates_native_driver_hidden_destroy",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeRoadDriverSettlesActualHiddenDestructionOnce(GameTestHelper helper)throws Exception {
        run(helper, Scenario.HIDDEN_DESTROY);
    }

    @GameTest(template="empty",batch="huntersgates_native_driver_duplicate",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeRoadDriverRejectsDuplicateJoinWithoutReplacingItsOriginalOwner(GameTestHelper helper)throws Exception {
        run(helper, Scenario.DUPLICATE);
    }

    private enum Scenario { RETRACK, HIDDEN_JOIN, HIDDEN_DESTROY, DUPLICATE }

    private static void run(GameTestHelper helper, Scenario scenario)throws Exception {
        var fixture=new Fixture(helper,scenario);
        NativeFixtureReadiness.run(helper,"native_driver_visibility_"+scenario.name().toLowerCase(java.util.Locale.ROOT),
                fixture::ready,160,fixture::step,fixture::close,fixture::diagnostic);
    }

    private static final class Fixture implements AutoCloseable {
        private static final int X=1_495_040,Z=1_495_040,Y=200;
        private static final String GENERATION="huntersgates_generation";
        private final GameTestHelper helper;
        private final Scenario scenario;
        private final NativeSocietyCityLifeGameTests.Fixture society;
        private final ServerLevel level;
        private final ChunkPos chunk=new ChunkPos(X>>4,Z>>4);
        private final ChunkPos absent=new ChunkPos(1_900_640>>4,1_900_000>>4);
        private final boolean previouslyForced;
        private final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        private final UUID registration=UUID.randomUUID(),entity=UUID.randomUUID();
        private final Vec3 position=new Vec3(X+8,Y,Z+8);
        private AutomobileEntity body,duplicate;
        private ItemStack cargo;
        private TransportState.Trip originalTrip;
        private TransportState.Vehicle originalVehicle;
        private int stage,originalTicks;
        private long changedAt;
        private CompoundTag settled;
        private boolean closed;

        private Fixture(GameTestHelper helper,Scenario scenario)throws Exception {
            this.helper=helper;this.scenario=scenario;
            society=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=society.level;
            previouslyForced=level.getForcedChunks().contains(chunk.toLong());
            level.setChunkForced(chunk.x,chunk.z,true);level.getChunk(chunk.x,chunk.z);
            for(int x=X+2;x<=X+13;x++)for(int z=Z+2;z<=Z+13;z++)for(int y=Y-1;y<=Y+4;y++){
                var at=new BlockPos(x,y,z);blocks.put(at,level.getBlockState(at));
                helper.assertTrue(level.getBlockEntity(at)==null,"The isolated native parking fixture does not replace an owned block entity");
                level.setBlock(at,(y==Y-1?Blocks.STONE:Blocks.AIR).defaultBlockState(),2);
            }
        }

        private boolean ready(){return NativeFixtureReadiness.ready(level,List.of(chunk.toLong()),Y);}
        private TransportState state(){return TransportService.state(level.getServer());}
        private void visibility(Visibility visibility){EntityDepartureGameTests.manager(level).updateChunkStatus(chunk,visibility);}

        private void prepare(){
            helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                    "The saved route endpoint is genuinely unavailable before the original body joins");
            var state=state();state.configure(new TransportState.Options(0,true,false,false,false,false,false));
            var snapshot=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(1_900_576,1_900_000),
                    new NativeStreetStrip.Point(1_900_640,1_900_000)),3,
                    (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
            var path=RoadVehicleRoute.observed("e".repeat(64),snapshot,3).orElseThrow();
            var route=new TransportState.Route("road/native_visibility_saved_owner","visibility/origin","visibility/destination",
                    TransportState.Mode.BUS,0,path.distance(),7,20,1,TransportState.ServiceStatus.READY,path.fingerprint(),path.references());
            state.register(route);
            helper.assertTrue(RoadVehicleRoute.nativeReference(route.roadEdges()).isPresent()&&TransportService.roadPath(level,route)==null,
                    "A saved route reference does not manufacture a live road provider or a commissioned physical route");
            long cycle=TransportService.clock(level.getServer());
            var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,UUID.randomUUID());
            var trip=state.book(UUID.randomUUID(),actor,TransportState.Purpose.PERSONAL,List.of(route),cycle,"original_visibility_manifest");
            body=AutomobilityAdapter.create(level,entity,"huntersgates:city_bus",position,0,true);
            body.setRearAttachment(RearAttachmentType.CHEST);
            cargo=new ItemStack(Items.DIAMOND,3);cargo.set(DataComponents.CUSTOM_NAME,Component.literal("Original visibility cargo"));
            ((Container)body.getRearAttachment()).setItem(0,cargo.copy());
            body.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,registration);
            body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip.id());
            body.getPersistentData().putLong(GENERATION,7);
            CompoundTag saved=AutomobilityAdapter.capture(body);
            state.registerVehicle(new TransportState.Vehicle(registration,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),
                    "huntersgates:city_bus",route.origin(),TransportState.VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),120,83,saved.toString()));
            helper.assertTrue(state.materialize(trip.id(),registration,cycle),"The native owner materializes the exact original saved ticket and vehicle generation");
            originalTrip=state.trip(trip.id());originalVehicle=state.vehicle(registration);
            // Construct the rejected duplicate while neither object is published;
            // the actual later add must not replace the first admitted owner.
            if(scenario==Scenario.DUPLICATE)duplicate=AutomobilityAdapter.restore(level,entity,saved,position);
            if(scenario==Scenario.HIDDEN_JOIN)visibility(Visibility.HIDDEN);
            helper.assertTrue(level.addFreshEntity(body)&&NativeEntityRegistration.contains(level,body)&&!body.isRemoved(),
                    "The real addFreshEntity call admits this exact saved native body to its actual section");
            helper.assertTrue(driver()!=null,"The genuine native join establishes an original driver owner without fixture insertion");
            originalTicks=body.tickCount;
        }

        private void step(){
            if(stage==0){
                prepare();
                if(scenario==Scenario.HIDDEN_JOIN){
                    verifyHidden();
                    RoadTrafficServer.tick(level);
                    helper.assertTrue(driver()!=null,"An initially HIDDEN but exactly registered native body retains its original driver while public lookup is absent");
                    verifyUnchangedTicketAndCargo();verifyHalted();visibility(Visibility.TICKING);
                }else helper.assertTrue(level.getEntity(entity)==body,"The original body starts publicly tracked before the lifecycle control");
                stage=1;return;
            }
            if(stage==1){
                if(body.tickCount<=originalTicks)return;
                verifyPending();
                if(scenario==Scenario.HIDDEN_JOIN){succeed();return;}
                if(scenario==Scenario.DUPLICATE){
                    Object originalDriver=driver();CompoundTag before=TransportCodec.encode(state());
                    helper.assertTrue(!level.addFreshEntity(duplicate)&&level.getEntity(entity)==body
                                    &&NativeEntityRegistration.contains(level,body)&&!NativeEntityRegistration.contains(level,duplicate),
                            "The actual native UUID admission rejects the duplicate and retains the exact original body");
                    helper.assertTrue(driver()==originalDriver&&before.equals(TransportCodec.encode(state())),
                            "A rejected same-UUID same-generation join cannot replace the original driver or alter its authoritative ledger");
                    duplicate.hitboxes.forEach(Entity::discard);duplicate.discard();stage=2;changedAt=level.getGameTime();return;
                }
                Object originalDriver=driver();int ticks=body.tickCount;Vec3 before=body.position();
                visibility(Visibility.HIDDEN);verifyHidden();
                if(scenario==Scenario.HIDDEN_DESTROY){
                    body.discard();
                    helper.assertTrue(body.isRemoved()&&body.getRemovalReason()==Entity.RemovalReason.DISCARDED
                                    &&!NativeEntityRegistration.contains(level,body)&&level.getEntity(entity)==null,
                            "Actual removal destroys the registered hidden body through its native callback, without a synthetic leave event");
                    stage=2;changedAt=level.getGameTime();return;
                }
                helper.assertTrue(driver()==originalDriver,"Native visibility demotion preserves the exact original driver owner");
                RoadTrafficServer.tick(level);
                helper.assertTrue(driver()==originalDriver&&body.tickCount==ticks&&body.position().equals(before),
                        "Traffic observation of a registered HIDDEN body retains ownership without ticking or moving it");
                verifyUnchangedTicketAndCargo();verifyHalted();visibility(Visibility.TICKING);
                helper.assertTrue(level.getEntity(entity)==body,"Native re-tracking publishes the same original body without another join or replacement");
                originalTicks=body.tickCount;stage=2;changedAt=level.getGameTime();return;
            }
            if(level.getGameTime()-changedAt<2)return;
            if(scenario==Scenario.HIDDEN_DESTROY){
                var trip=state().trip(originalTrip.id());var vehicle=state().vehicle(registration);
                helper.assertTrue(driver()==null&&!trip.materialized()&&trip.vehicle()==null
                                &&vehicle.status()==TransportState.VehicleStatus.WRECKED&&vehicle.condition()==0&&vehicle.nativeData().isEmpty(),
                        "The next ordinary traffic tick settles the exact hidden destroyed owner and retires its driver even without a second leave callback");
                helper.assertTrue(trip.paid()==originalTrip.paid()&&trip.refundable()==originalTrip.refundable()
                                &&trip.status()==originalTrip.status()&&trip.elapsed()==originalTrip.elapsed()
                                &&state().refund(originalTrip.actor())==0&&state().revenue(0)==0,
                        "Actual destruction cannot invent arrival, consume unfinished fare or issue a duplicate refund");
                if(settled==null){settled=TransportCodec.encode(state());changedAt=level.getGameTime();return;}
                helper.assertTrue(settled.equals(TransportCodec.encode(state())),"Repeated ordinary traffic ticks cannot settle the destroyed original twice");
            }else{
                helper.assertTrue(body.tickCount>originalTicks,"The same native body resumes actual entity ticks after re-tracking");
                verifyPending();
            }
            succeed();
        }

        private void verifyHidden(){
            helper.assertTrue(level.getEntity(entity)==null&&NativeEntityRegistration.contains(level,body)
                            &&!body.isRemoved()&&body.getRemovalReason()==null,
                    "Actual HIDDEN visibility removes public tracking while retaining the exact live section member and UUID");
        }

        private void verifyPending(){
            helper.assertTrue(level.getEntity(entity)==body&&NativeEntityRegistration.contains(level,body)&&!body.isRemoved(),
                    "The pending driver still belongs to the same publicly tracked native body");
            helper.assertTrue("waiting_for_native_road_evidence".equals(RoadTrafficServer.diagnostics(level,registration).get("state")),
                    "The retained driver waits for actual unavailable route evidence without manufacturing movement");
            verifyUnchangedTicketAndCargo();verifyHalted();
        }

        private void verifyUnchangedTicketAndCargo(){
            var vehicle=state().vehicle(registration);var stack=((Container)body.getRearAttachment()).getItem(0);
            helper.assertTrue(originalTrip.equals(state().trip(originalTrip.id()))&&vehicle.entityId().equals(entity)
                            &&vehicle.owner().equals(originalVehicle.owner())&&vehicle.status()==originalVehicle.status()
                            &&vehicle.odometer()==originalVehicle.odometer()&&vehicle.condition()==originalVehicle.condition()
                            &&body.getPersistentData().getLong(GENERATION)==7
                            &&state().refund(originalTrip.actor())==0&&state().revenue(0)==0,
                    "Visibility and retry preserve the original ticket, escrow, registration, generation and accounting");
            helper.assertTrue(ItemStack.isSameItemSameComponents(cargo,stack)&&cargo.getCount()==stack.getCount(),
                    "The same native chest retains the original complete cargo stack");
            helper.assertTrue(level.getChunkSource().getChunkNow(absent.x,absent.z)==null,
                    "Driver retention never loads the missing distant route endpoint");
        }

        private void verifyHalted(){
            helper.assertTrue(!body.input.accelerating&&body.getFrontAttachment() instanceof CityAutopilotAttachment driver
                            &&driver.commandDescription().contains("/stop=true/")&&body.position().subtract(position).horizontalDistanceSqr()<.01,
                    "Unavailable road evidence keeps the original native vehicle halted without invented journey progress");
        }

        @SuppressWarnings("unchecked") private Object driver(){
            try{
                var field=RoadTrafficServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
                var active=(Map<ServerLevel,Map<UUID,?>>)field.get(null);
                var owners=active.get(level);return owners==null?null:owners.get(entity);
            }catch(ReflectiveOperationException unavailable){throw new AssertionError("Pinned driver ownership cannot be observed",unavailable);}
        }

        private void succeed(){
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,new AABB(X,Y-3,Z,X+16,Y+8,Z+16)).isEmpty(),
                    "Native visibility and rejected identities do not duplicate cargo drops");
            System.out.println("HG_NATIVE_DRIVER_VISIBILITY_PASSED scenario="+scenario+" original_body="+entity+" registration="+registration+" route_pending=true");
            close();helper.succeed();
        }

        private String diagnostic(){return "scenario="+scenario+" stage="+stage+" body_ticks="+(body==null?-1:body.tickCount);}

        @Override public void close(){
            if(closed)return;closed=true;visibility(Visibility.TICKING);
            for(var candidate:new AutomobileEntity[]{duplicate,body})if(candidate!=null){candidate.hitboxes.forEach(Entity::discard);candidate.discard();}
            blocks.forEach((at,state)->level.setBlock(at,state,2));
            if(!previouslyForced)level.setChunkForced(chunk.x,chunk.z,false);
            society.close();
        }
    }
}
