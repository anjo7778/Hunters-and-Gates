package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.society.*;
import com.huntersandgates.worldgen.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Four real ordinary dedicated processes: actual full-work casualty pending
 * escrow, actual published native identities, actual completion and no replay.
 * Original clocks/budget, native registry/disk entities and all original owner
 * load/save/hash/player helpers remain authoritative. No DTO creates a body. */
public final class NativeSocietyRoadCasualtyRestartGameTests {
    private static Scenario active;
    public static void start(MinecraftServer server)throws Exception{
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated native casualty process required");
        active=new Scenario(server);DevelopmentRestartServer.observe(active::tick);
        if(!active.stage.equals("checkpoint")){active.resume();return;}
        var test=new TestFunction("native_road_casualty_restart","huntersgates:native_road_casualty_restart","huntersgates:empty",NativeFixtureReadiness.SETUP_TICK_BACKSTOP+32_002,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo value){}
            public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("Pending casualty checkpoint must stop before full completion"));}
            public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("Never reuse a failed casualty world"));}
        });runner.start();
    }
    private static final class Scenario extends NativeSocietyMunicipalRoadWorkRestartGameTests.Scenario {
        NativeRoadCasualtyJourneyGameTests.Scene full;UUID deceased;
        NativeJourneyVillager observed;boolean observedDiskBody;long nativeFrames;
        final Consumer<EntityJoinLevelEvent> publication=this::publication;
        Scenario(MinecraftServer server)throws Exception{
            super(server);check(Boolean.getBoolean("huntersgates.municipalRoadCasualtyRestart"),"Explicit saved-observer casualty mode required");
            report.put("scope","Four actual ordinary dedicated native JVMs through full original finite repair, actual casualty, pending real-item escrow, published native item identities, existing successor actual native pickup/backfill/same-tool return and completed-owner reopen. Native saved observer subtype matches pinned vanilla Villager mechanics; no generated world/crash/unpaid-cover/repeated-casualty claim.");
            report.put("observer_type","huntersgates_test:saved_journey_villager");
        }
        @Override void prepare(GameTestHelper h){try{
            check(!Files.exists(directory.resolve("road-work-checkpoint.nbt")),"Fresh-only actual native casualty world");
            var factory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
            check(level.getDataStorage().get(factory,ModernWorldSavedData.NAME)==null&&!SaveCheckpointGuard.hasModernDependents(world.resolve("data")),"No existing original or dependent save is overwritten");
            var activation=ModernWorldSavedData.disabled();level.getDataStorage().set(ModernWorldSavedData.NAME,activation);activation.save(ownerFile(ModernWorldSavedData.NAME).toFile(),level.registryAccess());net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            full=new NativeRoadCasualtyJourneyGameTests.Scene(h);fresh=full.first;var j=fresh.j;state=j.state;worker=full.replacement;deceased=j.worker.id();source=j.source;company=j.company;stock=j.sourceStock;
            infrastructure=j.society.active.get(level);roads=(com.huntersandgates.transport.roads.RoadConstructionSavedData)value(j.activeRoads.get(level),"data");
            level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);level.getDataStorage().set(com.huntersandgates.transport.roads.RoadConstructionSavedData.NAME,roads);
            chunks.addAll(j.chunks);for(var viewer:j.viewers)players.add(viewer.player);
            witness=new CompoundTag();witness.putInt("schema",1);witness.putString("run",run);witness.putLong("world_seed",level.getSeed());witness.putString("casualty_policy","native_road_casualty_v1");
            witness.putByteArray("country_decisions",new Gson().toJson(j.workCountries).getBytes(java.nio.charset.StandardCharsets.UTF_8));witness.put("terrain_decisions",WorldCitySavedData.createSurvey(j.workCities,j.workTerrain).save(new CompoundTag(),level.registryAccess()));
            witness.putByteArray("graph_decisions",new Gson().toJson(j.workGraph.snapshot()).getBytes(java.nio.charset.StandardCharsets.UTF_8));witness.putLong("planning_seed",j.workGraph.snapshot().seed());
            witness.put("activation",activation.save(new CompoundTag(),level.registryAccess()));witness.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);armed=true;
            NativeFixtureReadiness.run(h,"native_road_casualty_restart_checkpoint",()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)&&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)&&j.society.data.isWorldAgeInitialized(),32_001,
                ()->{try{
                    if(stopping)return;full.step();job=fresh.job;if(job==null||fresh.started<0||full.dead<0)return;
                    var a=access();var recovery=a.getAsJsonObject("recovery");
                    if(recovery==null||recovery.getAsJsonArray("pending").isEmpty()||!recovery.has("successor"))return;
                    check(recovery.get("successor").getAsString().equals(worker.id().toString())&&CityLifeService.persistedNativeView(full.successor)&&!full.successor.isPassenger(),"Original eligible actual native successor owns pending duty and native serialization admission before stop");
                    body=full.successor;started=fresh.started;witness.putUUID("job",job.id());witness.putUUID("worker",worker.id());witness.putUUID("deceased",deceased);witness.putLong("work_started",started);witness.putLong("death_time",full.dead);witness.putInt("death_tool_wear",full.deathWear);
                    witness.putLong("baseline_company",fresh.baselineCompany);witness.putLong("baseline_sales",fresh.baselineSales);witness.putLong("baseline_stock_cost",fresh.baselineAbstractStockCost);
                    report.put("actual_full_work_native_death_pending",true);report.put("initial_stock_or_funds_added_after_publication",false);stop();
                }catch(Exception error){throw new IllegalStateException(error);}},full::close,full::diagnostic);
        }catch(Throwable error){fail(error);}}
        void publication(EntityJoinLevelEvent event){
            if(!stage.equals("checkpoint")||job==null||!(event.getEntity() instanceof ItemEntity item))return;
            boolean material=MunicipalRoadMaterial.ownership(item.getItem()).filter(owner->owner.job().equals(job.id())).isPresent();
            boolean tool=MunicipalRoadTool.ownership(item.getItem()).filter(lease->lease.infrastructure().equals(state.infrastructureFingerprint())&&lease.supplier().equals(source.id())).isPresent();
            if(material||tool){event.setCanceled(true);report.put("native_publication_refused_before_pending_checkpoint",true);}
        }
        @Override void resume()throws Exception{
            var saved=read(directory.resolve("road-work-checkpoint.nbt"));check(saved.getString("casualty_policy").equals("native_road_casualty_v1"),"Original casualty witness required, not another component");
            super.resume();deceased=witness.getUUID("deceased");
            check(state.civilian(deceased)!=null&&state.civilian(deceased).health()==0&&state.civilian(deceased).routine()==CityLifeState.Routine.DECEASED,"The original actual native casualty reloads deceased without a cold health heuristic");
            check(access().has("recovery")!=stage.equals("verify"),"Exact original pending/published or completed recovery stage reloads");
            report.put("actual_saved_casualty_owners_loaded",true);report.put("original_work_ticks_remaining",8_000-(bootTime-started));
        }
        @Override void tick(){if(!armed||stopping||stage.equals("checkpoint"))return;try{
            long now=level.getGameTime();check(server.tickRateManager().tickrate()==20F&&now>=lastTick,"Original native20TPS and monotonic saved world clock required");
            check(income.problem()==null&&money()==bootMoney+income.totalCredited(),"All original city/player/Hunter/guild/commerce/fare accounts change only through exact observed native market receipts");
            if(stage.equals("verify")){
                check(job.complete()&&company.totalSales()==witness.getLong("sales")&&company.cash()+company.totalWages()==witness.getLong("casualty_company_and_wages"),"Completed original casualty work never repeats a material sale or labor payment");
                check(stock.saveWithFullMetadata(level.registryAccess()).equals(witness.getCompound("source_barrel"))&&countTools()==1&&toolDamage()==witness.getInt("death_tool_wear"),"The actual same worn source tool remains once after the completed-owner reopen");
                verifySurface();report.put("completed_casualty_not_replayed",true);stop();return;
            }
            check(now-started<8_000,"The original8000 work budget spans all actual JVM stops without reset");
            var actual=level.getEntity(worker.id());if(actual==null){check(now-bootTime<200,"The original saved actual native successor must load; no test body is recreated");return;}
            check(actual instanceof NativeJourneyVillager&&actual.isAlive()&&!actual.isRemoved()&&!actual.isNoGravity(),"The native entity registry reloads the same UUID observer Villager subtype with original physics");
            var current=(NativeJourneyVillager)actual;
            if(!observedDiskBody){
                check(current.actualDiskLoad()&&current.diskLoadBody()!=null&&current.tickCount-current.diskLoadBodyTick()>=0&&current.tickCount-current.diskLoadBodyTick()<=1,"Actual accepted loadedFromDisk event precedes at most one native body tick; no unseen body frames are skipped");
                var loaded=current.diskLoadBody();var expected=witness.getCompound("native_body");
                check(Objects.equals(loaded.get("Inventory"),expected.get("Inventory"))&&Objects.equals(loaded.get("HandItems"),expected.get("HandItems"))&&Objects.equals(loaded.get("HandDropChances"),expected.get("HandDropChances"))&&Objects.equals(loaded.get("Pos"),expected.get("Pos")),"Exact actual native inventory/tool/durability/equipment setting and position reload from their entity owner");
                observed=current;body=current;previous=current.diskLoadPosition();lastTick=now-1;observedDiskBody=true;report.put("native_disk_body_join_tick",current.diskLoadWorldTick());report.put("native_body_ticks_at_first_observation",current.tickCount-current.diskLoadBodyTick());
            }
            check(current==observed&&(!current.isNoAi()||current.isPassenger()),"No substituted body or disabled walking AI during native restart continuation");
            var movement=current.movement(previous,lastTick);check(movement.valid(),"Restart movement retains original exact native seating/dismount and ordinary physics proof: "+movement);walked+=movement.ordinaryDistance();largestStep=Math.max(largestStep,movement.ordinaryDistance());previous=current.position();lastTick=now;nativeFrames++;
            var a=access();
            if(stage.equals("published")){
                var recovery=a.getAsJsonObject("recovery");check(recovery!=null,"Published stage stops before original recovery is consumed");
                if(recovery.getAsJsonArray("pending").isEmpty()&&!recovery.getAsJsonArray("drops").isEmpty()&&!current.isPassenger()){
                    for(var row:recovery.getAsJsonArray("drops")){var entry=row.getAsJsonObject();var drop=level.getEntity(UUID.fromString(entry.get("entity").getAsString()));check(drop instanceof ItemEntity&&!drop.isRemoved(),"Every published original custody identity is an actual loaded native item entity before stop");}
                    report.put("actual_published_native_item_identities",true);stop();
                }
                return;
            }
            if(!job.complete())return;
            check(!a.has("recovery")&&!a.has("tool")&&!a.get("uncertain").getAsBoolean()&&worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id())&&current.getMainHandItem().isEmpty()&&!CityLifeService.persistedNativeView(current),"The actual original successor finishes native backfill and returns its real tool before releasing custody");
            check(company.totalSales()==witness.getLong("baseline_sales")+18&&company.cash()+company.totalWages()+stockCost()-witness.getLong("baseline_stock_cost")==witness.getLong("baseline_company")+19,"Only original18 material and1 labor receipts settle, with exact real wages/ordinary stock costs across processes");
            check(countTools()==1&&toolDamage()==witness.getInt("death_tool_wear"),"Exactly the same real worn finite tool returns once after original casualty recovery");verifySurface();report.put("actual_casualty_continuation_complete",true);stop();
        }catch(Throwable error){fail(error);}}
        JsonObject access(){return JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject().getAsJsonArray("repairs").asList().stream().map(JsonElement::getAsJsonObject).filter(row->row.get("id").getAsString().equals(job.id().toString())).findFirst().orElseThrow().getAsJsonObject("roadAccess");}
        long stockCost(){return company.stock().entrySet().stream().mapToLong(e->Math.multiplyExact((long)e.getValue(),e.getKey().supplierPrice())).sum();}
        @Override void saved()throws Exception{
            check(deceased!=null&&state.civilian(deceased).health()==0,"Actual deceased biography remains authoritative at normal stop");
            witness.putUUID("deceased",deceased);witness.putLong("casualty_company_and_wages",company.cash()+company.totalWages());
            witness.putByteArray("casualty_access",access().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(body!=null&&body.getMainHandItem().isEmpty())witness.remove("tool_stack");
            report.put("native_casualty_frames_after_reload",nativeFrames);report.put("deceased",deceased);report.put("casualty_access",access());
            report.put("actual_native_tool_damage",toolDamage());super.saved();
        }
        @Override void writeReport()throws Exception{Files.writeString(directory.resolve("municipal-road-casualty-"+stage+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");}
    }
    private static Object value(Object target,String field)throws Exception{var f=target.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(target);}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(128L*1024*1024));}
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
