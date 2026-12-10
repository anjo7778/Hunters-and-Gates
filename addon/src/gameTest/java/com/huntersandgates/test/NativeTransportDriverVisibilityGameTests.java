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
import net.minecraft.server.level.ServerPlayer;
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

/** Four pending-road saved-owner lifecycle controls. Their distant road is intentionally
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
    /** Actual publication control on a constructed route, still without a paid
     * booking or completed-journey claim. The four pending controls above stay
     * independent of road readiness and of this publisher regression. */
    @GameTest(template="empty",batch="huntersgates_native_driver_hidden_begin",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeRoadBeginRejectsARegisteredHiddenBusBeforeLedgerMutation(GameTestHelper helper)throws Exception {
        var fixture=new BeginFixture(helper);
        NativeFixtureReadiness.run(helper,"native_driver_hidden_begin",fixture.road::entityChunksReady,160,
                fixture::step,fixture::close,fixture::diagnostic);
    }

    /** Admission component: a declared saved native approach, not a claimed
     * traversal of the route. Both customer tickets use the original fare API.
     * No existing employee or car is teleported after native publication. */
    @GameTest(template="empty",batch="huntersgates_terminal_opposing_admission",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeTerminalDepartureWaitsForOriginalIncomingTaxiBeforeLedgerMutation(GameTestHelper helper)throws Exception{
        var fixture=new TerminalAdmission(helper,true);
        NativeFixtureReadiness.run(helper,"terminal_opposing_admission",fixture.f.road::entityChunksReady,160,
                fixture::step,fixture::close,fixture::diagnostic);
    }

    @GameTest(template="empty",batch="huntersgates_terminal_open_admission",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeTerminalDeparturePublishesWhenItsOriginalApproachIsUnoccupied(GameTestHelper helper)throws Exception{
        var fixture=new TerminalAdmission(helper,false);
        NativeFixtureReadiness.run(helper,"terminal_open_admission",fixture.f.road::entityChunksReady,160,
                fixture::step,fixture::close,fixture::diagnostic);
    }

    private static final class TerminalAdmission implements AutoCloseable{
        final GameTestHelper h;final BeginFixture f;final boolean occupied;
        AutomobileEntity outgoing;TransportState.Trip inbound;
        boolean prepared,closed;
        TerminalAdmission(GameTestHelper helper,boolean occupied)throws Exception{h=helper;f=new BeginFixture(helper,true);this.occupied=occupied;}
        @SuppressWarnings("unchecked") void step(){
            var level=f.level;var state=TransportService.state(level.getServer());
            if(!prepared){
                prepared=true;
                if(occupied){
                    f.road.owner.player.setPos(Vec3.atBottomCenterOf(f.road.garage.entrance()).add(0,0,12));
                    long gold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.owner.player);
                    var purchase=TransportService.requestPassengerTrip(f.road.owner.player,f.route.origin(),f.route.destination(),Set.of(TransportState.Mode.TAXI),100);
                    h.assertTrue(purchase.ok(),"Original native customer actually purchases the incoming taxi ticket: "+purchase.message());
                    var booked=state.trip(purchase.tripId());var route=state.route(booked.currentRoute());
                    h.assertTrue(booked.routes().size()==1&&route.mode()==TransportState.Mode.TAXI&&booked.paid()>0
                                    &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.owner.player)==gold-booked.paid(),
                            "The original incoming customer account pays its actual single-route fare");
                    // Declare a valid pre-existing journey view as this component's
                    // initial saved input. This is not a physical journey receipt.
                    inbound=new TransportState.Trip(booked.id(),booked.actor(),booked.purpose(),booked.origin(),booked.destination(),
                            booked.routes(),booked.leg(),TransportState.Status.TRAVELLING,booked.createdCycle(),booked.departureCycle(),
                            booked.lastCycle(),Math.max(0,route.duration()-1),booked.paid(),booked.refundable(),null,booked.cargo(),false,-1);
                    try{var field=TransportState.class.getDeclaredField("trips");field.setAccessible(true);
                        ((Map<UUID,TransportState.Trip>)field.get(state)).put(inbound.id(),inbound);
                    }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                    h.assertTrue(TransportCodec.decode(TransportCodec.encode(state)).trip(inbound.id()).equals(inbound),
                            "The original codec validates the declared initial saved trip without changing any world clock");
                    var restored=TransportService.roadPath(level,route);
                    h.assertTrue(restored!=null&&!restored.nativeObserved(),"Only the original constructed legacy terminal is in this admission component");
                    var initial=restored.sample(inbound.elapsed()*(double)restored.distance()/route.duration(),2);
                    f.road.owner.player.setPos(new Vec3(initial.x(),initial.y(),initial.z()).add(0,0,2));
                    f.body=f.begin(inbound);
                    h.assertTrue(f.body!=null&&NativeEntityRegistration.contains(level,f.body),"Production publishes the original declared incoming native view");
                    // Initial saved passenger attachment is part of the declared
                    // scene, before its first native tick; no employee is moved.
                    level.addNewPlayer(f.road.owner.player);
                    h.assertTrue(f.road.owner.player.startRiding(f.body,true),"The original paid customer's actual native body occupies its saved vehicle");
                }
                var entrance=com.huntersandgates.city.infrastructure.InfrastructureServer.facility(level,f.route.destination()).orElseThrow().entrance();
                f.road.intruder.player.setPos(Vec3.atCenterOf(entrance).add(0,0,12));
                level.addNewPlayer(f.road.intruder.player);
                if(occupied)return;
            }
            if(occupied&&f.body.tickCount==0)return;
            if(occupied){
                h.assertTrue(!f.body.isRemoved()&&NativeEntityRegistration.contains(level,f.body)
                                &&f.body.getPassengers().contains(f.road.owner.player)&&!f.body.hitboxes.isEmpty(),
                        "The same original incoming car has actually ticked with real native hitboxes and its original paid passenger");
                var incomingPath=TransportService.roadPath(level,state.route(inbound.currentRoute()));
                h.assertTrue(incomingPath!=null,"The original paid incoming route remains physically ready");
                double progress=incomingPath.project(f.body.getX(),f.body.getZ(),f.body.getPersistentData().getDouble("huntersgates_progress")),
                        remaining=incomingPath.distance()-progress;
                h.assertTrue(remaining>6&&remaining<16,"The original incoming car is on its narrow terminal approach, outside the unchanged arrival threshold; remaining="+remaining);
            }
            var departure=com.huntersandgates.city.infrastructure.InfrastructureServer.facility(level,f.route.destination()).orElseThrow();
            h.assertTrue(level.getServer().getPlayerList().getPlayer(f.road.intruder.player.getUUID())==f.road.intruder.player
                            &&f.road.intruder.player.distanceToSqr(Vec3.atCenterOf(departure.entrance()))<24*24
                            &&com.huntersandgates.city.infrastructure.InfrastructureServer.isReady(level,departure.id()),
                    "Original outgoing player, actual facility entrance and native complete receipt are ready; distance="
                            +f.road.intruder.player.distanceToSqr(Vec3.atCenterOf(departure.entrance()))+" ready="
                            +com.huntersandgates.city.infrastructure.InfrastructureServer.isReady(level,departure.id()));
            var purchase=TransportService.requestPassengerTrip(f.road.intruder.player,f.route.destination(),f.route.origin(),Set.of(TransportState.Mode.TAXI),100);
            h.assertTrue(purchase.ok(),"The original outgoing customer actually purchases its reverse taxi ticket: "+purchase.message());
            var ticket=state.trip(purchase.tripId());var route=state.route(ticket.currentRoute());var path=TransportService.roadPath(level,route);
            h.assertTrue(path!=null&&state.available(route)&&ticket.paid()>0,"The original reverse route, ticket and finite fare are valid before native admission");
            var start=path.sample(0,2);var position=new Vec3(start.x(),start.y(),start.z());
            h.assertTrue(AutomobilityAdapter.clear(level,position,3,3)
                            &&level.getEntitiesOfClass(AutomobileEntity.class,new AABB(position,position).inflate(5)).isEmpty(),
                    "Original native departure clearance and five-block spacing are actually open before the opposing-approach decision");
            var ledger=TransportCodec.encode(state);var saved=state.trip(ticket.id());
            long gold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.intruder.player);
            outgoing=f.begin(saved);
            if(occupied){
                h.assertTrue(outgoing==null,"A committed original incoming taxi excludes an opposing publication in the shared terminal taper");
                h.assertTrue(ledger.equals(TransportCodec.encode(state))&&saved.equals(state.trip(ticket.id()))
                                &&NativeEntityRegistration.contains(level,f.body)&&!f.body.isRemoved()
                                &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.intruder.player)==gold,
                        "Deferred publication preserves both original tickets, native ownership, saved generations and the already-paid account");
            }else h.assertTrue(outgoing!=null&&NativeEntityRegistration.contains(level,outgoing)&&state.trip(ticket.id()).materialized(),
                    "The same original native publisher really admits the paid outgoing taxi when no incoming car owns its approach");
            System.out.println("HG_NATIVE_TERMINAL_ADMISSION occupied="+occupied+" preserved_originals=true");
            close();h.succeed();
        }
        String diagnostic(){return "terminal_occupied="+occupied+" prepared="+prepared+" incoming="+(f.body==null?"none":f.body.position())+" owned_chunks="+f.road.chunks.size();}
        @Override public void close(){if(closed)return;closed=true;if(outgoing!=null&&outgoing!=f.body){outgoing.hitboxes.forEach(Entity::discard);outgoing.discard();}f.close();}
    }

    @GameTest(template="empty",batch="huntersgates_terminal_native_yield",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+160)
    public static void nativeTerminalApproachYieldsUntilItsOriginalOutgoingTaxiPhysicallyClears(GameTestHelper helper)throws Exception{
        var fixture=new TerminalYield(helper);
        NativeFixtureReadiness.run(helper,"terminal_native_yield",fixture.f.road::entityChunksReady,160,
                fixture::step,fixture::close,fixture::diagnostic);
    }

    /** Two paid tickets and initial saved passenger views, followed exclusively
     * by native vehicle ticks. No completed route or employee delivery claim. */
    private static final class TerminalYield implements AutoCloseable{
        final GameTestHelper h;final BeginFixture f;
        AutomobileEntity outgoing;TransportState.Trip incomingTicket,outgoingTicket;
        RoadVehicleRoute.Path incomingPath,outgoingPath;
        long ownerGold,intruderGold;int outgoingFirstTicks;
        boolean prepared,held,closed;double greatestDeparture;
        TerminalYield(GameTestHelper helper)throws Exception{h=helper;f=new BeginFixture(helper,true);}
        private TransportState.Trip purchase(ServerPlayer player,String origin,String destination){
            var entrance=com.huntersandgates.city.infrastructure.InfrastructureServer.facility(f.level,origin).orElseThrow().entrance();
            player.setPos(Vec3.atCenterOf(entrance).add(0,0,12));
            long before=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(player);
            var paid=TransportService.requestPassengerTrip(player,origin,destination,Set.of(TransportState.Mode.TAXI),100);
            h.assertTrue(paid.ok(),"Original customer really buys its terminal ticket: "+paid.message());
            var ticket=TransportService.state(f.level.getServer()).trip(paid.tripId());
            h.assertTrue(ticket.routes().size()==1&&ticket.paid()>0
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(player)==before-ticket.paid(),
                    "The original finite account pays exactly its actual single-route fare");
            return ticket;
        }
        @SuppressWarnings("unchecked") void step(){
            var level=f.level;var state=TransportService.state(level.getServer());
            if(!prepared){
                prepared=true;
                outgoingTicket=purchase(f.road.intruder.player,f.route.destination(),f.route.origin());
                outgoingPath=TransportService.roadPath(level,state.route(outgoingTicket.currentRoute()));
                outgoing=f.begin(outgoingTicket);
                h.assertTrue(outgoing!=null&&NativeEntityRegistration.contains(level,outgoing),"The unoccupied original terminal first admits its paid departure");
                level.addNewPlayer(f.road.intruder.player);
                h.assertTrue(f.road.intruder.player.startRiding(outgoing,true),"The declared original outgoing passenger occupies its saved view before its first tick");
                var booked=purchase(f.road.owner.player,f.route.origin(),f.route.destination());
                var route=state.route(booked.currentRoute());
                incomingPath=TransportService.roadPath(level,route);
                h.assertTrue(incomingPath!=null&&outgoingPath!=null&&!incomingPath.nativeObserved()&&!outgoingPath.nativeObserved(),
                        "Both original constructed terminal paths are physically ready");
                incomingTicket=new TransportState.Trip(booked.id(),booked.actor(),booked.purpose(),booked.origin(),booked.destination(),
                        booked.routes(),booked.leg(),TransportState.Status.TRAVELLING,booked.createdCycle(),booked.departureCycle(),
                        booked.lastCycle(),Math.max(0,route.duration()-2),booked.paid(),booked.refundable(),null,booked.cargo(),false,-1);
                try{var field=TransportState.class.getDeclaredField("trips");field.setAccessible(true);
                    ((Map<UUID,TransportState.Trip>)field.get(state)).put(incomingTicket.id(),incomingTicket);
                }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                h.assertTrue(TransportCodec.decode(TransportCodec.encode(state)).trip(incomingTicket.id()).equals(incomingTicket),
                        "The original codec validates this declared saved approach without any clock change");
                var initial=incomingPath.sample(incomingTicket.elapsed()*(double)incomingPath.distance()/route.duration(),2);
                f.road.owner.player.setPos(new Vec3(initial.x(),initial.y(),initial.z()).add(0,0,2));
                f.body=f.begin(incomingTicket);
                h.assertTrue(f.body!=null&&NativeEntityRegistration.contains(level,f.body),"The original saved incoming view is admitted away from the departure throat");
                level.addNewPlayer(f.road.owner.player);
                h.assertTrue(f.road.owner.player.startRiding(f.body,true),"The original incoming saved passenger attaches before the first native tick");
                ownerGold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.owner.player);
                intruderGold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.intruder.player);return;
            }
            if(outgoing.tickCount==0||f.body.tickCount==0)return;
            h.assertTrue(NativeEntityRegistration.contains(level,outgoing)&&NativeEntityRegistration.contains(level,f.body)
                            &&outgoing.getPassengers().contains(f.road.intruder.player)&&f.body.getPassengers().contains(f.road.owner.player)
                            &&!outgoing.hitboxes.isEmpty()&&!f.body.hitboxes.isEmpty(),
                    "Both same original native bodies actually tick with their real registered passengers and hitboxes");
            RoadTrafficServer.tick(level);
            double departure=outgoingPath.project(outgoing.getX(),outgoing.getZ(),outgoing.getPersistentData().getDouble("huntersgates_progress"));
            greatestDeparture=Math.max(greatestDeparture,departure);
            double remaining=incomingPath.distance()-incomingPath.project(f.body.getX(),f.body.getZ(),f.body.getPersistentData().getDouble("huntersgates_progress"));
            double clearance=com.huntersandgates.transport.service.RoadLaneGeometry.ENDPOINT_BLEND_DISTANCE+AutomobilityAdapter.parkingApproach(outgoing);
            var command=((CityAutopilotAttachment)f.body.getFrontAttachment()).commandDescription();
            h.assertTrue(state.trip(incomingTicket.id()).materialized()&&state.trip(outgoingTicket.id()).materialized()
                            &&!state.trip(incomingTicket.id()).terminal()&&!state.trip(outgoingTicket.id()).terminal()
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.owner.player)==ownerGold
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(f.road.intruder.player)==intruderGold,
                    "Real yielding cannot finish either ticket, refund a fare or debit either original account again");
            if(departure<=clearance){
                double incomingClearance=com.huntersandgates.transport.service.RoadLaneGeometry.ENDPOINT_BLEND_DISTANCE+AutomobilityAdapter.parkingApproach(f.body);
                h.assertTrue(remaining>incomingClearance&&remaining<incomingClearance+10&&command.contains("/stop=true/"),
                        "The original incoming driver holds before the narrow throat while the actual outgoing body occupies it; remaining="+remaining+" departure="+departure+" command="+command);
                if(!held){outgoingFirstTicks=outgoing.tickCount;held=true;}return;
            }
            h.assertTrue(held&&outgoing.tickCount>outgoingFirstTicks&&greatestDeparture>clearance&&command.contains("/stop=false/"),
                    "The same incoming native driver resumes only after actual original outgoing ticks move its body clear of the unchanged taper and physical margin");
            System.out.println("HG_NATIVE_TERMINAL_YIELD original_hold=true actual_outgoing_progress="+departure+" incoming_remaining="+remaining+" actual_release=true");
            close();h.succeed();
        }
        String diagnostic(){return "terminal_yield prepared="+prepared+" held="+held+" actual_departure="+greatestDeparture;}
        @Override public void close(){if(closed)return;closed=true;if(outgoing!=null){outgoing.hitboxes.forEach(Entity::discard);outgoing.discard();}f.close();}
    }

    private static final class BeginFixture implements AutoCloseable {
        private final GameTestHelper helper;
        private final NativeTransportRecoveryGameTests.Fixture road;
        private final ServerLevel level;
        private final TransportState.Route route;
        private final RoadVehicleRoute.Path path;
        private final Set<Long> hiddenChunks=new java.util.TreeSet<>();
        private AutomobileEntity body;
        private TransportState.Trip first,second;
        private long publishedAt;
        private boolean closed;

        private BeginFixture(GameTestHelper helper)throws Exception {this(helper,false);}
        private BeginFixture(GameTestHelper helper,boolean terminalScene)throws Exception {
            this.helper=helper;road=new NativeTransportRecoveryGameTests.Fixture(helper);level=road.level;
            var infrastructure=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(level).orElseThrow();
            var roads=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElseThrow();
            var destination=infrastructure.facilities().stream().filter(f->!f.id().equals(road.garage.id())
                            &&f.countryId()==road.garage.countryId()&&f.cityId()==road.garage.cityId()
                            &&(!terminalScene||!f.municipalDevelopmentLot()&&f.entrance().distSqr(road.garage.entrance())>=48*48))
                    .min(java.util.Comparator.comparingDouble(f->f.entrance().distSqr(road.garage.entrance()))).orElseThrow();
            path=new RoadVehicleRoute(roads).route(new com.huntersandgates.transport.RoadNetworkPlan.Point(road.garage.entrance().getX(),road.garage.entrance().getZ()),
                    new com.huntersandgates.transport.RoadNetworkPlan.Point(destination.entrance().getX(),destination.entrance().getZ())).orElseThrow();
            helper.assertTrue(!path.nativeObserved()&&path.distance()>=8&&path.distance()<=1024,
                    "The publication control uses a bounded actual constructed-road route between existing fixture facilities");
            completeRoute(roads,infrastructure,destination);
            route=new TransportState.Route("road/native_hidden_begin",road.garage.id(),destination.id(),TransportState.Mode.BUS,
                    road.garage.countryId(),path.distance(),7,Math.max(20,path.distance()),1,TransportState.ServiceStatus.READY,
                    path.fingerprint(),path.references());
            var state=TransportService.state(level.getServer());state.configure(new TransportState.Options(0,true,false,false,false,false,false));
            state.register(route);
        }

        /** Reuse the native road/facility kernels and receipt owner already
         * established by the recovery fixture. No geometry cache is inserted. */
        private void completeRoute(com.huntersandgates.transport.roads.RoadConstructionPlan roads,
                                   com.huntersandgates.city.infrastructure.InfrastructurePlan infrastructure,
                                   com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility destination)throws Exception {
            var chunks=new java.util.TreeSet<Long>(com.huntersandgates.transport.roads.RoadConstructionServer.requiredChunks(path.points()));
            for(int x=destination.footprint().minX()>>4;x<=destination.footprint().maxX()>>4;x++)
                for(int z=destination.footprint().minZ()>>4;z<=destination.footprint().maxZ()>>4;z++)chunks.add(ChunkPos.asLong(x,z));
            var all=new java.util.TreeSet<Long>(road.chunks);all.addAll(chunks);
            helper.assertTrue(all.size()<=64,"The explicit publication scene owns at most64 constructed native chunks");
            // Preserve the complete authoritative municipal group. Its original
            // kernel still builds only the requested original native chunks;
            // a singleton v5 endpoint is not a valid infrastructure manifest.
            var only=infrastructure;
            var active=road.roads.get(level);var accessor=active.getClass().getDeclaredMethod("data");accessor.setAccessible(true);
            var receipt=(com.huntersandgates.transport.roads.RoadConstructionSavedData)accessor.invoke(active);
            for(long key:chunks){
                var position=new ChunkPos(key);road.chunks.add(key);level.setChunkForced(position.x,position.z,true);level.getChunk(position.x,position.z);
                var chunk=RoadFurnitureGameTests.chunk(level,position);
                // This authored level has no terrain. Supply real bounded ground
                // below every local basement before invoking the original kernel.
                int ground=Math.min(64,only.atChunk(position.x,position.z).stream()
                        .mapToInt(f->f.minimumY()-1).min().orElse(64));
                for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++)for(int z=position.getMinBlockZ();z<=position.getMaxBlockZ();z++)
                    for(int y=ground;y<70;y++)chunk.setBlockState(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),false);
                com.huntersandgates.transport.roads.RoadConstruction.build(chunk,roads);
                com.huntersandgates.city.infrastructure.InfrastructureGeneration.build(chunk,only);
                for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++)for(int z=position.getMinBlockZ();z<=position.getMaxBlockZ();z++)
                    if(roads.surface(x,z).isPresent()||destination.footprint().contains(x,z))for(int y=ground;y<=Math.max(road.garage.maximumY(),destination.maximumY());y++){
                        var at=new BlockPos(x,y,z);level.setBlock(at,chunk.getBlockState(at),2);
                        var source=chunk.getBlockEntity(at);var live=level.getBlockEntity(at);
                        if(source!=null&&live!=null)live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                    }
                if(roads.reservesChunk(position.x,position.z)){
                    receipt.markComplete(position.x,position.z,roads);
                    level.getChunk(position.x,position.z).setData(com.huntersandgates.transport.roads.RoadConstructionServer.CHUNK_PROOF,roads.fingerprint());
                }
                if(position.x>=Math.floorDiv(destination.footprint().minX(),16)
                        &&position.x<=Math.floorDiv(destination.footprint().maxX(),16)
                        &&position.z>=Math.floorDiv(destination.footprint().minZ(),16)
                        &&position.z<=Math.floorDiv(destination.footprint().maxZ(),16))
                    road.society.active.get(level).markComplete(position.x,position.z);
            }
        }

        private AutomobileEntity begin(TransportState.Trip trip){
            try{
                var method=RoadTrafficServer.class.getDeclaredMethod("begin",ServerLevel.class,TransportState.class,TransportState.Trip.class);
                method.setAccessible(true);return (AutomobileEntity)method.invoke(null,level,TransportService.state(level.getServer()),trip);
            }catch(java.lang.reflect.InvocationTargetException failure){
                if(failure.getCause() instanceof RuntimeException runtime)throw runtime;
                if(failure.getCause() instanceof Error error)throw error;
                throw new AssertionError("Original native publication failed",failure.getCause());
            }catch(ReflectiveOperationException unavailable){throw new AssertionError("Pinned native publication is unavailable",unavailable);}
        }

        private void step(){
            var state=TransportService.state(level.getServer());
            var restored=TransportService.roadPath(level,route);
            helper.assertTrue(restored!=null&&restored.fingerprint().equals(path.fingerprint())&&restored.references().equals(path.references())
                            &&com.huntersandgates.transport.roads.RoadConstructionServer.isReady(level,path.points()),
                    "Production restores the same genuinely constructed route before either native publication attempt");
            if(body==null){
                long cycle=TransportService.clock(level.getServer());
                first=state.book(UUID.randomUUID(),new TransportState.Actor(TransportState.ActorKind.PLAYER,road.owner.player.getUUID()),
                        TransportState.Purpose.PERSONAL,List.of(route),cycle,"first_saved_begin_ticket");
                second=state.book(UUID.randomUUID(),new TransportState.Actor(TransportState.ActorKind.PLAYER,road.intruder.player.getUUID()),
                        TransportState.Purpose.PERSONAL,List.of(route),cycle,"second_saved_begin_ticket");
                helper.assertTrue(first.departureCycle()==second.departureCycle(),"Both original saved tickets belong to the same actual bus departure");
                body=begin(first);
                helper.assertTrue(body!=null&&NativeEntityRegistration.contains(level,body)&&level.getEntity(body.getUUID())==body
                                &&state.trip(first.id()).materialized(),
                        "The first actual production begin successfully publishes its genuine native bus and materializes only its original ticket");
                publishedAt=level.getGameTime();return;
            }
            if(body.tickCount==0)return;
            helper.assertTrue(level.getGameTime()-publishedAt<80&&level.getGameTime()<body.getPersistentData().getLong("huntersgates_board_until")
                            &&state.trip(first.id()).elapsed()==0&&!body.isRemoved(),
                    "The same original bus has actually ticked but remains inside its unchanged native80-tick boarding halt");
            var hitboxes=body.hitboxes.stream().filter(h->!h.isRemoved()).toList();
            helper.assertTrue(!hitboxes.isEmpty()&&hitboxes.size()<=8
                            &&hitboxes.stream().allMatch(h->h.automobile()==body&&NativeEntityRegistration.contains(level,h)),
                    "Every current native hitbox is an actual registered child of the original bus");
            hiddenChunks.add(body.chunkPosition().toLong());for(var hitbox:hitboxes)hiddenChunks.add(hitbox.chunkPosition().toLong());
            helper.assertTrue(hiddenChunks.size()<=9&&road.chunks.containsAll(hiddenChunks)
                            &&hiddenChunks.stream().allMatch(level::areEntitiesLoaded),
                    "Only the exact bus and owned hitbox chunks already loaded by this bounded fixture are demoted");
            for(long key:hiddenChunks)EntityDepartureGameTests.manager(level).updateChunkStatus(new ChunkPos(key),Visibility.HIDDEN);
            helper.assertTrue(level.getEntity(body.getUUID())==null&&NativeEntityRegistration.contains(level,body)&&!body.isRemoved()
                            &&hitboxes.stream().allMatch(h->level.getEntity(h.getUUID())==null&&NativeEntityRegistration.contains(level,h)),
                    "The original bus and all its real hitboxes are HIDDEN without removal or replacement");
            var start=path.sample(0,2);var departure=new Vec3(start.x(),start.y(),start.z());
            helper.assertTrue(level.hasChunkAt(BlockPos.containing(departure))&&AutomobilityAdapter.clear(level,departure,3,3)
                            &&level.getEntitiesOfClass(AutomobileEntity.class,new AABB(departure,departure).inflate(5)).isEmpty(),
                    "Native public departure clearance and five-block vehicle exclusion are truly open; no surviving hitbox can mask the duplicate-publication defect");
            var firstBefore=state.trip(first.id());var secondBefore=state.trip(second.id());
            UUID registration=body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG);var vehicleBefore=state.vehicle(registration);
            helper.assertTrue(state.available(route)&&TransportService.clock(level.getServer())>=secondBefore.departureCycle()
                            &&firstBefore.materialized()&&!secondBefore.materialized()&&!secondBefore.terminal()
                            &&firstBefore.departureCycle()==secondBefore.departureCycle()&&firstBefore.elapsed()==secondBefore.elapsed()
                            &&TransportState.sharedRoad(vehicleBefore)&&vehicleBefore.trip()==null,
                    "The second same-departure ticket satisfies the unchanged native shared-bus preconditions immediately before begin");
            long generation=body.getPersistentData().getLong("huntersgates_generation");CompoundTag ledger=TransportCodec.encode(state);
            AutomobileEntity attempted=begin(secondBefore);
            helper.assertTrue(attempted==null,"The original registered HIDDEN bus excludes a second native body with its UUID");
            helper.assertTrue(ledger.equals(TransportCodec.encode(state))&&vehicleBefore.equals(state.vehicle(registration))
                            &&firstBefore.equals(state.trip(first.id()))&&secondBefore.equals(state.trip(second.id()))
                            &&body.getPersistentData().getLong("huntersgates_generation")==generation
                            &&NativeEntityRegistration.contains(level,body)&&!body.isRemoved(),
                    "A second real begin cannot mutate either original ticket, saved generation or ledger before rejecting the registered HIDDEN bus");
            System.out.println("HG_NATIVE_DRIVER_VISIBILITY_PASSED scenario=HIDDEN_BEGIN original_body="+body.getUUID()+" registration="+registration
                    +" original_generation="+generation+" hidden_chunks="+hiddenChunks.size()+" hitboxes="+hitboxes.size()+" public_clearance=true");
            close();helper.succeed();
        }

        private String diagnostic(){return "scenario=HIDDEN_BEGIN body="+(body==null?"unpublished":body.getUUID())+" owned_chunks="+road.chunks.size();}
        @Override public void close(){
            if(closed)return;closed=true;
            for(long key:hiddenChunks)EntityDepartureGameTests.manager(level).updateChunkStatus(new ChunkPos(key),Visibility.TICKING);
            // This body was created by begin, not by Recovery.Fixture.publish.
            // Its original/entity fields deliberately remain unused.
            if(body!=null){body.hitboxes.forEach(Entity::discard);body.discard();}
            road.close();
        }
    }
}
