package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite native recipe and explicitly positioned original work components.
 * SHOP table and HOUSE plate retain actual current development demand. The
 * stair case covers the bounded recipe kernel only: no enrolled project
 * currently requests park benches. No logging, journey or regional supply claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyLumberProductionGameTests {
    private static final String BATCH="huntersgates_current_lumber_prerequisites";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void currentShopTableUsesOneActualLogThenOriginalPickup(GameTestHelper h)throws Exception{
        try(var f=new Endpoint(h,false)){
            f.atBench();
            h.assertTrue(!f.available(),"Missing native logs and planks cannot satisfy the current table request");
            f.stock.setItem(0,new ItemStack(Items.OAK_LOG));f.stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development(f.target.id());
            h.assertTrue(!f.produce(copy,f.product)&&f.count(Items.OAK_LOG)==1&&f.count(Items.OAK_PLANKS)==0,
                    "A copied project cannot authorize a prerequisite on the real supplier");
            h.assertTrue(!f.produce(f.project,"minecraft:oak_stairs")&&f.count(Items.OAK_LOG)==1,
                    "An unrelated recipe cannot substitute for the actual current table step");
            field(f.state,"reconstructionCommit",true);
            try{h.assertTrue(!f.produce(f.project,f.product)&&f.count(Items.OAK_LOG)==1,
                    "The original shared commit boundary also excludes prerequisite processing");}
            finally{field(f.state,"reconstructionCommit",false);}
            f.atLocker();f.work();
            h.assertTrue(f.count(Items.OAK_LOG)==1&&f.count(Items.OAK_PLANKS)==0&&f.cargo()==0,
                    "Locker attendance cannot stand in for the original native bench");
            f.atBench();f.work();
            h.assertTrue(f.count(Items.OAK_LOG)==0&&f.count(Items.OAK_PLANKS)==4&&f.count(Items.CRAFTING_TABLE)==0&&f.cargo()==0,
                    "One actual log becomes the entire registered four-plank batch, with no recursive final craft");
            f.work();
            h.assertTrue(f.count(Items.OAK_PLANKS)==0&&f.count(Items.CRAFTING_TABLE)==1&&f.cargo()==0,
                    "A separate owner call consumes exactly four native planks for the current table");
            h.assertTrue(f.stock.getItem(8).isEmpty(),"The additional declared log has its own empty native slot");
            f.stock.setItem(8,new ItemStack(Items.OAK_LOG));f.work();
            h.assertTrue(f.count(Items.OAK_LOG)==1&&f.count(Items.CRAFTING_TABLE)==1&&f.count(Items.OAK_PLANKS)==0,
                    "Existing finished table stock wins over another declared log and prevents extra output");
            f.atLocker();f.work();
            h.assertTrue(f.cargo()==1&&f.cargoItem().equals(f.product)&&f.count(Items.CRAFTING_TABLE)==0
                    &&f.count(Items.OAK_LOG)==1&&f.retained.getItem().is(Items.CRAFTING_TABLE)&&f.retained.getItem().getCount()==1,
                    "Original physical pickup moves only the produced table while retaining both separate fixture inputs");
            f.assertUnpaid();
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void currentHousePlateRetainsEveryUnusedNativePlank(GameTestHelper h)throws Exception{
        try(var f=new Endpoint(h,true)){
            f.stock.setItem(0,new ItemStack(Items.OAK_LOG));f.stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));f.atBench();
            f.work();h.assertTrue(f.count(Items.OAK_LOG)==0&&f.count(Items.OAK_PLANKS)==4&&f.count(Items.OAK_PRESSURE_PLATE)==0,
                    "The current house plate permits one real registered log-to-plank batch only");
            f.work();h.assertTrue(f.count(Items.OAK_PLANKS)==2&&f.count(Items.OAK_PRESSURE_PLATE)==1&&f.cargo()==0,
                    "The original plate recipe consumes two of four planks and preserves the remaining two");
            f.work();h.assertTrue(f.count(Items.OAK_PLANKS)==2&&f.count(Items.OAK_PRESSURE_PLATE)==1,
                    "Finished plate stock prevents another final recipe from consuming its retained remainder");
            f.atLocker();f.work();
            h.assertTrue(f.cargo()==1&&f.cargoItem().equals(f.product)&&f.count(Items.OAK_PRESSURE_PLATE)==0
                    &&f.count(Items.OAK_PLANKS)==2&&f.retained.getItem().is(Items.LIGHT_BLUE_BED)&&f.retained.getItem().getCount()==1,
                    "Actual house pickup conserves one plate, two leftover planks and the separately retained original bed");
            f.assertUnpaid();
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void existingCurrentRecipeInputsWinOverAnotherLogBatch(GameTestHelper h)throws Exception{
        try(var f=new Endpoint(h,false)){
            f.stock.setItem(0,new ItemStack(Items.OAK_LOG));f.stock.setItem(1,new ItemStack(Items.OAK_PLANKS,4));
            f.stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));f.atBench();f.work();
            h.assertTrue(f.count(Items.OAK_LOG)==1&&f.count(Items.OAK_PLANKS)==0&&f.count(Items.CRAFTING_TABLE)==1&&f.cargo()==0,
                    "Enough existing planks execute the current final native recipe before any log conversion");
            h.assertTrue(!f.available()&&!f.produce(f.project,f.product)&&f.count(Items.OAK_LOG)==1,
                    "A completed available product closes the prerequisite and final recipe admission");
            f.assertUnpaid();
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void nativeStairKernelMergesTwoFullPlankBatchesWithoutLosingRemainder(GameTestHelper h)throws Exception{
        try(var original=new NativeSocietyCityLifeGameTests.Fixture(h,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)){
            var level=original.level;var state=original.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            author(level,source,MunicipalRepairSupply.locker(source));author(level,source,bench(source));
            var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
            h.assertTrue(stock!=null&&stock.isEmpty(),"The recipe-kernel component starts with an empty original native barrel");
            var next=production("nextBatch",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
            h.assertTrue(next.invoke(null,level,state,source,"minecraft:oak_stairs")==null,
                    "A finite stair pattern does not create its missing logs");
            stock.setItem(0,new ItemStack(Items.OAK_LOG,2));stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            long money=state.totalGold();int[][] expected={{1,4,0},{0,8,0},{0,2,4}};
            for(int[] row:expected){
                var batch=next.invoke(null,level,state,source,"minecraft:oak_stairs");
                h.assertTrue(batch!=null,"Actual bounded recipe inputs admit the next original native batch");
                var commit=production("commit",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,batch.getClass());
                h.assertTrue((boolean)commit.invoke(null,level,state,source,batch)
                        &&count(stock,Items.OAK_LOG)==row[0]&&count(stock,Items.OAK_PLANKS)==row[1]&&count(stock,Items.OAK_STAIRS)==row[2]
                        &&count(stock,Items.GOLD_INGOT)==5&&state.totalGold()==money,
                        "Each native recipe kernel commit preserves every full batch and unrelated item without money: "+java.util.Arrays.toString(row));
            }
            h.assertTrue(next.invoke(null,level,state,source,"minecraft:oak_stairs")==null
                    &&count(stock,Items.OAK_STAIRS)==4&&count(stock,Items.OAK_PLANKS)==2,
                    "Finished native stairs stop the kernel while two real leftover planks remain");
        }h.succeed();
    }

    private static final class Endpoint implements AutoCloseable {
        final GameTestHelper h;final AutoCloseable original;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility source,target;final CityLifeState.DevelopmentProject project;
        final CityLifeState.Civilian worker;final CityLifeState.Business company;final BarrelBlockEntity stock;final Villager body;
        final String product;final Method physical;ItemEntity retained;
        final long money,escrow,cash,wages,gold;final int cursor;
        Endpoint(GameTestHelper h,boolean house)throws Exception{
            this.h=h;String type="com.huntersandgates.test."+(house?"NativeSocietyHousingConstructionGameTests$Fixture":"NativeSocietyDevelopmentWriteGameTests$Fixture");
            var constructor=Class.forName(type).getDeclaredConstructor(GameTestHelper.class,house?boolean.class:Item.class);constructor.setAccessible(true);
            original=(AutoCloseable)constructor.newInstance(h,house?Boolean.FALSE:Items.CRAFTING_TABLE);
            try{
                level=(ServerLevel)read(original,"level");state=(CityLifeState)read(original,"state");source=(InfrastructurePlan.Facility)read(original,"source");target=(InfrastructurePlan.Facility)read(original,"target");
                project=(CityLifeState.DevelopmentProject)read(original,"project");worker=(CityLifeState.Civilian)read(original,"worker");company=state.business(source.id());
                stock=(BarrelBlockEntity)read(original,"stock");body=(Villager)read(original,"body");body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                String old=(String)read(project,"cargoItem");var oldItem=BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(old));
                h.assertTrue(cargo()==1&&stock.isEmpty(),"The reused finite prefix carries exactly one original native item");
                retained=new ItemEntity(level,body.getX(),body.getY(),body.getZ(),new ItemStack(oldItem));retained.setDefaultPickUpDelay();
                h.assertTrue(level.addFreshEntity(retained),"The original carried fixture input has separate actual native custody");
                field(project,"cargoCount",0);field(project,"cargoItem","");field(worker,"location",source.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
                author(level,source,bench(source));atBench();
                if(house){
                    var steps=DevelopmentBlueprint.steps(target);int plate=0;while(plate<steps.size()&&steps.get(plate).item()!=Items.OAK_PRESSURE_PLATE)plate++;
                    h.assertTrue(plate<steps.size()&&plate>=project.cursor(),"The original house has an unpaid later pressure-plate step");
                    var prefix=original.getClass().getDeclaredMethod("declarePrefix",GameTestHelper.class,InfrastructurePlan.Facility.class,CityLifeState.DevelopmentProject.class,List.class,int.class);prefix.setAccessible(true);
                    prefix.invoke(original,h,target,project,steps,plate);
                }
                var current=DevelopmentBlueprint.steps(target).get(project.cursor());product=BuiltInRegistries.ITEM.getKey(current.item()).toString();
                h.assertTrue(current.item()==(house?Items.OAK_PRESSURE_PLATE:Items.CRAFTING_TABLE)&&stock.isEmpty(),
                        "Declared original paid prefix leaves this exact native work product current and no hidden source inputs");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                money=state.totalGold();escrow=project.escrow();cash=company.cash();wages=company.totalWages();gold=worker.gold();cursor=project.cursor();
            }catch(Exception|Error failure){if(retained!=null)retained.discard();original.close();throw failure;}
        }
        void atBench()throws Exception{stance(bench(source),MunicipalRepairSupply.locker(source));}
        void atLocker()throws Exception{stance(MunicipalRepairSupply.locker(source),bench(source));}
        private void stance(BlockPos endpoint,BlockPos other)throws Exception{
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            var present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
            boolean found=false;var box=source.footprint();
            for(int z=box.minZ();z<=box.maxZ()&&!found;z++)for(int x=box.minX();x<=box.maxX()&&!found;x++){
                var feet=new BlockPos(x,source.groundY()+1,z);if(!(boolean)safe.invoke(null,level,feet,body))continue;
                body.setPos(Vec3.atBottomCenterOf(feet));
                found=(boolean)present.invoke(null,level,body,source,endpoint)&&!(boolean)present.invoke(null,level,body,source,other);
            }
            h.assertTrue(found,"Explicit endpoint component has original supported native attendance at only the intended station");
        }
        void work()throws Exception{physical.invoke(null,level,state,worker,body);}
        boolean available()throws Exception{return (boolean)production("available",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class).invoke(null,level,state,source,product);}
        boolean produce(CityLifeState.DevelopmentProject request,String wanted)throws Exception{return (boolean)production("produceDevelopment",ServerLevel.class,CityLifeState.class,CityLifeState.DevelopmentProject.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,String.class).invoke(null,level,state,request,source,worker,wanted);}
        int cargo()throws Exception{return ((Number)read(project,"cargoCount")).intValue();}String cargoItem()throws Exception{return (String)read(project,"cargoItem");}
        int count(Item item){return NativeSocietyLumberProductionGameTests.count(stock,item);}
        void assertUnpaid(){h.assertTrue(project.cursor()==cursor&&project.escrow()==escrow&&state.totalGold()==money
                &&company.cash()==cash&&company.totalWages()==wages&&worker.gold()==gold&&count(Items.GOLD_INGOT)==5,
                "Processing and pickup preserve paid prefix, escrow, provider, worker and all unrelated finite items");}
        @Override public void close()throws Exception{try{if(retained!=null)retained.discard();}finally{original.close();}}
    }
    private static Method production(String name,Class<?>...types)throws Exception{var method=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod(name,types);method.setAccessible(true);return method;}
    private static BlockPos bench(InfrastructurePlan.Facility f){return new BlockPos(f.footprint().minX()+9,f.groundY()+1,f.footprint().maxZ()-4);}
    private static void author(ServerLevel level,InfrastructurePlan.Facility f,BlockPos at){level.setBlock(at,ModernFacilityTemplates.block(f,at.getX(),at.getY(),at.getZ()),3);}
    private static int count(BarrelBlockEntity stock,Item item){int n=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(item))n+=stock.getItem(i).getCount();return n;}
    private static Object read(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
