package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native death after finite endpoint collection, delivery, refill and
 * empty pickup. This asynchronous batch owns its fixture until cleanup; it is
 * separate from the synchronous water components and claims no walking. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalBucketDeathGameTests {
    private NativeSocietyMunicipalBucketDeathGameTests(){}

    @GameTest(template="empty",batch="huntersgates_municipal_bucket_return_death",timeoutTicks=160)
    public static void actualReturnedBucketSurvivesCarrierDeathWithoutASecondSavedReceipt(GameTestHelper helper)throws Exception{
        new Run(helper).start();
    }

    private static final class Run implements AutoCloseable{
        final GameTestHelper h;
        final NativeSocietyMunicipalWaterReturnGameTests.Fixture f;
        final CityLifeState.RepairJob job;
        final CityLifeState.RepairCargo originalCargo;
        final Object accounts;
        final long totalGold;
        final AABB area;
        final Set<UUID> publications=new LinkedHashSet<>();
        final Consumer<EntityJoinLevelEvent> observer;
        int publicationCalls;
        boolean prepublicationReceipt=true,prepublicationWorker=true,guardedReservation=true,previouslyInvisible=true;
        boolean registered,closed;

        Run(GameTestHelper helper)throws Exception{
            h=helper;f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY);
            try{
                f.origin.setItem(0,new ItemStack(Items.BUCKET));
                job=f.dry(f.tanks.getFirst());f.collectDeliverRefill(job,f.tanks.getFirst());
                f.advance();f.at(f.civic,MunicipalRepairSupply.locker(f.civic));f.duty();
                originalCargo=job.repairCargo();
                h.assertTrue(job.complete()&&job.restored()==1&&job.bucketReturn()
                        &&f.worker.id().equals(job.repairWorker())&&originalCargo!=null
                        &&originalCargo.item().equals("minecraft:bucket")&&originalCargo.cursor()==0
                        &&originalCargo.carrier().equals(f.worker.id())&&originalCargo.supplier().equals(f.source.id())
                        &&count(Items.BUCKET)==0&&count(Items.WATER_BUCKET)==0,
                        "Actual finite source collection, native delivery/refill and attended empty pickup place the sole real remainder in its original worker custody");
                area=f.body.getBoundingBox().inflate(4);accounts=f.accounts();totalGold=f.state.totalGold();
                h.assertTrue(dropped()==0,"The death component starts without any native bucket drop");
                observer=event->{
                    if(event.getLevel()!=f.level||!(event.getEntity() instanceof ItemEntity item)
                            ||!plainBucket(item)||!area.contains(item.position()))return;
                    publicationCalls++;publications.add(item.getUUID());
                    prepublicationReceipt&=job.bucketReturn();
                    prepublicationWorker&=f.worker.id().equals(job.repairWorker());
                    // The existing native recovery owner reserves cargo before
                    // publishing, under its original transient shared guard.
                    // Receipt and assignment settle only after acceptance.
                    try{guardedReservation&=job.repairCargo()==null
                            &&(boolean)NativeSocietyMunicipalWaterReturnGameTests.read(f.state,"reconstructionCommit");}
                    catch(Exception failure){throw new IllegalStateException(failure);}
                    previouslyInvisible&=f.level.getEntity(item.getUUID())==null;
                };
            }catch(Exception|Error failure){f.close();throw failure;}
        }

        void start(){
            try{
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,observer);registered=true;
                f.body.kill();
                h.assertTrue(f.body.getHealth()<=0,"Only actual native lethal damage starts this recovery control");
                h.runAfterDelay(30,()->{
                    try{verify();close();h.succeed();}
                    catch(Exception failure){throw new IllegalStateException(failure);}
                    finally{close();}
                });
            }catch(RuntimeException|Error failure){close();throw failure;}
        }

        private void verify()throws Exception{
            h.assertTrue(publicationCalls==1&&publications.size()==1&&prepublicationReceipt&&prepublicationWorker
                    &&guardedReservation&&previouslyInvisible,
                    "The original guarded reservation retains its return receipt and worker through the actual prepublication event, with one exact native bucket candidate");
            UUID id=publications.iterator().next();
            h.assertTrue(f.level.getEntity(id) instanceof ItemEntity actual&&plainBucket(actual)&&actual.getItem().getCount()==1
                    &&area.contains(actual.position())&&dropped()==1&&job.repairCargo()==null&&!job.bucketReturn()
                    &&job.repairWorker()==null&&job.complete()&&job.restored()==1&&job.cursor()==1
                    &&MunicipalWaterFixtures.waterLevel(f.level.getBlockState(f.tanks.getFirst()))==3
                    &&count(Items.BUCKET)==0&&count(Items.WATER_BUCKET)==0
                    &&accounts.equals(f.accounts())&&f.state.totalGold()==totalGold,
                    "Accepted publication transfers exactly the real empty bucket to native world custody and clears cargo/return/crew without changing completed water work or any account");
            CityLifeService.leaving(f.level,f.body);CityLifeService.leaving(f.level,f.body);
            f.advance();f.duty();
            h.assertTrue(publicationCalls==1&&dropped()==1&&job.repairCargo()==null&&!job.bucketReturn()
                    &&job.repairWorker()==null&&accounts.equals(f.accounts()),
                    "Replayed native retirement and original work processing cannot withdraw, drop or charge another bucket");
            var nativeSave=f.original.data.save(new CompoundTag(),f.level.registryAccess());
            var decoded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(nativeSave,f.level.registryAccess());
            var savedState=decoded.hg$getServices().cityLife();
            var saved=savedState.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(saved.complete()&&saved.restored()==1&&saved.cursor()==1&&!saved.bucketReturn()
                    &&saved.repairCargo()==null&&saved.repairWorker()==null&&savedState.totalGold()==totalGold
                    &&dropped()==1&&f.level.getEntity(id) instanceof ItemEntity actual&&plainBucket(actual),
                    "Real native Society save/load cannot recreate a container or pending return after accepted native death transfer; the original drop remains the sole physical item");
        }

        private int count(net.minecraft.world.item.Item item){
            return NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,item)
                    +NativeSocietyMunicipalWaterReturnGameTests.count(f.destination,item);
        }
        private int dropped(){return f.level.getEntitiesOfClass(ItemEntity.class,area,Run::plainBucket)
                .stream().mapToInt(e->e.getItem().getCount()).sum();}
        private static boolean plainBucket(ItemEntity item){
            return ItemStack.isSameItemSameComponents(item.getItem(),new ItemStack(Items.BUCKET));
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                if(registered){NeoForge.EVENT_BUS.unregister(observer);registered=false;}
                // Only candidates observed for this declared native transfer
                // belong to this test's item cleanup.
                for(UUID id:publications)if(f.level.getEntity(id) instanceof ItemEntity item&&plainBucket(item))item.discard();
            }finally{f.close();}
        }
    }
}
