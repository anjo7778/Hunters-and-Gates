package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native endpoint components. The existing fixture declares finite paid
 * prior construction and actual worker endpoints; no walked trip, natural
 * household demand or elapsed native work clock is inferred from them. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalRepairGameTests {
    private static final String BATCH="huntersgates_original_owner_repair";
    private NativeSocietyOriginalRepairGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void civilianOwnerPaysOriginalHomeWallAndLockerWithActualCarriedMaterials(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var wall=f.wall();
            var furniture=f.airCell(wall);f.level.setBlock(furniture,Blocks.BARREL.defaultBlockState(),18);
            var foreign=(BarrelBlockEntity)f.level.getBlockEntity(furniture);foreign.setItem(0,new ItemStack(Items.EMERALD));
            long total=f.state.totalGold(),treasury=f.state.publicBalance(0);var identities=f.state.civilians().stream().map(Civilian::id).toList();
            // Legacy homes have their paid personal-storage barrel; the
            // additional construction-site locker belongs only to extensions.
            var storage=f.original.steps.stream().filter(step->step.item()==Items.BARREL).findFirst().orElseThrow().position();
            for(var point:List.of(wall,storage)){
                var expected=ModernFacilityTemplates.block(f.target,point.getX(),point.getY(),point.getZ());var item=expected.getBlock().asItem();
                var job=f.damage(List.of(point));long owner=f.owner.gold(),supplier=f.company.cash()+f.company.totalWages();
                h.assertTrue(job.funding()!=null&&job.funding().owner().equals(f.state.property(f.target.id()).owner())
                        &&job.funding().propertyVersion()==f.state.property(f.target.id()).version(),"Observed original damage retains the exact private deed and version");
                f.advance();h.assertTrue(!job.complete()&&f.level.getBlockState(point).isAir()&&f.owner.gold()==owner,
                        "A solvent private owner and real reservation alone cannot create material or perform absent native work");
                f.collect(job,item);h.assertTrue(job.repairCargo()!=null&&f.stock.isEmpty(),"The original supplier physically transfers exactly one ordinary native input");
                f.endpoint(f.target,point);f.advance();
                long invoice=9;
                h.assertTrue(job.complete()&&job.restored()==1&&job.repairCargo()==null&&job.repairPayment()==null&&job.repairEscrow()==0
                        &&DevelopmentBlueprint.matches(f.level.getBlockState(point),expected)&&f.owner.gold()==owner-invoice
                        &&f.company.cash()+f.company.totalWages()==supplier+invoice&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==total,
                        "One actual original item and completed native repair charge only the civilian owner and original supplier once");
                if(item==Items.BARREL)h.assertTrue(f.level.getBlockEntity(point) instanceof BarrelBlockEntity restored&&restored.isEmpty(),
                        "The missing original private storage is rebuilt empty from its real carried barrel, without another target inventory");
                f.advance();h.assertTrue(f.owner.gold()==owner-invoice,"A completed original repair cannot replay its invoice");
            }
            h.assertTrue(f.level.getBlockEntity(furniture)==foreign&&foreign.getItem(0).is(Items.EMERALD)
                    &&identities.equals(f.state.civilians().stream().map(Civilian::id).toList())&&f.state.property(f.target.id()).locked(),
                    "Unrelated owner furnishing, private lock and every existing resident identity survive reconstruction");
            h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).totalGold()==total,"Actual funded repair receipts preserve exact total money in strict save decoding");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void changedDeedReturnsOriginalUnpaidRepairCargoWithoutTouchingForeignOwnerBlocks(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var point=f.wall();
            var job=f.damage(List.of(point));f.advance();f.collect(job,Items.WHITE_CONCRETE);
            long total=f.state.totalGold(),owner=f.owner.gold(),treasury=f.state.publicBalance(0),supplier=f.company.cash()+f.company.totalWages();
            var property=f.state.property(f.target.id());field(property,"version",property.version()+1);
            f.level.setBlock(point,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);f.endpoint(f.target,point);f.advance();
            h.assertTrue(!job.complete()&&job.repairCargo()!=null&&f.level.getBlockState(point).is(Blocks.DIAMOND_BLOCK)
                    &&f.owner.gold()==owner&&f.state.publicBalance(0)==treasury,"A changed deed/foreign block cannot consume held input or select a convenient payer");
            f.endpoint(f.source,MunicipalRepairSupply.locker(f.source));
            var recovery=Class.forName("com.huntersandgates.citylife.CityRepairProcurement").getDeclaredMethod("recoveryDuty",ServerLevel.class,CityLifeState.class,Civilian.class);
            recovery.setAccessible(true);recovery.invoke(null,f.level,f.state,f.worker);
            h.assertTrue(job.repairCargo()==null&&count(f.stock,Items.WHITE_CONCRETE)==1&&f.owner.gold()==owner
                    &&f.company.cash()+f.company.totalWages()==supplier&&f.state.totalGold()==total,
                    "The same actual unpaid item returns to its original supplier without a fictitious delivery or fee");
            h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).totalGold()==total,"A stale original owner snapshot remains readable without rebinding to a newer deed");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void privateBedMutationRetainsNativeMaterialAndChargesNoLaborAcrossStrictSave(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var step=f.original.step;var job=f.damage(step.cells().stream().map(DevelopmentBlueprint.Cell::position).toList());
            h.assertTrue(job.blocks().size()==1,"Two observed bed halves are one original native item/repair claim");
            f.advance();f.collect(job,Items.LIGHT_BLUE_BED);f.endpoint(f.target,step.position());
            long total=f.state.totalGold(),owner=f.owner.gold(),supplier=f.company.cash()+f.company.totalWages(),treasury=f.state.publicBalance(0);
            boolean[] fired={false};String[] callbackSave={null};var head=step.cells().getLast().position();
            Consumer<BlockEvent.NeighborNotifyEvent> listener=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(step.position())){
                    fired[0]=true;callbackSave[0]=CityLifeCodec.encode(f.state);
                    f.level.setBlock(head,Blocks.BARREL.defaultBlockState(),18);
                    var barrel=(BarrelBlockEntity)f.level.getBlockEntity(head);if(barrel==null)throw new AssertionError("Foreign native barrel missing");
                    barrel.setItem(0,new ItemStack(Items.EMERALD));
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,listener);
            try{f.advance();}finally{NeoForge.EVENT_BUS.unregister(listener);}
            h.assertTrue(fired[0]&&!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null&&job.repairPayment()==null
                    &&f.owner.gold()==owner-18&&f.company.cash()+f.company.totalWages()==supplier+18&&f.state.publicBalance(0)==treasury
                    &&f.state.totalGold()==total&&f.level.getBlockEntity(head) instanceof BarrelBlockEntity barrel&&barrel.getItem(0).is(Items.EMERALD),
                    "A retained foreign inventory consumes its one real bed input and material price, with no labor credit, replacement input or deletion");
            var interrupted=CityLifeCodec.decode(callbackSave[0]);var pending=interrupted.repairs().stream().filter(r->r.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(pending.repairPayment()!=null&&pending.repairCargo()==null&&pending.repairEscrow()==19&&interrupted.totalGold()==total,
                    "A synchronous callback save has one held original invoice and payment metadata, never a second physical bed item");
            CityReconstruction.advance(f.level,interrupted,f.cycle+1,8);
            h.assertTrue(pending.repairPayment()==null&&pending.repairEscrow()==0&&pending.repairCargo()==null&&pending.restored()==0
                    &&interrupted.civilian(f.owner.id()).gold()==owner-18&&interrupted.totalGold()==total,
                    "Interrupted original payment settles only the consumed real material once and never refunds or mints a bed");
            f.advance();h.assertTrue(f.owner.gold()==owner-18&&f.level.getBlockEntity(head) instanceof BarrelBlockEntity barrel&&barrel.getItem(0).is(Items.EMERALD),
                    "Further repair passes preserve the foreign fragment without another invoice");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH+"_callback_death",timeoutTicks=160)
    public static void fundedNativeRepairDeathPublishesOnlyItsActuallyRolledBackMaterial(GameTestHelper h)throws Exception{
        var f=new Fixture(h);var drops=new ArrayList<UUID>();int[] attempts={0};boolean[] closed={false},reserved={true};
        AutoCloseable[] retained={null};Vec3[] deathPose={null};
        Consumer<EntityJoinLevelEvent> publication=event->{
            if(event.getLevel()!=f.level||!(event.getEntity() instanceof ItemEntity item)
                    ||!ItemStack.isSameItemSameComponents(item.getItem(),new ItemStack(Items.WHITE_CONCRETE)))return;
            attempts[0]++;drops.add(item.getUUID());
            reserved[0]&=f.worker.workCargoDeath()==null&&f.state.repairs().stream().noneMatch(job->job.repairCargo()!=null)
                    &&item.getItem().getCount()==1&&item.position().equals(deathPose[0]);
        };
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;NeoForge.EVENT_BUS.unregister(publication);
            try{for(var id:drops)if(f.level.getEntity(id) instanceof ItemEntity item)item.discard();}
            finally{f.close();}
        };
        try{
            var point=f.wall();
            f.endpoint(f.target,point);var originalPose=f.body.position();
            // Retain the original native body before admitting its lifecycle;
            // the existing prerequisite never moves it or advances a clock.
            f.body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,false);
            var type=Class.forName("com.huntersandgates.test.NativeSocietyWorkCargoRecoveryGameTests$RetainedDeathArea");
            var actionType=Class.forName("com.huntersandgates.test.NativeSocietyWorkCargoRecoveryGameTests$CheckedAction");
            var retain=type.getDeclaredMethod("retain",String.class,ServerLevel.class,CityLifeState.class,Villager.class,AABB.class,Item.class,Runnable.class);retain.setAccessible(true);
            retained[0]=(AutoCloseable)retain.invoke(null,"original-funded-repair-death",f.level,f.state,f.body,f.body.getBoundingBox().inflate(4),Items.WHITE_CONCRETE,cleanup);
            var ready=type.getDeclaredMethod("whenReady",GameTestHelper.class,actionType);ready.setAccessible(true);
            var action=Proxy.newProxyInstance(actionType.getClassLoader(),new Class<?>[]{actionType},(proxy,method,args)->{
                if(method.getName().equals("run")){
                    f.body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                    var job=f.damage(List.of(point));f.collect(job,Items.WHITE_CONCRETE);f.endpoint(f.target,point);
                    h.assertTrue(f.body.position().equals(originalPose)&&f.level.getEntity(f.body.getUUID())==f.body,
                            "The declared collection endpoints return the same registered native engineer to its original ready repair stance");
                    deathPose[0]=f.body.position();
                    var finances=funds(f);var cargo=job.repairCargo();boolean[] fired={false},inFlight={false};
                    var flush=Class.forName("com.huntersandgates.citylife.CityWorkCargoRecovery").getDeclaredMethod("flush",ServerLevel.class,CityLifeState.class);flush.setAccessible(true);
                    Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                        if(fired[0]||event.getLevel()!=f.level||!event.getPos().equals(point)||!f.level.getBlockState(point).is(Blocks.WHITE_CONCRETE))return;
                        fired[0]=true;inFlight[0]=job.repairCargo()==null&&job.repairPayment()==cargo&&job.repairEscrow()==9;
                        f.body.kill();
                        try{flush.invoke(null,f.level,f.state);}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                        throw new IllegalStateException("Declared native death during an original funded repair");
                    };
                    NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);
                    NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);Throwable failure=null;
                    try{f.advance();}catch(RuntimeException expected){failure=expected;}
                    finally{NeoForge.EVENT_BUS.unregister(callback);}
                    h.assertTrue(fired[0]&&inFlight[0]&&failure!=null&&f.body.getHealth()<=0&&f.level.getBlockState(point).isAir()
                            &&job.repairCargo()==cargo&&job.repairPayment()==null&&job.repairEscrow()==0&&job.cursor()==0&&job.restored()==0
                            &&f.worker.workCargoDeath()==null&&attempts[0]==0&&f.stock.isEmpty()&&funds(f).equals(finances),
                            "The exact funded reservation becomes real cargo again only after verified native rollback; nested same-tick recovery cannot publish it or retain a fee");
                    h.runAfterDelay(30,()->{
                        try{
                            var accepted=drops.stream().map(f.level::getEntity).filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast).filter(e->!e.isRemoved()).toList();
                            h.assertTrue(attempts[0]==1&&accepted.size()==1&&reserved[0]&&accepted.getFirst().getItem().is(Items.WHITE_CONCRETE)
                                    &&accepted.getFirst().getItem().getCount()==1&&f.body.isRemoved()&&f.worker.health()==0&&f.worker.routine()==Routine.DECEASED
                                    &&f.worker.workCargoDeath()==null&&job.repairWorker()==null&&job.repairCargo()==null&&job.repairPayment()==null&&job.repairEscrow()==0
                                    &&!job.complete()&&job.cursor()==0&&job.restored()==0&&f.level.getBlockState(point).isAir()&&f.stock.isEmpty()&&funds(f).equals(finances),
                                    "Post-dispatch confirmation publishes precisely the original refunded material once, preserving unfinished work and every original account");
                            CityLifeService.leaving(f.level,f.body);flush.invoke(null,f.level,f.state);
                            var save=SocietyServices.nativeData(f.level.getServer()).save(new CompoundTag(),f.level.registryAccess());
                            var decoded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(save,f.level.registryAccess());
                            h.assertTrue(decoded.hg$getQuarantinedServices()==null&&decoded.hg$getServices()!=null,"The actual native saved owner accepts the completed death handoff");
                            var loaded=decoded.hg$getServices().cityLife();var savedJob=loaded.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
                            h.assertTrue(attempts[0]==1&&savedJob.repairCargo()==null&&savedJob.repairPayment()==null&&savedJob.repairEscrow()==0
                                    &&loaded.civilian(f.worker.id()).workCargoDeath()==null&&loaded.totalGold()==f.state.totalGold(),
                                    "Replayed retirement and the original native save cannot recreate the published material, invoice or death authority");
                            h.succeed();
                        }catch(Exception exception){throw new IllegalStateException(exception);}
                        finally{try{retained[0].close();}catch(Exception exception){throw new IllegalStateException(exception);}}
                    });
                    return null;
                }
                if(method.getName().equals("toString"))return "Original funded repair death readiness";
                if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
                return proxy==args[0];
            });
            ready.invoke(retained[0],h,action);
        }catch(Exception|Error failure){
            try{if(retained[0]!=null)retained[0].close();else cleanup.run();}catch(Exception cleanupFailure){failure.addSuppressed(cleanupFailure);}
            throw failure;
        }
    }

    private static List<Long> funds(Fixture f){return List.of(f.state.totalGold(),f.state.publicBalance(0),f.owner.gold(),f.company.cash(),f.company.totalSales(),f.company.totalWages());}

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyHousingConstructionGameTests.Fixture original;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility target,source;final Civilian worker,owner;final Business company;final BarrelBlockEntity stock;
        final Villager body;final long cycle;final Method present,safe,duty;
        Fixture(GameTestHelper h)throws Exception{
            original=new NativeSocietyHousingConstructionGameTests.Fixture(h,true);level=original.level;state=original.state;target=original.target;source=original.source;
            worker=original.worker;company=original.company;stock=original.stock;cycle=CityLifeService.cycle(level.getServer());
            CityDevelopment.advance(level,state,4);h.assertTrue(original.project.commissioned()&&state.property(target.id()).owner().kind()==OwnerKind.CIVILIAN,
                    "The original finite completed home settles its real prior household deed before any repair observation");
            owner=state.civilian(state.property(target.id()).owner().id());
            body=EntityType.VILLAGER.create(level);if(body==null)throw new AssertionError("Original engineer body missing");
            body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
            safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,Civilian.class);duty.setAccessible(true);
            for(int x=(target.footprint().minX()>>4)-1;x<=(target.footprint().maxX()>>4)+1;x++)
                for(int z=(target.footprint().minZ()>>4)-1;z<=(target.footprint().maxZ()>>4)+1;z++)level.getChunk(x,z);
            endpoint(source,MunicipalRepairSupply.locker(source));h.assertTrue(level.addFreshEntity(body),"One existing engineer owns one actual native endpoint body");
        }
        RepairJob damage(List<BlockPos> points){
            Set<UUID> before=state.repairs().stream().map(RepairJob::id).collect(Collectors.toSet());CityReconstruction.observe(level,points);
            var jobs=state.repairs().stream().filter(r->!before.contains(r.id())).toList();if(jobs.size()!=1)throw new AssertionError("Expected one exact original repair, got "+jobs.size());
            for(var point:points)level.setBlock(point,Blocks.AIR.defaultBlockState(),18);return jobs.getFirst();
        }
        void advance(){CityReconstruction.advance(level,state,CityLifeService.cycle(level.getServer())+1,8);}
        void collect(RepairJob job,Item item)throws Exception{
            endpoint(source,MunicipalRepairSupply.locker(source));stock.setItem(0,new ItemStack(item));advance();
            if(job.repairWorker()==null)throw new AssertionError("Original repair owner did not reserve its actual engineer");
            duty.invoke(null,level,state,worker);
            if(job.repairCargo()==null||!stock.isEmpty())throw new AssertionError("Native source did not transfer its exact one-item cargo");
        }
        BlockPos wall(){
            var box=target.footprint();var point=new BlockPos(box.maxX()-2,target.groundY()+1,(box.minZ()+box.maxZ())/2);
            if(original.steps.stream().noneMatch(step->step.item()==Items.WHITE_CONCRETE&&step.position().equals(point)))
                throw new AssertionError("The existing side-wall midpoint is not an original paid concrete step");
            return point;
        }
        void endpoint(InfrastructurePlan.Facility facility,BlockPos target)throws Exception{
            field(worker,"location",facility.id());field(worker,"destination","");field(worker,"trip",null);field(worker,"routine",Routine.WORKING);
            var b=facility.footprint();boolean found=false;
            for(int y=facility.groundY()+1;y<=facility.groundY()+2&&!found;y++)for(int z=b.minZ();z<=b.maxZ()&&!found;z++)for(int x=b.minX();x<=b.maxX()&&!found;x++){
                var feet=new BlockPos(x,y,z);if(!(Boolean)safe.invoke(null,level,feet,body))continue;body.setPos(Vec3.atBottomCenterOf(feet));
                if(!new AABB(target).intersects(body.getBoundingBox())&&(Boolean)present.invoke(null,level,body,facility,target))found=true;
            }
            if(!found)throw new AssertionError("No existing native safe endpoint stance at "+target);
        }
        BlockPos airCell(BlockPos except){
            var b=target.footprint();for(int z=b.minZ()+4;z<b.maxZ()-3;z++)for(int x=b.minX()+4;x<b.maxX()-3;x++){
                var p=new BlockPos(x,target.groundY()+1,z);if(!p.equals(except)&&level.getBlockState(p).isAir())return p;
            }throw new AssertionError("Original house has no declared furnishing space");
        }
        @Override public void close(){body.discard();original.close();}
    }
    private static int count(BarrelBlockEntity barrel,Item item){int result=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))result+=barrel.getItem(i).getCount();return result;}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
