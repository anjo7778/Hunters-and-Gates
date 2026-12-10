package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit finite arrival checkpoints on the original authored street. The
 * paid ticket, endpoint automobile and one carried return bucket are declared
 * inputs; no preceding road travel, refill, upstream production or restart is
 * claimed. Thereafter the original native road/civilian/crew owners alone move
 * the bodies and deposit the item. Every old whole-journey case is unchanged. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRoadArrivalGameTests {
    private NativeSocietyRoadArrivalGameTests() {}
    private enum Case { RETURN, SHARED_CANCEL, REENTRANT, BINDINGS, TRANSFER }

    @GameTest(template="empty",batch="huntersgates_native_arrival_return",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+600)
    public static void originalNativeArrivalKeepsTheEngineerForRealBucketDeposit(GameTestHelper h)throws Exception{run(h,Case.RETURN);}
    @GameTest(template="empty",batch="huntersgates_native_arrival_cancel",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+600)
    public static void oneCancelledSharedDismountKeepsEveryFareAndRetriesOriginalBodies(GameTestHelper h)throws Exception{run(h,Case.SHARED_CANCEL);}
    @GameTest(template="empty",batch="huntersgates_native_arrival_reentrant",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void nativeDismountOwnerChangeCannotCommitAStaleArrival(GameTestHelper h)throws Exception{run(h,Case.REENTRANT);}
    @GameTest(template="empty",batch="huntersgates_native_arrival_binding",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void wrongBodyVehicleAndTerminalReceiptCannotManufactureNativeHandoff(GameTestHelper h)throws Exception{run(h,Case.BINDINGS);}
    @GameTest(template="empty",batch="huntersgates_native_arrival_transfer",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+200)
    public static void originalIntermediateLegKeepsItsExistingTransferLifecycle(GameTestHelper h)throws Exception{run(h,Case.TRANSFER);}

    private static void run(GameTestHelper h,Case kind)throws Exception{
        var run=new Arrival(h,kind);
        NativeFixtureReadiness.run(h,"same_body_native_arrival_"+kind,
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),kind==Case.RETURN||kind==Case.SHARED_CANCEL?600:200,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }

    /** Observation wraps exactly one original native call. It does not change
     * its inputs, outcome, path, AI, gravity or collision handling. */
    private static final class ObservedVillager extends Villager {
        private Consumer<Dismount> observer;
        ObservedVillager(ServerLevel level){super(EntityType.VILLAGER,level);}
        @Override public void stopRiding(){
            Entity old=getVehicle();Vec3 before=position();
            Trip ticket=null;
            if(old!=null&&observer!=null&&level() instanceof ServerLevel level
                    &&getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG))
                ticket=TransportService.trip(level.getServer(),getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
            super.stopRiding();
            if(old!=null&&observer!=null)observer.accept(new Dismount(level().getGameTime(),getUUID(),old.getUUID(),before,position(),
                    getVehicle()==old,ticket));
        }
    }
    private record Dismount(long tick,UUID person,UUID vehicle,Vec3 before,Vec3 after,boolean stillMounted,Trip beforeTicket){}

    private static final class Arrival implements AutoCloseable {
        final GameTestHelper h;final Case kind;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        final TransportState transport;final RoadVehicleRoute.Path reverse;
        final List<ObservedVillager> bodies=new ArrayList<>();final List<Trip> booked=new ArrayList<>();
        final List<AutomobileEntity> otherVehicles=new ArrayList<>();
        final List<Dismount> dismounts=new ArrayList<>();final List<Map<String,Object>> events=new ArrayList<>();
        final List<Map<String,Object>> first=new ArrayList<>();final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final Consumer<EntityMountEvent> mount=this::mountEvent;
        AutomobileEntity auto;Vehicle registration;ObservedVillager body,second;CityLifeState.Civilian companion;
        CityLifeState.RepairJob job;CityLifeState.RepairCargo originalCargo;
        long started=-1,arrived=-1,deposit=-1,heldTick=-1,pool,workerGold,wages,sales,companyValue;
        long cityGold,inflow,outflow,settledBaseline,totalFare;
        int cancelled,firstReboards,nestedCalls;boolean initialized,listening,allowRetry,ownerChanged,nestedUnchanged,passed,closed;
        String nestedFailure="";
        Vec3 previous;double walked,largestOrdinaryStep;

        Arrival(GameTestHelper helper,Case scenario)throws Exception{
            h=helper;kind=scenario;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,true,"road-arrival-fixture-"+kind.name().toLowerCase(Locale.ROOT)+".json");
            try{
                transport=TransportService.state(j.level.getServer());
                reverse=new RoadVehicleRoute(j.road).route(new Point(j.civic.entrance().getX(),j.civic.entrance().getZ()),
                        new Point(j.source.entrance().getX(),j.source.entrance().getZ())).orElseThrow();
                h.assertTrue(reverse.distance()==j.path.distance()&&reverse.distance()>32,
                        "The endpoint uses the unchanged admitted reverse original road; no shortcut or route-generation claim");
            }catch(Exception|Error failure){j.close();throw failure;}
        }

        /** The original readiness phase retains its passive sheltered setup.
         * Publishing an actual return obligation earlier lets ordinary Crew
         * duty legitimately book/materialize a trip before this checkpoint. */
        void declareCheckpoint()throws Exception{
            long gold=j.state.totalGold();
            h.assertTrue(CityLifeService.spendPublic(j.level.getServer(),0,j.travelBudgetTransfer)
                            &&CityLifeService.creditCivilian(j.level.getServer(),j.worker.id(),j.travelBudgetTransfer)
                            &&j.worker.gold()==j.travelBudgetTransfer&&j.state.totalGold()==gold,
                    "Before publication the original fixture's temporary budget transfer is reversed exactly, preserving the existing engineer's real money");
            field(j.worker,"location",j.civic.id());field(j.worker,"routine",CityLifeState.Routine.COMMUTING);
            var ctor=CityLifeState.RepairJob.class.getDeclaredConstructor(UUID.class,String.class,List.class,long.class,CityLifeState.RepairWork.class);
            ctor.setAccessible(true);
            job=ctor.newInstance(UUID.randomUUID(),j.civic.id(),List.of(new CityLifeState.RepairBlock(
                    new CityLifeState.Position(j.tank.getX(),j.tank.getY(),j.tank.getZ()),"minecraft:water_cauldron",Map.of("level","3"))),
                    CityLifeService.cycle(j.level.getServer()),CityLifeState.RepairWork.WATER_REFILL);
            // Explicit component checkpoint: an already externally restored
            // cistern, no paid repair credit, and exactly one finite carried
            // native container. It proves subsequent handoff/return only.
            j.destinationStock.setItem(0,new ItemStack(Items.BUCKET));
            var input=j.destinationStock.removeItem(0,1);
            h.assertTrue(input.is(Items.BUCKET)&&input.getCount()==1&&count(j.destinationStock)==0,
                    "The declared checkpoint transfers exactly one authored native bucket out of the original locker before body publication; no prior attended pickup is claimed");
            field(job,"cursor",1);field(job,"bucketReturn",true);field(job,"repairWorker",j.worker.id());
            originalCargo=new CityLifeState.RepairCargo(j.source.id(),j.worker.id(),"minecraft:bucket",0);
            field(job,"repairCargo",originalCargo);input.shrink(1);
            @SuppressWarnings("unchecked") var jobs=(Map<UUID,CityLifeState.RepairJob>)read(j.state,"repairs");jobs.put(job.id(),job);j.job=job;
            h.assertTrue(job.complete()&&job.restored()==0&&job.bucketReturn()&&count(j.sourceStock)==0&&count(j.destinationStock)==0,
                    "Declared checkpoint holds one finite empty container in original cargo, with no native duplicate, paid work credit or added money");
            var restored=CityLifeCodec.decode(CityLifeCodec.encode(j.state));
            h.assertTrue(restored.repairs().stream().anyMatch(r->r.id().equals(job.id())&&originalCargo.equals(r.repairCargo())&&r.bucketReturn())
                            &&restored.totalGold()==j.state.totalGold(),"The original codec admits the exact finite checkpoint and conserved original accounts");
            j.state.changed();SocietyServices.changed(j.level.getServer());
        }

        void startCheckpoint()throws Exception{
            initialized=true;started=j.level.getGameTime();
            capture("ready_before_checkpoint_declaration");
            h.assertTrue(j.worker.routine()==CityLifeState.Routine.SHELTERED&&j.worker.gold()==0
                            &&j.worker.location().equals(j.source.id())&&j.worker.trip()==null&&j.worker.destination().isEmpty()
                            &&j.level.getEntity(j.worker.id())==null
                            &&transport.trips().stream().noneMatch(t->t.actor().equals(new Actor(ActorKind.CIVILIAN,j.worker.id()))&&!t.terminal())
                            &&j.state.repairs().stream().noneMatch(r->j.worker.id().equals(r.repairWorker())
                                ||r.repairCargo()!=null&&j.worker.id().equals(r.repairCargo().carrier())),
                    "Original readiness keeps the sheltered finite setup without publishing a return obligation, active trip or worker body");
            declareCheckpoint();capture("ready_checkpoint_obligation_declared");
            if(kind==Case.SHARED_CANCEL){
                companion=j.state.civilians().stream().filter(p->!p.id().equals(j.worker.id())).findFirst().orElseThrow();
                // Preserve the base fixture's original shelter routine for
                // the second seat; this component measures its paid handoff,
                // not a newly scheduled subsequent civilian journey.
                field(companion,"location",j.civic.id());
                Route route=new Route("road/native_arrival/shared/"+reverse.fingerprint(),j.civic.id(),j.source.id(),Mode.BUS,0,
                        reverse.distance(),2,Math.max(1,(reverse.distance()+7)/8)+4,1,ServiceStatus.READY,reverse.fingerprint(),List.of());
                transport.register(route);bookDirect(j.worker,List.of(route));bookDirect(companion,List.of(route));
            }else if(kind==Case.TRANSFER){
                var quote=TransportService.quote(j.level.getServer(),j.civic.id(),j.source.id(),j.worker.gold(),Set.of(Mode.TAXI));
                h.assertTrue(quote.available()&&quote.legs().size()==1,"Original physical road admits the declared first transfer leg");
                var onward=new Route("road/native_arrival/onward",j.source.id(),j.shop.id(),Mode.WALK,0,64,0,16,1,
                        ServiceStatus.READY,"explicit_unmeasured_transfer_control",List.of());transport.register(onward);
                bookDirect(j.worker,List.of(quote.legs().getFirst(),onward));
            }else{
                invoke(CityLifeService.class,"travel",new Class<?>[]{net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class},
                        j.level.getServer(),j.state,j.worker,j.source.id());
                Trip actual=transport.trip(j.worker.trip());
                h.assertTrue(actual!=null&&actual.routes().size()==1&&transport.route(actual.currentRoute()).mode()==Mode.TAXI&&actual.paid()>0,
                        "The original itinerary owner uses the existing funded engineer wallet and chooses its ordinary paid native road service");booked.add(actual);
            }
            totalFare=booked.stream().mapToLong(Trip::paid).sum();
            Route firstRoute=transport.route(booked.getFirst().currentRoute());
            h.assertTrue(TransportService.roadPath(j.level,firstRoute)!=null,
                    "Every materialized checkpoint retains the original native road finder and readiness owner");
            // An authored parked checkpoint in the existing native arrival
            // approach, not a body placed on the entrance/door itself.
            double along=reverse.distance()-5;
            var endpoint=reverse.sample(along,2);var before=reverse.sample(Math.max(0,along-4),2);
            float yaw=(float)Math.toDegrees(Math.atan2(-(endpoint.x()-before.x()),endpoint.z()-before.z()));
            UUID id=UUID.randomUUID(),entity=UUID.randomUUID();
            registration=new Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,1)),kind==Case.SHARED_CANCEL?"huntersgates:city_bus":"huntersgates:city_taxi",
                    j.civic.id(),VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),0,100,"");transport.registerVehicle(registration);
            Vec3 parked=new Vec3(endpoint.x(),endpoint.y(),endpoint.z());
            h.assertTrue(AutomobilityAdapter.clearRoad(j.level,j.road,parked,3,3),
                    "The declared checkpoint has original loaded pavement and native clearance before any fixture vehicle or hitbox is created");
            auto=AutomobilityAdapter.create(j.level,entity,registration.model(),parked,yaw,true);
            auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);auto.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,booked.getFirst().id());
            auto.getPersistentData().putLong("huntersgates_generation",1);auto.getPersistentData().putDouble("huntersgates_progress",along);
            var actualEnd=reverse.sample(reverse.distance(),0);
            h.assertTrue(reverse.distance()-along<=AutomobilityAdapter.parkingApproach(auto)
                            &&auto.position().distanceToSqr(new Vec3(actualEnd.x(),actualEnd.y(),actualEnd.z()))
                                <Math.pow(AutomobilityAdapter.parkingApproach(auto)+2,2)
                            &&auto.getBbWidth()<=3&&auto.getBbHeight()<=3,
                    "The declared stopped native checkpoint fits that clearance and satisfies the unchanged actual arrival approach");
            capture("before_original_checkpoint_materialization");
            for(Trip ticket:booked)h.assertTrue(transport.materialize(ticket.id(),id,TransportService.clock(j.level.getServer())),
                    "Original finite paid tickets materialize before the native endpoint checkpoint is published");
            transport.captureVehicle(id,AutomobilityAdapter.capture(auto).toString(),0,100,VehicleStatus.TRAVELLING);
            j.state.density(kind==Case.SHARED_CANCEL?2:1);
            h.assertTrue(j.level.addFreshEntity(auto)&&j.level.getEntity(entity)==auto,
                    "One declared original native automobile endpoint is admitted by its exact saved registration and road owner");
            body=publish(j.worker);j.body=body;
            if(companion!=null)second=publish(companion);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,EntityMountEvent.class,mount);listening=true;
            for(Trip ticket:booked)h.assertTrue(board(ticket.id()),"The original RoadTraffic owner actually boards each existing body and paid seat");
            if(second!=null)h.assertTrue(CityLifeService.prepareRoadArrival(j.level,transport,transport.trip(booked.get(1).id()),auto,body)==null,
                    "Another real materialized passenger on the same native bus cannot authorize this original civilian's handoff");
            previous=body.position();pool=money("total");settledBaseline=money("settledCountryZero");
            cityGold=j.state.totalGold();inflow=j.state.externalInflow();outflow=j.state.externalOutflow();
            workerGold=j.worker.gold();wages=j.company.totalWages();sales=j.company.totalSales();companyValue=providerValue();
            capture("checkpoint_published");
        }

        ObservedVillager publish(CityLifeState.Civilian person){
            var result=new ObservedVillager(j.level);bodies.add(result);result.setUUID(person.id());result.setPersistenceRequired();
            result.setPos(auto.position());result.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            result.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,person.trip());
            result.observer=sample->{if(!closed&&dismounts.size()<32)dismounts.add(sample);};
            h.assertTrue(!result.isNoAi()&&!result.isNoGravity()&&j.level.addFreshEntity(result)&&j.level.getEntity(person.id())==result,
                    "Initial publication preserves one original civilian UUID with ordinary native AI and gravity");return result;
        }
        void bookDirect(CityLifeState.Civilian person,List<Route> routes)throws Exception{
            long fare=routes.stream().mapToLong(Route::fare).sum(),now=TransportService.clock(j.level.getServer());
            var actor=new Actor(ActorKind.CIVILIAN,person.id());
            h.assertTrue(transport.canBook(actor,routes,now)&&CityLifeService.spendCivilian(j.level.getServer(),person.id(),fare),
                    "The declared seat uses actual original finite civilian funds and the original booking admission");
            Trip ticket=transport.book(UUID.randomUUID(),actor,Purpose.COMMUTE,routes,now,"");booked.add(ticket);
            field(person,"trip",ticket.id());field(person,"destination",ticket.destination());
        }
        boolean board(UUID ticket)throws Exception{return (boolean)invoke(RoadTrafficServer.class,"materializeCivilian",
                new Class<?>[]{ServerLevel.class,Trip.class,AutomobileEntity.class},j.level,transport.trip(ticket),auto);}
        void arriveNow()throws Exception{invoke(RoadTrafficServer.class,"arrive",new Class<?>[]{ServerLevel.class,TransportState.class,AutomobileEntity.class,Trip.class,long.class},
                j.level,transport,auto,transport.trip(booked.getFirst().id()),TransportService.clock(j.level.getServer()));}

        void mountEvent(EntityMountEvent event){
            if(closed||event.getLevel()!=j.level||event.getEntityBeingMounted()!=auto||!bodies.contains(event.getEntityMounting()))return;
            if(events.size()<64)events.add(Map.of("tick",j.level.getGameTime(),"person",event.getEntityMounting().getUUID(),
                    "mounting",event.isMounting(),"cancelled_before_observer",event.isCanceled(),"trip",String.valueOf(j.worker.trip())));
            if(kind==Case.SHARED_CANCEL){
                if(event.isDismounting()&&event.getEntityMounting()==second&&!allowRetry){
                    event.setCanceled(true);cancelled++;
                    if(nestedCalls==0){
                        nestedCalls++;var before=booked.stream().map(t->transport.trip(t.id())).toList();
                        long gold=j.state.totalGold();var cargo=job.repairCargo();Vec3 at=body.position();
                        try{arriveNow();nestedUnchanged=cancelled==1&&before.equals(booked.stream().map(t->transport.trip(t.id())).toList())
                                &&j.state.totalGold()==gold&&Objects.equals(cargo,job.repairCargo())&&body.position().equals(at)&&second.getVehicle()==auto;}
                        catch(Exception failure){nestedFailure=failure.toString();}
                    }
                }
                if(event.isMounting()&&event.getEntityMounting()==body&&cancelled>0)firstReboards++;
            }else if(kind==Case.REENTRANT&&event.isDismounting()&&!ownerChanged){
                ownerChanged=transport.dematerialize(booked.getFirst().id(),registration.id(),TransportService.clock(j.level.getServer()));
            }
        }

        void step()throws Exception{
            if(closed)return;
            if(!initialized){
                startCheckpoint();
                if(kind==Case.REENTRANT){reentrant();finish();return;}
                if(kind==Case.BINDINGS){bindings();finish();return;}
                if(kind==Case.TRANSFER){transfer();finish();return;}
                return;
            }
            capture("ordinary_tick");
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoGravity(),
                    "Every observed handoff/return tick retains the same actual native engineer and original gravity");
            h.assertTrue(job.cursor()==1&&job.restored()==0&&j.company.totalSales()==sales,
                    "Returning the declared empty container creates no material sale, reconstruction credit or labor fee");
            h.assertTrue(money("total")==pool&&j.state.totalGold()==cityGold+money("settledCountryZero")-settledBaseline
                            &&j.state.externalInflow()==inflow+money("settledCountryZero")-settledBaseline&&j.state.externalOutflow()==outflow,
                    "Actual city, native wallets and original transport escrow/revenue remain conserved across paid arrival and empty return");
            h.assertTrue(providerValue()==companyValue&&j.worker.gold()==workerGold+j.company.totalWages()-wages,
                    "Only an ordinary existing employer wage may move worker/company funds after the already-funded checkpoint");
            int held=job.repairCargo()==null?0:1;
            h.assertTrue(count(j.sourceStock)+count(j.destinationStock)+held==1
                            &&(job.repairCargo()==null||originalCargo.equals(job.repairCargo())),
                    "Exactly one finite plain bucket remains in original native storage or unchanged original carrier custody");
            Trip current=transport.trip(booked.getFirst().id());
            if(kind==Case.SHARED_CANCEL&&cancelled>0&&!allowRetry){
                h.assertTrue(booked.stream().allMatch(t->{var now=transport.trip(t.id());return now.materialized()&&!now.terminal()
                                    &&now.refundable()==t.refundable()&&registration.id().equals(now.vehicle());})
                                &&!body.isPassenger()&&second.getVehicle()==auto&&!auto.isRemoved()&&j.level.getEntity(auto.getUUID())==auto
                                &&j.worker.trip().equals(booked.getFirst().id())&&j.worker.location().equals(j.civic.id())&&originalCargo.equals(job.repairCargo()),
                        "Canceling the second actual shared dismount holds every original fare, registration, same body and cargo before settlement");
                h.assertTrue(dismounts.stream().anyMatch(d->d.person().equals(body.getUUID())&&!d.stillMounted())
                                &&dismounts.stream().anyMatch(d->d.person().equals(second.getUUID())&&d.stillMounted()),
                        "The hold positively observes both the first native exit and the second canceled native dismount");
                h.assertTrue(nestedCalls==1&&nestedFailure.isEmpty()&&nestedUnchanged&&cancelled==1,
                        "The actual native dismount callback cannot reenter arrival, repeat another dismount or settle original fares/cargo: "+nestedFailure);
                heldTick=j.level.getGameTime();allowRetry=true;capture("cancel_hold_verified");return;
            }
            if(current.status()!=Status.ARRIVED){
                h.assertTrue(current.materialized()&&!current.terminal()&&current.refundable()==booked.getFirst().refundable(),
                        "Unfinished native arrival preserves its original materialized fare authority");return;
            }
            if(arrived<0){
                var actual=dismounts.stream().filter(d->d.person().equals(body.getUUID())&&!d.stillMounted()).reduce((a,b)->b).orElseThrow();
                h.assertTrue(actual.beforeTicket()!=null&&actual.beforeTicket().id().equals(current.id())&&actual.beforeTicket().materialized()
                                &&registration.id().equals(actual.beforeTicket().vehicle())&&actual.vehicle().equals(auto.getUUID())
                                &&current.completedCycle()>=actual.beforeTicket().lastCycle(),
                        "The exact actual native stopRiding witness joins the old physical seat and newly completed original receipt");
                h.assertTrue(!body.isPassenger()&&!body.isNoAi()&&j.worker.trip()==null&&j.worker.destination().isEmpty()
                                &&j.worker.location().equals(j.source.id())&&!body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG),
                        "The arrival owner releases the same native body and exact marker at its genuine native exit, with ordinary walking AI");
                h.assertTrue(booked.stream().allMatch(t->{var now=transport.trip(t.id());return now.status()==Status.ARRIVED&&now.refundable()==0;})
                                &&(second==null||j.level.getEntity(second.getUUID())==second&&!second.isRemoved()&&!second.isPassenger()&&!second.isNoAi()),
                        "All final shared receipts settle once and every original city passenger survives its own native exit");
                if(kind==Case.SHARED_CANCEL)h.assertTrue(heldTick>=0&&firstReboards>0,
                        "The original native boarding owner really reboards the earlier exited body before the ordinary shared retry succeeds");
                arrived=j.level.getGameTime();previous=actual.after();capture("same_body_native_arrival");
            }
            double movement=body.position().distanceTo(previous);largestOrdinaryStep=Math.max(largestOrdinaryStep,movement);walked+=movement;
            h.assertTrue(movement<=1.5&&!body.isPassenger()&&!body.isNoAi(),
                    "After the separately recorded original native dismount, every observed ordinary walking step stays within the unchanged 1.5-block bound: "+movement);
            previous=body.position();
            if(job.bucketReturn()||job.repairCargo()!=null)return;
            deposit=j.level.getGameTime();
            h.assertTrue(deposit>arrived&&walked>.25&&count(j.sourceStock)==1&&count(j.destinationStock)==0&&job.repairWorker()==null,
                    "The same released engineer actually walks to original supplier attendance and deposits the sole real bucket before its original return receipt releases");
            h.assertTrue(body.onGround()&&j.source.usableBounds().contains(body.position())&&j.level.getEntity(j.worker.id())==body,
                    "Final native supplier attendance uses the original living grounded body, not a republished identity or inferred arrival");
            finish();
        }

        void reentrant()throws Exception{
            Trip before=transport.trip(booked.getFirst().id());long gold=j.state.totalGold();Vec3 at=body.position();
            arriveNow();capture("reentrant_owner_change");
            Trip after=transport.trip(before.id());
            h.assertTrue(ownerChanged&&after!=null&&!after.materialized()&&!after.terminal()&&after.refundable()==before.refundable()
                            &&after.paid()==before.paid()&&j.state.totalGold()==gold,
                    "An actual native dismount callback changes the original transport owner without allowing stale fare settlement");
            h.assertTrue(!auto.isRemoved()&&j.level.getEntity(auto.getUUID())==auto&&j.level.getEntity(body.getUUID())==body&&!body.isRemoved()
                            &&body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)&&j.worker.trip().equals(before.id())
                            &&j.worker.location().equals(j.civic.id())&&originalCargo.equals(job.repairCargo()),
                    "The rejected stale handoff never tears down the original native bodies, clears cargo or fabricates the destination");
            h.assertTrue(dismounts.size()==1&&!dismounts.getFirst().stillMounted()&&dismounts.getFirst().before().equals(at),
                    "The negative control entered an actual native dismount before its reentrant owner change was rejected");
        }
        void bindings()throws Exception{
            Trip before=transport.trip(booked.getFirst().id());
            h.assertTrue(CityLifeService.prepareRoadArrival(j.level,transport,before,auto,body)!=null,
                    "The negative boundary begins with a positively admitted exact current native seat");
            var other=new Villager(EntityType.VILLAGER,j.level);
            UUID otherId=UUID.randomUUID(),otherEntity=UUID.randomUUID();
            transport.registerVehicle(new Vehicle(otherId,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi",j.source.id(),
                    VehicleStatus.STORED,otherEntity,null,null,-1,0,true,Set.of(),0,100,""));
            var otherAuto=AutomobilityAdapter.create(j.level,otherEntity,"huntersgates:city_taxi",auto.position().add(0,0,-6),auto.getYRot(),true);
            otherVehicles.add(otherAuto);otherAuto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,otherId);
            transport.captureVehicle(otherId,AutomobilityAdapter.capture(otherAuto).toString(),0,100,VehicleStatus.PARKED);
            h.assertTrue(j.level.addFreshEntity(otherAuto)&&j.level.getEntity(otherEntity)==otherAuto,
                    "The wrong-vehicle negative uses another real registered and published native automobile");
            h.assertTrue(CityLifeService.prepareRoadArrival(j.level,transport,before,auto,other)==null
                            &&CityLifeService.prepareRoadArrival(j.level,transport,before,otherAuto,body)==null,
                    "Wrong native actor and vehicle objects cannot borrow the real materialized seat");
            UUID marker=body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG);
            body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,UUID.randomUUID());
            h.assertTrue(CityLifeService.prepareRoadArrival(j.level,transport,before,auto,body)==null,
                    "A wrong native passenger marker cannot acquire final arrival authority");body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,marker);
            h.assertTrue(transport.arrivePhysical(before.id(),registration.id(),TransportService.clock(j.level.getServer())),
                    "This separate negative explicitly authors only the original terminal ledger receipt, without calling native arrival");
            h.assertTrue(CityLifeService.prepareRoadArrival(j.level,transport,transport.trip(before.id()),auto,body)==null
                            &&body.getVehicle()==auto&&j.worker.trip().equals(before.id())&&j.worker.location().equals(j.civic.id())
                            &&originalCargo.equals(job.repairCargo()),
                    "A terminal receipt alone cannot release, relocate, replace or settle the city body and cargo");
            capture("binding_negatives");
        }
        void transfer()throws Exception{
            Trip before=transport.trip(booked.getFirst().id());
            h.assertTrue(before.leg()==0&&before.routes().size()==2&&CityLifeService.prepareRoadArrival(j.level,transport,before,auto,body)==null,
                    "An original materialized intermediate leg cannot acquire final same-body handoff authority");
            body.getPersistentData().putUUID(CityLifeService.ROAD_WORK_BODY,job.id());
            try{
                h.assertTrue(CityLifeService.prepareRoadTransfer(j.level,transport,before,auto,body)==null
                                &&before.equals(transport.trip(before.id()))&&originalCargo.equals(job.repairCargo())&&body.getVehicle()==auto,
                        "A forged road-body marker on an unrelated actual repair grants no municipal transfer authority or custody change");
            }finally{body.getPersistentData().remove(CityLifeService.ROAD_WORK_BODY);}
            arriveNow();Trip after=transport.trip(before.id());
            h.assertTrue(after.status()==Status.TRANSFER&&after.leg()==1&&!after.materialized()&&body.isRemoved()
                            &&j.worker.trip().equals(before.id())&&j.worker.location().equals(j.civic.id())&&originalCargo.equals(job.repairCargo()),
                    "The original intermediate transfer retirement and exact logical cargo remain unchanged by final-arrival handling");
            capture("original_transfer_retained");
        }

        long money(String name)throws Exception{var boundary=invokeInstance(j,"moneyBoundary");return (long)invokeInstance(boundary,name);}
        long providerValue(){return j.company.cash()+j.company.totalWages()+j.company.stock().entrySet().stream()
                .mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        void capture(String stage){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",j.level.getGameTime());
            row.put("body",body==null?null:List.of(body.getX(),body.getY(),body.getZ()));row.put("registered_same_body",body!=null&&j.level.getEntity(body.getUUID())==body);
            row.put("body_removed",body!=null&&body.isRemoved());row.put("body_passenger",body!=null&&body.isPassenger());row.put("body_no_ai",body!=null&&body.isNoAi());
            row.put("tickets",booked.stream().map(t->transport.trip(t.id())).toList());row.put("person_trip",j.worker.trip());row.put("person_location",j.worker.location());
            row.put("transport_clock",TransportService.clock(j.level.getServer()));
            row.put("actual_person_ticket",j.worker.trip()==null?null:transport.trip(j.worker.trip()));
            row.put("worker_routine",j.worker.routine());row.put("actual_worker_view_present",j.level.getEntity(j.worker.id())!=null);
            row.put("city_inflow",j.state.externalInflow());row.put("city_outflow",j.state.externalOutflow());
            var checkpointVehicle=registration==null?null:transport.vehicle(registration.id());
            row.put("checkpoint_vehicle",checkpointVehicle==null?Map.of():Map.of("id",checkpointVehicle.id(),"entity",checkpointVehicle.entityId(),
                    "status",checkpointVehicle.status(),"trip",checkpointVehicle.trip()==null?"":checkpointVehicle.trip(),"model",checkpointVehicle.model()));
            row.put("person_destination",j.worker.destination());row.put("worker_gold",j.worker.gold());row.put("city_gold",j.state.totalGold());
            row.put("cargo",job==null?null:job.repairCargo());row.put("return_pending",job!=null&&job.bucketReturn());row.put("source_buckets",count(j.sourceStock));
            row.put("cancelled",cancelled);row.put("reboards",firstReboards);row.put("nested_calls",nestedCalls);row.put("nested_unchanged",nestedUnchanged);row.put("nested_failure",nestedFailure);
            row.put("walked",walked);row.put("largest_ordinary_step",largestOrdinaryStep);
            if(first.size()<64)first.add(row);tail.addLast(row);while(tail.size()>64)tail.removeFirst();
        }
        String diagnostic(){return "case="+kind+",started="+started+",arrived="+arrived+",deposit="+deposit+",cancelled="+cancelled+",reboards="+firstReboards
                +",body="+(body==null?"absent":body.position()+"/vehicle="+body.getVehicle()+"/removed="+body.isRemoved())+",cargo="+(job==null?null:job.repairCargo());}
        void finish(){passed=true;close();h.succeed();}
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException failed=null;
            try{
                capture(passed?"passed_before_cleanup":"failed_before_cleanup");var out=new LinkedHashMap<String,Object>();
                out.put("passed",passed);out.put("case",kind);out.put("scope","Declared finite endpoint/checkpoint; actual native dismount and same-body continuation. No prior driving, refill, generation, production or restart claim.");
                out.put("started",started);out.put("arrival_tick",arrived);out.put("deposit_tick",deposit);out.put("walked",walked);out.put("largest_ordinary_step",largestOrdinaryStep);
                out.put("original_native_dismounts",dismounts);out.put("actual_mount_events",events);out.put("first_observations",first);out.put("tail",tail);
                out.put("original_paid_fare",totalFare);out.put("diagnostic",diagnostic());
                var directory=Path.of("native-arrival-evidence");Files.createDirectories(directory);
                Files.writeString(directory.resolve(kind.name().toLowerCase(Locale.ROOT)+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(out));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Native arrival evidence failed",failure);if(passed)failed=new IllegalStateException("Successful native arrival requires its receipt",failure);}
            finally{
                if(listening)NeoForge.EVENT_BUS.unregister(mount);
                try{for(var entity:bodies){entity.observer=null;entity.stopRiding();entity.discard();}}
                finally{try{if(auto!=null&&!auto.isRemoved())auto.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);
                    for(var other:otherVehicles)if(!other.isRemoved())other.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);}finally{j.close();}}
            }
            if(failed!=null)throw failed;
        }
    }
    private static int count(BarrelBlockEntity stock){if(stock==null)return 0;int n=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.BUCKET))n+=stock.getItem(i).getCount();return n;}
    private static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    private static Object invoke(Class<?> type,String name,Class<?>[] signature,Object...args)throws Exception{var m=type.getDeclaredMethod(name,signature);m.setAccessible(true);return m.invoke(null,args);}
    private static Object invokeInstance(Object target,String name)throws Exception{Method m=target.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(target);}
}
