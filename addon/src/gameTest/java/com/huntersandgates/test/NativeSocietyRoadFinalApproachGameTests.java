package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite paid approach checkpoints on the original authored road. Initial
 * stopped vehicle, paid ticket and one return bucket are declared inputs;
 * subsequent motion, native seating/exit and deposit use the original owners.
 * No outbound journey, refill, generation or restart is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRoadFinalApproachGameTests {
    private NativeSocietyRoadFinalApproachGameTests(){}
    private static final int STEP_TICKS=600,BLOCKED_TICKS=30;
    private static final int STALL_STEP_TICKS=1_400,STALL_BLOCKED_TICKS=1_050;

    @GameTest(template="empty",batch="huntersgates_native_paid_final_approach",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STEP_TICKS+1)
    public static void originalPaidTaxiApproachesBeyondBrakingMarginBeforeNativeArrival(GameTestHelper h)throws Exception{run(h,false);}
    @GameTest(template="empty",batch="huntersgates_native_paid_final_approach_blocked",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STEP_TICKS+1)
    public static void blockedPaidTaxiApproachRetainsOriginalFareAndBucketThenResumes(GameTestHelper h)throws Exception{run(h,true);}
    @GameTest(template="empty",batch="huntersgates_native_paid_final_approach_stalled",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STALL_STEP_TICKS+1)
    public static void visibleStalledPaidTaxiRetainsItsOriginalPassengerFareAndBucketThenResumes(GameTestHelper h)throws Exception{
        run(h,true,STALL_STEP_TICKS,STALL_BLOCKED_TICKS,true);
    }

    private static void run(GameTestHelper h,boolean blocked)throws Exception{
        run(h,blocked,STEP_TICKS,BLOCKED_TICKS,false);
    }
    private static void run(GameTestHelper h,boolean blocked,int stepTicks,int blockedTicks,boolean stalled)throws Exception{
        var run=new Approach(h,blocked,stepTicks,blockedTicks,stalled);
        NativeFixtureReadiness.run(h,stalled?"paid_native_final_approach_stalled":"paid_native_final_approach_"+blocked,
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),stepTicks,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }

    private static final class Approach implements AutoCloseable {
        final GameTestHelper h;final boolean blocked,stalled;final int stepTicks,blockedTicks;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        final TransportState transport;final RoadVehicleRoute.Path reverse;
        final List<Map<String,Object>> first=new ArrayList<>();final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final List<Map<String,Object>> milestones=new ArrayList<>();
        NativeJourneyVillager body;AutomobileEntity auto;Vehicle registration;Trip ticket;
        CityLifeState.RepairJob job;CityLifeState.RepairCargo cargo;
        Vec3 initialVehicle,previousVehicle,previousBody,target,entrance;
        BlockPos obstruction;BlockState originalBlock;
        long started=-1,opened=-1,arrived=-1,deposited=-1,previousTick,pool,settledBaseline,cityGold,inflow,outflow,workerGold,wages,sales,companyValue;
        int heldTicks,nativeSeats,nativeExits,maximumNativeStuck,stuckAtRelease=-1;double vehicleTravel,footTravel,largestOrdinaryStep,targetWidth=3,targetHeight=3,initialProjectedRemaining;
        boolean passed,closed,obstructionPresent;NativeJourneyVillager.Frame lastFrame;
        List<Map<String,Object>> originalTargetColumns=List.of();

        Approach(GameTestHelper h,boolean blocked,int stepTicks,int blockedTicks,boolean stalled)throws Exception{
            this.h=h;this.blocked=blocked;this.stepTicks=stepTicks;this.blockedTicks=blockedTicks;this.stalled=stalled;
            j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,true,"road-final-approach-fixture-"+(stalled?"stalled":blocked?"blocked":"open")+".json");
            try{
                transport=TransportService.state(j.level.getServer());
                reverse=new RoadVehicleRoute(j.road).route(new Point(j.civic.entrance().getX(),j.civic.entrance().getZ()),
                        new Point(j.source.entrance().getX(),j.source.entrance().getZ())).orElseThrow();
                h.assertTrue(reverse.distance()==j.path.distance()&&reverse.distance()>32,"The approach uses the same admitted original reverse road");
            }catch(Exception|Error failure){j.close();throw failure;}
        }

        void publish()throws Exception{
            started=j.level.getGameTime();
            h.assertTrue(j.worker.trip()==null&&j.level.getEntity(j.worker.id())==null&&j.worker.gold()==0
                            &&j.worker.routine()==CityLifeState.Routine.SHELTERED,
                    "Readiness precedes the declared return obligation, paid booking and original body publication");
            long gold=j.state.totalGold();
            h.assertTrue(CityLifeService.spendPublic(j.level.getServer(),0,j.travelBudgetTransfer)
                            &&CityLifeService.creditCivilian(j.level.getServer(),j.worker.id(),j.travelBudgetTransfer)&&j.state.totalGold()==gold,
                    "The original temporary travel-budget transfer is reversed without creating native money");
            field(j.worker,"location",j.civic.id());field(j.worker,"routine",CityLifeState.Routine.COMMUTING);
            var ctor=CityLifeState.RepairJob.class.getDeclaredConstructor(UUID.class,String.class,List.class,long.class,CityLifeState.RepairWork.class);
            ctor.setAccessible(true);
            job=ctor.newInstance(UUID.randomUUID(),j.civic.id(),List.of(new CityLifeState.RepairBlock(
                    new CityLifeState.Position(j.tank.getX(),j.tank.getY(),j.tank.getZ()),"minecraft:water_cauldron",Map.of("level","3"))),
                    CityLifeService.cycle(j.level.getServer()),CityLifeState.RepairWork.WATER_REFILL);
            j.destinationStock.setItem(0,new ItemStack(Items.BUCKET));var input=j.destinationStock.removeItem(0,1);
            h.assertTrue(input.is(Items.BUCKET)&&input.getCount()==1&&count(j.destinationStock)==0,
                    "The explicit checkpoint transfers one finite authored native empty bucket into its original cargo owner");
            field(job,"cursor",1);field(job,"bucketReturn",true);field(job,"repairWorker",j.worker.id());
            cargo=new CityLifeState.RepairCargo(j.source.id(),j.worker.id(),"minecraft:bucket",0);field(job,"repairCargo",cargo);input.shrink(1);
            @SuppressWarnings("unchecked") var jobs=(Map<UUID,CityLifeState.RepairJob>)read(j.state,"repairs");jobs.put(job.id(),job);j.job=job;
            h.assertTrue(job.complete()&&job.restored()==0&&count(j.sourceStock)==0,"The finite return checkpoint gives no paid work or duplicate native bucket");
            var decoded=CityLifeCodec.decode(CityLifeCodec.encode(j.state));
            h.assertTrue(decoded.repairs().stream().anyMatch(r->r.id().equals(job.id())&&cargo.equals(r.repairCargo())&&r.bucketReturn())
                            &&decoded.totalGold()==j.state.totalGold(),"Original codec accepts the same finite cargo and conserved checkpoint accounts");
            j.state.changed();SocietyServices.changed(j.level.getServer());
            invoke(CityLifeService.class,"travel",new Class<?>[]{net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,String.class},
                    j.level.getServer(),j.state,j.worker,j.source.id());
            ticket=transport.trip(j.worker.trip());
            h.assertTrue(ticket!=null&&ticket.purpose()==Purpose.COMMUTE&&ticket.routes().size()==1&&ticket.paid()>0
                            &&transport.route(ticket.currentRoute()).mode()==Mode.TAXI&&TransportService.roadPath(j.level,transport.route(ticket.currentRoute()))!=null,
                    "Original itinerary and wallet owners book one genuine funded native taxi return");
            double along=reverse.distance()-(stalled?5.5:6);
            var at=reverse.sample(along,2);var ahead=reverse.sample(along+2,2);var stop=reverse.sample(reverse.distance()-2,2);
            initialVehicle=new Vec3(at.x(),at.y(),at.z());target=new Vec3(stop.x(),stop.y(),stop.z());entrance=Vec3.atBottomCenterOf(j.source.entrance());
            float yaw=(float)Math.toDegrees(Math.atan2(-(ahead.x()-at.x()),ahead.z()-at.z()));
            h.assertTrue(initialVehicle.distanceToSqr(entrance)>16&&AutomobilityAdapter.clearRoad(j.level,j.road,initialVehicle,3,3),
                    stalled?"The declared stopped5.5-metre checkpoint has real pavement and starts outside genuine four-metre arrival attendance":"The declared stopped six-metre checkpoint has real pavement and starts outside genuine four-metre arrival attendance");
            UUID id=UUID.randomUUID(),entity=UUID.randomUUID();
            registration=new Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi",j.civic.id(),
                    VehicleStatus.STORED,entity,null,null,-1,0,true,Set.of(),0,100,"");transport.registerVehicle(registration);
            auto=AutomobilityAdapter.create(j.level,entity,registration.model(),initialVehicle,yaw,true);
            if(stalled)h.assertTrue(nativeStuck()==0,"The long blocked component begins with no synthetic native stall credit");
            initialProjectedRemaining=reverse.distance()-reverse.project(initialVehicle.x,initialVehicle.z,along);
            if(stalled)h.assertTrue(initialProjectedRemaining<=AutomobilityAdapter.parkingApproach(auto),
                    "The declared5.5-metre lane sample actually projects inside the unchanged native braking margin: "+initialProjectedRemaining);
            targetWidth=Math.max(2.5,auto.getBbWidth());targetHeight=Math.max(3.0,auto.getBbHeight());originalTargetColumns=targetColumns();
            h.assertTrue(AutomobilityAdapter.clearRoad(j.level,j.road,target,targetWidth,targetHeight),
                    "The exact native two-metre terminal footprint must have genuine loaded pavement and headroom; no fixture extends the road through the building: "+originalTargetColumns);
            auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);auto.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
            auto.getPersistentData().putLong("huntersgates_generation",1);auto.getPersistentData().putDouble("huntersgates_progress",along);
            h.assertTrue(Math.abs(auto.getHSpeed())==0&&auto.getDeltaMovement().horizontalDistanceSqr()==0
                            &&reverse.distance()-along<=AutomobilityAdapter.parkingApproach(auto),
                    "The declared native checkpoint is actually stopped at the original braking margin, which alone cannot finish this paid return");
            h.assertTrue(transport.materialize(ticket.id(),id,TransportService.clock(j.level.getServer())),"The original funded ticket materializes before native publication");
            transport.captureVehicle(id,AutomobilityAdapter.capture(auto).toString(),0,100,VehicleStatus.TRAVELLING);
            ticket=transport.trip(ticket.id());registration=transport.vehicle(id);j.state.density(1);
            h.assertTrue(j.level.addFreshEntity(auto)&&j.level.getEntity(entity)==auto,"The original registration and road owner admit exactly this native taxi");
            body=new NativeJourneyVillager(j.level,j.state);j.body=body;body.setUUID(j.worker.id());body.setPersistenceRequired();body.setPos(auto.position());
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
            h.assertTrue(!body.isNoAi()&&!body.isNoGravity()&&j.level.addFreshEntity(body)&&j.level.getEntity(j.worker.id())==body,
                    "Only setup publishes the same original living civilian body with native AI and gravity");
            h.assertTrue((Boolean)invoke(RoadTrafficServer.class,"materializeCivilian",new Class<?>[]{ServerLevel.class,Trip.class,AutomobileEntity.class},
                            j.level,ticket,auto)&&body.getVehicle()==auto&&auto.getPassengers().contains(body),
                    "Original RoadTraffic performs the actual native mounting call and establishes both passenger edges");
            previousBody=body.position();previousVehicle=auto.position();previousTick=j.level.getGameTime();
            var account=invokeInstance(j,"moneyBoundary");pool=(long)invokeInstance(account,"total");settledBaseline=(long)invokeInstance(account,"settledCountryZero");
            cityGold=j.state.totalGold();inflow=j.state.externalInflow();outflow=j.state.externalOutflow();workerGold=j.worker.gold();
            wages=j.company.totalWages();sales=j.company.totalSales();companyValue=providerValue();
            if(blocked){
                obstruction=BlockPos.containing(target);originalBlock=j.level.getBlockState(obstruction);var box=new AABB(obstruction);
                h.assertTrue(originalBlock.isAir()&&j.level.getBlockEntity(obstruction)==null&&!box.intersects(auto.getBoundingBox())
                                &&auto.hitboxes.stream().noneMatch(hitbox->box.intersects(hitbox.getBoundingBox()))&&!box.intersects(body.getBoundingBox()),
                        "The declared terminal headroom obstruction replaces only actual air ahead of every original native body and hitbox");
                h.assertTrue(j.level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),3),"The explicit obstruction is a real loaded native block mutation");
                obstructionPresent=true;
                h.assertTrue(!AutomobilityAdapter.clearRoad(j.level,j.road,target,targetWidth,targetHeight),"The real terminal obstruction invalidates the same original road clearance");
            }
            milestone("published");
        }

        void step()throws Exception{
            if(closed)return;if(started<0){publish();return;}
            long now=j.level.getGameTime();Trip current=transport.trip(ticket.id());
            maximumNativeStuck=Math.max(maximumNativeStuck,nativeStuck());
            h.assertTrue(now==previousTick+1,"Each component observation follows exactly one actual ordinary native tick");
            lastFrame=body.movement(previousBody,previousTick);nativeSeats+=lastFrame.nativeBoardings();nativeExits+=lastFrame.nativeExits();
            largestOrdinaryStep=Math.max(largestOrdinaryStep,lastFrame.ordinaryDistance());
            double carStep=auto.position().distanceTo(previousVehicle);vehicleTravel+=carStep;
            capture("ordinary_tick");
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoGravity()
                            &&lastFrame.valid()&&lastFrame.ordinaryDistance()<=1.5&&carStep<=1.5,
                    "Original native physics retains one live engineer and bounded ordinary body/vehicle movement: "+lastFrame+"/car="+carStep);
            h.assertTrue(nativeSeats<=1&&nativeExits<=1&&current!=null&&current.id().equals(ticket.id())&&current.actor().equals(ticket.actor())&&current.paid()==ticket.paid(),
                    "No substituted ticket or repeated first-seat/arrival credit can qualify");
            accounts();
            if(current.status()!=Status.ARRIVED){
                h.assertTrue(current.materialized()&&!current.terminal()&&current.refundable()==ticket.paid()
                                &&registration.id().equals(current.vehicle())&&j.level.getEntity(auto.getUUID())==auto&&!auto.isRemoved()
                                &&body.getVehicle()==auto&&auto.getPassengers().contains(body)&&nativeExits==0
                                &&ticket.id().equals(j.worker.trip())&&j.worker.location().equals(j.civic.id())&&j.worker.destination().equals(j.source.id())
                                &&cargo.equals(job.repairCargo())&&job.bucketReturn()&&j.worker.id().equals(job.repairWorker())
                                &&count(j.sourceStock)==0&&count(j.destinationStock)==0,
                        "Until real entrance arrival the same physical taxi, paid refundable ticket, engineer and sole bucket remain pending");
                if(obstructionPresent){
                    h.assertTrue(j.level.getBlockState(obstruction).equals(Blocks.STONE.defaultBlockState())
                                    &&auto.hitboxes.stream().noneMatch(hitbox->new AABB(obstruction).intersects(hitbox.getBoundingBox())),
                            "Native movement cannot pass through or silently clear the declared terminal obstruction");
                    if(stalled)h.assertTrue(!AutomobilityAdapter.clearRoad(j.level,j.road,target,targetWidth,targetHeight)
                                    &&reverse.distance()-Math.max(0,auto.getPersistentData().getDouble("huntersgates_progress"))<=AutomobilityAdapter.parkingApproach(auto)
                                    &&auto.position().distanceToSqr(entrance)<Math.pow(AutomobilityAdapter.parkingApproach(auto)+2,2),
                            "The real terminal obstruction holds the blocked-road clearance branch inside the original braking window");
                    heldTicks++;
                    if(heldTicks==blockedTicks){
                        stuckAtRelease=nativeStuck();
                        if(stalled)h.assertTrue(now-started==STALL_BLOCKED_TICKS&&stuckAtRelease>1_000&&maximumNativeStuck>=stuckAtRelease,
                                "The same observed car, body, refundable fare and bucket survive1050 actual blocked ticks and naturally accumulated native stall credit beyond1000");
                        milestone(stalled?"blocked_for_1050_native_ticks":"blocked_for_30_native_ticks");
                        h.assertTrue(j.level.setBlock(obstruction,originalBlock,3),"Only the explicitly introduced native obstruction is restored");
                        obstructionPresent=false;opened=now;milestone("original_approach_reopened");
                    }
                }
            }else{
                if(arrived<0){
                    h.assertTrue(!obstructionPresent&&(!blocked||heldTicks==blockedTicks&&opened>=0&&now>opened)
                                    &&nativeSeats==1&&nativeExits==1&&lastFrame.nativeExits()==1&&body.observedArrival(ticket.id())
                                    &&initialVehicle.distanceTo(auto.position())>2&&vehicleTravel>2
                                    &&initialVehicle.distanceTo(entrance)-auto.position().distanceTo(entrance)>2
                                    &&auto.position().subtract(target).horizontalDistanceSqr()<=.25
                                    &&lastFrame.ordinaryStart().distanceToSqr(entrance)<=16,
                            "Actual native approach exceeds two metres after the braking margin and its sole genuine exit reaches the original four-metre entrance: "+lastFrame);
                    h.assertTrue(current.refundable()==0&&!body.isPassenger()&&!body.isNoAi()&&j.worker.trip()==null
                                    &&j.worker.destination().isEmpty()&&j.worker.location().equals(j.source.id())
                                    &&!body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG),
                            "Original native arrival alone settles this fare and releases the same body to ordinary walking");
                    arrived=now;milestone("native_entrance_arrival");
                }
                footTravel+=body.position().distanceTo(lastFrame.ordinaryStart());
                if(!job.bucketReturn()&&job.repairCargo()==null){
                    deposited=now;
                    h.assertTrue(deposited>arrived&&footTravel>.25&&job.repairWorker()==null&&count(j.sourceStock)==1&&count(j.destinationStock)==0
                                    &&body.onGround()&&j.source.usableBounds().contains(body.position()),
                            "The released original engineer actually walks to grounded supplier attendance and deposits its sole bucket within the declared component budget");
                    milestone("original_bucket_deposited");passed=true;close();h.succeed();return;
                }
            }
            previousBody=body.position();previousVehicle=auto.position();previousTick=now;
        }

        void accounts()throws Exception{
            var account=invokeInstance(j,"moneyBoundary");long total=(long)invokeInstance(account,"total"),settled=(long)invokeInstance(account,"settledCountryZero");
            h.assertTrue(total==pool&&j.state.totalGold()==cityGold+settled-settledBaseline
                            &&j.state.externalInflow()==inflow+settled-settledBaseline&&j.state.externalOutflow()==outflow,
                    "Original native wallets, city money and real fare escrow/revenue remain conserved");
            h.assertTrue(job.cursor()==1&&job.restored()==0&&j.company.totalSales()==sales&&providerValue()==companyValue
                            &&j.worker.gold()==workerGold+j.company.totalWages()-wages,
                    "Final approach and empty return create no work credit, material sale or extra wage beyond the original employer's ordinary cycle");
            h.assertTrue(count(j.sourceStock)+count(j.destinationStock)+(job.repairCargo()==null?0:1)==1
                            &&(job.repairCargo()==null||cargo.equals(job.repairCargo())),"Exactly one finite native bucket remains with its original storage or unchanged cargo owner");
        }
        long providerValue(){return j.company.cash()+j.company.totalWages()+j.company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        int nativeStuck(){return auto==null?0:auto.getPersistentData().getInt("huntersgates_stuck");}
        List<Map<String,Object>> targetColumns(){
            var rows=new ArrayList<Map<String,Object>>();
            double half=targetWidth/2;
            for(int x=(int)Math.floor(target.x-half);x<=(int)Math.floor(target.x+half-1e-7);x++)for(int z=(int)Math.floor(target.z-half);z<=(int)Math.floor(target.z+half-1e-7);z++){
                var at=new BlockPos(x,(int)Math.floor(target.y),z);var surface=j.road.surface(x,z).orElse(null);var row=new LinkedHashMap<String,Object>();
                row.put("position",List.of(x,at.getY(),z));row.put("loaded",j.level.hasChunkAt(at));row.put("surface",surface);
                row.put("floor",j.level.getBlockState(at.below()).toString());row.put("feet",j.level.getBlockState(at).toString());row.put("head",j.level.getBlockState(at.above()).toString());rows.add(row);
            }return List.copyOf(rows);
        }
        Map<String,Object> capture(String stage){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",j.level.getGameTime());row.put("body",body==null?List.of():vector(body.position()));
            row.put("vehicle",auto==null?List.of():vector(auto.position()));row.put("vehicle_speed",auto==null?0:auto.getHSpeed());
            row.put("native_stuck",nativeStuck());row.put("maximum_native_stuck",maximumNativeStuck);
            row.put("projected_remaining",auto==null?null:reverse.distance()-reverse.project(auto.getX(),auto.getZ(),Math.max(0,auto.getPersistentData().getDouble("huntersgates_progress"))));
            row.put("body_alive",body!=null&&body.isAlive());row.put("body_removed",body!=null&&body.isRemoved());
            row.put("body_removal_reason",body==null||body.getRemovalReason()==null?"":body.getRemovalReason().name());
            row.put("original_body_lookup",body!=null&&j.level.getEntity(j.worker.id())==body);
            row.put("original_vehicle_lookup",auto!=null&&j.level.getEntity(auto.getUUID())==auto);
            row.put("vehicle_removed",auto!=null&&auto.isRemoved());row.put("original_native_seat",body!=null&&auto!=null&&body.getVehicle()==auto);
            row.put("driver",auto!=null&&auto.getFrontAttachment() instanceof CityAutopilotAttachment driver?driver.stopReason():"absent");
            row.put("ticket",ticket==null?null:transport.trip(ticket.id()));row.put("cargo",job==null?null:job.repairCargo());
            row.put("return_pending",job!=null&&job.bucketReturn());row.put("held_ticks",heldTicks);row.put("obstruction_present",obstructionPresent);
            row.put("source_buckets",count(j.sourceStock));row.put("destination_buckets",count(j.destinationStock));row.put("frame",lastFrame);
            if(first.size()<32)first.add(row);tail.addLast(row);while(tail.size()>64)tail.removeFirst();return row;
        }
        void milestone(String stage){milestones.add(capture(stage));}
        String diagnostic(){return "blocked="+blocked+",stalled="+stalled+",step_limit="+stepTicks+",blocked_limit="+blockedTicks+",started="+started+",held="+heldTicks+",native_stuck="+nativeStuck()+",stuck_at_release="+stuckAtRelease+",opened="+opened+",arrived="+arrived+",deposit="+deposited
                +",vehicle="+(auto==null?"absent":auto.position())+",body="+(body==null?"absent":body.position())+",target="+target+",cargo="+(job==null?null:job.repairCargo());}
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException failure=null;
            try{
                capture(passed?"passed_before_cleanup":"failed_before_cleanup");var report=new LinkedHashMap<String,Object>();
                report.put("passed",passed);report.put("scope",stalled?"Declared paid5.5-metre lane sample verified by actual road projection inside the original braking margin, with one finite carried bucket; real original native motion, arrival and deposit only. No preceding journey or restart claim.":"Declared paid six-metre approach checkpoint and one finite carried bucket; real original native motion, arrival and deposit only. No preceding journey or restart claim.");
                report.put("blocked_control",blocked);report.put("step_tick_limit",stepTicks);report.put("blocked_tick_limit",blockedTicks);
                report.put("long_stall_control",stalled);report.put("native_stuck_at_release",stuckAtRelease);report.put("maximum_native_stuck",maximumNativeStuck);
                report.put("retirement_branch",stalled?"blocked_road_clearance":"not_a_stall_retirement_control");
                report.put("stall_scope",stalled?"The actual blocked-road branch remains pending beyond its200-tick retirement threshold and accumulates more than1000 native stall ticks before the declared obstruction is restored. This does not independently exercise the clear-road1000-tick steering-stall branch.":"Original30-tick obstruction or unobstructed final approach; no elapsed stall-retirement claim.");
                report.put("initial_vehicle",initialVehicle==null?List.of():vector(initialVehicle));report.put("target",target==null?List.of():vector(target));report.put("entrance",entrance==null?List.of():vector(entrance));
                report.put("declared_remaining",stalled?5.5:6);report.put("initial_projected_remaining",initialProjectedRemaining);
                report.put("original_target_columns",originalTargetColumns);report.put("current_target_columns",target==null?List.of():targetColumns());
                report.put("target_width",targetWidth);report.put("target_height",targetHeight);
                report.put("arrival_tick",arrived);report.put("deposit_tick",deposited);report.put("vehicle_travel",vehicleTravel);report.put("foot_travel",footTravel);
                report.put("largest_ordinary_step",largestOrdinaryStep);report.put("native_seats",nativeSeats);report.put("native_exits",nativeExits);
                report.put("observation",body==null?Map.of():body.observation());report.put("milestones",milestones);report.put("first",first);report.put("tail",tail);report.put("diagnostic",diagnostic());
                var folder=Path.of("native-arrival-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve(stalled?"final-approach-stalled.json":blocked?"final-approach-blocked.json":"final-approach.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception problem){if(passed)failure=new IllegalStateException("Successful final approach requires its native receipt",problem);}
            finally{
                if(body!=null)body.stopObserving();
                try{if(obstructionPresent&&j.level.getBlockState(obstruction).equals(Blocks.STONE.defaultBlockState()))j.level.setBlock(obstruction,originalBlock,3);}
                finally{try{if(auto!=null&&!auto.isRemoved())auto.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);}finally{j.close();}}
            }
            if(failure!=null)throw failure;
        }
    }
    private static List<Double> vector(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static int count(BarrelBlockEntity stock){if(stock==null)return 0;int n=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.BUCKET))n+=stock.getItem(i).getCount();return n;}
    private static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    private static Object invoke(Class<?> type,String name,Class<?>[] signature,Object...args)throws Exception{var m=type.getDeclaredMethod(name,signature);m.setAccessible(true);return m.invoke(null,args);}
    private static Object invokeInstance(Object target,String name)throws Exception{var m=target.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(target);}
}
