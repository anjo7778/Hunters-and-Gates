package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite endpoint components for the original native barrel notification
 * boundary. Existing authored prefix, explicit attendance and injected
 * notification faults do not certify walking, a full build or restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentInventoryGameTests {
    private static final String BATCH="huntersgates_city_development_inventory";
    private NativeSocietyDevelopmentInventoryGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void throwingPickupSettlesActualCargoBeforeSameProjectReentry(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var replacement=f.prepareReplacementPickup();f.installNotificationBarrel();
            h.assertTrue(f.stock.getItem(1).isEmpty(),"Declared replacement stock does not overwrite the returned original door");
            f.stock.setItem(1,new ItemStack(replacement.item(),2));
            var before=f.ledger();long changes=f.state.changes();f.original.data.setDirty(false);boolean[] fired={false};
            f.stock.callback=()->{
                fired[0]=true;
                h.assertTrue(f.guarded()&&f.cargo()==1&&count(f.stock,replacement.item())==1
                        &&count(f.stock,Items.IRON_DOOR)==1&&f.ledger().equals(before),
                        "Native pickup notification sees exactly one moved input in its original project, with no payment");
                f.assertSaved(1,0,false);f.work();
                h.assertTrue(f.cargo()==1&&count(f.stock,replacement.item())==1&&f.ledger().equals(before),
                        "Same-project reentry cannot collect the remaining actual source input");
                throw new NotificationFailure();
            };
            var caught=f.failure();
            h.assertTrue(fired[0]&&caught instanceof NotificationFailure&&f.cargo()==1
                    &&count(f.stock,replacement.item())==1&&count(f.stock,Items.IRON_DOOR)==1
                    &&f.ledger().equals(before)&&!f.guarded()&&f.state.changes()>changes&&f.original.data.isDirty(),
                    "An exceptional pickup retains exactly its removed input, dirties the existing save and releases the shared guard");
            f.assertSaved(1,0,false);f.record("pickup-throw",caught);
            f.atTarget(replacement);f.work();
            h.assertTrue(f.cargo()==0&&f.project.repairIndex()==-1&&f.project.cursor()==before.cursor()
                    &&f.project.escrow()==before.escrow()&&f.state.totalGold()==before.total()
                    &&f.state.publicBalance(f.source.countryId())==before.treasury()-1
                    &&f.company.cash()+f.company.totalWages()==before.cash()+before.wages()+1
                    &&f.company.totalWages()==before.wages()+45&&f.worker.gold()==before.workerGold()+45
                    &&count(f.stock,replacement.item())==1&&count(f.stock,Items.IRON_DOOR)==1
                    &&replacement.cells().stream().allMatch(c->DevelopmentBlueprint.matches(f.level.getBlockState(c.position()),c.state())),
                    "The next ordinary attended call can consume that same retained input for one original replacement fee and one wage");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void throwingPartialReturnRetainsOnlyTheUntransferredRemainder(GameTestHelper h)throws Exception{
        partialReturn(h,true);h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void callbackChangedFutureSlotIsPreservedBeforeTheRemainingReturn(GameTestHelper h)throws Exception{
        partialReturn(h,false);h.succeed();
    }

    private static void partialReturn(GameTestHelper h,boolean throwing)throws Exception{
        try(var f=new Fixture(h)){
            var item=f.prepareTwoItemReturn();f.installNotificationBarrel();
            int full=new ItemStack(item).getMaxStackSize();
            f.stock.setItem(0,new ItemStack(item,full-1));f.stock.setItem(2,new ItemStack(Items.DIAMOND));
            var before=f.ledger();long changes=f.state.changes();f.original.data.setDirty(false);boolean[] fired={false};
            f.stock.callback=()->{
                fired[0]=true;
                h.assertTrue(f.guarded()&&f.cargo()==1&&f.returning()&&f.project.repairIndex()==0
                        &&f.stock.getItem(0).getCount()==full&&f.ledger().equals(before),
                        "The first actual slot handoff reduces cargo before its native notification while retaining the unfinished receipt");
                f.assertSaved(1,0,true);f.work();
                // A distinct callback moves one already-declared actual item
                // into the next planned slot. No new material is generated.
                var foreign=f.stock.removeItem(2,1);h.assertTrue(foreign.is(Items.DIAMOND)&&foreign.getCount()==1,
                        "The changed slot uses one existing finite native diamond");
                f.stock.setItem(1,foreign);f.work();
                h.assertTrue(f.cargo()==1&&f.ledger().equals(before)&&count(f.stock,item)==full,
                        "Nested original work cannot replay the return or settle its remaining receipt");
                if(throwing)throw new NotificationFailure();
            };
            Throwable caught=null;if(throwing)caught=f.failure();else f.work();
            h.assertTrue(fired[0]&&(!throwing||caught instanceof NotificationFailure)&&f.cargo()==1
                    &&f.returning()&&f.project.repairIndex()==0&&count(f.stock,item)==full
                    &&f.stock.getItem(1).is(Items.DIAMOND)&&f.stock.getItem(2).isEmpty()
                    &&f.ledger().equals(before)&&!f.guarded()&&f.state.changes()>changes&&f.original.data.isDirty(),
                    "A notification failure or changed future slot preserves the installed input, foreign stack and only the untransferred cargo");
            f.assertSaved(1,0,true);f.record(throwing?"partial-return-throw":"partial-return-changed-slot",caught);
            f.work();
            h.assertTrue(f.cargo()==0&&!f.returning()&&f.project.repairIndex()==-1
                    &&count(f.stock,item)==full+1&&count(f.stock,Items.DIAMOND)==1
                    &&f.stock.getItem(1).is(Items.DIAMOND)&&f.ledger().equals(before)&&!f.guarded(),
                    "A later ordinary call returns only the actual remainder into newly preflighted space without overwriting the foreign slot");
            f.assertSaved(0,-1,false);f.work();
            h.assertTrue(f.cargo()==0&&count(f.stock,item)==full+1&&count(f.stock,Items.DIAMOND)==1&&f.ledger().equals(before),
                    "Subsequent pending repair work cannot duplicate the returned lot or any transfer payment");
        }
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void lastReturnedReplacementClearsItsReceiptBeforeThrowingNotification(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var replacement=(DevelopmentBlueprint.Step)f.call("prepareReplacement");
            // Explicit external restoration consumes one additional actual
            // native input; the original carried replacement remains owned.
            h.assertTrue(f.originalStock.getItem(0).isEmpty()&&count(f.originalStock,Items.IRON_DOOR)==1,
                    "The external input uses the actually emptied replacement slot and preserves the returned original door");
            f.originalStock.setItem(0,new ItemStack(replacement.item()));var external=f.originalStock.removeItem(0,1);
            h.assertTrue(external.is(replacement.item())&&external.getCount()==1
                    &&InfrastructureGeneration.placeDevelopmentStep(f.level,f.target,replacement),
                    "One separately declared finite native input restores the requested paid cell externally");
            external.shrink(1);h.assertTrue(external.isEmpty(),"The external restoration consumes its own real input");
            CityDevelopment.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer()));f.atSource();
            h.assertTrue(f.cargo()==1&&f.returning()&&f.project.repairIndex()==0,
                    "External restoration retains the original carried replacement and its saved return receipt");
            f.installNotificationBarrel();var before=f.ledger();long changes=f.state.changes();f.original.data.setDirty(false);boolean[] fired={false};
            f.stock.callback=()->{
                fired[0]=true;
                h.assertTrue(f.guarded()&&f.cargo()==0&&!f.returning()&&f.project.repairIndex()==-1
                        &&count(f.stock,replacement.item())==1&&count(f.stock,Items.IRON_DOOR)==1&&f.ledger().equals(before),
                        "The native setter installs the last returned item before its notification observes the cleared receipt");
                f.assertSaved(0,-1,false);f.work();
                h.assertTrue(f.cargo()==0&&count(f.stock,replacement.item())==1&&count(f.stock,Items.IRON_DOOR)==1,
                        "Same-project reentry cannot reopen the completed return or pick up the next door during its commit");
                throw new NotificationFailure();
            };
            var caught=f.failure();
            h.assertTrue(fired[0]&&caught instanceof NotificationFailure&&f.cargo()==0&&!f.returning()
                    &&f.project.repairIndex()==-1&&count(f.stock,replacement.item())==1&&count(f.stock,Items.IRON_DOOR)==1
                    &&f.ledger().equals(before)&&!f.guarded()&&f.state.changes()>changes&&f.original.data.isDirty(),
                    "A final-slot notification failure cannot retain both installed stock and a completed carried-item receipt");
            f.assertSaved(0,-1,false);f.record("final-return-throw",caught);f.work();
            h.assertTrue(f.cargo()==1&&read(f.project,"cargoItem").equals("minecraft:iron_door")
                    &&count(f.stock,Items.IRON_DOOR)==0&&count(f.stock,replacement.item())==1&&f.ledger().equals(before),
                    "The next ordinary call may collect the original returned door without replaying the completed replacement return");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void returnPreflightsCapacityForItsWholeActualLot(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var item=f.prepareTwoItemReturn();f.installNotificationBarrel();int full=new ItemStack(item).getMaxStackSize();
            f.stock.setItem(0,new ItemStack(item,full-1));
            for(int slot=1;slot<f.stock.getContainerSize();slot++)f.stock.setItem(slot,new ItemStack(Items.DIAMOND,64));
            var before=f.ledger();var slots=f.snapshot();boolean[] notified={false};f.stock.callback=()->notified[0]=true;
            f.work();
            h.assertTrue(!notified[0]&&f.cargo()==2&&f.returning()&&f.project.repairIndex()==0
                    &&f.sameSlots(slots)&&f.ledger().equals(before)&&!f.guarded(),
                    "One free item space cannot admit any part of a two-item return when the complete native lot has no capacity");
            f.assertSaved(2,0,true);f.record("return-capacity-denied",null);f.stock.callback=null;
        }h.succeed();
    }

    private static final class Fixture implements AutoCloseable{
        final Object delegate;final AutoCloseable owner;final NativeSocietyCityLifeGameTests.Fixture original;
        final GameTestHelper helper;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility target,source;final CityLifeState.DevelopmentProject project;
        final CityLifeState.Civilian worker;final CityLifeState.Business company;final Villager body;final Method physical;
        BarrelBlockEntity originalStock;NotificationBarrel stock;
        Fixture(GameTestHelper h)throws Exception{
            helper=h;var type=Class.forName(NativeSocietyDevelopmentCustodyGameTests.class.getName()+"$Fixture");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);delegate=constructor.newInstance(h);
            owner=(AutoCloseable)delegate;original=(NativeSocietyCityLifeGameTests.Fixture)read(delegate,"original");
            level=(ServerLevel)read(delegate,"level");state=(CityLifeState)read(delegate,"state");
            target=(InfrastructurePlan.Facility)read(delegate,"target");source=(InfrastructurePlan.Facility)read(delegate,"source");
            project=(CityLifeState.DevelopmentProject)read(delegate,"project");worker=(CityLifeState.Civilian)read(delegate,"worker");
            company=(CityLifeState.Business)read(delegate,"company");body=(Villager)read(delegate,"body");
            physical=(Method)read(delegate,"physical");originalStock=(BarrelBlockEntity)read(delegate,"stock");
        }
        Object call(String name)throws Exception{var method=delegate.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(delegate);}
        void work()throws Exception{physical.invoke(null,level,state,worker,body);}
        void atSource()throws Exception{call("atSource");}
        void atTarget(DevelopmentBlueprint.Step step)throws Exception{
            var method=delegate.getClass().getDeclaredMethod("attend",CityLifeState.Civilian.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,boolean.class);
            method.setAccessible(true);method.invoke(delegate,worker,body,target,step.position(),true);
        }
        int cargo()throws Exception{return ((Number)read(project,"cargoCount")).intValue();}
        boolean returning()throws Exception{return (boolean)read(project,"cargoReturn");}
        boolean guarded()throws Exception{return (boolean)read(state,"reconstructionCommit");}
        DevelopmentBlueprint.Step prepareReplacementPickup()throws Exception{
            var first=DevelopmentBlueprint.steps(target).getFirst();
            helper.assertTrue(first.item()!=Items.IRON_DOOR&&first.cells().size()==1,"The original paid first step differs from the actual carried door");
            for(var cell:first.cells())level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),18);
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));atSource();work();
            helper.assertTrue(cargo()==0&&count(originalStock,Items.IRON_DOOR)==1,
                    "The original carried door returns through actual native source attendance before the pickup control");
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));
            helper.assertTrue(project.repairIndex()==0&&!returning(),"Original recovery requests the retained missing first paid cell");
            return first;
        }
        Item prepareTwoItemReturn()throws Exception{
            work();var steps=DevelopmentBlueprint.steps(target);var item=steps.get(project.cursor()).item();
            helper.assertTrue(cargo()==0&&project.cursor()+1<steps.size()&&steps.get(project.cursor()+1).item()==item,
                    "One real original door placement exposes at least two successive native blueprint inputs");
            atSource();originalStock.setItem(0,new ItemStack(item,2));work();
            helper.assertTrue(cargo()==2&&originalStock.isEmpty(),"Both declared finite inputs enter the original project through actual pickup");
            var first=steps.getFirst();helper.assertTrue(first.item()!=item,"An actual earlier paid cell requires a different material");
            for(var cell:first.cells())level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),18);
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));
            helper.assertTrue(cargo()==2&&returning()&&project.repairIndex()==0,
                    "Original damage selection retains both carried inputs until their real source return");
            return item;
        }
        void installNotificationBarrel(){
            var locker=MunicipalRepairSupply.locker(source);var held=new ArrayList<ItemStack>();
            for(int slot=0;slot<originalStock.getContainerSize();slot++)held.add(originalStock.removeItemNoUpdate(slot));
            helper.assertTrue(originalStock.isEmpty(),"The callback fixture does not leave duplicate stock in its replaced native view");
            stock=new NotificationBarrel(locker,level);level.setBlockEntity(stock);
            for(int slot=0;slot<held.size();slot++)stock.setItem(slot,held.get(slot));
            helper.assertTrue(level.getBlockEntity(locker)==stock,"Only the inherited native barrel notification is instrumented");
        }
        Ledger ledger()throws Exception{return new Ledger(state.totalGold(),state.publicBalance(source.countryId()),company.cash(),company.totalWages(),
                worker.gold(),project.escrow(),project.cursor(),((Number)read(project,"lastBuildTick")).longValue(),state.externalInflow(),state.externalOutflow());}
        void assertSaved(int cargo,int repair,boolean returning)throws Exception{
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(state)).development();
            helper.assertTrue(copy!=null&&copy.facility().equals(project.facility())&&copy.supplier().equals(project.supplier())
                    &&copy.worker().equals(worker.id())&&copy.cursor()==project.cursor()&&copy.escrow()==project.escrow()
                    &&((Number)read(copy,"cargoCount")).intValue()==cargo&&copy.repairIndex()==repair
                    &&(boolean)read(copy,"cargoReturn")==returning&&read(copy,"cargoItem").equals(read(project,"cargoItem")),
                    "The unchanged saved owner retains exactly the actual custody and pending receipt without installing replacement state");
        }
        Throwable failure()throws Exception{
            try{work();return null;}catch(InvocationTargetException failure){return failure.getCause();}
        }
        List<ItemStack> snapshot(){var result=new ArrayList<ItemStack>();for(int slot=0;slot<stock.getContainerSize();slot++)result.add(stock.getItem(slot).copy());return result;}
        boolean sameSlots(List<ItemStack> before){for(int slot=0;slot<before.size();slot++)if(!ItemStack.matches(stock.getItem(slot),before.get(slot)))return false;return true;}
        void record(String label,Throwable caught)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","Finite endpoint native inventory notification component; no journey or restart claim");
            row.put("case",label);row.put("caught",caught==null?null:caught.toString());row.put("ledger",ledger());row.put("cargo_count",cargo());
            row.put("cargo_item",read(project,"cargoItem"));row.put("cargo_return",returning());row.put("repair_index",project.repairIndex());
            row.put("guard",guarded());row.put("native_dirty",original.data.isDirty());row.put("worker",worker.id());
            row.put("source",snapshot().stream().map(s->s.isEmpty()?"empty":BuiltInRegistries.ITEM.getKey(s.getItem())+" x"+s.getCount()).toList());
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-inventory-evidence").resolve(label+".json");
            Files.createDirectories(path.getParent());if(Files.exists(path))throw new IllegalStateException("A native inventory receipt cannot overwrite earlier evidence");
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        @Override public void close()throws Exception{if(stock!=null)stock.callback=null;owner.close();}
    }
    private record Ledger(long total,long treasury,long cash,long wages,long workerGold,long escrow,int cursor,long lastBuildTick,long inflow,long outflow){}
    @FunctionalInterface private interface Notification{void run()throws Exception;}
    private static final class NotificationBarrel extends BarrelBlockEntity{
        Notification callback;
        NotificationBarrel(BlockPos pos,ServerLevel level){super(pos,level.getBlockState(pos));}
        @Override public void setChanged(){
            super.setChanged();var once=callback;if(once==null)return;callback=null;
            try{once.run();}catch(RuntimeException failure){throw failure;}catch(Exception failure){throw new IllegalStateException(failure);}
        }
    }
    private static final class NotificationFailure extends IllegalStateException{NotificationFailure(){super("Declared native construction inventory notification failure");}}
    private static int count(BarrelBlockEntity stock,Item item){int amount=0;for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(item))amount+=stock.getItem(slot).getCount();return amount;}
    private static Object read(Object object,String name)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);}
}
