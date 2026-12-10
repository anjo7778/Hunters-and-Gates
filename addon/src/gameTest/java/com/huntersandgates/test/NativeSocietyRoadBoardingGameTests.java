package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite boarding components on the original authored street. The exact
 * original civilian wallet funds the declared native taxi checkpoint. The
 * original road owner mounts its same body and actual server passenger ticks
 * position it. Explicit negative mutations are faults, never journey progress.
 * No preceding travel, completed arrival, refill or restart is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRoadBoardingGameTests {
    private NativeSocietyRoadBoardingGameTests(){}
    private enum Case { LARGE, SMALL_THEN_JUMP, CANCELLED, CANCELLED_NO_AI, CANCELLED_NEW_BODY, MARKER_CHANGED, OWNER_CHANGED, VEHICLE_JUMP, BEFORE_SEAT_JUMP,
        CANCELLED_RETRIES, WAITING_RETRIES, UNASSIGNED_HUNTER }

    @GameTest(template="empty",batch="huntersgates_native_boarding_large",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void paidNativeBoardingSeparatesOnlyItsFirstActualSeatWrite(GameTestHelper h)throws Exception{run(h,Case.LARGE);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_small",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void smallFirstNativeSeatCannotAuthorizeALaterRiderRelocation(GameTestHelper h)throws Exception{run(h,Case.SMALL_THEN_JUMP);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_cancel",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void cancelledNativeMountCannotAuthorizeARelocatedBody(GameTestHelper h)throws Exception{run(h,Case.CANCELLED);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_cancel_no_ai",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void cancelledNativeMountPreservesAnAlreadyDisabledOriginalAi(GameTestHelper h)throws Exception{run(h,Case.CANCELLED_NO_AI);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_cancel_new_body",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void cancelledFirstNativeMountLeavesPublishedCivilianWithOrdinaryAi(GameTestHelper h)throws Exception{run(h,Case.CANCELLED_NEW_BODY);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_marker",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void changedPassengerMarkerCannotBorrowTheFirstNativeSeatWrite(GameTestHelper h)throws Exception{run(h,Case.MARKER_CHANGED);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_owner",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void changedOriginalTicketCannotBorrowTheFirstNativeSeatWrite(GameTestHelper h)throws Exception{run(h,Case.OWNER_CHANGED);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_vehicle",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void firstNativeSeatingCannotHideAnOriginalVehicleRelocation(GameTestHelper h)throws Exception{run(h,Case.VEHICLE_JUMP);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_before",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void anUnrelatedWriteBeforeFirstSeatingRemainsRejected(GameTestHelper h)throws Exception{run(h,Case.BEFORE_SEAT_JUMP);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_cancel_retries",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void repeatedCancelledMountsPreserveTheLaterOriginalNativeSeat(GameTestHelper h)throws Exception{run(h,Case.CANCELLED_RETRIES);}
    @GameTest(template="empty",batch="huntersgates_native_boarding_waiting_retries",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void repeatedUnownedMountsCannotConsumeNativeSeatingAuthority(GameTestHelper h)throws Exception{run(h,Case.WAITING_RETRIES);}

    @GameTest(template="empty",batch="huntersgates_native_boarding_unassigned_hunter",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void unrelatedNativeHunterCannotOccupyTheOriginalPaidCivilianSeat(GameTestHelper h)throws Exception{run(h,Case.UNASSIGNED_HUNTER);}

    /** This case requires a real Automobility taxi and first passenger tick.
     * Register it here so the shared housing holder keeps its foot journeys
     * in profiles that deliberately omit the physical transport runtime. */
    @GameTest(template="empty",batch="huntersgates_original_upper_floor_paid_departure",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+801)
    public static void nativeUpperFloorResidentDescendsOriginalStairsBeforePaidTaxiSeating(GameTestHelper helper)throws Exception{
        NativeSocietyHousingJourneyGameTests.startPaidStairDeparture(helper);
    }

    private static void run(GameTestHelper h,Case kind)throws Exception{
        var run=new Boarding(h,kind);
        NativeFixtureReadiness.run(h,"original_native_boarding_"+kind,
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),40,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }

    private static final class Boarding implements AutoCloseable {
        final GameTestHelper h;final Case kind;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        final TransportState transport;final List<NativeJourneyVillager.Frame> frames=new ArrayList<>();
        final Consumer<EntityMountEvent> cancel=this::cancelMount;
        Map<String,Object> deniedCheckpoint=Map.of();
        NativeJourneyVillager body;AutomobileEntity auto;Trip ticket;Vehicle registration;
        net.minecraft.world.entity.npc.Villager createdBody;
        Vec3 initial,previous;long previousTick,started=-1,money,workerGold,inflow,outflow,revenue;
        int stage,cancelled,deniedUnassignedHunterMounts;boolean listening,passed,closed;
        Map<String,Object> unassignedHunterCheckpoint=Map.of();

        Boarding(GameTestHelper h,Case kind)throws Exception{
            this.h=h;this.kind=kind;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,true);
            transport=TransportService.state(j.level.getServer());
        }

        void cancelMount(EntityMountEvent event){
            if(kind==Case.CANCELLED_NEW_BODY&&event.isMounting()&&event.getLevel()==j.level
                    &&event.getEntityMounting() instanceof net.minecraft.world.entity.npc.Villager candidate
                    &&candidate.getUUID().equals(j.worker.id())&&event.getEntityBeingMounted()==auto){
                createdBody=candidate;cancelled++;event.setCanceled(true);return;
            }
            if((kind==Case.CANCELLED||kind==Case.CANCELLED_NO_AI||kind==Case.CANCELLED_RETRIES)&&event.isMounting()&&event.getLevel()==j.level
                    &&event.getEntityMounting()==body&&event.getEntityBeingMounted()==auto){cancelled++;event.setCanceled(true);}
        }

        void publish()throws Exception{
            started=j.level.getGameTime();
            h.assertTrue(j.worker.trip()==null&&j.level.getEntity(j.worker.id())==null&&j.worker.gold()==0,
                    "The finite readiness fixture has no existing trip or native worker body");
            long total=j.state.totalGold();
            h.assertTrue(CityLifeService.spendPublic(j.level.getServer(),0,j.travelBudgetTransfer)
                    &&CityLifeService.creditCivilian(j.level.getServer(),j.worker.id(),j.travelBudgetTransfer)&&j.state.totalGold()==total,
                    "The original temporary treasury transfer is reversed without minting the original engineer's taxi fare");
            field(j.worker,"location",j.civic.id());field(j.worker,"routine",CityLifeState.Routine.COMMUTING);
            var quote=TransportService.quote(j.level.getServer(),j.civic.id(),j.source.id(),j.worker.gold(),Set.of(Mode.TAXI));
            h.assertTrue(quote.available()&&quote.legs().size()==1&&quote.fare()>0,"The original built reverse road admits one actually funded native taxi leg");
            var route=quote.legs().getFirst();var actor=new Actor(ActorKind.CIVILIAN,j.worker.id());long cycle=TransportService.clock(j.level.getServer());
            h.assertTrue(transport.canBook(actor,List.of(route),cycle)&&CityLifeService.spendCivilian(j.level.getServer(),j.worker.id(),quote.fare()),
                    "The original finite civilian wallet funds the original transport booking owner");
            ticket=transport.book(UUID.randomUUID(),actor,Purpose.COMMUTE,List.of(route),cycle,"");
            field(j.worker,"trip",ticket.id());field(j.worker,"destination",ticket.destination());
            var path=TransportService.roadPath(j.level,route);h.assertTrue(path!=null,"Original native route readiness precedes publication");
            // A terminal sample tapers to the entrance center; its road does not
            // extend a whole vehicle footprint through the reserved building.
            // Declare this finite checkpoint on the same original approach.
            double along=5;
            var start=path.sample(along,2);var next=path.sample(along+4,2);Vec3 parked=new Vec3(start.x(),start.y(),start.z());
            float yaw=(float)Math.toDegrees(Math.atan2(-(next.x()-start.x()),next.z()-start.z()));
            h.assertTrue(AutomobilityAdapter.clearRoad(j.level,j.road,parked,3,3),"The original loaded departure lane admits the native taxi and its collision bodies");
            UUID id=UUID.randomUUID(),entity=UUID.randomUUID();
            registration=new Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi",j.civic.id(),
                    VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),0,100,"");transport.registerVehicle(registration);
            auto=AutomobilityAdapter.create(j.level,entity,registration.model(),parked,yaw,true);
            auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);auto.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
            auto.getPersistentData().putLong("huntersgates_generation",1);
            auto.getPersistentData().putDouble("huntersgates_progress",along);
            if(kind!=Case.WAITING_RETRIES)
                h.assertTrue(transport.materialize(ticket.id(),id,cycle),"The original paid ticket owns the registered native seat before publication");
            transport.captureVehicle(id,AutomobilityAdapter.capture(auto).toString(),0,100,
                    kind==Case.WAITING_RETRIES?VehicleStatus.PARKED:VehicleStatus.TRAVELLING);
            ticket=transport.trip(ticket.id());registration=transport.vehicle(id);
            h.assertTrue(j.level.addFreshEntity(auto)&&j.level.getEntity(entity)==auto,"The original road join guard admits the exact registered native automobile");
            if(kind==Case.CANCELLED_NEW_BODY){verifyNewBodyDenial();return;}
            j.state.density(1);body=new NativeJourneyVillager(j.level,j.state);j.body=body;body.setUUID(j.worker.id());body.setPersistenceRequired();
            initial=kind==Case.SMALL_THEN_JUMP?parked:parked.add(-.83008373,0,3.4907697946);
            body.setPos(initial);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
            h.assertTrue(!body.isNoAi()&&!body.isNoGravity()&&j.level.addFreshEntity(body)&&j.level.getEntity(j.worker.id())==body,
                    "Only initial setup publishes the same original civilian with ordinary native AI and gravity");
            // This negative component declares an independently disabled body;
            // a failed boarding attempt must not enable its existing AI.
            if(kind==Case.CANCELLED_NO_AI)body.setNoAi(true);
            previous=initial;previousTick=j.level.getGameTime();
            if(kind==Case.CANCELLED||kind==Case.CANCELLED_NO_AI||kind==Case.CANCELLED_RETRIES){NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,EntityMountEvent.class,cancel);listening=true;}
            var board=RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,Trip.class,AutomobileEntity.class);board.setAccessible(true);
            money=j.state.totalGold();workerGold=j.worker.gold();inflow=j.state.externalInflow();outflow=j.state.externalOutflow();revenue=transport.revenue(0);
            if(retries()){
                if(kind==Case.WAITING_RETRIES)h.assertTrue(ticket.status()==Status.WAITING&&!ticket.materialized()
                                &&registration.status()==VehicleStatus.PARKED&&registration.trip()==null,
                        "The original waiting ticket has no seat in this actually registered parked native taxi");
                for(int attempt=0;attempt<65;attempt++){
                    // The native automobile's nearby-mob pickup calls this same
                    // unforced native API. Only the original city guard denies
                    // the WAITING control; it has no test cancellation listener.
                    boolean mounted=kind==Case.WAITING_RETRIES?body.startRiding(auto):(Boolean)board.invoke(null,j.level,ticket,auto);
                    h.assertTrue(!mounted&&!body.isPassenger()&&!auto.getPassengers().contains(body)&&body.position().equals(initial)&&!body.isNoAi(),
                            "Each of the 65 actual native denials retains both missing passenger edges, original walking AI and the unchanged original body");
                }
                var still=sample();deniedCheckpoint=body.observation();
                deniedCheckpoint.put("large_position_writes",List.copyOf((List<?>)deniedCheckpoint.get("large_position_writes")));
                h.assertTrue(still.valid()&&still.ordinaryDistance()==0&&still.nativeBoardings()==0&&still.nativeExits()==0
                                &&!body.observedBoarding(ticket.id())&&!body.observedArrival(ticket.id())
                                &&((Number)deniedCheckpoint.get("limit")).intValue()==64
                                &&((Number)deniedCheckpoint.get("boarding_calls")).longValue()==65
                                &&((Number)deniedCheckpoint.get("boarding_rejected")).longValue()==65
                                &&((Number)deniedCheckpoint.get("boarding_unqualified")).longValue()==65
                                &&((Number)deniedCheckpoint.get("boarding_retained")).intValue()==0,
                        "More than 64 denied attempts retain no first-seat authority and cannot poison unchanged ordinary movement");
                var recent=(List<?>)deniedCheckpoint.get("recent_native_boardings");
                h.assertTrue(recent.size()==4&&recent.stream().allMatch(value->value instanceof Map<?,?> row
                                &&Boolean.TRUE.equals(row.get("event_cancelled"))&&Boolean.FALSE.equals(row.get("mount_returned"))
                                &&Boolean.FALSE.equals(row.get("joined_mount"))&&((Number)row.get("native_events")).intValue()==1),
                        "Exactly four recent real cancelled events remain diagnostic, with exact counters for the complete bounded control");
                if(kind==Case.CANCELLED_RETRIES)h.assertTrue(cancelled==65,"Every declared cancellation retry reached the actual native mounting event");
                unchangedMoney();
                body.setPos(body.position().add(0,0,-4));var fault=sample();
                h.assertTrue(fault.valid()&&fault.nativeBoardings()==0&&fault.nativeExits()==0&&fault.ordinaryDistance()>1.5,
                        "An explicit unrelated body relocation after all denials remains ordinary and violates the unchanged movement bound");
                if(listening){NeoForge.EVENT_BUS.unregister(cancel);listening=false;}
                if(kind==Case.WAITING_RETRIES){
                    h.assertTrue(transport.materialize(ticket.id(),id,cycle),"Only the original transport owner may now grant the paid waiting ticket its actual native seat");
                    transport.captureVehicle(id,AutomobilityAdapter.capture(auto).toString(),0,100,VehicleStatus.TRAVELLING);
                    ticket=transport.trip(ticket.id());registration=transport.vehicle(id);
                }
            }
            if(kind==Case.UNASSIGNED_HUNTER){
                var unrelated=(net.solocraft.entity.HunterEntity)net.solocraft.init.SololevelingModEntities.HUNTER.get().create(j.level);
                h.assertTrue(unrelated!=null,"The original native Hunter factory supplies the unrelated finite pickup control");
                try{
                    unrelated.setPos(parked.add(0,0,3));
                    h.assertTrue(!unrelated.isNoAi()&&!unrelated.isNoGravity()&&j.level.addFreshEntity(unrelated)
                                    &&j.level.getEntity(unrelated.getUUID())==unrelated,
                            "The unrelated original Hunter retains native identity, AI and gravity at its one declared initial stance");
                    unrelated.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
                    var pose=unrelated.position();
                    var guard=CityLifeService.class.getDeclaredMethod("mayBoardRoadVehicle",ServerLevel.class,
                            net.minecraft.world.entity.Entity.class,net.minecraft.world.entity.Entity.class);guard.setAccessible(true);
                    h.assertTrue(!(Boolean)guard.invoke(null,j.level,unrelated,auto),
                            "The original production seat predicate rejects an unrelated Hunter even with this civilian's exact forged trip marker");
                    for(int attempt=0;attempt<65;attempt++){
                        h.assertTrue(!unrelated.startRiding(auto)&&!unrelated.isPassenger()&&!auto.getPassengers().contains(unrelated)
                                        &&unrelated.position().equals(pose),
                                "Each unforced original native pickup rejects the unassigned Hunter without movement or a passenger edge");
                        deniedUnassignedHunterMounts++;
                    }
                    h.assertTrue(deniedUnassignedHunterMounts==65&&j.level.getEntity(unrelated.getUUID())==unrelated
                                    &&unrelated.isAlive()&&!unrelated.isRemoved()&&!unrelated.isNoAi()&&!unrelated.isNoGravity()
                                    &&auto.getPassengers().isEmpty()&&ticket.equals(transport.trip(ticket.id())),
                            "Denied unrelated pickup preserves the original paid seat and exact ticket for its actual owner");
                    unchangedMoney();
                    unassignedHunterCheckpoint=Map.of("native_uuid",unrelated.getUUID(),"denied_mounts",deniedUnassignedHunterMounts,
                            "position",List.of(pose.x,pose.y,pose.z),"ai_enabled",!unrelated.isNoAi(),"gravity_enabled",!unrelated.isNoGravity(),
                            "passenger",unrelated.isPassenger(),"vehicle_passengers",auto.getPassengers().size(),"paid_ticket",ticket.id());
                }finally{unrelated.discard();}
            }
            Vec3 beforeMount=body.position();
            boolean originalNoAi=body.isNoAi();
            boolean boarded=(Boolean)board.invoke(null,j.level,ticket,auto);
            h.assertTrue(body.position().equals(beforeMount),"The original mount owner attaches the edge without positioning or relocating the rider");
            if(kind==Case.CANCELLED||kind==Case.CANCELLED_NO_AI){
                h.assertTrue(!boarded&&cancelled==1&&!body.isPassenger()&&!auto.getPassengers().contains(body)&&body.isNoAi()==originalNoAi,
                        "One actual cancelled native mount preserves its original unmounted body, prior AI state and pending ticket");
                body.setPos(body.position().add(4,0,0));var fault=sample();
                h.assertTrue(fault.nativeBoardings()==0&&fault.ordinaryDistance()>1.5&&!body.observedBoarding(ticket.id()),
                        "A cancelled mounting event cannot excuse a declared unrelated body relocation");
                unchangedMoney();finish();return;
            }
            h.assertTrue(boarded&&body.getVehicle()==auto&&auto.getPassengers().contains(body)&&body.isNoAi(),
                    "The real original RoadTraffic owner completed its delegated native mount, both passenger edges and native passenger AI control");
            // An invalid civilian marker may legitimately retire its view on a
            // Society cursor pass. Scope this declared fault to the actual seat
            // write so the control always observes that write on the same body.
            if(kind==Case.MARKER_CHANGED)body.faultNextNativeSeatMarker(ticket.id(),UUID.randomUUID());
            if(kind==Case.OWNER_CHANGED)h.assertTrue(transport.dematerialize(ticket.id(),registration.id(),cycle),
                    "The explicit ownership fault uses the real original dematerialization operation");
            if(kind==Case.VEHICLE_JUMP)auto.setPos(auto.position().add(8,0,0));
            if(kind==Case.BEFORE_SEAT_JUMP)body.setPos(body.position().add(4,0,0));
            stage=1;
        }

        private void verifyNewBodyDenial()throws Exception{
            h.assertTrue(j.level.getEntity(j.worker.id())==null&&CityLifeService.mayPublishView(j.level,j.worker.id(),auto.blockPosition()),
                    "The original paid civilian has no live or hidden body before its native first publication");
            j.state.density(1);
            money=j.state.totalGold();workerGold=j.worker.gold();inflow=j.state.externalInflow();outflow=j.state.externalOutflow();revenue=transport.revenue(0);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,EntityMountEvent.class,cancel);listening=true;
            var board=RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,Trip.class,AutomobileEntity.class);board.setAccessible(true);
            boolean mounted=(Boolean)board.invoke(null,j.level,ticket,auto);
            j.body=createdBody;
            h.assertTrue(!mounted&&cancelled==1&&createdBody!=null&&j.level.getEntity(j.worker.id())==createdBody
                            &&createdBody.isAlive()&&!createdBody.isRemoved()&&!createdBody.isPassenger()
                            &&!auto.getPassengers().contains(createdBody)&&!createdBody.isNoAi()&&!createdBody.isNoGravity()
                            &&createdBody.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG).equals(ticket.id()),
                    "A real cancelled first mount keeps its sole newly published original civilian alive with ordinary AI and the unchanged pending ticket");
            unchangedMoney();finish();
        }

        void step()throws Exception{
            if(closed)return;
            if(body==null){publish();return;}
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoGravity()
                    &&j.level.getEntity(auto.getUUID())==auto&&!auto.isRemoved(),"Every component tick retains the exact original live body, automobile and native gravity");
            var frame=sample();unchangedMoney();
            if(stage==1){
                if(frame.boardings().isEmpty()){
                    h.assertTrue(frame.nativeBoardings()==0&&frame.nativeExitDistance()==0,"No seating boundary is invented before the actual native passenger tick");return;
                }
                if(kind!=Case.LARGE&&kind!=Case.UNASSIGNED_HUNTER&&kind!=Case.SMALL_THEN_JUMP&&!retries()){
                    if(kind==Case.MARKER_CHANGED){
                        var fault=body.nativeSeatMarkerFault();var seat=frame.boardings().getFirst();
                        h.assertTrue(frame.boardings().size()==1&&Integer.valueOf(1).equals(fault.get("injections"))
                                        &&Integer.valueOf(1).equals(fault.get("restorations"))
                                        &&fault.get("invalid_marker").equals(seat.get("seat_body_marker_before"))
                                        &&fault.get("invalid_marker").equals(seat.get("seat_body_marker_after"))
                                        &&fault.get("tick").equals(seat.get("seat_tick"))
                                        &&fault.get("entity_tick").equals(seat.get("seat_entity_tick"))
                                        &&Boolean.TRUE.equals(seat.get("mount_returned"))&&Boolean.TRUE.equals(seat.get("joined_mount"))
                                        &&Boolean.FALSE.equals(seat.get("joined_seat"))&&"".equals(seat.get("error"))
                                        &&((List<?>)seat.get("seat_before")).size()==3&&((List<?>)seat.get("seat_after")).size()==3
                                        &&ticket.id().equals(body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG)),
                                "Exactly one real native first seat observed the declared invalid marker on both sides, then restored its original marker");
                    }
                    h.assertTrue(!frame.valid()&&frame.nativeBoardings()==0&&!body.observedBoarding(ticket.id())
                            &&frame.nativeExits()==0&&!body.observedArrival(ticket.id()),
                            "Changed original identity or a pre-seating relocation cannot borrow a real native seating write: "+kind+"/"+frame);
                    finish();return;
                }
                h.assertTrue(frame.valid()&&frame.nativeBoardings()==1&&frame.ordinaryDistance()<=1.5&&frame.nativeExits()==0
                        &&body.observedBoarding(ticket.id())&&!body.observedArrival(ticket.id())
                        &&ticket.equals(transport.trip(ticket.id()))&&body.getVehicle()==auto,
                        "The first native passenger-tick write joins only its own successful original paid mount, with no arrival or settled fare");
                h.assertTrue(kind==Case.LARGE||kind==Case.UNASSIGNED_HUNTER?frame.nativeBoardingDistance()>1.5
                                :frame.nativeBoardingDistance()>0&&(retries()||frame.nativeBoardingDistance()<=1.5),
                        "The declared large/small control measures the actual first native seat displacement");
                if(retries())h.assertTrue(((Number)body.observation().get("boarding_calls")).longValue()==66
                                &&((Number)body.observation().get("boarding_retained")).intValue()==1
                                &&((Number)body.observation().get("boarding_unqualified")).longValue()==65,
                        "Only the later original successful mount consumes one of the unchanged 64 retained seating records");
                var again=body.movement(body.position(),j.level.getGameTime());frames.add(again);
                h.assertTrue(again.valid()&&again.nativeBoardings()==0&&again.ordinaryDistance()==0,
                        "A second observation cannot consume the original native seating write again");
                if(kind==Case.SMALL_THEN_JUMP||retries()){
                    body.setPos(body.position().add(4,0,0));var fault=sample();
                    h.assertTrue(fault.valid()&&fault.nativeBoardings()==0&&fault.ordinaryDistance()>1.5,
                            "After even a small first seat, a declared large rider relocation stays ordinary and violates the unchanged movement bound");
                }
                stage=2;return;
            }
            h.assertTrue(frame.valid()&&frame.nativeBoardings()==0&&frame.nativeExits()==0&&frame.boardings().isEmpty()
                    &&body.observedBoarding(ticket.id())&&!body.observedArrival(ticket.id()),
                    "Later actual native rider updates cannot reuse the first seating boundary or manufacture arrival");
            h.assertTrue(kind==Case.SMALL_THEN_JUMP||retries()?frame.ordinaryDistance()>1.5:frame.ordinaryDistance()<=1.5,
                    "An actual later native correction of the declared rider relocation remains over the unchanged bound; ordinary valid riding remains bounded");
            finish();
        }
        NativeJourneyVillager.Frame sample(){
            var frame=body.movement(previous,previousTick);frames.add(frame);previous=body.position();previousTick=j.level.getGameTime();return frame;
        }
        boolean retries(){return kind==Case.CANCELLED_RETRIES||kind==Case.WAITING_RETRIES;}
        void unchangedMoney(){
            var current=transport.trip(ticket.id());
            h.assertTrue(j.state.totalGold()==money&&j.worker.gold()==workerGold&&j.state.externalInflow()==inflow&&j.state.externalOutflow()==outflow
                    &&transport.revenue(0)==revenue&&current!=null&&!current.terminal()&&current.paid()==ticket.paid()&&current.refundable()==ticket.refundable(),
                    "Observation and the declared denial controls cannot settle a fare, refund or change the original civilian money");
        }
        void finish(){passed=true;close();h.succeed();}
        String diagnostic(){return NativeFixtureReadiness.describe(j.level,j.chunks,j.source.groundY()+1,j.preparationStarted)
                +"/case="+kind+"/stage="+stage+"/started="+started+"/body="+(body==null?"absent":body.position())
                +"/observation="+(body==null?Map.of():body.observation());}
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException reportFailure=null;
            try{
                var report=new LinkedHashMap<String,Object>();report.put("passed",passed);report.put("case",kind);
                report.put("scope","Declared original-road paid boarding checkpoint; actual native mount and passenger ticks, plus explicit denial faults. No full journey or arrival claim.");
                if(!unassignedHunterCheckpoint.isEmpty())report.put("unassigned_native_hunter",unassignedHunterCheckpoint);
                if(body!=null&&!body.nativeSeatMarkerFault().isEmpty()){
                    var fault=body.nativeSeatMarkerFault();
                    report.put("explicit_native_marker_fault",Map.of("tick",fault.get("tick"),"entity_tick",fault.get("entity_tick"),
                            "original_ticket",fault.get("original_marker"),"wrong_marker",fault.get("invalid_marker"),
                            "actual_passenger_tick",Integer.valueOf(1).equals(fault.get("injections"))));
                }
                report.put("frames",frames);report.put("observation",body==null?Map.of():body.observation());report.put("diagnostic",diagnostic());
                if(body!=null)report.put("body_state",Map.of("registered",j.level.getEntity(body.getUUID())==body,
                        "alive",body.isAlive(),"removed",body.isRemoved(),"removal_reason",String.valueOf(body.getRemovalReason()),
                        "health",body.getHealth(),"no_ai",body.isNoAi(),"no_gravity",body.isNoGravity(),"passenger",body.isPassenger()));
                if(auto!=null)report.put("vehicle_state",Map.of("registered",j.level.getEntity(auto.getUUID())==auto,
                        "removed",auto.isRemoved(),"removal_reason",String.valueOf(auto.getRemovalReason()),
                        "contains_original_body",body!=null&&auto.getPassengers().contains(body)));
                if(createdBody!=null)report.put("new_body_denial",Map.of("uuid",createdBody.getUUID(),"registered",j.level.getEntity(createdBody.getUUID())==createdBody,
                        "alive",createdBody.isAlive(),"no_ai",createdBody.isNoAi(),"passenger",createdBody.isPassenger(),"cancelled",cancelled));
                if(!deniedCheckpoint.isEmpty())report.put("denied_mount_checkpoint",deniedCheckpoint);
                var folder=Path.of("native-arrival-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("boarding-"+kind.name().toLowerCase(Locale.ROOT)+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception failure){if(passed)reportFailure=new IllegalStateException("Native boarding requires its actual receipt",failure);}
            finally{
                if(listening)NeoForge.EVENT_BUS.unregister(cancel);
                if(body!=null)body.stopObserving();
                if(auto!=null){auto.discard();auto.hitboxes.forEach(net.minecraft.world.entity.Entity::discard);}
                j.close();
            }
            if(reportFailure!=null)throw reportFailure;
        }
    }
    private static void field(Object owner,String name,Object value)throws Exception{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
}
