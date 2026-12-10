package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.city.infrastructure.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.*;

/** Declared original after-restoration custody checkpoint. Actual native
 * canceled death, committed death, denied publication and successor pickup.
 * No prior mining, funded restoration, full backfill or restart claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRoadCasualtyCustodyGameTests {
    @GameTest(template="empty",batch="huntersgates_native_road_casualty_custody",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+32_000)
    public static void actualRoadCasualtyRetainsNativeToolAndMaterialAcrossCancellationDeniedDropAndSuccessorPickup(GameTestHelper h)throws Exception{
        var run=new Scene(h);
        NativeFixtureReadiness.run(h,"native_road_casualty_custody",()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())&&run.j.society.data.isWorldAgeInitialized(),32_000,
                ()->{try{run.step();}catch(Exception e){throw new IllegalStateException(e);}},run::close,run::diagnostic);
    }
    private static final class Scene implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        final Consumer<EntityJoinLevelEvent> publication=this::publication;
        final List<Map<String,Object>> events=new ArrayList<>();final Set<UUID> accepted=new LinkedHashSet<>();
        CityLifeState.RepairJob job;CityLifeState.Civilian replacement;NativeJourneyVillager original,successor;
        MunicipalRoadTool.Lease lease;MunicipalRoadMaterial.Owner owner;Vec3 death,previous;
        NativeSocietyPaidHunterIncomeObservation income;
        long started=-1,deadTick=-1,previousTick,whole;double walked;int denials,guardedPickupCallbacks;boolean watched,deny=true,passed,closed,canceled;
        Scene(GameTestHelper h)throws Exception{
            this.h=h;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,"native-road-casualty-scene.json",true,true,true,new com.huntersandgates.transport.RoadNetworkPlan.Point(1_600_000,960_000));
            replacement=j.state.civilians().stream().filter(c->!c.id().equals(j.worker.id())&&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(j.state.employ(replacement.id(),j.source.id()),"A second existing original household member becomes the initially declared workshop engineer before native readiness");
        }
        void prepare()throws Exception{
            var record=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair").getDeclaredMethod("recordThreatened",ServerLevel.class,CityLifeState.class,BlockPos.class);record.setAccessible(true);
            var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
            var capture=Class.forName("com.huntersandgates.citylife.MunicipalRoadAccess").getDeclaredMethod("capture",ServerLevel.class,CityLifeState.class,MunicipalRoadWorkAuthority.Permit.class);capture.setAccessible(true);
            search:for(var fragment:j.roadConduits.fragments())for(var cell:fragment.cells()){
                if(cell.channel()!=MunicipalConduitGeometry.Channel.ELECTRICITY||cell.position().distSqr(j.civic.entrance())>32*32)continue;
                @SuppressWarnings("unchecked") var permit=(Optional<MunicipalRoadWorkAuthority.Permit>)query.invoke(null,j.level,j.state,cell.position());
                if(permit.isEmpty()||capture.invoke(null,j.level,j.state,permit.get())==null)continue;
                var possible=(CityLifeState.RepairJob)record.invoke(null,j.level,j.state,cell.position());
                if(possible!=null&&value(possible,"roadAccess")!=null){job=possible;break search;}
                if(possible!=null)throw new IllegalStateException("The declared checkpoint requires actual current intact native cover");
            }
            h.assertTrue(job!=null,"The original intact public conduit and cover admit a native after-restoration custody checkpoint");j.job=job;
            var a=value(job,"roadAccess");var parts=(List<?>)value(a,"parts");set(a,"placed",true);set(a,"excavation",parts.size());
            set(a,"carrier",j.worker.id());set(job,"repairWorker",j.worker.id());
            set(j.worker,"location",job.facility());set(j.worker,"routine",CityLifeState.Routine.WORKING);set(j.worker,"lastRoutineSlot",j.level.getGameTime()/6_000);
            var target=job.conduitSite().position();var column=j.road.surface(target.x(),target.z()).orElseThrow();
            var feet=new BlockPos(target.x(),column.floorY()+1,target.z());
            original=new NativeJourneyVillager(j.level,j.state);original.setUUID(j.worker.id());original.setPersistenceRequired();
            original.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);original.getPersistentData().putUUID(CityLifeService.ROAD_WORK_BODY,job.id());
            original.setPos(Vec3.atBottomCenterOf(feet));
            int slot=-1;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(MunicipalRoadTool.ordinary(j.sourceStock.getItem(i))){slot=i;break;}
            h.assertTrue(slot>=0,"The actual original finite source pickaxe exists before checkpoint publication");
            var tool=j.sourceStock.removeItemNoUpdate(slot);tool.setDamageValue(7);
            var chances=original.saveWithoutId(new CompoundTag()).getList("HandDropChances",Tag.TAG_FLOAT);
            lease=new MunicipalRoadTool.Lease(j.state.infrastructureFingerprint(),j.source.id(),j.state.property(j.source.id()).version(),UUID.randomUUID(),Float.floatToRawIntBits(chances.getFloat(0)));
            MunicipalRoadTool.mark(tool,lease);original.setItemInHand(InteractionHand.MAIN_HAND,tool);original.setGuaranteedDrop(EquipmentSlot.MAINHAND);set(a,"tool",lease);
            // One explicitly declared initial real stock input, moved into the
            // original native inventory. No excavation or production claim.
            int empty=-1;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(j.sourceStock.getItem(i).isEmpty()){empty=i;break;}
            h.assertTrue(empty>=0,"Declared initial stock has actual native capacity");j.sourceStock.setItem(empty,new ItemStack(Items.GRAY_CONCRETE));
            var material=j.sourceStock.removeItemNoUpdate(empty);owner=new MunicipalRoadMaterial.Owner(job.id(),j.state.infrastructureFingerprint());MunicipalRoadMaterial.mark(material,owner);
            h.assertTrue(MunicipalRoadMaterial.put(original.getInventory(),material,owner)&&material.isEmpty(),"Exactly one declared actual native stack moves into original checkpoint custody");
            h.assertTrue(replacement.workplace().equals(j.source.id())&&replacement.job()==CityLifeState.Job.ENGINEER,"The initially declared existing successor retains its original workshop employment");
            set(replacement,"location",j.source.id());set(replacement,"routine",CityLifeState.Routine.WORKING);set(replacement,"lastRoutineSlot",j.level.getGameTime()/6_000);
            successor=new NativeJourneyVillager(j.level,j.state);successor.observeWorkTransfers();successor.setDropChance(EquipmentSlot.MAINHAND,.42f);successor.setUUID(replacement.id());successor.setPersistenceRequired();successor.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            successor.setPos(Vec3.atBottomCenterOf(j.source.entrance()));j.state.density(2);
            h.assertTrue(j.level.addFreshEntity(original)&&j.level.addFreshEntity(successor),"Both existing household identities publish once at their declared initial actual checkpoint locations");
            successor.getInventory().addListener(container->{
                if(MunicipalRoadMaterial.count(successor.getInventory(),owner,Items.GRAY_CONCRETE)==0)return;
                try{
                    h.assertTrue((Boolean)value(j.state,"reconstructionCommit")&&(Boolean)value(job,"writing"),"Actual native pickup retains both original reconstruction transaction and this exact local item-write guard");
                    var before=CityLifeCodec.encode(j.state);
                    h.assertTrue(CityReconstruction.advance(j.level,j.state,CityLifeService.cycle(j.level.getServer()),256)==0&&before.equals(CityLifeCodec.encode(j.state)),"A synchronous actual native inventory callback cannot nest repair progress, payments or release the outer owner");
                    flush();h.assertTrue(before.equals(CityLifeCodec.encode(j.state)),"A nested native recovery flush cannot duplicate publication or pickup during the original transaction");guardedPickupCallbacks++;
                }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            });
            j.body=successor;previous=successor.position();previousTick=started=j.level.getGameTime();whole=wholeGold();income=new NativeSocietyPaidHunterIncomeObservation(j.level.getServer(),j.society.data);death=original.position();
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);watched=true;
            Consumer<LivingDeathEvent> cancel=event->{if(event.getEntity()==original){canceled=true;flush();event.setCanceled(true);original.setHealth(20);}};
            NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class,cancel);
            try{original.kill();}finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(canceled&&original.isAlive()&&j.worker.health()==20&&value(a,"recovery")==null&&denials==0
                    &&MunicipalRoadTool.ownership(original.getMainHandItem()).filter(lease::equals).isPresent()&&MunicipalRoadMaterial.count(original.getInventory(),owner,Items.GRAY_CONCRETE)==1,
                    "The actual late canceled death and nested flush retain exact native tool/material and biography without creating death authority");
        }
        void commitDeath()throws Exception{
            var a=value(job,"roadAccess");
            h.assertTrue(!job.complete()&&original.isAlive(),"The original declared custody checkpoint still owns unfinished work after its ordinary native hurt cooldown");
            death=original.position();original.kill();deadTick=j.level.getGameTime();var r=value(a,"recovery");
            h.assertTrue(r!=null&&j.worker.health()==0&&j.worker.routine()==CityLifeState.Routine.DECEASED&&original.getMainHandItem().isEmpty()
                    &&MunicipalRoadMaterial.count(original.getInventory(),owner,Items.GRAY_CONCRETE)==0&&((List<?>)value(r,"pending")).size()==2,
                    "Only actual uncanceled native die TAIL moves the original real worn tool and material into their sole job escrow");
            assertCodec();
        }
        void publication(EntityJoinLevelEvent event){
            if(!(event.getEntity() instanceof ItemEntity drop)||owner==null)return;
            var item=drop.getItem();boolean tool=MunicipalRoadTool.ownership(item).filter(lease::equals).isPresent();
            if(!tool&&MunicipalRoadMaterial.ownership(item).filter(owner::equals).isEmpty())return;
            h.assertTrue(drop.position().equals(death),"Every native custody publication begins at the exact observed actual death pose");
            if(tool)h.assertTrue(item.getDamageValue()==7,"The original finite leased pickaxe retains its actual initial checkpoint wear");
            if(deny){denials++;event.setCanceled(true);flush();}else accepted.add(drop.getUUID());
            events.add(Map.of("tick",j.level.getGameTime(),"entity",drop.getUUID(),"denied",deny,"item",item.toString(),"damage",item.getDamageValue(),"position",List.of(drop.getX(),drop.getY(),drop.getZ())));
        }
        void step()throws Exception{
            if(started<0){prepare();return;}
            long now=j.level.getGameTime();h.assertTrue(now==previousTick+1,"The successor is observed on every ordinary native frame");
            h.assertTrue(j.level.getEntity(replacement.id())==successor&&successor.isAlive()&&!successor.isRemoved()&&!successor.isNoGravity()
                    &&(!successor.isNoAi()||successor.isPassenger()),"The original successor keeps actual native body, AI, gravity and only actual seats");
            var frame=successor.movement(previous,previousTick);h.assertTrue(frame.valid(),"Every successor movement keeps the original exact native walking/seat/exit proof: "+frame);walked+=frame.ordinaryDistance();previous=successor.position();previousTick=now;
            h.assertTrue(income.problem()==null&&wholeGold()==whole+income.totalCredited(),"Every native custody frame conserves original whole accounts and fare escrow, allowing only exact original observed per-profile native market income/purchase receipts: "+income.problem());
            if(deadTick<0){
                // The first actual canceled lethal hit still installed vanilla
                // hurt resistance. Wait ordinary frames; do not reset it or
                // weaken the native damage admission to force another death.
                if(now-started>=21)commitDeath();
                return;
            }
            flush();
            var a=value(job,"roadAccess");var r=value(a,"recovery");
            if(now-deadTick<6){h.assertTrue(r!=null&&((List<?>)value(r,"pending")).size()==2&&accepted.isEmpty(),"Denied native publication retains sole actual item escrow; an existing reserved successor gains no physical item or repair progress");assertCodec();return;}
            if(deny){h.assertTrue(denials>0,"At least one actual native ItemEntity join was refused before retry");deny=false;}
            if(r!=null){assertCodec();return;}
            h.assertTrue(guardedPickupCallbacks>0&&accepted.size()==2&&job.repairWorker().equals(replacement.id())&&value(a,"carrier").equals(replacement.id())
                    &&MunicipalRoadTool.ownership(successor.getMainHandItem()).filter(new MunicipalRoadTool.Lease(lease.infrastructure(),lease.supplier(),lease.propertyVersion(),lease.id(),Float.floatToRawIntBits(.42f))::equals).isPresent()&&successor.getMainHandItem().getDamageValue()==7
                    &&MunicipalRoadMaterial.count(successor.getInventory(),owner,Items.GRAY_CONCRETE)==1&&walked>32,
                    "The existing successor actually travels and picks up the same finite native material and worn tool lease ID, preserving its own declared .42 native return drop setting without duplicate items or second restoration payment");
            h.assertTrue(accepted.stream().noneMatch(id->j.level.getEntity(id)!=null)&&j.worker.health()==0,"Successfully collected original drop identities cannot remain published or resurrect the deceased owner");
            passed=j.passed=true;h.succeed();
        }
        void assertCodec(){var saved=CityLifeCodec.encode(j.state);h.assertTrue(saved.equals(CityLifeCodec.encode(CityLifeCodec.decode(saved))),"The original native casualty custody has a strict round-trippable save; this is not disk restart proof");}
        long wholeGold()throws Exception{var method=j.getClass().getDeclaredMethod("moneyBoundary");method.setAccessible(true);var value=method.invoke(j);var total=value.getClass().getDeclaredMethod("total");total.setAccessible(true);return (Long)total.invoke(value);}
        void flush(){try{var method=MunicipalRoadDeathRecovery.class.getDeclaredMethod("flush",ServerLevel.class,CityLifeState.class);method.setAccessible(true);method.invoke(null,j.level,j.state);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
        String diagnostic(){return "started="+started+",tick="+j.level.getGameTime()+",denials="+denials+",joined="+accepted.size()+",walked="+walked+",replacement="+(replacement==null?null:replacement.location()+"->"+replacement.destination());}
        public void close(){if(closed)return;closed=true;try{
            var report=new LinkedHashMap<String,Object>();report.put("passed",passed);report.put("scope","Declared after-restoration custody checkpoint only; actual native late cancellation, death, refused publication, original paid transport/physical pickup. No previous production, paid restoration, complete backfill, natural generation or restart claim.");
            report.put("initial_inputs","Original finite source pickaxe declared worn7; one declared initial actual gray concrete source item; two existing household engineers published once at initial native endpoints; no subsequent item, money, body relocation or AI/gravity bypass.");
            report.put("guarded_pickup_callbacks",guardedPickupCallbacks);report.put("successor_original_return_drop_chance",.42f);report.put("baseline_whole_gold",whole);report.put("actual_whole_gold",wholeGold());report.put("original_market_net",income==null?null:income.totalCredited());report.put("original_market_events",income==null?null:income.events());report.put("original_market_problem",income==null?null:income.problem());report.put("diagnostic",diagnostic());report.put("publications",events);report.put("lease",lease);report.put("native_original",original==null?null:original.saveWithoutId(new CompoundTag()).toString());report.put("native_successor",successor==null?null:successor.saveWithoutId(new CompoundTag()).toString());report.put("saved_state",JsonParser.parseString(CityLifeCodec.encode(j.state)));
            var dir=Path.of("road-custody-evidence");Files.createDirectories(dir);Files.writeString(dir.resolve("native-road-casualty-custody.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }catch(Exception e){throw new IllegalStateException(e);}finally{if(income!=null)income.close();if(watched)NeoForge.EVENT_BUS.unregister(publication);if(original!=null&&j.level.getEntity(original.getUUID())==original)original.discard();j.close();}}
    }
    private static Object value(Object owner,String field)throws ReflectiveOperationException{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(owner);}
    private static void set(Object owner,String field,Object value)throws Exception{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);f.set(owner,value);}
}
