package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native material/time and depot-custody components. Endpoint attendance is
 * explicit here; the separate operating equipment journey proves walking. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOperatingSupplierResourceGameTests {
    @GameTest(template="empty",batch="huntersgates_operating_supplier_resources",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+181)
    public static void actualTimedStoneExtractionAndNativeFurnaceRecipeKeepFiniteSavedDepletion(GameTestHelper h)throws Exception{
        new ResourceWork(h).start();
    }

    @GameTest(template="empty",batch="huntersgates_operating_supplier_depot",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+24_121)
    public static void actualPublicDepotBarrelCustodyRestoresMissingSupplierStockWithoutASale(GameTestHelper h)throws Exception{
        new DepotWork(h).start();
    }

    @GameTest(template="empty",batch="huntersgates_operating_supplier_delivery_callbacks",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+81)
    public static void actualCarriedDeliveryRetiresCustodyBeforeNativeCallbacksAndPaysOnlyItsOriginalOwner(GameTestHelper h)throws Exception{
        new DeliveryCases(h).start();
    }

    private abstract static class Work implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyOperatingEquipmentRepairGameTests.Fixture f;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final Method duty;final boolean oldGriefing;
        CityLifeState.Civilian worker;Villager body;TestHunters observer;boolean closed;
        Work(GameTestHelper h)throws Exception{
            this.h=h;f=new NativeSocietyOperatingEquipmentRepairGameTests.Fixture(h);
            oldGriefing=f.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,f.level.getServer());
            for(var person:f.state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
            worker=f.state.civilians().stream().filter(c->c.country()==f.source.countryId()&&c.city()==f.source.cityId()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED
                    &&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(worker.id(),f.source.id()),"One original local household member is employed by the admitted supplier");
            field(worker,"location",f.source.id());
            duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
            duty.setAccessible(true);
            for(var site:List.of(f.source,f.plant)){
                var b=site.footprint();
                for(int x=Math.floorDiv(b.minX()-16,16);x<=Math.floorDiv(b.maxX()+16,16);x++)
                    for(int z=Math.floorDiv(b.minZ()-16,16);z<=Math.floorDiv(b.maxZ()+16,16);z++){
                        long key=ChunkPos.asLong(x,z);chunks.add(key);
                        if(!f.level.getForcedChunks().contains(key)){f.level.setChunkForced(x,z,true);forced.add(key);}f.level.getChunk(x,z);
                    }
            }
        }
        void publish(InfrastructurePlan.Facility site,BlockPos target)throws ReflectiveOperationException{
            observer=TestHunters.unawakened(h);observer.observeNativePresences();f.state.density(1);
            body=EntityType.VILLAGER.create(f.level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            endpoint(site,target);h.assertTrue(f.level.addFreshEntity(body),"The existing engineer has an actual native body at the explicit component endpoint");
        }
        void endpoint(InfrastructurePlan.Facility site,BlockPos target)throws ReflectiveOperationException{
            field(worker,"location",site.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var feet=target.north(2);
            f.level.setBlock(feet.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
            for(var p:List.of(feet,feet.above(),feet.south(),feet.south().above()))f.level.setBlock(p,Blocks.AIR.defaultBlockState(),18);
            body.setPos(Vec3.atBottomCenterOf(feet));
            if(observer!=null){
                var watching=feet.north(2);f.level.setBlock(watching.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
                f.level.setBlock(watching,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(watching.above(),Blocks.AIR.defaultBlockState(),18);
                observer.player.setPos(Vec3.atBottomCenterOf(watching));
            }
        }
        void duty()throws ReflectiveOperationException{duty.invoke(null,f.level,f.state,worker);}
        boolean ready(){return NativeFixtureReadiness.ready(f.level,chunks,81);}
        @Override public void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();if(observer!=null)observer.close();
            f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(oldGriefing,f.level.getServer());
            for(long key:forced)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);f.close();
        }
    }

    private enum DeliveryMutation { REENTRY, PRIVATE_OWNER, REPLACED_INVENTORY, UNCHANGED_WRITE }
    private static final class CallbackBarrel extends BarrelBlockEntity {
        Runnable callback;boolean before,suppress,fired;
        CallbackBarrel(BlockPos pos,BlockState state){super(pos,state);}
        @Override public void setItem(int slot,ItemStack stack){
            var once=callback;callback=null;
            if(once!=null){fired=true;if(before)once.run();}
            if(!suppress)super.setItem(slot,stack);
            if(once!=null&&!before)once.run();
        }
    }
    private static final class DeliveryCases implements AutoCloseable {
        final GameTestHelper h;DeliveryWork current;int index;
        DeliveryCases(GameTestHelper h)throws Exception{this.h=h;current=new DeliveryWork(h);}
        void start(){NativeFixtureReadiness.run(h,"operating_supplier_native_delivery_callbacks",()->current.ready(),80,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,()->"case="+index);}
        void step()throws Exception{
            if(!current.ready())return;
            current.verify(DeliveryMutation.values()[index++]);current.close();
            if(index==DeliveryMutation.values().length){h.succeed();return;}
            current=new DeliveryWork(h);
        }
        @Override public void close(){if(current!=null)current.close();}
    }
    private static final class DeliveryWork extends Work {
        DeliveryWork(GameTestHelper h)throws Exception{super(h);}
        void verify(DeliveryMutation mutation)throws ReflectiveOperationException{
            var source=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(f.source));source.clearContent();
            source.setItem(0,new ItemStack(Items.FURNACE));source.setItem(5,new ItemStack(Items.GOLD_INGOT,5));
            var locker=MunicipalRepairSupply.locker(f.plant);
            var destination=new CallbackBarrel(locker,f.level.getBlockState(locker));
            destination.setItem(5,new ItemStack(Items.DIAMOND,3));f.level.setBlockEntity(destination);
            var missing=MunicipalPlantFixtures.furnace(f.plant,0);var job=f.record(missing);
            f.level.setBlock(missing,Blocks.AIR.defaultBlockState(),18);
            field(worker,"routine",CityLifeState.Routine.WORKING);
            // This component reserves an original job; it makes no travel or
            // repair-maturity claim. Pickup itself still owns real native stock.
            CityReconstruction.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer())+1,8);
            h.assertTrue(worker.id().equals(job.repairWorker()),"An existing same-city engineer is reserved for the actual missing machine");
            publish(f.source,MunicipalRepairSupply.locker(f.source));duty();
            var cargo=job.repairCargo();
            h.assertTrue(cargo!=null&&cargo.carrier().equals(worker.id())&&cargo.supplier().equals(f.source.id())
                            &&cargo.item().equals("minecraft:furnace")&&count(source,Items.FURNACE)==0&&count(destination,Items.FURNACE)==0,
                    "Delivery begins only after original native pickup has removed the one real furnace into retained cargo");
            endpoint(f.plant,locker);
            long treasury=f.state.publicBalance(0),cash=f.company.cash(),sales=f.company.totalSales(),money=f.state.totalGold();
            var replacement=new BarrelBlockEntity(locker,f.level.getBlockState(locker));
            destination.before=mutation==DeliveryMutation.REENTRY;
            destination.suppress=mutation==DeliveryMutation.UNCHANGED_WRITE;
            destination.callback=()->{
                h.assertTrue(job.repairCargo()==null,"Saved cargo is retired before callback-capable native insertion starts");
                try{duty();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                h.assertTrue(count(source,Items.FURNACE)==0&&f.state.publicBalance(0)==treasury&&f.company.totalSales()==sales,
                        "Reentrant engineer duty cannot pick up, deliver or charge the in-flight material again");
                if(mutation==DeliveryMutation.PRIVATE_OWNER){
                    try{field(f.state.property(f.plant.id()),"owner",CityLifeState.Owner.player(observer.player.getUUID()));}
                    catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                }else if(mutation==DeliveryMutation.REPLACED_INVENTORY){
                    // The replacement retains actual delivered and pre-existing
                    // items; the test creates no second copy of either one.
                    replacement.setItem(7,destination.removeItem(0,1));
                    replacement.setItem(8,destination.removeItem(5,3));f.level.setBlockEntity(replacement);
                }
            };
            duty();
            h.assertTrue(destination.fired&&count(source,Items.GOLD_INGOT)==5&&job.restored()==0&&job.cursor()==0
                            &&f.level.getBlockState(missing).isAir()&&f.state.totalGold()==money,
                    "The native callback runs without restoring the machine, changing unrelated source stock or creating money");
            if(mutation==DeliveryMutation.UNCHANGED_WRITE){
                h.assertTrue(cargo.equals(job.repairCargo())&&count(destination,Items.FURNACE)==0
                                &&f.state.publicBalance(0)==treasury&&f.company.cash()==cash&&f.company.totalSales()==sales,
                        "An unchanged original native inventory retains the original unpaid cargo for one later attempt");
                destination.suppress=false;duty();
            }
            boolean payable=mutation==DeliveryMutation.REENTRY||mutation==DeliveryMutation.UNCHANGED_WRITE;
            var actual=mutation==DeliveryMutation.REPLACED_INVENTORY?replacement:destination;
            h.assertTrue(f.level.getBlockEntity(locker)==actual&&count(actual,Items.FURNACE)==1&&count(actual,Items.DIAMOND)==3
                            &&count(source,Items.FURNACE)==0&&job.repairCargo()==null
                            &&f.state.publicBalance(0)==treasury-(payable?8:0)&&f.company.cash()==cash+(payable?8:0)
                            &&f.company.totalSales()==sales+(payable?8:0),
                    "Exactly one physical furnace survives: only an exact authorized insertion pays its one material price; changed native owners remain untouched");
            duty();duty();
            h.assertTrue(f.level.getBlockEntity(locker)==actual&&count(actual,Items.FURNACE)==1&&count(actual,Items.DIAMOND)==3
                            &&count(source,Items.FURNACE)==0&&job.repairCargo()==null&&job.restored()==0
                            &&f.state.publicBalance(0)==treasury-(payable?8:0)&&f.company.totalSales()==sales+(payable?8:0)
                            &&f.state.totalGold()==money,
                    "Repeated later duty cannot refund or resell material already retained by the native destination");
        }
    }

    private static final class ResourceWork extends Work {
        final Method task;final MunicipalOreYard.Cell cell;
        final BlockPos bench;BarrelBlockEntity stock;CityLifeState.RepairJob job;
        long began=-1,money;boolean initialized;
        ResourceWork(GameTestHelper h)throws Exception{
            super(h);var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
            task=raw.getDeclaredMethod("task",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);task.setAccessible(true);
            cell=MunicipalOreYard.cells(f.source).stream().filter(c->c.resource()==MunicipalOreYard.Resource.STONE).findFirst().orElseThrow();
            var product=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction").getDeclaredMethod("bench",InfrastructurePlan.Facility.class);
            product.setAccessible(true);bench=(BlockPos)product.invoke(null,f.source);
        }
        void start(){NativeFixtureReadiness.run(h,"operating_supplier_actual_extraction",this::ready,180,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                ()->"mask="+f.state.municipalOperatingOreMask(f.source.id())+"/elapsed="+(f.level.getGameTime()-began));}
        void step()throws ReflectiveOperationException{
            if(!initialized){
                initialized=true;stock=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(f.source));stock.clearContent();
                stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));stock.setItem(1,new ItemStack(Items.COBBLESTONE,7));
                // All other new stone cells are deliberately absent: this
                // component's sole remaining stock cell cannot be replayed.
                for(var c:MunicipalOreYard.cells(f.source))if(c.resource()==MunicipalOreYard.Resource.STONE)
                    f.level.setBlock(c.position(),Blocks.AIR.defaultBlockState(),18);
                f.author(f.source,cell.position());f.author(f.source,bench);
                var pos=MunicipalPlantFixtures.furnace(f.plant,0);job=f.record(pos);f.level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
                field(worker,"routine",CityLifeState.Routine.WORKING);
                CityReconstruction.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer())+1,8);
                h.assertTrue(worker.id().equals(job.repairWorker()),"Actual missing furnace, registered native recipe, stock and tool reserve an engineer");
                publish(f.source,cell.position());money=f.state.totalGold();began=f.level.getGameTime();
                for(int i=0;i<80;i++)duty();
                h.assertTrue(f.level.getBlockState(cell.position()).is(Blocks.STONE)&&stock.getItem(0).getDamageValue()==0
                                &&count(stock,Items.COBBLESTONE)==7,"Same-tick repetitions cannot mine or synthesize the missing eighth ingredient");
                return;
            }
            duty();
            if(f.level.getBlockState(cell.position()).is(Blocks.STONE))return;
            h.assertTrue(f.level.getGameTime()-began>=60&&f.level.getBlockState(cell.position()).isAir()
                            &&stock.getItem(0).is(Items.IRON_PICKAXE)&&stock.getItem(0).getDamageValue()==1&&count(stock,Items.COBBLESTONE)==8
                            &&f.state.municipalOperatingOreMask(f.source.id())==(1L<<cell.index())&&f.state.municipalOreMask(f.source.id())==0,
                    "Sixty actual native ticks remove one new stone cell, retain its exact native cobblestone and wear the real tool once");
            endpoint(f.source,bench);duty();
            h.assertTrue(count(stock,Items.COBBLESTONE)==0&&count(stock,Items.FURNACE)==1&&stock.getItem(0).getDamageValue()==1
                            &&job.repairCargo()==null&&job.restored()==0&&f.state.totalGold()==money,
                    "Attended registered native crafting consumes all eight real ingredients into one furnace without delivery, repair or money credit");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(saved.municipalOperatingOreMask(f.source.id())==(1L<<cell.index())&&saved.municipalOreMask(f.source.id())==0,
                    "The new finite source receipt survives the original CityLife codec independently of legacy forty-eight-cell masks");
            f.level.setBlock(cell.position(),Blocks.STONE.defaultBlockState(),18);
            int outputSlot=-1;for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(Items.FURNACE)){outputSlot=slot;break;}
            h.assertTrue(outputSlot>=0,"The actual recipe leaves its output in native supplier inventory");
            var produced=stock.removeItem(outputSlot,1);
            // Retain the real finished item while testing a later unsatisfied demand.
            h.assertTrue(produced.is(Items.FURNACE),"The actual native recipe output is retained, never deleted to fabricate another output");
            h.assertTrue(task.invoke(null,f.level,saved,f.source,"minecraft:furnace")==null&&stock.getItem(0).getDamageValue()==1,
                    "A replaced already-spent stock cell cannot satisfy a new recipe demand after codec reload");
            int jobs=f.state.repairs().size();CityReconstruction.observe(f.level,List.of(cell.position()));
            h.assertTrue(f.state.repairs().size()==jobs,"Recorded destruction cannot reconstruct finite timber/stone stock as infrastructure");
            stock.setItem(outputSlot,produced);
            close();h.succeed();
        }
    }

    private static final class DepotWork extends Work {
        CityLifeState.RepairJob job;BarrelBlockEntity depot;BlockPos target;long waiting=-1;
        DepotWork(GameTestHelper h)throws Exception{super(h);}
        void start(){NativeFixtureReadiness.run(h,"operating_supplier_depot_recovery",
                ()->ready()&&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(f.level.getServer())&&f.original.data.isWorldAgeInitialized(),24_120,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                ()->"cycle="+CityLifeService.cycle(f.level.getServer())+"/observed="+(job==null?-1:job.observedCycle()));}
        void step()throws ReflectiveOperationException{
            long cycle=CityLifeService.cycle(f.level.getServer());
            if(job==null){
                target=MunicipalRepairSupply.locker(f.source);job=f.record(target);f.level.setBlock(target,Blocks.AIR.defaultBlockState(),18);
                depot=f.stock;depot.clearContent();depot.setItem(0,new ItemStack(Items.BARREL));depot.setItem(1,new ItemStack(Items.DIAMOND,3));
                waiting=f.level.getGameTime();return;
            }
            if(cycle<=job.observedCycle()){
                h.assertTrue(f.level.getGameTime()-waiting<24_000,"Depot repair waits for real original damage maturity");return;
            }
            field(worker,"routine",CityLifeState.Routine.WORKING);
            // This scheduling component runs before body publication. An
            // idle civic employee must yield to the actual depot-backed job;
            // the ordinary travel owner, not this observation, owns a return.
            field(worker,"location",f.plant.id());field(worker,"lastRoutineSlot",f.level.getGameTime()/6_000);
            long beforeYield=f.state.publicBalance(0);
            MunicipalPlantOperations.advance(f.level,f.state,f.plan,cycle);
            var slot=worker.getClass().getDeclaredField("lastRoutineSlot");slot.setAccessible(true);
            h.assertTrue(slot.getLong(worker)==-1&&!MunicipalPlantOperations.assigned(f.state,worker)
                            &&job.repairWorker()==null&&job.repairCargo()==null&&worker.trip()==null
                            &&worker.location().equals(f.plant.id())&&count(depot,Items.BARREL)==1
                            &&f.level.getBlockState(target).isAir()&&f.state.publicBalance(0)==beforeYield,
                    "Actual government depot stock yields the idle civic engineer's schedule for missing supplier-locker recovery without moving stock, assigning cargo or charging a fee");
            field(worker,"location",f.source.id());field(worker,"lastRoutineSlot",f.level.getGameTime()/6_000);
            CityReconstruction.advance(f.level,f.state,cycle,8);
            h.assertTrue(worker.id().equals(job.repairWorker()),"The supplier's existing employer reserves its engineer despite its missing sole locker");
            publish(f.plant,MunicipalRepairSupply.locker(f.plant));
            long treasury=f.state.publicBalance(0),company=f.company.cash()+f.company.totalWages(),sales=f.company.totalSales(),money=f.state.totalGold();
            duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().supplier().equals(f.plant.id())
                            &&job.repairCargo().carrier().equals(worker.id())&&job.repairCargo().item().equals("minecraft:barrel")
                            &&count(depot,Items.BARREL)==0&&f.level.getBlockState(target).isAir()&&f.state.publicBalance(0)==treasury,
                    "Actual government-depot pickup removes exactly one plain barrel and retains its true physical source without remote repair or a sale");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(saved.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow().repairCargo().equals(job.repairCargo()),
                    "The exact government-to-workshop custody survives the constrained original repair codec");
            endpoint(f.source,target);
            var paid=worker.getClass().getDeclaredField("lastPaidCycle");paid.setAccessible(true);
            h.assertTrue(paid.getLong(worker)<cycle,"The existing engineer has not yet earned this actual cycle's work wage");
            long wages=f.company.totalWages();field(f.company,"totalWages",Long.MAX_VALUE);duty();
            h.assertTrue(f.level.getBlockState(target).isAir()&&job.repairCargo()!=null&&job.restored()==0
                            &&count(depot,Items.BARREL)==0&&f.state.publicBalance(0)==treasury&&f.company.totalWages()==Long.MAX_VALUE,
                    "A lifetime wage overflow is rejected before any native reconstruction, fee or cargo retirement");
            field(f.company,"totalWages",wages);duty();
            h.assertTrue(job.complete()&&job.restored()==1&&job.repairCargo()==null&&job.repairWorker()==null
                            &&f.level.getBlockEntity(target) instanceof BarrelBlockEntity restored&&restored.isEmpty()
                            &&count(depot,Items.BARREL)==0&&count(depot,Items.DIAMOND)==3
                            &&f.state.publicBalance(0)==treasury-1&&f.company.cash()+f.company.totalWages()==company+1
                            &&f.company.totalSales()==sales&&f.state.totalGold()==money,
                    "Actual return attendance rebuilds an empty supplier locker from the retained public item with one labor gold and no material sale");
            close();h.succeed();
        }
    }
    private static int count(net.minecraft.world.Container container,net.minecraft.world.item.Item item){
        return NativeSocietyOperatingEquipmentRepairGameTests.count(container,item);
    }
    private static void field(Object object,String name,Object value)throws ReflectiveOperationException{
        NativeSocietyOperatingEquipmentRepairGameTests.field(object,name,value);
    }
}
