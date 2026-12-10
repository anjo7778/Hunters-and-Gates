package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityMedicalResponse;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native mounting components. Pads, ready routes and finite starting player funds are
 * explicit fixture inputs; these cases do not claim road generation or a completed journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportCivilianBoardingGameTests {
    private NativeTransportCivilianBoardingGameTests() {}
    private enum Case { COLLISION, BUS, WRONG_TICKET, CREW, OTHER_OWNERS }

    @GameTest(template="empty",batch="huntersgates_city_boarding_collision",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void nativeAutomobileCannotCollectAnUnbookedCityResident(GameTestHelper helper)throws Exception{run(helper,Case.COLLISION);}
    @GameTest(template="empty",batch="huntersgates_city_boarding_bus",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void separatePaidCivilianTicketsBoardTheSameOriginalBus(GameTestHelper helper)throws Exception{run(helper,Case.BUS);}
    @GameTest(template="empty",batch="huntersgates_city_boarding_binding",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void wrongVehicleMarkerAndUnmaterializedTicketCannotBoard(GameTestHelper helper)throws Exception{run(helper,Case.WRONG_TICKET);}
    @GameTest(template="empty",batch="huntersgates_city_boarding_medical",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void originalAssignedMedicalCrewBoardsItsFundedAmbulance(GameTestHelper helper)throws Exception{run(helper,Case.CREW);}
    @GameTest(template="empty",batch="huntersgates_city_boarding_other_owners",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void nativeOtherMobsHuntersAndUnmanagedVehiclesKeepTheirMountRules(GameTestHelper helper)throws Exception{run(helper,Case.OTHER_OWNERS);}

    private static void run(GameTestHelper helper,Case kind)throws Exception{
        var fixture=new BoardingFixture(helper,kind);
        NativeFixtureReadiness.run(helper,"native_civilian_mount_"+kind,
                ()->NativeFixtureReadiness.ready(fixture.level,fixture.required,81),200,
                ()->{try{fixture.step();}catch(Exception failure){throw new RuntimeException(failure);}},
                fixture::close,fixture::diagnostic);
    }

    private static final class BoardingFixture implements AutoCloseable {
        final GameTestHelper h;final Case kind;final NativeSocietyCityLifeGameTests.Fixture city;
        final TestHunters observer;final ServerLevel level;final TransportState transport;
        final Set<Long> required=new LinkedHashSet<>();final List<ChunkPos> forced=new ArrayList<>();
        final List<Entity> bodies=new ArrayList<>();final List<AutomobileEntity> autos=new ArrayList<>();
        final List<String> attempts=new ArrayList<>();
        final Consumer<EntityMountEvent> collision=this::observeCollision;
        Villager resident;CityLifeState.Civilian person;AutomobileEntity taxi;
        boolean started,closed,listening,uncancelledAttempt;long initialWallet,initialGold,initialTransportChanges;
        BoardingFixture(GameTestHelper helper,Case scenario)throws Exception{
            h=helper;kind=scenario;city=new NativeSocietyCityLifeGameTests.Fixture(h,true);
            TestHunters created=null;
            try{
                created=TestHunters.unawakened(h);observer=created;level=city.level;transport=SocietyServices.state(level.getServer()).transport();
                city.state.density(0);transport.configure(new TransportState.Options(0,true,false,false,false,false,false));
                for(var civilian:city.state.civilians())field(civilian,"routine",CityLifeState.Routine.SHELTERED);
                preparePad(city.apartment.entrance());if(kind==Case.CREW)preparePad(city.hospital.entrance());
                observer.player.setPos(Vec3.atBottomCenterOf(city.apartment.entrance()).add(-4,0,-4));
                level.addNewPlayer(observer.player);city.registerPlayer(observer.player);
            }catch(Exception|Error failure){
                if(created!=null)created.close();city.close();
                for(var chunk:forced)city.level.setChunkForced(chunk.x,chunk.z,false);
                throw failure;
            }
        }
        void preparePad(BlockPos center){
            for(int x=(center.getX()>>4)-1;x<=(center.getX()>>4)+1;x++)for(int z=(center.getZ()>>4)-1;z<=(center.getZ()>>4)+1;z++){
                var chunk=new ChunkPos(x,z);required.add(chunk.toLong());level.getChunk(x,z);
                if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(x,z,true);forced.add(chunk);}
            }
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
                var at=center.offset(x,0,z);level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=0;y<4;y++)level.setBlock(at.above(y),Blocks.AIR.defaultBlockState(),3);
            }
        }
        void step()throws Exception{
            if(!started){
                started=true;city.state.density(2);
                switch(kind){
                    case COLLISION -> startCollision();
                    case BUS -> {paidBus();finish();}
                    case WRONG_TICKET -> {wrongTicket();finish();}
                    case CREW -> {medicalCrew();finish();}
                    case OTHER_OWNERS -> {otherOwners();finish();}
                }
            }else if(kind==Case.COLLISION&&!attempts.isEmpty()){
                h.assertTrue(!uncancelledAttempt&&resident.isAlive()&&!resident.isRemoved()&&level.getEntity(person.id())==resident&&!resident.isPassenger()
                                &&!resident.isNoAi()&&!resident.isNoGravity(),
                        "The ordinary native automobile attempt leaves the original living normal-AI civilian unmounted: "+attempts);
                h.assertTrue(person.trip()==null&&person.gold()==initialWallet&&city.state.totalGold()==initialGold
                                &&transport.changes()==initialTransportChanges&&transport.trips().isEmpty(),
                        "Refusing native collision boarding creates no ticket, fare, wallet transfer or replacement identity");
                finish();
            }
        }
        void startCollision()throws Exception{
            person=city.state.civilians().iterator().next();
            taxi=vehicle("huntersgates:city_taxi",city.apartment.id(),Vec3.atBottomCenterOf(city.apartment.entrance()),true);
            resident=civilian(person,taxi.position().add(.25,0,0),city.apartment.id());
            h.assertTrue(!resident.isPassenger()&&person.trip()==null&&transport.trips().isEmpty(),"The declared original resident has no seat reservation");
            initialWallet=person.gold();initialGold=city.state.totalGold();initialTransportChanges=transport.changes();
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,EntityMountEvent.class,collision);listening=true;
            // No test call to startRiding or AutomobileEntity.tick: observe the real native server tick.
        }
        void observeCollision(EntityMountEvent event){
            if(!event.isMounting()||event.getEntityMounting()!=resident||event.getEntityBeingMounted()!=taxi)return;
            if(attempts.size()<16)attempts.add("tick="+level.getGameTime()+",cancelled="+event.isCanceled()+",rider="+resident.getUUID()+",vehicle="+taxi.getUUID());
            if(!event.isCanceled())uncancelledAttempt=true;
        }
        void paidBus()throws Exception{
            var people=city.state.civilians().stream().limit(2).toList();h.assertTrue(people.size()==2,"Two original civilian identities are available");
            var first=civilian(people.get(0),Vec3.atBottomCenterOf(city.apartment.entrance()),city.apartment.id());
            var second=civilian(people.get(1),first.position().add(0,0,1),city.apartment.id());
            long gold=city.state.totalGold(),firstGold=people.get(0).gold(),secondGold=people.get(1).gold();
            registerBusRoute();var a=book(people.get(0));var b=book(people.get(1));
            h.assertTrue(!a.id().equals(b.id())&&a.paid()==2&&b.paid()==2&&people.get(0).gold()==firstGold-2&&people.get(1).gold()==secondGold-2,
                    "The original civilian wallet and ticket owners pay for two distinct real reservations");
            var bus=vehicle("huntersgates:city_bus",city.apartment.id(),first.position().add(2,0,0),true);
            var registration=registration(bus);long now=TransportService.clock(level.getServer());
            h.assertTrue(transport.materialize(a.id(),registration.id(),now)&&transport.materialize(b.id(),registration.id(),now),
                    "The original shared vehicle owner materializes both tickets before any native mount");
            bus.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,a.id());
            h.assertTrue(board(a.id(),bus)&&board(b.id(),bus)&&first.getVehicle()==bus&&second.getVehicle()==bus,
                    "The existing RoadTraffic owner boards both original bodies despite separate passenger and primary vehicle trip IDs");
            h.assertTrue(first.isNoAi()&&second.isNoAi()&&city.state.totalGold()+transport.trip(a.id()).refundable()+transport.trip(b.id()).refundable()==gold,
                    "Original vehicle-controlled passenger AI and both real fare escrows remain intact");
            first.stopRiding();second.stopRiding();h.assertTrue(!first.isPassenger()&&!second.isPassenger(),"Native dismount remains outside the new mounting permission");
        }
        void wrongTicket()throws Exception{
            person=city.state.civilians().iterator().next();resident=civilian(person,Vec3.atBottomCenterOf(city.apartment.entrance()),city.apartment.id());
            registerBusRoute();var booked=book(person);long gold=city.state.totalGold(),wallet=person.gold();
            var bus=vehicle("huntersgates:city_bus",city.apartment.id(),resident.position().add(2,0,0),true);
            var wrong=vehicle("huntersgates:city_taxi",city.apartment.id(),resident.position().add(-2,0,0),true);
            var registration=registration(bus);long now=TransportService.clock(level.getServer());
            h.assertTrue(transport.materialize(booked.id(),registration.id(),now),"The positive seat is genuinely materialized by its original ledger");
            Vec3 at=resident.position();
            h.assertTrue(!resident.startRiding(wrong,true)&&resident.position().equals(at),"An exact active ticket cannot board a different registered native body");
            resident.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,UUID.randomUUID());
            h.assertTrue(!resident.startRiding(bus,true),"A stale body ticket marker cannot borrow the logical person's seat");
            resident.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,booked.id());
            bus.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,registration(wrong).id());
            h.assertTrue(!resident.startRiding(bus,true),"A managed marker pointing to another native registration cannot board");
            bus.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,registration.id());
            h.assertTrue(transport.dematerialize(booked.id(),registration.id(),now)&&!resident.startRiding(bus,true),
                    "A real waiting ticket without a current physical seat cannot board a native vehicle");
            h.assertTrue(transport.materialize(booked.id(),registration.id(),now),"The original ledger can admit the unchanged funded ticket again");
            bus.getPersistentData().remove(AutomobilityAdapter.VEHICLE_TAG);
            h.assertTrue(board(booked.id(),bus)&&resident.getVehicle()==bus,
                    "The exact registered native UUID still boards when its legacy optional vehicle marker is absent");
            h.assertTrue(person.gold()==wallet&&city.state.totalGold()==gold&&transport.trip(booked.id()).paid()==2&&transport.trip(booked.id()).refundable()==2,
                    "All rejected and admitted native mount attempts leave the existing fare and civilian balances unchanged");
        }
        void medicalCrew()throws Exception{
            person=city.state.civilians().stream().filter(p->city.hospital.id().equals(p.workplace())).findFirst().orElse(null);
            if(person==null){person=city.state.civilians().stream().filter(p->p.workplace().isEmpty()&&p.job()!=CityLifeState.Job.STUDENT&&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
                h.assertTrue(city.state.employ(person.id(),city.hospital.id()),"The original employment owner assigns an existing clinician");}
            field(person,"routine",CityLifeState.Routine.WORKING);
            resident=civilian(person,Vec3.atBottomCenterOf(city.hospital.entrance()),city.hospital.id());
            long cityGold=city.state.totalGold(),workerGold=person.gold();
            // Explicit finite native patient funds and authored ready dispatch routes; no dispatch quote or road-generation claim.
            observer.state().golds=20;long payer=PlayerGuildFunds.balance(observer.player),now=TransportService.clock(level.getServer());
            var out=new TransportState.Route("road/native_mount/out",city.hospital.id(),city.apartment.id(),TransportState.Mode.TAXI,0,64,2,8,1,TransportState.ServiceStatus.READY,"explicit_mount_control",List.of());
            var back=new TransportState.Route("road/native_mount/back",city.apartment.id(),city.hospital.id(),TransportState.Mode.TAXI,0,64,2,8,1,TransportState.ServiceStatus.READY,"explicit_mount_control",List.of());
            transport.register(out);transport.register(back);
            var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,observer.player.getUUID());
            h.assertTrue(transport.canBook(actor,List.of(out,back),now)&&PlayerGuildFunds.spend(observer.player,4),"Actual finite patient funds enter the original fare escrow");
            var ticket=transport.book(UUID.randomUUID(),actor,TransportState.Purpose.EMERGENCY,List.of(out,back),now,TransportState.medicalCrewManifest(person.id()));
            var ambulance=vehicle("huntersgates:ambulance",city.hospital.id(),resident.position().add(2,0,0),true);
            var registration=registration(ambulance);ambulance.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
            h.assertTrue(transport.materialize(ticket.id(),registration.id(),now),"The original ambulance ticket is materialized before crew boarding");
            h.assertTrue(CityMedicalResponse.boardDispatchCrew(level,transport.trip(ticket.id()),ambulance)&&resident.getVehicle()==ambulance
                            &&CityMedicalResponse.assignedCrew(transport.trip(ticket.id()),resident)&&person.trip()==null,
                    "The exact original assigned clinician boards through the existing medical owner without a personal fare ticket");
            h.assertTrue(resident.isNoAi()&&person.gold()==workerGold&&city.state.totalGold()==cityGold
                            &&PlayerGuildFunds.balance(observer.player)+transport.trip(ticket.id()).refundable()==payer,
                    "Medical native passenger control, worker balance and funded patient escrow remain with their original owners");
        }
        void otherOwners()throws Exception{
            var managed=vehicle("huntersgates:city_taxi",city.apartment.id(),Vec3.atBottomCenterOf(city.apartment.entrance()),true);
            var mob=EntityType.VILLAGER.create(level);h.assertTrue(mob!=null,"Native unrelated villager is available");bodies.add(mob);mob.setPos(managed.position().add(1,0,0));h.assertTrue(level.addFreshEntity(mob),"The unrelated ordinary mob is published");
            h.assertTrue(mob.startRiding(managed,true),"Untagged ordinary mobs retain native mounting behavior");mob.stopRiding();
            var hunter=net.solocraft.init.SololevelingModEntities.HUNTER.get().create(level);h.assertTrue(hunter!=null,"Native Hunter is available");bodies.add(hunter);hunter.setPos(managed.position().add(-1,0,0));h.assertTrue(level.addFreshEntity(hunter),"The native unrelated Hunter is published");
            // Registered city seats belong to their assigned paid travelers.
            // A raw Hunter has no such owner; unmanaged native cars still do.
            var hunterPoint=hunter.position();var hunterId=hunter.getUUID();var managedPoint=managed.position();var parked=registration(managed);
            boolean hunterAi=hunter.isNoAi(),hunterGravity=hunter.isNoGravity();
            long cityGold=city.state.totalGold(),payerGold=PlayerGuildFunds.balance(observer.player),changes=transport.changes();
            h.assertTrue(!hunter.startRiding(managed,true)&&hunter.getVehicle()==null&&!hunter.isPassenger()&&managed.getPassengers().isEmpty()
                            &&hunter.getUUID().equals(hunterId)&&level.getEntity(hunterId)==hunter&&hunter.isAlive()&&!hunter.isRemoved()
                            &&hunter.position().equals(hunterPoint)&&managed.position().equals(managedPoint)
                            &&hunter.isNoAi()==hunterAi&&hunter.isNoGravity()==hunterGravity
                            &&!hunter.isNoAi()&&!hunter.isNoGravity()
                            &&registration(managed)==parked&&parked.status()==TransportState.VehicleStatus.PARKED
                            &&transport.trips().isEmpty()&&transport.changes()==changes
                            &&city.state.totalGold()==cityGold&&PlayerGuildFunds.balance(observer.player)==payerGold
                            &&!hunter.getPersistentData().contains(AutomobilityAdapter.TRIP_TAG),
                    "An unassigned native Hunter cannot occupy a registered city seat or mutate its original owners");
            person=city.state.civilians().iterator().next();resident=civilian(person,managed.position().add(0,0,1),city.apartment.id());
            var unmanaged=vehicle("huntersgates:city_taxi",city.apartment.id(),managed.position().add(0,0,3),false);
            h.assertTrue(hunter.startRiding(unmanaged,true)&&hunter.getVehicle()==unmanaged
                            &&unmanaged.getPassengers().contains(hunter)&&hunter.getUUID().equals(hunterId)
                            &&level.getEntity(hunterId)==hunter,
                    "The same native Hunter retains its unmanaged vehicle mounting behavior");hunter.stopRiding();
            h.assertTrue(resident.startRiding(unmanaged,true),"Unregistered native vehicles retain their own mounting rules");resident.stopRiding();
            h.assertTrue(!resident.startRiding(managed,true)&&transport.trips().isEmpty(),"The same city civilian is denied only at the registered unbooked vehicle boundary");
        }
        Villager civilian(CityLifeState.Civilian identity,Vec3 at,String location)throws Exception{
            field(identity,"location",location);h.assertTrue(identity.trip()==null,"Initial fixture identity has no competing trip");
            var body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"Native original civilian body is available");bodies.add(body);
            body.setUUID(identity.id());body.setPos(at);body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            h.assertTrue(!body.isNoAi()&&!body.isNoGravity()&&level.addFreshEntity(body)&&level.getEntity(identity.id())==body,
                    "The original UUID is published once with normal native AI and gravity");return body;
        }
        AutomobileEntity vehicle(String model,String garage,Vec3 at,boolean managed){
            UUID entity=UUID.randomUUID(),id=UUID.randomUUID();
            if(managed)transport.registerVehicle(new TransportState.Vehicle(id,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),model,garage,
                    TransportState.VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),0,100,""));
            var auto=AutomobilityAdapter.create(level,entity,model,at,0,true);autos.add(auto);
            if(managed){
                auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);
                // Normal managed native publication requires the exact captured
                // payload and a physically parked registration, never STORED.
                transport.captureVehicle(id,AutomobilityAdapter.capture(auto).toString(),0,100,TransportState.VehicleStatus.PARKED);
            }
            h.assertTrue(level.addFreshEntity(auto)&&level.getEntity(entity)==auto,"The registered or explicitly unmanaged native automobile is published once");return auto;
        }
        TransportState.Vehicle registration(AutomobileEntity auto){return transport.vehicles().stream().filter(v->v.entityId().equals(auto.getUUID())).findFirst().orElseThrow();}
        void registerBusRoute(){transport.register(new TransportState.Route("civilian/native_mount",city.apartment.id(),city.hotel.id(),TransportState.Mode.BUS,0,160,2,9,1,TransportState.ServiceStatus.READY,"explicit_mount_control",List.of()));}
        TransportState.Trip book(CityLifeState.Civilian citizen)throws Exception{
            var travel=CityLifeService.class.getDeclaredMethod("travel",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class);travel.setAccessible(true);
            travel.invoke(null,level.getServer(),city.state,citizen,city.hotel.id());
            h.assertTrue(citizen.trip()!=null,"The original civilian routine commits a funded ticket");return transport.trip(citizen.trip());
        }
        boolean board(UUID trip,AutomobileEntity auto)throws Exception{
            var method=RoadTrafficServer.class.getDeclaredMethod("materializeCivilian",ServerLevel.class,TransportState.Trip.class,AutomobileEntity.class);method.setAccessible(true);
            return (boolean)method.invoke(null,level,transport.trip(trip),auto);
        }
        void finish(){close();h.succeed();}
        String diagnostic(){return "case="+kind+",started="+started+",attempts="+attempts+",resident="+(resident==null?"absent":resident.position()+"/passenger="+resident.isPassenger()+"/removed="+resident.isRemoved());}
        @Override public void close(){
            if(closed)return;closed=true;
            if(listening){NeoForge.EVENT_BUS.unregister(collision);listening=false;}
            try{for(var body:bodies){body.stopRiding();body.discard();}
                for(var auto:autos)if(!auto.isRemoved())auto.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);
            }finally{try{observer.close();}finally{try{city.close();}finally{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);}}}
        }
    }
    private static void field(Object target,String name,Object value)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
