package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared finite inventory and explicitly positioned native endpoints.
 * Native recipe lookup is real; these components are not full traveled supply. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyBuildingProductionGameTests {
    private static final String BATCH="huntersgates_city_building_production";
    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void buildingInputsUseEveryExactRegisteredNativeRecipe(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCityLifeGameTests.Fixture(h,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)){
            var source=InfrastructureServer.planFor(f.level).orElseThrow().repairSupplier().orElseThrow();
            var locker=MunicipalRepairSupply.locker(source);author(f.level,source,locker);
            var stock=(BarrelBlockEntity)f.level.getBlockEntity(locker);var bench=bench(source);author(f.level,source,bench);
            var prepare=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod("prepare",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);prepare.setAccessible(true);
            var inputs=List.of(Items.IRON_INGOT,Items.SMOOTH_QUARTZ,Items.SMOOTH_STONE,Items.SMOOTH_QUARTZ,
                    Items.OAK_LOG,Items.OAK_PLANKS,Items.OAK_PLANKS,Items.OAK_PLANKS,Items.IRON_INGOT);
            var outputs=List.of(Items.IRON_DOOR,Items.SMOOTH_QUARTZ_SLAB,Items.SMOOTH_STONE_SLAB,Items.SMOOTH_QUARTZ_STAIRS,
                    Items.OAK_PLANKS,Items.OAK_STAIRS,Items.OAK_PRESSURE_PLATE,Items.CRAFTING_TABLE,Items.BUCKET);
            int[] used={6,3,3,6,1,6,2,4,3},made={3,6,6,4,4,4,1,1,1};long money=f.state.totalGold();
            for(int i=0;i<inputs.size();i++){
                stock.clearContent();stock.setItem(0,new ItemStack(inputs.get(i),used[i]));stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
                String key=BuiltInRegistries.ITEM.getKey(outputs.get(i)).toString();
                var batch=prepare.invoke(null,f.level,f.state,source,key);h.assertTrue(batch!=null,"Actual native recipe accepts exact construction pattern: "+key);
                var afterMethod=batch.getClass().getDeclaredMethod("after");afterMethod.setAccessible(true);
                @SuppressWarnings("unchecked") var after=(List<ItemStack>)afterMethod.invoke(batch);
                Item input=inputs.get(i),output=outputs.get(i);
                h.assertTrue(after.stream().filter(s->s.is(output)).mapToInt(ItemStack::getCount).sum()==made[i]
                        &&after.stream().noneMatch(s->s.is(input))&&after.get(4).is(Items.GOLD_INGOT)&&after.get(4).getCount()==5
                        &&stock.getItem(0).getCount()==used[i]&&f.state.totalGold()==money,
                        "Read-only recipe preflight accounts for every output and preserves stock and money: "+key);
                stock.setItem(0,new ItemStack(input,Math.max(0,used[i]-1)));
                h.assertTrue(prepare.invoke(null,f.level,f.state,source,key)==null,"Missing native input cannot be supplied by a recipe label: "+key);
            }
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void developmentEngineerCraftsFiniteDoorBatchBeforeOriginalPickup(GameTestHelper h)throws Exception{
        var constructor=Class.forName("com.huntersandgates.test.NativeSocietyDevelopmentWriteGameTests$Fixture").getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
        var fixture=(AutoCloseable)constructor.newInstance(h);ItemEntity retained=null;
        try(fixture){
            var level=(ServerLevel)read(fixture,"level");var state=(CityLifeState)read(fixture,"state");
            var source=(InfrastructurePlan.Facility)read(fixture,"source");var project=state.development();
            var worker=(CityLifeState.Civilian)read(fixture,"worker");var body=(Villager)read(fixture,"body");
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            var stock=(BarrelBlockEntity)read(fixture,"stock");var company=state.business(source.id());
            h.assertTrue(((Number)read(project,"cargoCount")).intValue()==1&&read(project,"cargoItem").equals("minecraft:iron_door"),"Original fixture has one actual carried door");
            // Explicit fixture handoff preserves that original item in a real
            // separate native drop. The additional six iron are declared input.
            retained=new ItemEntity(level,body.getX(),body.getY(),body.getZ(),new ItemStack(Items.IRON_DOOR));
            h.assertTrue(level.addFreshEntity(retained),"Original finite carried door remains a real separate fixture item");
            field(project,"cargoCount",0);field(project,"cargoItem","");
            stock.setItem(0,new ItemStack(Items.IRON_INGOT,6));stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            field(worker,"location",source.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var bench=bench(source);author(level,source,bench);
            var physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
            var inputDemand=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod("developmentInputDemand",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);inputDemand.setAccessible(true);
            h.assertTrue((int)inputDemand.invoke(null,level,state,source,"minecraft:iron_ingot")==6
                    &&(int)inputDemand.invoke(null,level,state,source,"minecraft:diamond")==0,"Only the original current recipe creates standing raw demand");
            long money=state.totalGold(),escrow=project.escrow(),cash=company.cash(),wages=company.totalWages(),gold=worker.gold();int cursor=project.cursor();
            stance(level,body,MunicipalRepairSupply.locker(source));physical.invoke(null,level,state,worker,body);
            h.assertTrue(count(stock,Items.IRON_INGOT)==6&&count(stock,Items.IRON_DOOR)==0,"Actual locker attendance cannot counterfeit native bench work");
            stance(level,body,bench);physical.invoke(null,level,state,worker,body);
            h.assertTrue(count(stock,Items.IRON_INGOT)==0&&count(stock,Items.IRON_DOOR)==3&&stock.getItem(4).getCount()==5
                    &&((Number)read(project,"cargoCount")).intValue()==0&&project.cursor()==cursor&&project.escrow()==escrow
                    &&state.totalGold()==money&&company.cash()==cash&&company.totalWages()==wages&&worker.gold()==gold,
                    "Real engineer bench attendance converts six ordinary iron to all three native doors, without construction or monetary credit");
            physical.invoke(null,level,state,worker,body);
            h.assertTrue(count(stock,Items.IRON_DOOR)==3&&((Number)read(project,"cargoCount")).intValue()==0,
                    "The finished batch cannot replay or be remotely collected from the bench");
            stance(level,body,MunicipalRepairSupply.locker(source));physical.invoke(null,level,state,worker,body);
            int cargo=((Number)read(project,"cargoCount")).intValue();
            h.assertTrue(cargo>0&&count(stock,Items.IRON_DOOR)+cargo==3&&retained.getItem().is(Items.IRON_DOOR)
                    &&retained.getItem().getCount()==1&&state.totalGold()==money&&project.cursor()==cursor&&project.escrow()==escrow,
                    "Separate actual pickup conserves the entire produced batch and the fixture's original door without premature placement or payment");
        }finally{if(retained!=null)retained.discard();}
        h.succeed();
    }
    private static BlockPos bench(InfrastructurePlan.Facility f){return new BlockPos(f.footprint().minX()+9,f.groundY()+1,f.footprint().maxZ()-4);}
    private static void author(ServerLevel level,InfrastructurePlan.Facility f,BlockPos p){level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),3);}
    private static void stance(ServerLevel level,Villager body,BlockPos endpoint){var p=endpoint.north(2);level.setBlock(p.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);level.setBlock(p,Blocks.AIR.defaultBlockState(),18);level.setBlock(p.above(),Blocks.AIR.defaultBlockState(),18);body.setPos(Vec3.atBottomCenterOf(p));}
    private static int count(BarrelBlockEntity b,Item item){int n=0;for(int i=0;i<b.getContainerSize();i++)if(b.getItem(i).is(item))n+=b.getItem(i).getCount();return n;}
    private static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
}
