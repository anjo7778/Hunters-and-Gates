package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit full-tank/worker endpoint fixtures. No weather or movement is
 * accelerated; these cases do not certify natural rainfall or a traveled commute. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalRainGameTests {
    private static final String BATCH="huntersgates_municipalrain";
    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void municipalRainWaterUsesNativeBucketRecipeAndExistingDelivery(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.repairSupplier().orElseThrow();
            var civic=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            for(var f:plan.powerFacilities())for(var c:MunicipalPowerFixtures.cells(f))author(level,f,c.position());
            for(var f:plan.waterFacilities())for(var c:MunicipalWaterFixtures.cells(f))author(level,f,c.position());
            var rain=MunicipalRainCollector.position(source);
            author(level,source,rain);
            var tank=MunicipalWaterFixtures.cells(civic).stream().filter(c->c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            var origin=locker(level,source);var destination=locker(level,civic);
            origin.clearContent();destination.clearContent();
            origin.setItem(0,new ItemStack(Items.IRON_INGOT,3));
            origin.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            var bench=new BlockPos(source.footprint().minX()+9,source.groundY()+1,source.footprint().maxZ()-4);
            author(level,source,bench);
            var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),source.id()),"Existing native civilian is employed by the commissioned workshop");
            field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),total=state.totalGold();
            level.setBlock(tank,Blocks.CAULDRON.defaultBlockState(),3);
            observe(level,state,plan,cycle);
            var job=state.repairs().stream().filter(j->j.work()==CityLifeState.RepairWork.WATER_REFILL).findFirst().orElseThrow();
            helper.assertTrue(!MunicipalWaterService.reading(server,fixture.shop.id()).available()
                    &&level.getBlockState(rain).is(Blocks.CAULDRON),"Dry civic cistern restricts the existing low-priority shop; collection tank starts empty");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(job.repairCargo()==null&&count(origin,Items.IRON_INGOT)==3&&count(origin,Items.WATER_BUCKET)==0
                    &&state.publicBalance(0)==treasury,"Dry collector cannot manufacture water or consume raw inputs");
            // Declared physical initial water input; not a weather-tick receipt.
            level.setBlock(rain,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),3);
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(worker.id().equals(job.repairWorker()),"Full collection tank and real recipe ingredients admit existing repair assignment");
            var body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Native engineer body exists");
            body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            try{
                stance(level,body,bench,Direction.NORTH);
                helper.assertTrue(level.addFreshEntity(body),"Actual native body attends the original workshop bench");
                duty(level,state,worker);
                helper.assertTrue(count(origin,Items.IRON_INGOT)==0&&count(origin,Items.BUCKET)==1&&count(origin,Items.WATER_BUCKET)==0
                                &&MunicipalWaterFixtures.waterLevel(level.getBlockState(rain))==3&&state.publicBalance(0)==treasury,
                        "Existing native recipe consumes three actual ingots for one empty bucket, not water or money");
                duty(level,state,worker);
                helper.assertTrue(count(origin,Items.BUCKET)==1&&count(origin,Items.WATER_BUCKET)==0,
                        "Saved assignment and bench attendance do not substitute for physical tank attendance");
                stance(level,body,rain,Direction.EAST);
                duty(level,state,worker);
                helper.assertTrue(level.getBlockState(rain).is(Blocks.CAULDRON)&&count(origin,Items.BUCKET)==0&&count(origin,Items.WATER_BUCKET)==1
                                &&job.repairCargo()==null&&state.totalGold()==total,
                        "Actual attended native collection exchanges one empty bucket and one full tank for one water bucket");
                duty(level,state,worker);
                helper.assertTrue(count(origin,Items.WATER_BUCKET)==1&&job.repairCargo()==null,"Unattended locker and now-empty collector cannot duplicate custody");
                stance(level,body,MunicipalRepairSupply.locker(source),Direction.NORTH);duty(level,state,worker);
                helper.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:water_bucket")
                                &&count(origin,Items.WATER_BUCKET)==0&&state.publicBalance(0)==treasury,
                        "Original courier removes the produced bucket without paying again");
                field(worker,"location",civic.id());stance(level,body,MunicipalRepairSupply.locker(civic),Direction.NORTH);
                duty(level,state,worker);
                helper.assertTrue(job.repairCargo()==null&&count(destination,Items.WATER_BUCKET)==1
                                &&state.publicBalance(0)==treasury-26,"Existing delivery settles precisely the original water price");
                stance(level,body,tank,Direction.NORTH);CityReconstruction.advance(level,state,cycle+1,8);
                helper.assertTrue(job.complete()&&job.restored()==1&&MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))==3
                                &&count(destination,Items.BUCKET)==1&&count(destination,Items.WATER_BUCKET)==0
                                &&count(origin,Items.GOLD_INGOT)==5&&state.publicBalance(0)==treasury-27&&state.totalGold()==total
                                &&MunicipalWaterService.reading(server,fixture.shop.id()).available(),
                        "Original cistern refill restores the retail allocation with one retained empty bucket and conserved internal money");
                CityReconstruction.advance(level,state,cycle+1,8);
                helper.assertTrue(state.publicBalance(0)==treasury-27&&count(destination,Items.BUCKET)==1,"Repeated processing cannot pay or fill again");
            }finally{body.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void municipalRainCollectionRejectsPartialLavaAndInsufficientStorage(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                true,true,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var rain=MunicipalRainCollector.position(source);author(level,source,rain);
            var stock=locker(level,source);stock.clearContent();
            Method collect=Class.forName("com.huntersandgates.citylife.MunicipalRainSupply").getDeclaredMethod("collect",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class);
            collect.setAccessible(true);
            long total=state.totalGold(),treasury=state.publicBalance(0);
            stock.setItem(0,new ItemStack(Items.BUCKET));
            for(var rejected:new net.minecraft.world.level.block.state.BlockState[]{Blocks.CAULDRON.defaultBlockState(),
                    Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,2),Blocks.LAVA_CAULDRON.defaultBlockState(),Blocks.STONE.defaultBlockState()}){
                level.setBlock(rain,rejected,3);
                helper.assertTrue(!(boolean)collect.invoke(null,level,state,source)&&level.getBlockState(rain).equals(rejected)
                                &&count(stock,Items.BUCKET)==1&&count(stock,Items.WATER_BUCKET)==0,
                        "Unfilled, foreign or changed native collector preserves exact bucket and block");
            }
            var full=Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3);
            level.setBlock(rain,full,3);var custom=new ItemStack(Items.BUCKET);
            custom.set(DataComponents.CUSTOM_NAME,Component.literal("Private bucket"));
            stock.setItem(0,custom);
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source)&&ItemStack.matches(stock.getItem(0),custom)
                            &&level.getBlockState(rain).equals(full),"Component-bearing bucket cannot be converted by municipal stock");
            for(int i=0;i<stock.getContainerSize();i++)stock.setItem(i,new ItemStack(Items.COBBLESTONE,64));
            stock.setItem(0,new ItemStack(Items.BUCKET,2));
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source)&&count(stock,Items.BUCKET)==2
                            &&level.getBlockState(rain).equals(full),"Full stock with stacked input cannot discard a remainder or drain water");
            stock.setItem(0,new ItemStack(Items.BUCKET));
            // Direct component transaction; assigned worker attendance is exercised separately above.
            helper.assertTrue((boolean)collect.invoke(null,level,state,source)&&stock.getItem(0).is(Items.WATER_BUCKET)
                            &&level.getBlockState(rain).is(Blocks.CAULDRON)&&count(stock,Items.COBBLESTONE)==26*64,
                    "One consumed input frees its own exact output slot; unrelated stock is untouched");
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source)&&count(stock,Items.WATER_BUCKET)==1
                            &&state.totalGold()==total&&state.publicBalance(0)==treasury,"Empty tank and replay cannot mint another water bucket or money");
        }
        helper.succeed();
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
        var feet=p.relative(side,2);
        level.setBlock(feet.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        for(int h=0;h<2;h++)for(int d=1;d<=2;d++)level.setBlock(p.relative(side,d).above(h),Blocks.AIR.defaultBlockState(),3);
        body.setPos(Vec3.atBottomCenterOf(feet));
    }
}
