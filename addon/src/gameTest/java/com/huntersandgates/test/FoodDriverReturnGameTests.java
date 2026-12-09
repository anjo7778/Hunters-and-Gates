package com.huntersandgates.test;

import com.huntersandgates.food.*;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Finite native return component. The inactive ledger rows reproduce the
 * original 124-row appearance queue; they declare no additional native bodies,
 * shipment, food, payment, elapsed arrival or generated-world acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodDriverReturnGameTests {
    @GameTest(template="food_street",batch="huntersgates_food_driver_return",timeoutTicks=1800)
    public static void foodFreeDriverContinuesItsNativeReturnWithoutWaitingForAppearanceRotation(GameTestHelper h)throws Exception{
        run(h,0);
    }
    @GameTest(template="food_street",batch="huntersgates_food_driver_cargo",timeoutTicks=1800)
    public static void foodFreeReturnContinuationCannotStealAnActualReservedShipment(GameTestHelper h)throws Exception{run(h,1);}
    @GameTest(template="food_street",batch="huntersgates_food_driver_unpaid",timeoutTicks=1800)
    public static void foodFreeReturnContinuationCannotGrantAnUnpaidDriverWork(GameTestHelper h)throws Exception{run(h,2);}
    @GameTest(template="food_street",batch="huntersgates_food_driver_dining",timeoutTicks=1800)
    public static void foodFreeReturnContinuationCannotReplaceAnActualDiningOrder(GameTestHelper h)throws Exception{run(h,3);}
    @GameTest(template="food_street",batch="huntersgates_food_internal_travel",timeoutTicks=1800)
    public static void foodInternalShipmentWalksDuringItsMinimumTimeAndKeepsOriginalArrivalAndEscrow(GameTestHelper h)throws Exception{run(h,4);}
    private static void run(GameTestHelper h,int control)throws Exception{
        var work=new Work(h,control);
        h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){work.close();}
            public void testFailed(GameTestInfo t,GameTestRunner r){work.close();}
            public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner r){work.close();}
        });
        h.onEachTick(()->{try{work.tick();}catch(Exception e){throw new IllegalStateException(e);}});
    }
    private static final class Work implements AutoCloseable {
        final GameTestHelper h;final ServerLevel level;final MinecraftServer server;final int control;
        final FoodSavedData saved=new FoodSavedData();final FoodSavedData.District district;
        final FoodDistrictPlan plan;final FoodDistrictPlan.Site source,start;
        final List<ChunkPos> chunks=new ArrayList<>();final Set<ChunkPos> tickets=new HashSet<>();
        final Map<String,Map<Object,Object>> maps=new LinkedHashMap<>();final Map<String,Object> previous=new HashMap<>();
        final Set<String> present=new HashSet<>();final UUID driver=UUID.randomUUID();
        Villager body;Vec3 position;long began=-1;int setup,cursor;double walked;boolean closed,installed;
        long travelDue=-1,originalMoney,originalBread;boolean earlyNativeMovement;FoodDistrictPlan.Site internalTarget;
        Work(GameTestHelper h,int control){
            this.h=h;this.control=control;level=h.getLevel();server=level.getServer();
            district=new FoodSavedData.District("driver_return_component",level.dimension().location().toString(),
                    new BlockPos(4_800_000+control*512,80,4_800_000),FoodSavedData.PERIMETER_LOGISTICS_LAYOUT);
            plan=district.plan();source=plan.sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
            start=plan.sites().stream().filter(s->s.kind().equals("GREENHOUSE")).findFirst().orElseThrow();
            h.assertTrue(source.loadingDock().distSqr(start.entrance())>48*48,"The declared return crosses real district lanes");
            var bounds=plan.placements().stream().map(FoodDistrictPlan.Placement::position).toList();
            int minX=bounds.stream().mapToInt(BlockPos::getX).min().orElseThrow()-40,maxX=bounds.stream().mapToInt(BlockPos::getX).max().orElseThrow()+40;
            int minZ=bounds.stream().mapToInt(BlockPos::getZ).min().orElseThrow()-40,maxZ=bounds.stream().mapToInt(BlockPos::getZ).max().orElseThrow()+40;
            for(int z=minZ>>4;z<=maxZ>>4;z++)for(int x=minX>>4;x<=maxX>>4;x++)chunks.add(new ChunkPos(x,z));
            h.assertTrue(chunks.size()<=196,"Native search setup remains a finite declared district area");
        }
        @SuppressWarnings("unchecked") void begin()throws Exception{
            var approval=FoodDistrictBuilder.preflight(level,plan);
            h.assertTrue(approval.allowed(),"The exact original full district must preflight before fixture construction: "+approval);
            for(int index=0;index<plan.placements().size();){
                var step=FoodDistrictBuilder.placeStep(level,plan,index,512);
                h.assertTrue(step.pausedReason().isEmpty()&&step.nextBlock()>index,"Every declared native fixture block is placed");index=step.nextBlock();
            }
            district.commissioned=true;district.nextBlock=plan.placements().size();
            var districts=FoodSavedData.class.getDeclaredField("districts");districts.setAccessible(true);
            ((List<FoodSavedData.District>)districts.get(saved)).add(district);
            saved.settings(new FoodSettings(true,FoodSettings.Hunger.RELAXED));
            var food=saved.economy();
            food.addBusiness(source.id(),FoodEconomy.BusinessKind.WAREHOUSE,"Return component warehouse",FoodRuntime.position(level,source.counter()),control==2?0:1000,2048,0);
            for(int i=0;i<123;i++){
                var id=UUID.nameUUIDFromBytes(("inactive-return-row-"+i).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                food.addCitizen(id,"Inactive declared row "+i,FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,source.counter()),0);
                food.setCitizenAvailability(id,false);
            }
            var initial=control==4?source.loadingDock():start.entrance();
            food.addCitizen(driver,"Returning original driver",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,initial),40);
            food.assignWorker(driver,source.id(),FoodEconomy.WorkerRole.DRIVER,0,0);
            food.tick(level.getGameTime(),128,FoodEconomy.UNLOADED);
            h.assertTrue(food.citizens().size()==124&&food.business(source.id()).workers().getFirst().onDuty()==(control!=2),
                    "The appearance queue has 124 original rows and only an actually funded driver is paid");
            if(control==4){
                internalTarget=plan.sites().stream().filter(s->s.kind().equals("AGRICULTURAL_CENTER")).findFirst().orElseThrow();
                food.addBusiness(internalTarget.id(),FoodEconomy.BusinessKind.AGRICULTURAL_CENTER,"Finite internal buyer",FoodRuntime.position(level,internalTarget.counter()),1000,2048,0);
                food.importStock(source.id(),"minecraft:bread",8);originalMoney=food.totalMoney();originalBread=food.totalCommodity("minecraft:bread");
            }
            var result=FoodWorldActors.ensureOnce(level,driver,"Returning original driver",source.id(),"DRIVER",initial,true);
            h.assertTrue(result.created()&&result.actor()!=null,"Only one declared original native body is created");body=result.actor();position=body.position();
            installed=true;
            for(String name:List.of("ACTIVE","ACTOR_CURSOR","COURIER_CURSOR")){
                java.lang.reflect.Field field;
                try{field=FoodRuntime.class.getDeclaredField(name);}catch(NoSuchFieldException absent){if(name.equals("COURIER_CURSOR"))continue;throw absent;}
                field.setAccessible(true);var map=(Map<Object,Object>)field.get(null);maps.put(name,map);
                if(map.containsKey(server)){present.add(name);previous.put(name,map.get(server));}
                if(name.equals("ACTIVE"))map.put(server,saved);else map.put(server,0);
            }
            began=level.getGameTime();
            h.assertTrue(FoodRuntime.enabled(server),"The ordinary native Food controller owns this active fixture");
        }
        void control()throws Exception{
            var food=saved.economy();
            if(control==1){
                food.importStock(source.id(),"minecraft:bread",2);
                var manifest=food.requestCitySupply(source.id(),"f/0/0/shop/0",FoodRuntime.position(level,source.loadingDock().north(8)),"minecraft:bread",2,8);
                h.assertTrue(manifest!=null&&food.shipments().size()==1&&food.citizen(driver).activity()==FoodEconomy.Activity.DELIVERING,
                        "The original Food ledger actually reserves this driver's finite cargo before testing return exclusion");
            }else if(control==3){
                var kitchen=plan.sites().stream().filter(s->s.kind().equals("KOREAN_RESTAURANT")).findFirst().orElseThrow();
                food.addBusiness(kitchen.id(),FoodEconomy.BusinessKind.KOREAN_RESTAURANT,"Dining control",FoodRuntime.position(level,kitchen.counter()),1000,128,2);
                var staff=UUID.randomUUID();food.addCitizen(staff,"Declared paid server",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,kitchen.counter()),0);
                food.assignWorker(staff,kitchen.id(),FoodEconomy.WorkerRole.SERVER,0,0);food.tick(level.getGameTime(),128,FoodEconomy.UNLOADED);
                food.importStock(kitchen.id(),"minecraft:cooked_beef",1);
                var receipt=food.purchase(food.nextTransactionId(driver),driver,kitchen.id(),"minecraft:cooked_beef",1,true);
                h.assertTrue(receipt.success()&&food.citizen(driver).activity()==FoodEconomy.Activity.DINING,
                        "The original funded dining order owns this customer's actual meal and payment");
            }
            var intent=new net.minecraft.world.entity.ai.memory.WalkTarget(start.entrance().east(3),.65f,0);
            body.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,intent);
            var original=food.toJson();var before=body.position();
            var method=FoodRuntime.class.getDeclaredMethod("materialize",MinecraftServer.class,FoodSavedData.class);method.setAccessible(true);
            method.invoke(null,server,saved);
            h.assertTrue(body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null)==intent
                            &&body.position().equals(before)&&original.equals(food.toJson()),
                    "A return continuation cannot replace the original cargo/dining intent, grant unpaid work, move a body or alter any ledger");
            close();h.succeed();
        }
        void tick()throws Exception{
            if(closed)return;
            if(began<0){
                h.assertTrue(++setup<=500,"Native setup retains its finite ordinary-tick guard");
                if(cursor<chunks.size()){
                    var chunk=chunks.get(cursor++);if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);tickets.add(chunk);}
                    level.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,true);return;
                }
                if(!NativeFixtureReadiness.ready(level,chunks.stream().map(ChunkPos::toLong).toList(),plan.origin().getY()+1))return;
                begin();if(control>0&&control<4)control();return;
            }
            double step=body.position().distanceTo(position);walked+=step;position=body.position();
            h.assertTrue(level.getEntity(driver)==body&&body.isAlive()&&!body.isNoAi()&&!body.isPassenger()&&step<=1.5,
                    "Every observed step retains one living original body and native navigation/physics");
            if(control==4){internalTravel();return;}
            h.assertTrue(saved.economy().shipments().isEmpty()&&saved.economy().completedDeliveries()==0&&saved.economy().business(source.id()).stock().isEmpty(),
                    "Returning an empty driver grants no cargo, stock, delivery receipt or payment");
            boolean arrived=body.distanceToSqr(Vec3.atBottomCenterOf(source.loadingDock()))<=1.7*1.7;
            h.assertTrue(level.getGameTime()-began<=1000,"The free driver's route must progress independently of the 124-row appearance cursor: walked="+walked+" body="+position);
            if(arrived){h.assertTrue(walked>48,"Only an actual continuous native walk completes this return");close();h.succeed();}
        }
        void internalTravel(){
            var food=saved.economy();
            h.assertTrue(level.getGameTime()-began<=1000,"The original finite internal native journey retains its ordinary-tick guard");
            var shipment=food.shipments().stream().findFirst().orElse(null);
            if(shipment!=null){
                h.assertTrue(shipment.courier().equals(driver)&&shipment.fromBusiness().equals(source.id())
                                &&shipment.toBusiness().equals(internalTarget.id())&&shipment.quantity()==8&&shipment.escrow()>0,
                        "Only the original driver's finite eight-loaf order and original buyer escrow own this native journey");
                if(shipment.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_PICKUP&&travelDue<0){
                    travelDue=shipment.dueAt();h.assertTrue(travelDue>level.getGameTime(),"Actual pickup starts the unchanged future minimum arrival clock");
                }
            }
            if(travelDue>=0&&level.getGameTime()<travelDue&&walked>1)earlyNativeMovement=true;
            if(travelDue>=0&&level.getGameTime()>=travelDue)h.assertTrue(earlyNativeMovement,
                    "A loaded internal driver must physically walk during its minimum travel interval, rather than idle then begin a second interval");
            if(travelDue<0||level.getGameTime()<travelDue)h.assertTrue(food.completedDeliveries()==0
                            &&food.business(internalTarget.id()).stock().getOrDefault("minecraft:bread",0)==0,
                    "Early native walking or actual arrival cannot bypass the original minimum clock and escrow custody");
            h.assertTrue(food.totalMoney()==originalMoney&&food.totalCommodity("minecraft:bread")==originalBread,
                    "All walking and waiting conserve the original accounts, cargo and finite native fixture stock");
            if(food.completedDeliveries()==0)return;
            h.assertTrue(earlyNativeMovement&&food.completedDeliveries()==1&&shipment==null&&walked>20
                            &&body.distanceToSqr(Vec3.atBottomCenterOf(internalTarget.loadingDock()))<=1.7*1.7
                            &&food.business(internalTarget.id()).stock().getOrDefault("minecraft:bread",0)==8,
                    "Only minimum time plus actual native dock arrival releases exactly the original cargo and payment");
            close();h.succeed();
        }
        public void close(){
            if(closed)return;closed=true;if(body!=null&&!body.isRemoved())body.discard();
            if(installed)for(var entry:maps.entrySet()){if(present.contains(entry.getKey()))entry.getValue().put(server,previous.get(entry.getKey()));else entry.getValue().remove(server);}
            for(var chunk:tickets)level.setChunkForced(chunk.x,chunk.z,false);
        }
    }
}
