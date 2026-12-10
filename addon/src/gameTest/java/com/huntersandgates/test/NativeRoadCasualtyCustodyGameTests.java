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
    @GameTest(template="empty",batch="huntersgates_native_road_repeated_casualty_custody",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+32_000)
    public static void repeatedActualRoadCasualtyKeepsUncollectedNativeIdentityAndRepublishesOnlyTheCollectedRealStack(GameTestHelper h)throws Exception{
        var run=new Scene(h,true);
        NativeFixtureReadiness.run(h,"repeated_native_road_casualty_custody",()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())&&run.j.society.data.isWorldAgeInitialized(),32_000,
                ()->{try{run.step();}catch(Exception e){throw new IllegalStateException(e);}},run::close,run::diagnostic);
    }
    @GameTest(template="empty",batch="huntersgates_native_road_reentrant_casualty",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+32_000)
    public static void actualNativeDeathInsideOriginalGuardedInventoryCallbackEscrowsOnlyAfterOuterWrite(GameTestHelper h)throws Exception{
        var run=new Scene(h,true,true);
        NativeFixtureReadiness.run(h,"reentrant_native_road_casualty",()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())&&run.j.society.data.isWorldAgeInitialized(),32_000,
                ()->{try{run.step();}catch(Exception error){throw new IllegalStateException(error);}},run::close,run::diagnostic);
    }
    private static final class Scene implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;final boolean repeated,reentrant;
        CityLifeState.Civilian third,secondCasualty;NativeJourneyVillager thirdBody,secondDeadBody;
        Vec3 secondDeath,previousThird;UUID untouchedTool;boolean repeatedCommitted,collectedTool,callbackDeathObserved,callbackEscrowCommitted;
        final Consumer<EntityJoinLevelEvent> publication=this::publication;
        final List<Map<String,Object>> events=new ArrayList<>();final Set<UUID> accepted=new LinkedHashSet<>();
        CityLifeState.RepairJob job;CityLifeState.Civilian replacement;NativeJourneyVillager original,successor;
        MunicipalRoadTool.Lease lease;MunicipalRoadMaterial.Owner owner;Vec3 death,previous;
        NativeSocietyPaidHunterIncomeObservation income;
        long started=-1,deadTick=-1,previousTick,whole;double walked;int denials,guardedPickupCallbacks;boolean watched,deny=true,passed,closed,canceled;
        Scene(GameTestHelper h)throws Exception{this(h,false);}
        Scene(GameTestHelper h,boolean repeated)throws Exception{this(h,repeated,false);}
        Scene(GameTestHelper h,boolean repeated,boolean reentrant)throws Exception{
            this.h=h;this.repeated=repeated;this.reentrant=reentrant;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,repeated?"native-road-repeated-casualty-scene.json":"native-road-casualty-scene.json",true,true,true,new com.huntersandgates.transport.RoadNetworkPlan.Point(1_600_000,reentrant?1_280_000:repeated?1_120_000:960_000));
            replacement=j.state.civilians().stream().filter(c->!c.id().equals(j.worker.id())&&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).sorted(Comparator.comparing(CityLifeState.Civilian::id)).findFirst().orElseThrow();
            h.assertTrue(j.state.employ(replacement.id(),j.source.id()),"A second existing original household member becomes the initially declared workshop engineer before native readiness");
            if(repeated){
                third=j.state.civilians().stream().filter(c->!c.id().equals(j.worker.id())&&!c.id().equals(replacement.id())&&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).sorted(Comparator.comparing(CityLifeState.Civilian::id)).findFirst().orElseThrow();
                h.assertTrue(j.state.employ(third.id(),j.source.id()),"Repeated casualty uses a third existing household identity initially employed before readiness");
            }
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
            if(repeated){
                set(third,"location",j.source.id());set(third,"routine",CityLifeState.Routine.WORKING);set(third,"lastRoutineSlot",j.level.getGameTime()/6_000);
                thirdBody=new NativeJourneyVillager(j.level,j.state);thirdBody.observeWorkTransfers();thirdBody.setDropChance(EquipmentSlot.MAINHAND,.37f);thirdBody.setUUID(third.id());thirdBody.setPersistenceRequired();
                thirdBody.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);thirdBody.setPos(Vec3.atBottomCenterOf(j.source.entrance().offset(1,0,0)));j.state.density(3);
                h.assertTrue(j.level.addFreshEntity(thirdBody),"Third existing engineer publishes only at its declared initial supported workshop floor");previousThird=thirdBody.position();
            }
            observeInventory(successor);if(thirdBody!=null)observeInventory(thirdBody);
            j.body=successor;previous=successor.position();previousTick=started=j.level.getGameTime();whole=wholeGold();income=new NativeSocietyPaidHunterIncomeObservation(j.level.getServer(),j.society.data);death=original.position();
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);watched=true;
            Consumer<LivingDeathEvent> cancel=event->{if(event.getEntity()==original){canceled=true;flush();event.setCanceled(true);original.setHealth(20);}};
            NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class,cancel);
            try{original.kill();}finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(canceled&&original.isAlive()&&j.worker.health()==20&&value(a,"recovery")==null&&denials==0
                    &&MunicipalRoadTool.ownership(original.getMainHandItem()).filter(lease::equals).isPresent()&&MunicipalRoadMaterial.count(original.getInventory(),owner,Items.GRAY_CONCRETE)==1,
                    "The actual late canceled death and nested flush retain exact native tool/material and biography without creating death authority");
        }
        void observeInventory(NativeJourneyVillager observedSecond){
            observedSecond.getInventory().addListener(container->{
                if(MunicipalRoadMaterial.count(observedSecond.getInventory(),owner,Items.GRAY_CONCRETE)==0)return;
                try{
                    h.assertTrue((Boolean)value(j.state,"reconstructionCommit")&&(Boolean)value(job,"writing"),"Actual native pickup retains both original reconstruction transaction and this exact local item-write guard");
                    var before=CityLifeCodec.encode(j.state);
                    h.assertTrue(CityReconstruction.advance(j.level,j.state,CityLifeService.cycle(j.level.getServer()),256)==0&&before.equals(CityLifeCodec.encode(j.state)),"A synchronous actual native inventory callback cannot nest repair progress, payments or release the outer owner");
                    flush();h.assertTrue(before.equals(CityLifeCodec.encode(j.state)),"A nested native recovery flush cannot duplicate publication or pickup during the original transaction");guardedPickupCallbacks++;
                    if(reentrant&&observedSecond==successor&&!repeatedCommitted){
                        var a=value(job,"roadAccess");var r=value(a,"recovery");var drops=(List<?>)value(r,"drops");
                        h.assertTrue(drops.size()==1&&successor.getMainHandItem().isEmpty(),"Actual material pickup callback leaves the original worn tool uncollected");
                        var receipt=drops.getFirst();var entity=receipt.getClass().getDeclaredMethod("entity");entity.setAccessible(true);untouchedTool=(UUID)entity.invoke(receipt);
                        h.assertTrue(j.level.getEntity(untouchedTool) instanceof ItemEntity,"Same original uncollected tool identity exists before callback death");
                        var frame=successor.movement(previous,previousTick);h.assertTrue(frame.valid(),"The actual callback death has no unobserved approach");
                        secondDeath=successor.position();secondCasualty=replacement;secondDeadBody=successor;repeatedCommitted=true;callbackDeathObserved=true;
                        successor.kill();
                        h.assertTrue(!successor.isAlive()&&secondCasualty.health()==0&&secondCasualty.routine()==CityLifeState.Routine.DECEASED
                                &&(Boolean)value(j.state,"reconstructionCommit")&&(Boolean)value(job,"writing")
                                &&value(a,"recovery")==r&&((List<?>)value(r,"pending")).isEmpty()
                                &&MunicipalRoadMaterial.count(successor.getInventory(),owner,Items.GRAY_CONCRETE)==1,
                            "Actual uncanceled native die TAIL marks only the biography while the outer write still owns its actual one native material stack");
                        var dead=CityLifeCodec.encode(j.state);flush();
                        h.assertTrue(dead.equals(CityLifeCodec.encode(j.state))&&CityReconstruction.advance(j.level,j.state,CityLifeService.cycle(j.level.getServer()),256)==0,
                            "Nested callbacks after actual death still cannot settle custody, publish an item or release the outer reconstruction guard");
                    }

                }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
            });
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
            var expected=repeatedCommitted&&tool==collectedTool?secondDeath:death;
            h.assertTrue(drop.position().equals(expected),"Every native custody publication begins at its own exact observed actual death pose");
            if(tool)h.assertTrue(item.getDamageValue()==7,"The original finite leased pickaxe retains its actual initial checkpoint wear");
            if(deny){denials++;event.setCanceled(true);flush();}else accepted.add(drop.getUUID());
            events.add(Map.of("tick",j.level.getGameTime(),"entity",drop.getUUID(),"denied",deny,"item",item.toString(),"damage",item.getDamageValue(),"position",List.of(drop.getX(),drop.getY(),drop.getZ())));
        }
        void step()throws Exception{
            if(started<0){prepare();return;}
            long now=j.level.getGameTime();h.assertTrue(now==previousTick+1,"The successor is observed on every ordinary native frame");
            if(reentrant&&callbackDeathObserved&&!callbackEscrowCommitted){
                var a=value(job,"roadAccess");var r=value(a,"recovery");
                h.assertTrue(!(Boolean)value(j.state,"reconstructionCommit")&&!(Boolean)value(job,"writing")&&r!=null
                        &&value(r,"deceased").equals(secondCasualty.id())&&MunicipalRoadMaterial.count(secondDeadBody.getInventory(),owner,Items.GRAY_CONCRETE)==0
                        &&((List<?>)value(r,"pending")).size()+((List<?>)value(r,"drops")).size()==2
                        &&j.level.getEntity(untouchedTool) instanceof ItemEntity,
                    "Only after the original outer write returns does exact observed native death escrow the one committed material while preserving the original uncollected tool identity");
                replacement=third;successor=thirdBody;j.body=successor;previous=previousThird;callbackEscrowCommitted=true;assertCodec();
            }
            if(repeated&&!repeatedCommitted){
                h.assertTrue(j.level.getEntity(third.id())==thirdBody&&thirdBody.isAlive()&&!thirdBody.isNoGravity()&&(!thirdBody.isNoAi()||thirdBody.isPassenger()),"The third original body retains actual ordinary mechanics even before recovery duty");
                h.assertTrue(thirdBody.movement(previousThird,previousTick).valid(),"The third original engineer has no unobserved relocation before its later duty");previousThird=thirdBody.position();
            }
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
            if(repeated&&!repeatedCommitted&&r!=null&&((List<?>)value(r,"pending")).isEmpty()
                    &&((List<?>)value(r,"drops")).size()==1
                    &&(MunicipalRoadMaterial.count(successor.getInventory(),owner,Items.GRAY_CONCRETE)==1
                        ^MunicipalRoadTool.ownership(successor.getMainHandItem()).isPresent())){
                var drops=(List<?>)value(r,"drops");
                h.assertTrue(drops.size()==1,"Partial actual pickup leaves exactly one original uncollected native identity");
                var raw=drops.getFirst();var entity=raw.getClass().getDeclaredMethod("entity");entity.setAccessible(true);untouchedTool=(UUID)entity.invoke(raw);
                h.assertTrue(j.level.getEntity(untouchedTool) instanceof ItemEntity,"The uncollected stack remains the exact original actual native item entity");
                collectedTool=MunicipalRoadTool.ownership(successor.getMainHandItem()).isPresent();
                if(collectedTool)lease=MunicipalRoadTool.ownership(successor.getMainHandItem()).orElseThrow();
                secondDeath=successor.position();secondCasualty=replacement;secondDeadBody=successor;repeatedCommitted=true;successor.kill();
                r=value(a,"recovery");
                h.assertTrue(secondCasualty.health()==0&&secondCasualty.routine()==CityLifeState.Routine.DECEASED
                        &&MunicipalRoadMaterial.count(secondDeadBody.getInventory(),owner,Items.GRAY_CONCRETE)==0
                        &&((List<?>)value(r,"pending")).size()==1&&((List<?>)value(r,"drops")).size()==1
                        &&j.level.getEntity(untouchedTool) instanceof ItemEntity,"Second real death escrows only its actually collected stack and preserves the other original uncollected native identity");
                replacement=third;successor=thirdBody;j.body=successor;previous=successor.position();assertCodec();return;
            }
            if(r!=null){assertCodec();return;}
            h.assertTrue((!reentrant||callbackDeathObserved&&callbackEscrowCommitted)&&(!repeated||repeatedCommitted&&secondCasualty.health()==0)&&guardedPickupCallbacks>0&&accepted.size()==(repeated?3:2)&&job.repairWorker().equals(replacement.id())&&value(a,"carrier").equals(replacement.id())
                    &&MunicipalRoadTool.ownership(successor.getMainHandItem()).filter(new MunicipalRoadTool.Lease(lease.infrastructure(),lease.supplier(),lease.propertyVersion(),lease.id(),Float.floatToRawIntBits(repeated?.37f:.42f))::equals).isPresent()&&successor.getMainHandItem().getDamageValue()==7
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
            var report=new LinkedHashMap<String,Object>();report.put("passed",passed);report.put("repeated_casualty",repeated);report.put("death_in_guarded_native_callback",callbackDeathObserved);report.put("escrow_after_outer_native_write",callbackEscrowCommitted);report.put("repeated_committed",repeatedCommitted);report.put("original_uncollected_tool",untouchedTool);report.put("scope","Declared after-restoration custody checkpoint only; actual native late cancellation, death, refused publication, original paid transport/physical pickup. No previous production, paid restoration, complete backfill, natural generation or restart claim.");
            report.put("initial_inputs","Original finite source pickaxe declared worn7; one declared initial actual gray concrete source item; two existing household engineers published once at initial native endpoints; no subsequent item, money, body relocation or AI/gravity bypass.");
            report.put("guarded_pickup_callbacks",guardedPickupCallbacks);report.put("successor_original_return_drop_chance",.42f);report.put("baseline_whole_gold",whole);report.put("actual_whole_gold",wholeGold());report.put("original_market_net",income==null?null:income.totalCredited());report.put("original_market_events",income==null?null:income.events());report.put("original_market_problem",income==null?null:income.problem());report.put("diagnostic",diagnostic());report.put("publications",events);report.put("lease",lease);report.put("native_original",original==null?null:original.saveWithoutId(new CompoundTag()).toString());report.put("native_successor",successor==null?null:successor.saveWithoutId(new CompoundTag()).toString());report.put("saved_state",JsonParser.parseString(CityLifeCodec.encode(j.state)));
            var dir=Path.of("road-custody-evidence");Files.createDirectories(dir);Files.writeString(dir.resolve(reentrant?"native-road-reentrant-casualty-custody.json":repeated?"native-road-repeated-casualty-custody.json":"native-road-casualty-custody.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }catch(Exception e){throw new IllegalStateException(e);}finally{if(income!=null)income.close();if(watched)NeoForge.EVENT_BUS.unregister(publication);if(original!=null&&j.level.getEntity(original.getUUID())==original)original.discard();if(secondDeadBody!=null&&j.level.getEntity(secondDeadBody.getUUID())==secondDeadBody)secondDeadBody.discard();if(thirdBody!=null&&j.level.getEntity(thirdBody.getUUID())==thirdBody)thirdBody.discard();j.close();}}
    }
    private static Object value(Object owner,String field)throws ReflectiveOperationException{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(owner);}
    private static void set(Object owner,String field,Object value)throws Exception{var f=owner.getClass().getDeclaredField(field);f.setAccessible(true);f.set(owner,value);}
}
