package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native block, inventory, worker and accounting components. Explicit endpoint
 * fixtures are not evidence of a natural commute or a full-world installation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalReserveGameTests {
    private static final String BATCH="huntersgates_municipalreserve";
    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void poweredReserveRequiresAttendedIntakeAndExistingCisternDelivery(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                true,true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();var source=plan.repairSupplier().orElseThrow();
            var civic=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            authorUtilities(level,plan);authorReserve(level,source);
            var origin=locker(level,source);var destination=locker(level,civic);
            origin.clearContent();destination.clearContent();origin.setItem(0,new ItemStack(Items.BUCKET));
            var pump=MunicipalReserveIntake.pump(source);var power=MunicipalReserveIntake.power(source);
            var rain=MunicipalRainCollector.position(source);
            var tank=MunicipalWaterFixtures.cells(civic).stream().filter(c->c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            level.setBlock(power,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(tank,Blocks.CAULDRON.defaultBlockState(),3);
            var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),source.id()),"Existing civilian occupies original workshop employment");
            field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),total=state.totalGold();
            observe(level,state,plan,cycle);
            var job=state.repairs().stream().filter(j->j.work()==CityLifeState.RepairWork.WATER_REFILL).findFirst().orElseThrow();
            helper.assertTrue(!MunicipalWaterService.reading(server,fixture.shop.id()).available(),"Dry civic cistern denies the original shop");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(job.repairCargo()==null&&count(origin,Items.BUCKET)==1&&count(origin,Items.WATER_BUCKET)==0
                    &&sources(level,source)==6&&state.publicBalance(0)==treasury,"Unpowered reserve and empty rain tank cannot issue water");
            author(level,source,power);
            helper.assertTrue(level.hasNeighborSignal(pump),"Real adjacent redstone block powers the local intake");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(worker.id().equals(job.repairWorker()),"Existing repair job assigns the original engineer");
            var body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Native body exists");
            body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            try{
                stance(level,body,MunicipalRepairSupply.locker(source),Direction.NORTH);
                helper.assertTrue(level.addFreshEntity(body),"Actual engineer attends only the stock locker");
                duty(level,state,worker);
                helper.assertTrue(sources(level,source)==6&&count(origin,Items.BUCKET)==1&&count(origin,Items.WATER_BUCKET)==0,
                        "A distant locker or saved assignment is not attendance at the intake");
                stance(level,body,pump,Direction.SOUTH);duty(level,state,worker);
                helper.assertTrue(sources(level,source)==5&&count(origin,Items.BUCKET)==0&&count(origin,Items.WATER_BUCKET)==1
                        &&level.getBlockState(rain).is(Blocks.CAULDRON)&&job.repairCargo()==null&&state.totalGold()==total,
                        "Attended powered operation consumes exactly one real enclosed source and one original bucket");
                stance(level,body,MunicipalRepairSupply.locker(source),Direction.NORTH);duty(level,state,worker);
                helper.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:water_bucket")
                        &&count(origin,Items.WATER_BUCKET)==0&&state.publicBalance(0)==treasury,
                        "Original courier collects actual output without duplicate payment");
                field(worker,"location",civic.id());stance(level,body,MunicipalRepairSupply.locker(civic),Direction.NORTH);duty(level,state,worker);
                helper.assertTrue(job.repairCargo()==null&&count(destination,Items.WATER_BUCKET)==1&&state.publicBalance(0)==treasury-26,
                        "Original delivery settles exact native water price");
                stance(level,body,tank,Direction.NORTH);CityReconstruction.advance(level,state,cycle+1,8);
                helper.assertTrue(job.complete()&&job.restored()==1&&job.bucketReturnPending()
                        &&MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))==3&&count(destination,Items.BUCKET)==1
                        &&count(destination,Items.WATER_BUCKET)==0&&state.publicBalance(0)==treasury-27&&state.totalGold()==total
                        &&MunicipalWaterService.reading(server,fixture.shop.id()).available(),
                        "Same paid cistern refill restores service and queues reuse of its actual empty bucket");
            }finally{body.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void reserveRejectsBreachesFlowAndExhaustionAndPreservesRainFallback(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                true,true,true,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            authorReserve(level,source);var stock=locker(level,source);stock.clearContent();
            stock.setItem(0,new ItemStack(Items.BUCKET,7));stock.setItem(1,new ItemStack(Items.GOLD_INGOT,5));
            var pump=MunicipalReserveIntake.pump(source);var power=MunicipalReserveIntake.power(source);var rain=MunicipalRainCollector.position(source);
            var cells=MunicipalReserveIntake.waterCells(source);var first=cells.getFirst();
            long treasury=state.publicBalance(0),total=state.totalGold();
            var collect=Class.forName("com.huntersandgates.citylife.MunicipalRainSupply").getDeclaredMethod("collect",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,BlockPos.class);
            collect.setAccessible(true);
            level.setBlock(power,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,pump)&&sources(level,source)==6,"No real native power means no pumping");
            author(level,source,power);
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,rain)&&sources(level,source)==6,"Wrong intake cannot authorize pumping");
            // Explicit component inputs: isolate one possible source for the breach and flowing-water negatives.
            for(var p:cells)if(!p.equals(first))level.setBlock(p,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(first.above(),Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,pump)&&count(stock,Items.BUCKET)==7
                    &&count(stock,Items.WATER_BUCKET)==0,"An uncovered source is not commissioned reserve stock");
            author(level,source,first.above());
            level.setBlock(first,Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,1),3);
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,pump)&&count(stock,Items.BUCKET)==7,
                    "Flowing water cannot be drawn as a full source");
            // Author six explicit physical source inputs for the finite-stock transaction test.
            for(var p:cells)author(level,source,p);
            var outputs=new ArrayList<ItemStack>();
            for(int i=0;i<6;i++){
                helper.assertTrue((boolean)collect.invoke(null,level,state,source,pump)&&sources(level,source)==5-i
                        &&count(stock,Items.BUCKET)==6-i&&count(stock,Items.WATER_BUCKET)==1,"One real source for one real output");
                for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(Items.WATER_BUCKET)){outputs.add(stock.removeItem(slot,1));break;}
            }
            helper.assertTrue(outputs.size()==6&&outputs.stream().allMatch(s->s.is(Items.WATER_BUCKET)&&s.getCount()==1)
                    &&cells.stream().allMatch(p->level.getBlockState(p).isAir())
                    &&!(boolean)collect.invoke(null,level,state,source,pump)&&count(stock,Items.BUCKET)==1,
                    "Exhausted enclosed cells do not regenerate or mint another output");
            level.setBlock(power,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(rain,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),3);
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,pump)
                    &&(boolean)collect.invoke(null,level,state,source,rain)&&level.getBlockState(rain).is(Blocks.CAULDRON)
                    &&count(stock,Items.WATER_BUCKET)==1&&count(stock,Items.BUCKET)==0&&count(stock,Items.GOLD_INGOT)==5
                    &&state.totalGold()==total&&state.publicBalance(0)==treasury,
                    "Actual rain fallback survives pump outage, but the stale pump target cannot select it or charge money");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void copperWaterValvesAcceptAgingButNotPhysicalBreakage(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                true,true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
            var buyer=TestHunters.unawakened(helper)){
            var level=fixture.level;var server=level.getServer();var state=fixture.state;
            var plan=InfrastructureServer.planFor(level).orElseThrow();authorUtilities(level,plan);
            var shop=fixture.shop;var valve=MunicipalWaterFixtures.cells(shop).stream().filter(c->c.block()==Blocks.COPPER_BLOCK).findFirst().orElseThrow().position();
            for(var intact:List.of(Blocks.COPPER_BLOCK,Blocks.EXPOSED_COPPER,Blocks.WEATHERED_COPPER,Blocks.OXIDIZED_COPPER,
                    Blocks.WAXED_COPPER_BLOCK,Blocks.WAXED_EXPOSED_COPPER,Blocks.WAXED_WEATHERED_COPPER,Blocks.WAXED_OXIDIZED_COPPER)){
                level.setBlock(valve,intact.defaultBlockState(),3);
                var reading=MunicipalWaterService.reading(server,shop.id());
                helper.assertTrue(reading.available()&&reading.capacity()==6&&reading.status()==MunicipalWaterService.Status.SUPPLIED,
                        "Aging/waxing an intact full copper valve preserves original water allocation");
            }
            buyer.state().golds=10_000;buyer.player.setPos(Vec3.atBottomCenterOf(shop.entrance()));
            long wallet=PlayerGuildFunds.balance(buyer.player);
            for(var broken:List.of(Blocks.AIR,Blocks.CUT_COPPER,Blocks.STONE)){
                level.setBlock(valve,broken.defaultBlockState(),3);
                helper.assertTrue(MunicipalWaterService.reading(server,shop.id()).status()==MunicipalWaterService.Status.DISCONNECTED
                        &&!CityLifeService.buyGoods(buyer.player,shop.id(),"bread",1).ok()
                        &&PlayerGuildFunds.balance(buyer.player)==wallet,"Missing or substituted valve denies native paid retail");
            }
            level.setBlock(valve,Blocks.OXIDIZED_COPPER.defaultBlockState(),3);
            helper.assertTrue(MunicipalWaterService.reading(server,shop.id()).available()
                    &&CityLifeService.buyGoods(buyer.player,shop.id(),"bread",1).ok()
                    &&PlayerGuildFunds.balance(buyer.player)<wallet,"Intact oxidized valve restores original paid retail access");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void destroyedRainCollectorRepairsDryWithoutRecreatingStock(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                true,true,true,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var rain=MunicipalRainCollector.position(source);author(level,source,rain);
            level.setBlock(rain,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),3);
            long cycle=CityLifeService.cycle(level.getServer()),treasury=state.publicBalance(0),total=state.totalGold();
            // Native observer and explicit loss, rather than a simulated weather or explosion receipt.
            CityReconstruction.observe(level,List.of(rain));level.setBlock(rain,Blocks.AIR.defaultBlockState(),3);
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(level.getBlockState(rain).is(Blocks.CAULDRON)
                    &&state.repairs().stream().anyMatch(j->j.facility().equals(source.id())&&j.complete()&&j.restored()==1)
                    &&state.publicBalance(0)==treasury-1&&state.totalGold()==total,
                    "Reconstruction restores the vessel, not its lost water contents");
        }
        helper.succeed();
    }

    private static void authorUtilities(ServerLevel level,InfrastructurePlan plan){
        for(var f:plan.powerFacilities())for(var c:MunicipalPowerFixtures.cells(f))author(level,f,c.position());
        for(var f:plan.waterFacilities())for(var c:MunicipalWaterFixtures.cells(f))author(level,f,c.position());
    }
    private static void authorReserve(ServerLevel level,InfrastructurePlan.Facility f){
        for(var p:MunicipalReserveIntake.waterCells(f))for(var side:Direction.values())author(level,f,p.relative(side));
        for(var p:MunicipalReserveIntake.waterCells(f))author(level,f,p);
        author(level,f,MunicipalRainCollector.position(f));author(level,f,MunicipalReserveIntake.pump(f));author(level,f,MunicipalReserveIntake.power(f));
    }
    private static long sources(ServerLevel level,InfrastructurePlan.Facility f){
        return MunicipalReserveIntake.waterCells(f).stream().filter(p->level.getBlockState(p).is(Blocks.WATER)&&level.getFluidState(p).isSource()).count();
    }
    private static void observe(ServerLevel level,CityLifeState state,InfrastructurePlan plan,long cycle)throws Exception{
        var m=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);
        m.setAccessible(true);m.invoke(null,level,state,plan,cycle);
    }
    private static void duty(ServerLevel level,CityLifeState state,CityLifeState.Civilian person)throws Exception{
        var m=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
        m.setAccessible(true);m.invoke(null,level,state,person);
    }
    private static void field(Object obj,String name,Object value)throws Exception{
        var f=obj.getClass().getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }
    private static void author(ServerLevel level,InfrastructurePlan.Facility f,BlockPos p){
        level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),3);
    }
    private static BarrelBlockEntity locker(ServerLevel level,InfrastructurePlan.Facility f){
        var p=MunicipalRepairSupply.locker(f);author(level,f,p);return (BarrelBlockEntity)level.getBlockEntity(p);
    }
    private static int count(BarrelBlockEntity b,Item item){
        int n=0;for(int i=0;i<b.getContainerSize();i++)if(b.getItem(i).is(item))n+=b.getItem(i).getCount();return n;
    }
    private static void stance(ServerLevel level,Villager body,BlockPos p,Direction side){
        var feet=p.relative(side,2);level.setBlock(feet.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        for(int h=0;h<2;h++)for(int d=1;d<=2;d++)level.setBlock(p.relative(side,d).above(h),Blocks.AIR.defaultBlockState(),3);
        body.setPos(Vec3.atBottomCenterOf(feet));
    }
}
