package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native finite-inventory transaction components. These deliberately invoke
 * the private furnace transfer boundary; they do not claim native smelting
 * time, live repair authorization, worker travel or process persistence. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRawSupplyCustodyGameTests {
    private static final String BATCH="huntersgates_rawsupplycustody";
    private static final class DeclaredFailure extends IllegalStateException {
        DeclaredFailure(){super("Declared native furnace custody callback");}
    }
    private static final class ProbedBarrel extends BarrelBlockEntity {
        Runnable callback,readCallback;
        int watched=-1,readSlot=-1,readAt,reads;
        boolean before,fired;
        ProbedBarrel(BlockPos pos,BlockState state){super(pos,state);}
        @Override public ItemStack getItem(int slot){
            if(slot==readSlot&&readCallback!=null&&++reads==readAt){
                var run=readCallback;readCallback=null;run.run();
            }
            return super.getItem(slot);
        }
        @Override public void setItem(int slot,ItemStack stack){
            var run=slot==watched?callback:null;
            if(run!=null){callback=null;fired=true;if(before)run.run();}
            super.setItem(slot,stack);
            if(run!=null&&!before)run.run();
        }
    }
    private static final class ProbedFurnace extends FurnaceBlockEntity {
        Runnable callback;
        int watched=-1,dirtyWrites;
        boolean before,fired;
        ProbedFurnace(BlockPos pos,BlockState state){super(pos,state);}
        @Override public void setItem(int slot,ItemStack stack){
            var run=slot==watched?callback:null;
            if(run!=null){callback=null;fired=true;if(before)run.run();}
            super.setItem(slot,stack);
            if(run!=null&&!before)run.run();
        }
        @Override public void setChanged(){dirtyWrites++;super.setChanged();}
    }
    private static final class Transfer implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan.Facility source;
        final ProbedBarrel stock;
        final ProbedFurnace furnace;
        final Method operation;
        final Object task;
        @SuppressWarnings({"unchecked","rawtypes"}) Transfer(GameTestHelper helper)throws Exception{
            fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,
                    InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT);
            level=fixture.level;state=fixture.state;
            source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var stockPos=MunicipalRepairSupply.locker(source);var machinePos=MunicipalOreYard.furnace(source);
            var stockState=ModernFacilityTemplates.block(source,stockPos.getX(),stockPos.getY(),stockPos.getZ());
            var machineState=ModernFacilityTemplates.block(source,machinePos.getX(),machinePos.getY(),machinePos.getZ());
            helper.assertTrue(stockState!=null&&stockState.is(Blocks.BARREL)
                    &&machineState!=null&&machineState.is(Blocks.FURNACE),"Original owned workshop supplies actual native storage and machine");
            level.setBlock(stockPos,stockState,3);level.setBlock(machinePos,machineState,3);
            stock=new ProbedBarrel(stockPos,stockState);furnace=new ProbedFurnace(machinePos,machineState);
            level.setBlockEntity(stock);level.setBlockEntity(furnace);
            stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
            var taskType=Class.forName(raw.getName()+"$Task");var kindType=Class.forName(raw.getName()+"$Kind");
            var constructor=taskType.getDeclaredConstructor(kindType,BlockPos.class,MunicipalOreYard.Cell.class,Item.class,int.class);
            constructor.setAccessible(true);
            task=constructor.newInstance(Enum.valueOf((Class)kindType,"FURNACE"),machinePos,null,Items.RAW_COPPER,9);
            operation=raw.getDeclaredMethod("furnaceWork",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,taskType);
            operation.setAccessible(true);
        }
        boolean work()throws Exception{return (boolean)operation.invoke(null,level,state,source,task);}
        boolean nested(){try{return work();}catch(Exception failure){throw new AssertionError(failure);}}
        Throwable failure()throws Exception{
            try{work();return null;}catch(InvocationTargetException failure){return failure.getCause();}
        }
        boolean guarded()throws Exception{
            var field=CityLifeState.class.getDeclaredField("reconstructionCommit");field.setAccessible(true);return field.getBoolean(state);
        }
        @Override public void close()throws Exception{fixture.close();}
    }
    private static int count(Container inventory,Item item){
        int total=0;for(int slot=0;slot<inventory.getContainerSize();slot++)
            if(inventory.getItem(slot).is(item))total+=inventory.getItem(slot).getCount();
        return total;
    }
    private static int total(Transfer f,Item item){return count(f.stock,item)+count(f.furnace,item);}
    private static void accounts(GameTestHelper helper,Transfer f,long money,long treasury)throws Exception{
        helper.assertTrue(f.stock.getItem(4).is(Items.GOLD_INGOT)&&f.stock.getItem(4).getCount()==5
                &&f.state.totalGold()==money&&f.state.publicBalance(0)==treasury&&!f.guarded(),
                "Original unrelated stock and public accounts remain unchanged; shared guard is released");
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void furnaceOutputCallbacksPreserveOneCustodyAndRejectNestedWork(GameTestHelper helper)throws Exception{
        for(boolean before:List.of(false,true))try(var f=new Transfer(helper)){
            f.furnace.setItem(2,new ItemStack(Items.COPPER_INGOT,8));f.furnace.dirtyWrites=0;
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
            boolean[] nestedDenied={false};
            f.stock.watched=0;f.stock.before=before;f.stock.callback=()->{
                nestedDenied[0]=!f.nested()&&CityReconstruction.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer())+1,8)==0;
                throw new DeclaredFailure();
            };
            var failure=f.failure();
            helper.assertTrue(f.stock.fired&&failure instanceof DeclaredFailure&&nestedDenied[0]
                    &&total(f,Items.COPPER_INGOT)==8&&f.furnace.dirtyWrites>0,
                    "Throwing output callback cannot replay collection: stock="+count(f.stock,Items.COPPER_INGOT)
                            +", furnace="+count(f.furnace,Items.COPPER_INGOT)+", nestedDenied="+nestedDenied[0]
                            +", dirtyWrites="+f.furnace.dirtyWrites);
            helper.assertTrue(count(f.stock,Items.COPPER_INGOT)==(before?0:8)
                    &&count(f.furnace,Items.COPPER_INGOT)==(before?8:0),
                    "Only an unpublished transfer is refunded; a completed destination retains the sole output");
            accounts(helper,f,money,treasury);
            helper.assertTrue(f.work()==before&&count(f.stock,Items.COPPER_INGOT)==8&&f.furnace.getItem(2).isEmpty(),
                    "Normal retry collects only actual remaining furnace output");
            accounts(helper,f,money,treasury);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void furnacePartialOutputKeepsUncollectedRemainderInNativeMachine(GameTestHelper helper)throws Exception{
        try(var f=new Transfer(helper)){
            f.stock.setItem(0,new ItemStack(Items.COPPER_INGOT,61));
            f.furnace.setItem(2,new ItemStack(Items.COPPER_INGOT,8));
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
            f.stock.watched=0;f.stock.callback=()->{throw new DeclaredFailure();};
            helper.assertTrue(f.failure() instanceof DeclaredFailure&&f.stock.fired
                    &&f.stock.getItem(0).getCount()==64&&f.furnace.getItem(2).getCount()==5
                    &&total(f,Items.COPPER_INGOT)==69,
                    "An interrupted partial-stack transfer leaves exactly the five uncollected ingots in the furnace");
            accounts(helper,f,money,treasury);
            helper.assertTrue(f.work()&&f.stock.getItem(0).getCount()==64&&f.stock.getItem(1).getCount()==5
                    &&f.furnace.getItem(2).isEmpty()&&total(f,Items.COPPER_INGOT)==69,
                    "The next ordinary transfer collects only that native remainder");
            accounts(helper,f,money,treasury);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void furnaceInputAndFuelCallbacksCannotDuplicateReservedStock(GameTestHelper helper)throws Exception{
        for(int watched:List.of(0,1))for(boolean before:List.of(true,false))try(var f=new Transfer(helper)){
            f.stock.setItem(2,new ItemStack(Items.RAW_COPPER,3));f.stock.setItem(3,new ItemStack(Items.RAW_COPPER,5));
            f.stock.setItem(5,new ItemStack(Items.COAL,2));
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
            boolean[] nestedDenied={false};
            f.furnace.watched=watched;f.furnace.before=before;f.furnace.callback=()->{
                nestedDenied[0]=!f.nested();throw new DeclaredFailure();
            };
            helper.assertTrue(f.failure() instanceof DeclaredFailure&&f.furnace.fired&&nestedDenied[0]
                    &&total(f,Items.RAW_COPPER)==8&&total(f,Items.COAL)==2&&total(f,Items.COPPER_INGOT)==0,
                    "Input/fuel exceptions retain exact finite material custody without creating a cooked result");
            if(watched==0)helper.assertTrue(count(f.furnace,Items.RAW_COPPER)==(before?0:3)
                            &&count(f.furnace,Items.COAL)==0,
                    "First raw slot is either retained at source or uniquely delivered before fuel handling");
            else helper.assertTrue(count(f.furnace,Items.RAW_COPPER)==8
                            &&count(f.furnace,Items.COAL)==(before?0:1),
                    "Both real raw slots load before the separately reserved fuel");
            accounts(helper,f,money,treasury);
            f.work();
            helper.assertTrue(total(f,Items.RAW_COPPER)==8&&total(f,Items.COAL)==2
                    &&f.furnace.getItem(0).is(Items.RAW_COPPER)&&f.furnace.getItem(1).is(Items.COAL)
                    &&f.furnace.getItem(2).isEmpty(),"Retry supplies the native furnace without advancing its cooking clock");
            accounts(helper,f,money,treasury);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void furnacePreflightForeignRemovalNeverRecreatesUnreservedInput(GameTestHelper helper)throws Exception{
        try(var f=new Transfer(helper)){
            f.stock.setItem(2,new ItemStack(Items.RAW_COPPER,8));f.stock.setItem(5,new ItemStack(Items.COAL));
            var foreignPos=f.stock.getBlockPos().offset(0,0,2);
            f.level.setBlock(foreignPos,Blocks.BARREL.defaultBlockState(),3);
            var foreign=(BarrelBlockEntity)f.level.getBlockEntity(foreignPos);foreign.clearContent();
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
            // Two snapshots precede the final unchanged-inventory check.
            // The third read throws before this transfer attempts a setter.
            f.stock.readSlot=2;f.stock.readAt=3;f.stock.readCallback=()->{
                foreign.setItem(0,f.stock.removeItemNoUpdate(2));throw new DeclaredFailure();
            };
            helper.assertTrue(f.failure() instanceof DeclaredFailure&&f.stock.readCallback==null
                    &&foreign.getItem(0).is(Items.RAW_COPPER)&&foreign.getItem(0).getCount()==8
                    &&total(f,Items.RAW_COPPER)==0&&f.furnace.getItem(0).isEmpty()&&f.stock.getItem(5).getCount()==1,
                    "A preflight callback's foreign removal is retained without refunding input this transfer never reserved");
            accounts(helper,f,money,treasury);
            helper.assertTrue(!f.work()&&foreign.getItem(0).getCount()==8&&total(f,Items.RAW_COPPER)==0,
                    "Retry cannot claim the separately retained foreign input");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=300)
    public static void furnaceFullCapacityAndCustomComponentsKeepOriginalDenials(GameTestHelper helper)throws Exception{
        try(var f=new Transfer(helper)){
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
            for(int slot=0;slot<f.stock.getContainerSize();slot++)if(slot!=4)f.stock.setItem(slot,new ItemStack(Items.GOLD_INGOT,64));
            f.stock.setItem(0,new ItemStack(Items.COPPER_INGOT,63));f.furnace.setItem(2,new ItemStack(Items.COPPER_INGOT,2));
            helper.assertTrue(!f.work()&&f.stock.getItem(0).getCount()==63&&f.furnace.getItem(2).getCount()==2,
                    "One free unit cannot admit the original complete two-item output");
            f.stock.setItem(0,ItemStack.EMPTY);
            var named=new ItemStack(Items.COPPER_INGOT,2);named.set(DataComponents.CUSTOM_NAME,Component.literal("Owned native custom output"));
            f.furnace.setItem(2,named.copy());
            helper.assertTrue(!f.work()&&f.stock.getItem(0).isEmpty()&&ItemStack.matches(f.furnace.getItem(2),named),
                    "A component-bearing native output is never treated as ordinary municipal material");
            accounts(helper,f,money,treasury);
            f.furnace.setItem(2,ItemStack.EMPTY);f.stock.clearContent();f.stock.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            f.stock.setItem(2,new ItemStack(Items.RAW_COPPER,3));f.stock.setItem(3,new ItemStack(Items.RAW_COPPER,5));
            f.stock.setItem(5,new ItemStack(Items.COAL,2));
            helper.assertTrue(f.work()&&count(f.stock,Items.RAW_COPPER)==0&&f.furnace.getItem(0).getCount()==8
                    &&count(f.stock,Items.COAL)==1&&f.furnace.getItem(1).getCount()==1&&f.furnace.getItem(2).isEmpty(),
                    "Ordinary split inventory still loads the original eight-item raw batch and one real fuel");
            helper.assertTrue(!f.work()&&f.furnace.getItem(0).getCount()==8&&f.furnace.getItem(1).getCount()==1
                    &&f.furnace.getItem(2).isEmpty(),"Same-tick repetition cannot advance native furnace cooking");
            accounts(helper,f,money,treasury);
        }
        helper.succeed();
    }
}
