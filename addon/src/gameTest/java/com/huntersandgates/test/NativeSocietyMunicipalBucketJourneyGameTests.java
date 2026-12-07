package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Continues the unchanged original outbound street fixture through actual
 * empty-container return. One initial full bucket is a declared finite input.
 * No later movement, arrival, booking, inventory or owner state is authored.
 * This is not natural district, source collection, rainfall or JVM evidence. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalBucketJourneyGameTests {
    private NativeSocietyMunicipalBucketJourneyGameTests(){}

    @GameTest(template="empty",batch="huntersgates_municipal_bucket_return_journey",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP
                    +NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS
                    +NativeSocietyMunicipalJourneyGameTests.JOURNEY_TICKS+2)
    public static void originalEngineerWalksItsEmptyBucketBackAfterRealRefillAndReopening(GameTestHelper helper)throws Exception{
        new ReturnJourney(helper).start();
    }

    private static final class ReturnJourney implements AutoCloseable{
        final GameTestHelper h;
        final NativeSocietyMunicipalJourneyGameTests.Journey original;
        final RoadVehicleRoute.Path reverse;
        long returnStarted=-1,pickedUp=-1,booked=-1,arrived=-1,deposited=-1;
        long treasury,stockValue,providerValue,sales,wages,workerGold,settledAtStart;
        double walkedAtStart;
        int roadSamples;
        UUID tripId;
        String lastStage="original_outbound";
        boolean closed;

        ReturnJourney(GameTestHelper helper)throws Exception{
            h=helper;original=new NativeSocietyMunicipalJourneyGameTests.Journey(helper,false,true);
            try{
                reverse=new RoadVehicleRoute(original.road).route(point(original.civic),point(original.source)).orElseThrow();
                h.assertTrue(reverse.distance()>32&&reverse.distance()<=192
                        &&RoadConstructionServer.isReady(original.level,reverse.points()),
                        "The same original built road admits a real reverse WALK corridor without another fixture surface or chunk ticket");
            }catch(Exception|Error failure){original.close();throw failure;}
        }

        void start(){
            NativeFixtureReadiness.run(h,"municipal_empty_bucket_walking_return",
                    ()->NativeFixtureReadiness.ready(original.level,original.chunks,original.source.groundY()+1)
                            &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(original.level.getServer())
                            &&original.society.data.isWorldAgeInitialized(),
                    NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS
                            +NativeSocietyMunicipalJourneyGameTests.JOURNEY_TICKS+1,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    this::close,this::diagnostics);
        }

        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(!original.outboundPassed){
                // The existing fixture executes every original assertion and
                // the actual native retail purchase. Only its final cleanup
                // is deferred by the fresh-only constructor flag.
                call(original,"step");
                if(original.outboundPassed)beginReturn();
                return;
            }
            var j=original;long now=j.level.getGameTime();
            h.assertTrue(now-j.started<NativeSocietyMunicipalJourneyGameTests.JOURNEY_TICKS,
                    "Outbound work and empty return share the original cumulative 2,400-tick movement allowance: "+diagnostics());
            h.assertTrue(j.level.getEntity(j.worker.id())==j.body&&j.body.isAlive()&&!j.body.isRemoved()
                    &&!j.body.isPassenger()&&!j.body.isNoAi()&&!j.body.isNoGravity(),
                    "The same published engineer performs the return with normal native movement and gravity");
            double movement=j.body.position().distanceTo(j.previousPosition);
            j.largestStep=Math.max(j.largestStep,movement);j.walked+=movement;
            h.assertTrue(movement<=1.5,"Every native return tick rejects a relocated or synthetic-arrival body: "+movement);
            var money=money();long settled=money.settled()-j.originalTransportSettlement;
            h.assertTrue(money.total()==j.originalAccountGold&&j.state.totalGold()==j.originalGold+settled+4
                    &&j.state.externalInflow()==j.originalExternalInflow+settled+4
                    &&j.state.externalOutflow()==j.originalExternalOutflow,
                    "The complete original city/native-wallet/transport boundary stays conserved after the already-verified four-gold retail reopening");
            h.assertTrue(j.state.publicBalance(0)==treasury+stockValue()-stockValue+money.settled()-settledAtStart
                    &&providerValue()==providerValue&&j.company.totalSales()==sales&&j.company.totalWages()==wages
                    &&j.worker.gold()==workerGold&&PlayerGuildFunds.balance(j.customer.player)==j.customerWallet-4,
                    "Empty return has no material sale, work fee, wage or wallet debit; only original stock funding and independently observed native fares may move their existing accounts");
            h.assertTrue(j.level.getBlockEntity(MunicipalRepairSupply.locker(j.source))==j.sourceStock
                    &&j.level.getBlockEntity(MunicipalRepairSupply.locker(j.civic))==j.destinationStock
                    &&j.sourceStock.getItem(4).is(Items.GOLD_INGOT)&&j.sourceStock.getItem(4).getCount()==5,
                    "Original native inventory owners and unrelated finite source stock remain intact");
            var cargo=j.job.repairCargo();
            h.assertTrue(j.job.complete()&&j.job.restored()==1&&j.job.cursor()==1
                    &&MunicipalWaterFixtures.waterLevel(j.level.getBlockState(j.tank))==3
                    &&count(j.sourceStock,Items.WATER_BUCKET)==0&&count(j.destinationStock,Items.WATER_BUCKET)==0
                    &&count(j.sourceStock,Items.BUCKET)+count(j.destinationStock,Items.BUCKET)+(cargo==null?0:1)==1,
                    "Every tick preserves exactly the actual empty container and the already-paid full cistern without replaying work");

            if(cargo!=null){
                h.assertTrue(j.job.bucketReturn()&&cargo.item().equals("minecraft:bucket")&&cargo.cursor()==0
                        &&cargo.carrier().equals(j.worker.id())&&cargo.supplier().equals(j.source.id())
                        &&count(j.sourceStock,Items.BUCKET)==0&&count(j.destinationStock,Items.BUCKET)==0,
                        "The original one-item courier holds precisely the actual bucket removed from the original civic locker");
                if(pickedUp<0){
                    pickedUp=now;
                    h.assertTrue(j.worker.trip()==null&&j.worker.destination().isEmpty()&&j.worker.location().equals(j.civic.id())
                            &&nearObserved(MunicipalRepairSupply.locker(j.civic),36),
                            "Empty pickup occurs at the actual worksite locker before an original return ticket is booked");
                    var decoded=CityLifeCodec.decode(CityLifeCodec.encode(j.state));
                    var saved=decoded.repairs().stream().filter(v->v.id().equals(j.job.id())).findFirst().orElseThrow();
                    h.assertTrue(saved.complete()&&saved.bucketReturn()&&saved.restored()==1
                            &&Objects.equals(saved.repairCargo(),cargo)&&Objects.equals(saved.repairWorker(),j.job.repairWorker())
                            &&decoded.totalGold()==j.state.totalGold(),
                            "The actually observed returning cargo satisfies the original saved owner codec without replacing any live owner or native body");
                }
            }
            if(j.worker.trip()!=null&&tripId==null){
                h.assertTrue(pickedUp>=0&&cargo!=null&&!j.worker.trip().equals(j.tripId),
                        "The scheduler books a distinct real return only after physical empty-bucket pickup");
                tripId=j.worker.trip();booked=now;
            }
            Trip ticket=tripId==null?null:TransportService.trip(j.level.getServer(),tripId);
            if(tripId!=null){
                h.assertTrue(ticket!=null&&ticket.actor().kind()==ActorKind.CIVILIAN&&ticket.actor().id().equals(j.worker.id())
                        &&ticket.origin().equals(j.civic.id())&&ticket.destination().equals(j.source.id())
                        &&ticket.routes().size()==1&&ticket.paid()==0&&ticket.refundable()==0,
                        "The native return ticket retains the original engineer, reverse endpoints and exact zero WALK fare");
                var route=TransportService.state(j.level.getServer()).route(ticket.currentRoute());
                h.assertTrue(route!=null&&route.mode()==Mode.WALK&&route.status()==ServiceStatus.READY
                        &&route.verification().equals(reverse.fingerprint())&&TransportService.roadPath(j.level,route)!=null,
                        "The original return service uses the same physically admitted road in its actual reverse direction");
                if(!ticket.terminal()){
                    h.assertTrue(tripId.equals(j.worker.trip())&&j.worker.location().equals(j.civic.id())
                            &&j.worker.destination().equals(j.source.id())&&cargo!=null
                            &&!CityLifeService.mayAdvanceOffscreen(j.level.getServer(),tripId),
                            "Observed native return travel cannot complete offscreen or deliver while its real ticket is pending");
                    if(j.road.surface(j.body.getBlockX(),j.body.getBlockZ()).isPresent())roadSamples++;
                }else if(arrived<0){
                    arrived=now;
                    h.assertTrue(ticket.status()==Status.ARRIVED&&now>booked
                            &&nearObservedEntrance(j.source.entrance(),16)&&j.walked-walkedAtStart>32&&roadSamples>10,
                            "Logical return arrival follows observed continuous walking into the original workshop entrance");
                }
            }
            String stage=cargo!=null?(tripId==null?"return_picked_up":arrived<0?"return_walking":"return_arrived")
                    :j.job.bucketReturn()?"approaching_empty_bucket":"return_deposited";
            if(!stage.equals(lastStage)||(now-j.started)%20==0)capture(stage);
            if(j.job.bucketReturn()||cargo!=null){j.previousPosition=j.body.position();return;}
            deposited=now;
            h.assertTrue(pickedUp>=0&&booked>=0&&arrived>=0&&now>arrived&&j.job.repairWorker()==null
                    &&j.worker.trip()==null&&j.worker.destination().isEmpty()&&j.worker.location().equals(j.source.id())
                    &&count(j.sourceStock,Items.BUCKET)==1&&count(j.destinationStock,Items.BUCKET)==0
                    &&nearObserved(MunicipalRepairSupply.locker(j.source),36)
                    &&MunicipalWaterService.reading(j.level.getServer(),j.shop.id()).available(),
                    "Actual attended source deposit returns the sole bucket and clears its original custody/receipt after real arrival, with the repaired retail utility still open");
            var decoded=CityLifeCodec.decode(CityLifeCodec.encode(j.state));
            var saved=decoded.repairs().stream().filter(v->v.id().equals(j.job.id())).findFirst().orElseThrow();
            h.assertTrue(!saved.bucketReturn()&&saved.repairCargo()==null&&saved.repairWorker()==null
                    &&saved.complete()&&saved.restored()==1&&decoded.totalGold()==j.state.totalGold(),
                    "The final original save has one paid refill and no phantom return assignment or held duplicate");
            j.previousPosition=j.body.position();
            j.passed=true;capture("empty_bucket_returned");close();h.succeed();
        }

        private void beginReturn()throws ReflectiveOperationException{
            var j=original;
            h.assertTrue(j.outboundPassed&&!j.passed&&!j.closed&&j.job.bucketReturn()&&j.job.repairCargo()==null
                    &&j.job.repairWorker()==null&&count(j.destinationStock,Items.BUCKET)==1&&count(j.sourceStock,Items.BUCKET)==0,
                    "All original outbound/refill/retail assertions finish before this observer continues the same actual empty-container receipt");
            var quote=TransportService.quote(j.level.getServer(),j.civic.id(),j.source.id(),j.worker.gold(),Set.of(Mode.WALK));
            h.assertTrue(quote.available()&&quote.fare()==0&&quote.legs().size()==1
                    &&quote.legs().getFirst().mode()==Mode.WALK&&quote.legs().getFirst().status()==ServiceStatus.READY
                    &&quote.legs().getFirst().verification().equals(reverse.fingerprint()),
                    "The original service can quote the actual reverse corridor without the observer creating or selecting a ticket");
            returnStarted=j.level.getGameTime();treasury=j.state.publicBalance(0);stockValue=stockValue();
            providerValue=providerValue();sales=j.company.totalSales();wages=j.company.totalWages();workerGold=j.worker.gold();
            settledAtStart=money().settled();walkedAtStart=j.walked;capture("return_pending_after_original_retail");
        }

        private boolean nearObserved(BlockPos point,double squared){
            return Math.min(original.body.position().distanceToSqr(Vec3.atCenterOf(point)),
                    original.previousPosition.distanceToSqr(Vec3.atCenterOf(point)))<=squared;
        }
        private boolean nearObservedEntrance(BlockPos point,double squared){
            return Math.min(original.body.position().distanceToSqr(Vec3.atBottomCenterOf(point)),
                    original.previousPosition.distanceToSqr(Vec3.atBottomCenterOf(point)))<=squared;
        }
        private long stockValue(){return original.state.businesses().stream().mapToLong(ReturnJourney::stockValue).sum();}
        private long providerValue(){return original.company.cash()+original.company.totalWages()+stockValue(original.company);}
        private static long stockValue(CityLifeState.Business business){
            return business.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();
        }
        private record Money(long total,long settled){}
        private Money money()throws ReflectiveOperationException{
            Object boundary=call(original,"moneyBoundary");
            var field=original.getClass().getDeclaredField("observedMoney");field.setAccessible(true);field.set(original,boundary);
            return new Money((long)call(boundary,"total"),(long)call(boundary,"settledCountryZero"));
        }
        private void capture(String stage)throws ReflectiveOperationException{
            lastStage=stage;call(original,"capture",new Class<?>[]{String.class},stage);
            var row=original.trace.getLast();
            row.put("return_pending",original.job!=null&&original.job.bucketReturn());
            row.put("source_empty_buckets",count(original.sourceStock,Items.BUCKET));
            row.put("return_started",returnStarted);row.put("return_pickup",pickedUp);row.put("return_booked",booked);
            row.put("return_arrived",arrived);row.put("return_deposited",deposited);
            row.put("return_trip",tripId==null?"":tripId.toString());
            var trip=tripId==null?null:TransportService.trip(original.level.getServer(),tripId);
            row.put("return_ticket",trip==null?Map.of():trip);row.put("return_route_fingerprint",reverse.fingerprint());
            row.put("return_route_points",reverse.points().stream().map(p->List.of(p.x(),p.z())).toList());
            row.put("return_road_samples",roadSamples);row.put("return_walked",original.walked-walkedAtStart);
            row.put("return_account_baseline",Map.of("treasury",treasury,"stock_value",stockValue,"provider_value",providerValue,
                    "sales",sales,"wages",wages,"worker_gold",workerGold,"settled_fares",settledAtStart));
        }
        private String diagnostics(){
            String originalDiagnostic;
            try{originalDiagnostic=(String)call(original,"diagnostics");}
            catch(ReflectiveOperationException failure){originalDiagnostic="Original diagnostic unavailable: "+failure;}
            return originalDiagnostic+"/return_stage="+lastStage+"/return_pickup="+pickedUp+"/return_booked="+booked
                    +"/return_arrived="+arrived+"/return_deposited="+deposited+"/return_trip="+tripId;
        }
        @Override public void close(){
            if(closed)return;closed=true;
            // The original fixture owns all cleanup, including only its own
            // original force-load tickets. It writes a distinct receipt name.
            original.close();
        }
    }
    private static Point point(InfrastructurePlan.Facility facility){return new Point(facility.entrance().getX(),facility.entrance().getZ());}
    private static int count(BarrelBlockEntity barrel,Item item){
        if(barrel==null)return 0;int count=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))count+=barrel.getItem(i).getCount();return count;
    }
    private static Object call(Object owner,String name)throws ReflectiveOperationException{return call(owner,name,new Class<?>[0]);}
    private static Object call(Object owner,String name,Class<?>[] signature,Object...args)throws ReflectiveOperationException{
        Method method=owner.getClass().getDeclaredMethod(name,signature);method.setAccessible(true);
        try{return method.invoke(owner,args);}
        catch(InvocationTargetException failure){
            if(failure.getCause() instanceof RuntimeException runtime)throw runtime;
            if(failure.getCause() instanceof Error error)throw error;
            throw failure;
        }
    }
}
