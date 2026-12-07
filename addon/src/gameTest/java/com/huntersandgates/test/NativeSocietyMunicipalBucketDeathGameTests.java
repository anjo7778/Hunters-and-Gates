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
                    if(publicationCalls<=16)observe("publication-"+publicationCalls,event);
                };
            }catch(Exception|Error failure){f.close();throw failure;}
        }

        void start(){
            try{
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,observer);registered=true;
                observe("before-kill",null);f.body.kill();
                h.assertTrue(f.body.getHealth()<=0,"Only actual native lethal damage starts this recovery control");
                h.runAfterDelay(30,()->{
                    try{verify();close();h.succeed();}
                    catch(Exception failure){throw new IllegalStateException(failure);}
                    finally{close();}
                });
            }catch(RuntimeException|Error failure){close();throw failure;}
        }

        private void verify()throws Exception{
            observe("before-verify",null);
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

        /** Read-only operands only. Failure observation cannot change a native
         * publication decision or replace the original gameplay assertion. */
        private void observe(String phase,EntityJoinLevelEvent publication){
            var row=new java.util.LinkedHashMap<String,Object>();row.put("case","bucket-death");row.put("phase",phase);
            try{
                // Reuse the existing bounded state/body/chunk/PENDING observer.
                // It reads getChunkNow/native maps and never prepares readiness.
                var shared=NativeSocietyWorkCargoRecoveryGameTests.class.getDeclaredMethod("observe",String.class,String.class,
                        net.minecraft.server.level.ServerLevel.class,CityLifeState.class,net.minecraft.world.entity.npc.Villager.class,
                        net.minecraft.world.level.block.entity.BarrelBlockEntity.class,AABB.class,net.minecraft.world.item.Item.class,int.class);
                shared.setAccessible(true);shared.invoke(null,"bucket-death",phase,f.level,f.state,f.body,f.origin,area,Items.BUCKET,-1);
                row.put("game_time",f.level.getGameTime());row.put("publication_calls",publicationCalls);
                row.put("publication_ids",publications.stream().limit(16).map(UUID::toString).toList());row.put("publication_id_count",publications.size());
                row.put("prepublication_receipt",prepublicationReceipt);row.put("prepublication_worker",prepublicationWorker);
                row.put("guarded_reservation",guardedReservation);row.put("previously_invisible",previouslyInvisible);
                row.put("registered_listener",registered);row.put("fixture_state_identity",System.identityHashCode(f.state));
                row.put("original_cargo",originalCargo);row.put("current_cargo",job.repairCargo());row.put("current_worker",job.repairWorker());
                row.put("original_worker",f.worker.id());row.put("bucket_return",job.bucketReturn());row.put("cursor",job.cursor());row.put("restored",job.restored());row.put("complete",job.complete());
                row.put("original_accounts",accounts.toString());var company=f.company();
                row.put("current_accounts",java.util.Map.of("total",f.state.totalGold(),"treasury",f.state.publicBalance(0),"cash",company.cash(),"sales",company.totalSales(),"wages",company.totalWages(),"worker_gold",f.worker.gold()));
                row.put("original_total_gold",totalGold);row.put("source_empty_buckets",NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.BUCKET));
                row.put("worksite_empty_buckets",NativeSocietyMunicipalWaterReturnGameTests.count(f.destination,Items.BUCKET));
                row.put("source_water_buckets",NativeSocietyMunicipalWaterReturnGameTests.count(f.origin,Items.WATER_BUCKET));
                row.put("worksite_water_buckets",NativeSocietyMunicipalWaterReturnGameTests.count(f.destination,Items.WATER_BUCKET));
                var tank=f.tanks.getFirst();var chunk=f.level.getChunkSource().getChunkNow(tank.getX()>>4,tank.getZ()>>4);
                row.put("water_level",chunk==null?"unloaded":MunicipalWaterFixtures.waterLevel(chunk.getBlockState(tank)));row.put("live_drop_count",dropped());
                if(publication!=null&&publication.getEntity() instanceof ItemEntity item){
                    row.put("event_candidate",java.util.Map.of("uuid",item.getUUID().toString(),"position",java.util.List.of(item.getX(),item.getY(),item.getZ()),
                            "count",item.getItem().getCount(),"plain_bucket",plainBucket(item),"inside_original_area",area.contains(item.position()),
                            "already_visible",f.level.getEntity(item.getUUID())==item,"canceled_at_observation",publication.isCanceled()));
                }
            }catch(Exception failure){row.put("observation_error",failure.toString());}
            try{
                var json=new com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(row);
                com.mojang.logging.LogUtils.getLogger().info("HG_BUCKET_DEATH_OBSERVATION {}",json);
                var folder=java.nio.file.Path.of("work-cargo-recovery-evidence","bucket-death");java.nio.file.Files.createDirectories(folder);
                java.nio.file.Files.writeString(folder.resolve(phase+"-operands.json"),json+"\n");
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Bucket-death observation_error {} {}",phase,failure.toString());}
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
