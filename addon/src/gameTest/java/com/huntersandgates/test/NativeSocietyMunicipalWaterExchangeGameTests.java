package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native callback/custody components for every supported saved supply
 * layout. Direct transaction calls here do not claim natural worker travel. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalWaterExchangeGameTests {
    private static final String BATCH="huntersgates_municipalwaterexchange";
    private static final List<String> POLICIES=List.of(InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY,
            InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY,InfrastructurePlan.RESERVE_SUPPLIER_TEMPLATE_POLICY);
    private record Source(BlockPos cell,BlockPos attended,BlockState empty){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void upstreamWaterCallbackReturnsOnlyVerifiedOutputAndBlocksNestedWork(GameTestHelper helper)throws Exception{
        for(var policy:POLICIES)try(var fixture=fixture(helper,policy)){
            var level=fixture.level;var state=fixture.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var target=authorSupply(level,source);var stock=stock(level,source);
            var collect=collection();long money=state.totalGold(),treasury=state.publicBalance(0);
            long cycle=CityLifeService.cycle(level.getServer());
            boolean[] fired={false},nestedDenied={false};
            Consumer<NeighborNotifyEvent> callback=event->{
                if(fired[0]||event.getLevel()!=level||!event.getPos().equals(target.cell())
                        ||!level.getBlockState(target.cell()).equals(target.empty()))return;
                fired[0]=true;
                try{
                    nestedDenied[0]=!(boolean)collect.invoke(null,level,state,source,target.attended())
                            &&CityReconstruction.advance(level,state,cycle+1,8)==0;
                }catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
                throw new IllegalStateException("Declared upstream water callback failure");
            };
            Throwable caught=null;NeoForge.EVENT_BUS.addListener(NeighborNotifyEvent.class,callback);
            try{collect.invoke(null,level,state,source,target.attended());}
            catch(InvocationTargetException failure){caught=failure.getCause();}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            helper.assertTrue(fired[0]&&caught!=null&&nestedDenied[0]
                    &&level.getBlockState(target.cell()).equals(target.empty()),
                    policy+": actual completed native write survives throwing callback and denies nested work");
            helper.assertTrue(stock.getItem(0).is(Items.WATER_BUCKET)&&stock.getItem(0).getCount()==1
                    &&stock.getItem(4).is(Items.GOLD_INGOT)&&stock.getItem(4).getCount()==5
                    &&state.totalGold()==money&&state.publicBalance(0)==treasury,
                    policy+": only verified filled bucket returns, with unchanged unrelated stock and accounts");
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,target.attended()),
                    policy+": filled stock and absent input cannot replay the transaction");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void upstreamForeignReplacementNeverRefundsOrInventsWater(GameTestHelper helper)throws Exception{
        for(var policy:POLICIES)try(var fixture=fixture(helper,policy)){
            var level=fixture.level;var state=fixture.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var target=authorSupply(level,source);var stock=stock(level,source);
            var collect=collection();long money=state.totalGold(),treasury=state.publicBalance(0);
            boolean[] fired={false};
            Consumer<NeighborNotifyEvent> callback=event->{
                if(fired[0]||event.getLevel()!=level||!event.getPos().equals(target.cell())
                        ||!level.getBlockState(target.cell()).equals(target.empty()))return;
                fired[0]=true;level.setBlock(target.cell(),Blocks.STONE.defaultBlockState(),3);
            };
            boolean completed;NeoForge.EVENT_BUS.addListener(NeighborNotifyEvent.class,callback);
            try{completed=(boolean)collect.invoke(null,level,state,source,target.attended());}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            helper.assertTrue(fired[0]&&!completed&&level.getBlockState(target.cell()).is(Blocks.STONE)
                    &&stock.getItem(0).isEmpty()&&stock.getItem(4).getCount()==5
                    &&state.totalGold()==money&&state.publicBalance(0)==treasury,
                    policy+": changed native state keeps its reserved input, preserves foreign block and grants no water or fee");
            helper.assertTrue(!(boolean)collect.invoke(null,level,state,source,target.attended())&&stock.getItem(0).isEmpty(),
                    policy+": an unknown transfer cannot be replayed as free input");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void legacyFullSupplyVesselRepairReloadsDryForEverySavedLayout(GameTestHelper helper)throws Exception{
        for(var policy:POLICIES)try(var fixture=fixture(helper,policy)){
            var level=fixture.level;var state=fixture.state;
            var source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var vessel=source.municipalRainSupplier()?MunicipalRainCollector.position(source):MunicipalWaterReservoir.cells(source).getFirst();
            long cycle=CityLifeService.cycle(level.getServer());
            // An actual old save may have recorded the full cauldron before
            // contents were distinguished from the repairable vessel.
            var constructor=CityLifeState.RepairJob.class.getDeclaredConstructor(UUID.class,String.class,List.class,long.class);
            constructor.setAccessible(true);var id=UUID.randomUUID();
            var record=new CityLifeState.RepairBlock(new CityLifeState.Position(vessel.getX(),vessel.getY(),vessel.getZ()),
                    "minecraft:water_cauldron",Map.of("level","3"));
            var job=(CityLifeState.RepairJob)constructor.newInstance(id,source.id(),List.of(record),cycle);
            var field=CityLifeState.class.getDeclaredField("repairs");field.setAccessible(true);
            @SuppressWarnings("unchecked") var jobs=(Map<UUID,CityLifeState.RepairJob>)field.get(state);jobs.put(id,job);
            var saved=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            fixture.carrier.hg$setServices(saved.hg$getServices());var restored=saved.hg$getServices().cityLife();
            long money=restored.totalGold(),treasury=restored.publicBalance(0);
            level.setBlock(vessel,Blocks.AIR.defaultBlockState(),3);
            CityReconstruction.advance(level,restored,cycle+1,8);
            var retained=restored.repairs().stream().filter(j->j.id().equals(id)).findFirst().orElseThrow();
            helper.assertTrue(level.getBlockState(vessel).is(Blocks.CAULDRON)&&retained.complete()&&retained.restored()==1
                    &&restored.publicBalance(0)==treasury-1&&restored.totalGold()==money,
                    policy+": original owner reload repairs the empty vessel without restoring saved water contents");
        }
        helper.succeed();
    }

    private static NativeSocietyCityLifeGameTests.Fixture fixture(GameTestHelper helper,String policy)throws Exception{
        return new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                policy,FacilityKind.GOVERNMENT);
    }
    private static Method collection()throws Exception{
        var method=Class.forName("com.huntersandgates.citylife.MunicipalWaterSupply").getDeclaredMethod("collectAt",
                ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,BlockPos.class);
        method.setAccessible(true);return method;
    }
    private static Source authorSupply(ServerLevel level,InfrastructurePlan.Facility facility){
        if(facility.municipalReserveSupplier()){
            for(var cell:MunicipalReserveIntake.waterCells(facility))for(var side:Direction.values())author(level,facility,cell.relative(side));
            for(var cell:MunicipalReserveIntake.waterCells(facility))author(level,facility,cell);
            author(level,facility,MunicipalRainCollector.position(facility));
            author(level,facility,MunicipalReserveIntake.pump(facility));author(level,facility,MunicipalReserveIntake.power(facility));
            return new Source(MunicipalReserveIntake.waterCells(facility).getFirst(),MunicipalReserveIntake.pump(facility),Blocks.AIR.defaultBlockState());
        }
        var cell=facility.municipalRainSupplier()?MunicipalRainCollector.position(facility):MunicipalWaterReservoir.cells(facility).getFirst();
        level.setBlock(cell,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),3);
        return new Source(cell,cell,Blocks.CAULDRON.defaultBlockState());
    }
    private static BarrelBlockEntity stock(ServerLevel level,InfrastructurePlan.Facility facility){
        var pos=MunicipalRepairSupply.locker(facility);author(level,facility,pos);
        var barrel=(BarrelBlockEntity)level.getBlockEntity(pos);barrel.clearContent();
        barrel.setItem(0,new ItemStack(Items.BUCKET));barrel.setItem(4,new ItemStack(Items.GOLD_INGOT,5));return barrel;
    }
    private static void author(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos pos){
        level.setBlock(pos,ModernFacilityTemplates.block(facility,pos.getX(),pos.getY(),pos.getZ()),3);
    }
}
