package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.service.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Proxy;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Two ordinary 20-TPS JVMs, one original endpoint engineer and one finite
 * recorded support item. Fresh setup deliberately denies native publication;
 * resume only observes loaded owners and their normal retry. This is normal
 * stop recovery, not travel, generated-world activation or crash atomicity. */
public final class NativeSocietyConfirmedCargoRestartGameTests {
    private static final Gson JSON=new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private static final long NBT_BUDGET=768L*1024*1024;
    private static final int PHASE_TICKS=160,DEATH_TICKS=30;
    private static Scenario active;
    private NativeSocietyConfirmedCargoRestartGameTests() {}
    public static void start(MinecraftServer server)throws Exception {
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated server owns this observation");
        active=new Scenario(server);ConfirmedCargoRestartServer.observe(active::tick);
        if(active.stage.equals("resume")){active.resume();return;}
        var test=new TestFunction("confirmed_cargo_restart","huntersgates:confirmed_cargo_checkpoint","huntersgates:empty",PHASE_TICKS,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld())
                .newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo value) {}
            @Override public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("A denied checkpoint is not completed repair work"));}
            @Override public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("No rerun may replace this saved world"));}
        });
        runner.start();
    }
    private static final class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;final String stage,run;final long bootTime;
        final Map<String,Object> report=new LinkedHashMap<>();final List<Map<String,Object>> publications=new ArrayList<>();
        final List<EntityJoinLevelEvent> publicationEvents=new ArrayList<>();
        final List<Map<String,Object>> publicationOwnership=new ArrayList<>();
        final Set<Long> chunks=new TreeSet<>();final List<ServerPlayer> players=new ArrayList<>();final List<EmbeddedChannel> channels=new ArrayList<>();
        final Set<UUID> candidates=new LinkedHashSet<>();
        Object endpoint,original;Villager body;CityLifeState state;CityLifeState.Civilian worker;CityLifeState.RepairJob job;
        CityLifeState.RepairCargo originalCargo;InfrastructureSavedData infrastructure;BarrelBlockEntity source;BlockPos sourcePos;
        CompoundTag witness,sourceAtStop,servicesAtStop;JsonObject baseline;Map<String,Object> stoppedState;
        Vec3 pose;AABB area;long preparedTick=-1,killedTick=-1,acceptedTick=-1;boolean armed,stopping,finished;
        Consumer<EntityJoinLevelEvent> publication;String callbackError;
        Scenario(MinecraftServer server)throws Exception {
            this.server=server;level=server.overworld();bootTime=level.getGameTime();directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();stage=System.getProperty("huntersgates.confirmedCargoRestartStage","");
            run=System.getProperty("huntersgates.confirmedCargoRestartRun","");UUID.fromString(run);
            check(List.of("checkpoint","resume").contains(stage)&&Files.readString(directory.resolve("confirmed-cargo-restart-run.marker")).trim().equals(run),"Exact same isolated host run and stage");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world")&&server.tickRateManager().tickrate()==20F,"Original native world and unchanged 20-TPS clock");
            check(!Files.exists(directory.resolve(stage+"-result.json")),"No process overwrites earlier evidence");
            report.put("schema",2);report.put("run",run);report.put("stage",stage);report.put("pid",ProcessHandle.current().pid());
            report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());report.put("started",Instant.now().toString());
            report.put("world",world.toString());report.put("native_seed",level.getSeed());report.put("boot_time",bootTime);report.put("tick_rate",20);
            report.put("phase_tick_limit",PHASE_TICKS);report.put("death_interval",DEATH_TICKS);report.put("publications",publications);
            report.put("publication_ownership",publicationOwnership);
            report.put("scope","Fresh finite endpoint setup; actual denied death publication, normal saved stop and new-JVM retry; no walking or crash-atomicity claim");
        }
        @SuppressWarnings("unchecked") void prepare(GameTestHelper helper) {
            try {
                check(!Files.exists(directory.resolve("checkpoint.nbt")),"Fresh setup refuses prior custody evidence");preparedTick=level.getGameTime();
                var type=Class.forName("com.huntersandgates.test.NativeSocietyConfirmedCargoDeathGameTests$Endpoint");
                var constructor=type.getDeclaredConstructor(GameTestHelper.class,boolean.class,String.class);constructor.setAccessible(true);
                endpoint=constructor.newInstance(helper,false,"restart-checkpoint");original=value(endpoint,"original");
                call(original,"authorOriginalDropFloor");state=(CityLifeState)value(endpoint,"state");body=(Villager)value(endpoint,"body");
                source=(BarrelBlockEntity)value(endpoint,"stock");sourcePos=source.getBlockPos();job=(CityLifeState.RepairJob)call(endpoint,"job");
                worker=state.civilian(body.getUUID());originalCargo=job.repairCargo();pose=body.position();area=body.getBoundingBox().inflate(4);
                var activeField=InfrastructureServer.class.getDeclaredField("ACTIVE");activeField.setAccessible(true);
                infrastructure=((Map<ServerLevel,InfrastructureSavedData>)activeField.get(null)).get(level);
                check(infrastructure!=null&&infrastructure.healthy(),"Fresh endpoint has its actual original infrastructure owner");
                level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);
                check(originalCargo!=null&&originalCargo.item().equals("minecraft:smooth_quartz")&&originalCargo.cursor()==2&&source.isEmpty()
                        &&job.cursor()==0&&job.restored()==0&&job.supportIndex()==2&&job.paidAhead().isEmpty(),"One actual original future support item is carried, with no paid repair prefix");
                report.put("before_readiness",snapshot());armed=true;
                var actionType=Class.forName(type.getName().replace("$Endpoint","$Action"));
                var action=Proxy.newProxyInstance(actionType.getClassLoader(),new Class<?>[]{actionType},(proxy,method,args)->{
                    if(method.getName().equals("run")){ready();return null;}
                    if(method.getName().equals("toString"))return "Original confirmed-cargo checkpoint readiness";
                    if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);return proxy==args[0];
                });
                var ready=type.getDeclaredMethod("ready",actionType);ready.setAccessible(true);ready.invoke(endpoint,action);
            }catch(Throwable failure){fail(failure);}
        }
        @SuppressWarnings("unchecked") void ready()throws Exception {
            check(level.getGameTime()-preparedTick<=120&&level.getEntity(worker.id())==body&&body.isAlive()&&body.position().equals(pose),"Original registered body reaches readiness within the existing 120-tick prerequisite");
            check(com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)&&SocietyServices.nativeData(server).isWorldAgeInitialized(),"Original native monetary owners initialized before the death interval");
            check(originalCargo.equals(job.repairCargo())&&source.isEmpty(),"Readiness has not consumed, delivered or replaced the declared finite input");
            Object retained=value(endpoint,"retained");chunks.addAll((Set<Long>)value(retained,"chunks"));
            players.add(((TestHunters)value(retained,"observer")).player);
            check(chunks.size()==9&&players.getFirst().isCreative()&&!players.getFirst().isSpectator(),"The existing endpoint observer and nine actual source/drop chunks are retained");
            field(endpoint,"blockPublication",true);call(endpoint,"watch");
            baseline=new JsonObject();baseline.addProperty("job",job.id().toString());baseline.addProperty("worker",worker.id().toString());
            baseline.addProperty("supplier",originalCargo.supplier());baseline.addProperty("item",originalCargo.item());baseline.addProperty("cargo_index",originalCargo.cursor());
            baseline.add("pose",JSON.toJsonTree(List.of(pose.x,pose.y,pose.z)));baseline.addProperty("dimension",level.dimension().location().toString());
            baseline.add("finances",finances());baseline.addProperty("money",money());baseline.add("records",JSON.toJsonTree(records()));
            baseline.addProperty("plan",infrastructure.plan().fingerprint());baseline.addProperty("work_cycle",CityLifeService.cycle(server));
            report.put("before_kill",snapshot());killedTick=level.getGameTime();body.kill();
            check((boolean)call(endpoint,"pending",new Class<?>[]{net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class},new Object[]{null}),"Actual original uncancelled native death enters its pending owner before confirmation");
            report.put("actual_pending_before_confirmation",true);
        }
        void resume()throws Exception {
            witness=read(directory.resolve("checkpoint.nbt"));baseline=JsonParser.parseString(new String(witness.getByteArray("baseline_json"),StandardCharsets.UTF_8)).getAsJsonObject();
            check(witness.getString("run").equals(run)&&witness.getString("stage").equals("checkpoint")&&level.getSeed()==witness.getLong("seed")
                    &&bootTime==witness.getLong("saved_time"),"Same native saved world, seed and clock reopen in the new JVM");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            observeResumeEnvelope(carrier);
            check(carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null&&services().equals(witness.getCompound("services")),"The original native Society envelope loads exactly before ordinary recovery");
            state=carrier.hg$getServices().cityLife();worker=state.civilian(UUID.fromString(baseline.get("worker").getAsString()));
            job=state.repairs().stream().filter(j->j.id().toString().equals(baseline.get("job").getAsString())).findFirst().orElseThrow();
            check(worker!=null&&worker.health()==0&&worker.routine()==CityLifeState.Routine.DECEASED&&worker.workCargoDeath()!=null
                    &&job.repairCargo()!=null&&level.getEntity(worker.id())==null,"Original deceased identity, confirmed metadata and sole real cargo load without any civilian body");
            originalCargo=job.repairCargo();var p=worker.workCargoDeath();pose=new Vec3(p.x(),p.y(),p.z());area=new AABB(pose,pose).inflate(5);
            sourcePos=new BlockPos(witness.getInt("source_x"),witness.getInt("source_y"),witness.getInt("source_z"));
            var factory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
            infrastructure=level.getDataStorage().get(factory,InfrastructureSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure")),"Same saved original infrastructure, with no activation, survey, writer or new view");
            for(long key:witness.getLongArray("chunks"))check(chunks.add(key)&&level.getForcedChunks().contains(key),"Only original saved chunk tickets may load this drop area");
            check(chunks.size()==9&&forced().equals(longSet(witness.getLongArray("all_forced_chunks"))),"No resume chunk ticket is added or replaced");
            // Ordinary native playerdata loading only. No civilian construction,
            // endpoint movement, world setter, inventory or financial assignment.
            loadPlayer(witness.getCompound("observer"));
            check(services().equals(witness.getCompound("services"))&&finances().equals(baseline.getAsJsonObject("finances"))&&money()==baseline.get("money").getAsLong(),"Loading the original observer changes no gameplay custody or money");
            report.put("previous_witness_sha256",sha(directory.resolve("checkpoint.nbt")));report.put("exact_saved_services_loaded",true);
            report.put("exact_saved_infrastructure_loaded",true);report.put("original_forced_chunks_loaded",true);report.put("native_playerdata_loaded",true);
            report.put("original_body_absent",true);report.put("resume_fixture_constructions",0);report.put("resume_chunk_tickets_added",0);
            report.put("initial_state",snapshot());preparedTick=bootTime;publication=this::observePublication;NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);armed=true;
        }
        void observePublication(EntityJoinLevelEvent event) {
            if(event.getLevel()!=level||!(event.getEntity() instanceof ItemEntity item)||!plain(item)||!area.contains(item.position()))return;
            try {
                check(publications.size()<16,"Bounded original publication evidence");candidates.add(item.getUUID());publicationEvents.add(event);
                var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("uuid",item.getUUID().toString());
                row.put("item",BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString());row.put("count",item.getItem().getCount());row.put("position",List.of(item.getX(),item.getY(),item.getZ()));
                row.put("guarded",value(state,"reconstructionCommit"));row.put("proof_reserved",worker.workCargoDeath()==null);row.put("cargo_reserved",job.repairCargo()==null);
                row.put("worker_retained",worker.id().equals(job.repairWorker()));row.put("previously_invisible",level.getEntity(item.getUUID())==null);row.put("event_canceled",event.isCanceled());publications.add(row);
            }catch(Throwable failure){callbackError=failure.toString();} // observation cannot change native publication semantics
        }
        void tick() {
            if(!armed||stopping||finished)return;
            try {
                check(server.tickRateManager().tickrate()==20F&&level.getGameTime()-preparedTick<PHASE_TICKS,"Original 160-tick component limit and native clock remain unchanged");
                if(baseline==null)return;
                check(callbackError==null,"Native publication observation failed: "+callbackError);
                check(state==((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server)).hg$getServices().cityLife()
                        &&state.civilian(worker.id())==worker&&state.repairs().contains(job),"Exact original current state/person/job owners remain installed");
                invariant();
                if(stage.equals("checkpoint")) {
                    if(level.getGameTime()-killedTick<DEATH_TICKS)return;
                    check(worker.workCargoDeath()!=null&&job.repairCargo().equals(originalCargo)&&body.isRemoved()&&level.getEntity(worker.id())==null,"Actual confirmed death retires the original body while denied publication retains its original cargo");
                    check(((Number)value(endpoint,"attempts")).intValue()>0&&((List<?>)call(endpoint,"accepted")).isEmpty()
                            &&(boolean)value(endpoint,"reserved")&&(boolean)value(endpoint,"exactPose"),"Actual native rejection preserves reserved custody and the original unmodified death pose");
                    report.put("denied_publications",value(endpoint,"attempts"));report.put("denied_candidates",((Set<?>)value(endpoint,"candidates")).stream().map(Object::toString).toList());
                    report.put("guarded_denial",true);report.put("body_retired_before_stop",true);stop();return;
                }
                check(level.getEntity(worker.id())==null,"Resume never hydrates or republishes the deceased civilian body");
                source=loadedSource();
                if(source!=null)check(source.saveWithFullMetadata(level.registryAccess()).equals(witness.getCompound("source_barrel")),"Actual original native source barrel reloads exactly");
                if(job.repairCargo()!=null)return;
                check(publications.size()==1&&publicationEvents.size()==1&&candidates.size()==1,
                        "Exactly one original publication event owns the released finite cargo");
                var published=(ItemEntity)publicationEvents.getFirst().getEntity();
                boolean accessible=observePublicationOwnership(published,publicationEvents.getFirst());
                if(acceptedTick<0){
                    var event=publications.getFirst();
                    check(published.getUUID().toString().equals(event.get("uuid")),"The accepted entity is the exact observed native publication");
                    acceptedTick=((Number)event.get("tick")).longValue();
                    check(acceptedTick>bootTime&&acceptedTick<=level.getGameTime(),"Replay observation starts at the actual publication tick, independent of equal-priority subscriber ordering");
                }
                // Publication may precede native section visibility on reopen.
                // Wait only while the exact live item remains installed in its
                // original native section; loss still fails on this same tick.
                if(!accessible)return;
                var accepted=accepted();check(accepted.size()==1&&accepted.getFirst().getItem().getCount()==1&&publications.size()==1,"Exactly one original finite item is published through ordinary native recovery");
                if(source==null||!NativeFixtureReadiness.ready(level,chunks,BlockPos.containing(pose).getY())||level.getGameTime()-acceptedTick<DEATH_TICKS)return;
                var ownership=publicationOwnership.getLast();
                if(!"TICKING".equals(ownership.get("section_status"))||!Boolean.TRUE.equals(ownership.get("entities_loaded"))
                        ||!Boolean.TRUE.equals(ownership.get("position_ticking")))return;
                check(worker.workCargoDeath()==null&&job.repairWorker()==null&&source.isEmpty(),"Accepted publication clears original cargo, confirmation and staffing, without restoring native source stock");
                report.put("exact_native_barrel_loaded",true);report.put("native_entity_chunks_ready",true);report.put("no_replay_ticks",level.getGameTime()-acceptedTick);stop();
            }catch(Throwable failure){fail(failure);}
        }
        @SuppressWarnings("unchecked") boolean observePublicationOwnership(ItemEntity item,EntityJoinLevelEvent event)throws Exception {
            var manager=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level).hg$entitySections();
            var storage=(EntitySectionStorage<Entity>)value(manager,"sectionStorage");
            var section=storage.getSection(SectionPos.asLong(item.blockPosition()));
            var members=section==null?List.<Entity>of():section.getEntities().filter(e->e.getUUID().equals(item.getUUID())).toList();
            var visible=level.getEntity(item.getUUID());boolean accessible=section!=null&&section.getStatus().isAccessible();
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("uuid",item.getUUID().toString());
            row.put("item",BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString());row.put("count",item.getItem().getCount());
            row.put("position",List.of(item.getX(),item.getY(),item.getZ()));row.put("level_matches",item.level()==level);
            row.put("alive",item.isAlive());row.put("removed",item.isRemoved());row.put("added",item.isAddedToLevel());row.put("always_ticking",item.isAlwaysTicking());
            row.put("known_uuid",manager.isLoaded(item.getUUID()));row.put("section_count",members.size());
            row.put("exact_section_member",members.size()==1&&members.getFirst()==item);row.put("section_status",section==null?null:section.getStatus().name());
            row.put("section_accessible",accessible);row.put("visible_same",visible==item);row.put("visible_absent",visible==null);
            row.put("entities_loaded",level.areEntitiesLoaded(new ChunkPos(item.blockPosition()).toLong()));
            row.put("position_ticking",level.isPositionEntityTicking(item.blockPosition()));row.put("event_canceled",event.isCanceled());
            check(publicationOwnership.size()<PHASE_TICKS,"Native publication ownership evidence remains within the original phase bound");publicationOwnership.add(row);
            check(item.level()==level&&item.isAlive()&&!item.isRemoved()&&item.isAddedToLevel()&&!item.isAlwaysTicking()
                    &&plain(item)&&item.getItem().getCount()==1&&!event.isCanceled()&&manager.isLoaded(item.getUUID())
                    &&members.size()==1&&members.getFirst()==item,
                    "Released cargo remains the same live one-item entity installed in its actual native section");
            check(accessible?visible==item:visible==null,"Native UUID visibility agrees with the original item's actual section status");
            return accessible;
        }
        void invariant() {
            check(job.cursor()==0&&job.restored()==0&&job.supportIndex()==2&&job.paidAhead().isEmpty()
                    &&JSON.toJsonTree(records()).equals(baseline.get("records")),"Original recorded pending support/door order and unpaid progress never change");
            check(finances().equals(baseline.getAsJsonObject("finances"))&&money()==baseline.get("money").getAsLong(),"Every original account and joined monetary custodian remains conserved across death/retry");
            check(CityLifeService.cycle(server)==baseline.get("work_cycle").getAsLong(),"This bounded death interval cannot hide another work-cycle settlement");
            check(heldPlayers()==0,"The saved visibility observer cannot collect the tested material");
        }
        void stop()throws Exception {
            stopping=true;invariant();check(source!=null&&source.isEmpty(),"Actual original source barrel is loaded and unchanged at normal stop");
            for(var player:players)playerStorage(server).save(player);
            sourceAtStop=source.saveWithFullMetadata(level.registryAccess());servicesAtStop=services();stoppedState=snapshot();
            report.put("stopped_state",stoppedState);report.put("baseline",baseline);report.put("original_records",records());
            report.put("source_barrel_position",List.of(sourcePos.getX(),sourcePos.getY(),sourcePos.getZ()));report.put("chunks",chunks.stream().map(k->List.of(ChunkPos.getX(k),ChunkPos.getZ(k))).toList());
            report.put("prepared_tick",preparedTick);report.put("killed_tick",stage.equals("checkpoint")?killedTick:witness.getLong("killed_tick"));
            report.put("accepted_tick",acceptedTick);report.put("observer",players.getFirst().getUUID().toString());
            // Deliberately no fixture close/succeed: it would restore earlier
            // owners, remove the true corpse/item, and erase this saved cut.
            NativeStopEvidence.observe(server,()->{try{finishSaved();}catch(Throwable failure){fail(failure);}});server.halt(false);
        }
        void finishSaved()throws Exception {
            check(services().equals(servicesAtStop)&&finances().equals(baseline.getAsJsonObject("finances")),"No trailing normal shutdown changes the exact confirmation/cargo/account cut");
            check(read(world.resolve("level.dat")).getCompound("Data").getLong("Time")==level.getGameTime(),"Native level.dat contains the actual stopping clock");
            var nativeServices=read(ownerFile(societyName())).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            check(nativeServices.equals(servicesAtStop),"Actual native Society file saves the entire observed original service envelope");
            var nativeInfrastructure=infrastructure.save(new CompoundTag(),level.registryAccess());
            check(read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(nativeInfrastructure),"Native DataStorage saves the original infrastructure owner");
            var tag=new CompoundTag();tag.putString("run",run);tag.putString("stage",stage);tag.putLong("seed",level.getSeed());tag.putLong("saved_time",level.getGameTime());
            tag.putLong("killed_tick",stage.equals("checkpoint")?killedTick:witness.getLong("killed_tick"));tag.putByteArray("baseline_json",JSON.toJson(baseline).getBytes(StandardCharsets.UTF_8));
            tag.put("services",nativeServices.copy());tag.put("infrastructure",nativeInfrastructure);tag.put("source_barrel",sourceAtStop.copy());
            tag.putInt("source_x",sourcePos.getX());tag.putInt("source_y",sourcePos.getY());tag.putInt("source_z",sourcePos.getZ());
            tag.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());tag.putLongArray("all_forced_chunks",forced().stream().mapToLong(Long::longValue).toArray());
            var player=players.getFirst();var observer=new CompoundTag();observer.putUUID("id",player.getUUID());observer.putString("name",player.getGameProfile().getName());observer.putLong("gold",PlayerGuildFunds.balance(player));
            observer.putDouble("x",player.getX());observer.putDouble("y",player.getY());observer.putDouble("z",player.getZ());observer.putInt("mode",player.gameMode.getGameModeForPlayer().getId());tag.put("observer",observer);
            writeNbt(directory.resolve(stage+".nbt"),tag);report.put("status",stage.equals("checkpoint")?"checkpoint_saved":"passed");
            report.put("native_stop_returned",true);report.put("witness_sha256",sha(directory.resolve(stage+".nbt")));report.put("saved_time",level.getGameTime());
            report.put("society_file",relative(ownerFile(societyName())));report.put("infrastructure_file",relative(ownerFile(InfrastructureSavedData.NAME)));
            report.put("owner_sha256",ownerHashes());report.put("finished",Instant.now().toString());writeReport();finished=true;
        }
        Map<String,Object> snapshot()throws Exception {
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("job",job.id().toString());row.put("worker",worker.id().toString());
            row.put("cursor",job.cursor());row.put("restored",job.restored());row.put("support_index",job.supportIndex());row.put("paid_ahead",job.paidAhead().stream().sorted().toList());
            row.put("repair_worker",job.repairWorker()==null?"":job.repairWorker().toString());row.put("cargo",job.repairCargo()==null?0:1);
            row.put("cargo_item",job.repairCargo()==null?"":job.repairCargo().item());row.put("cargo_index",job.repairCargo()==null?-1:job.repairCargo().cursor());
            row.put("confirmation",JSON.toJsonTree(worker.workCargoDeath()));row.put("health",worker.health());row.put("routine",worker.routine().name());
            row.put("body_registered",level.getEntity(worker.id())!=null);row.put("source_empty",source==null?null:source.isEmpty());
            row.put("finances",finances());row.put("money",money());row.put("native_items",accepted().stream().map(i->Map.of("uuid",i.getUUID().toString(),"item",BuiltInRegistries.ITEM.getKey(i.getItem().getItem()).toString(),"count",i.getItem().getCount(),"position",List.of(i.getX(),i.getY(),i.getZ()))).toList());return row;
        }
        List<Map<String,Object>> records(){return job.blocks().stream().map(r->Map.<String,Object>of("position",List.of(r.position().x(),r.position().y(),r.position().z()),"block",r.block(),"properties",r.properties())).toList();}
        BarrelBlockEntity loadedSource(){var chunk=level.getChunkSource().getChunkNow(sourcePos.getX()>>4,sourcePos.getZ()>>4);return chunk!=null&&chunk.getBlockEntities().get(sourcePos) instanceof BarrelBlockEntity barrel?barrel:null;}
        boolean plain(ItemEntity item){return ItemStack.isSameItemSameComponents(item.getItem(),new ItemStack(Items.SMOOTH_QUARTZ));}
        List<ItemEntity> accepted(){return candidates.stream().map(level::getEntity).filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast).filter(this::plain).filter(i->!i.isRemoved()).toList();}
        int heldPlayers(){int n=0;for(var p:players)for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(Items.SMOOTH_QUARTZ))n+=p.getInventory().getItem(i).getCount();return n;}
        JsonObject finances(){
            var root=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();var result=new JsonObject();
            for(String key:List.of("initialCapital","externalInflow","externalOutflow","publicFunds"))result.add(key,root.get(key).deepCopy());
            var people=new JsonObject();for(var raw:root.getAsJsonArray("civilians")){var r=raw.getAsJsonObject();people.add(r.get("id").getAsString(),r.get("gold").deepCopy());}result.add("people",people);
            var companies=new JsonObject();for(var raw:root.getAsJsonArray("businesses")){var r=raw.getAsJsonObject();var values=new JsonObject();for(String k:List.of("cash","totalSales","totalWages"))values.add(k,r.get(k).deepCopy());companies.add(r.get("facility").getAsString(),values);}result.add("companies",companies);
            for(String name:List.of("development","housingDevelopment","housing"))if(root.has(name)){var owner=root.getAsJsonObject(name);result.add(name,name.equals("housing")?owner.get("contributions").deepCopy():owner.get("escrow").deepCopy());}return result;
        }
        long money(){
            long total=state.totalGold();var data=SocietyServices.nativeData(server);var ids=new HashSet<UUID>();
            for(var profile:data.allHunterProfiles())if(profile!=null&&profile.hunterId!=null){check(ids.add(profile.hunterId)&&profile.marketGold>=0,"Unique nonnegative original Hunter wallet");total=Math.addExact(total,profile.marketGold);}
            ids.clear();for(var player:players){check(ids.add(player.getUUID()),"Unique actual observer wallet");total=Math.addExact(total,PlayerGuildFunds.balance(player));}
            for(var guild:net.solocraft.guild.GuildSavedData.get(level).allGuilds())total=Math.addExact(total,com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,data));
            var transport=TransportService.state(server);check(transport!=null,"Original transport custody is loaded");for(var trip:transport.trips())total=Math.addExact(total,trip.refundable());
            var encoded=TransportCodec.encode(transport);for(String account:List.of("revenue","refunds"))for(var raw:encoded.getList(account,Tag.TAG_COMPOUND))total=Math.addExact(total,((CompoundTag)raw).getLong("amount"));
            var commerce=SocietyServices.state(server).commerce();for(var lot:commerce.lots()){if(lot.status==CommerceState.LotStatus.AUCTION&&lot.bidder!=null)total=Math.addExact(total,lot.bid);else check(lot.bid==0&&lot.bidder==null,"Closed lots retain no bid custody");}
            for(var payment:commerce.payments())total=Math.addExact(total,payment.amount);for(var order:commerce.orders())if(order.status==CommerceState.OrderStatus.WORKING)total=Math.addExact(total,order.fee);
            for(var contract:commerce.contracts())total=Math.addExact(total,contract.escrow);return Math.addExact(total,commerce.insuranceReserve());
        }
        @SuppressWarnings("unchecked") void loadPlayer(CompoundTag saved)throws Exception {
            var profile=new GameProfile(saved.getUUID("id"),saved.getString("name"));var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);var player=new ServerPlayer(server,level,profile,cookie.clientInformation());
            var connection=new Connection(PacketFlow.SERVERBOUND);channels.add(new EmbeddedChannel(connection));NetworkRegistry.configureMockConnection(connection);player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
            var loaded=server.getPlayerList().load(player);check(loaded.isPresent(),"Original native observer playerdata must exist");
            // Native PlayerList.placeNewPlayer performs this separate mode load
            // after PlayerDataStorage.load; readAdditionalSaveData does not.
            player.loadGameTypes(loaded.orElseThrow());
            check(PlayerGuildFunds.balance(player)==saved.getLong("gold")&&player.gameMode.getGameModeForPlayer().getId()==saved.getInt("mode")
                    &&player.isCreative()&&!player.isSpectator()&&player.position().equals(new Vec3(saved.getDouble("x"),saved.getDouble("y"),saved.getDouble("z"))),"Same native saved observer position, Creative mode and wallet load without assignment");
            check(!player.getBoundingBox().inflate(2).intersects(area),"The saved observer remains outside native item pickup reach");
            level.addNewPlayer(player);var f=PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);var accounts=(Map<UUID,ServerPlayer>)f.get(server.getPlayerList());
            check(accounts.putIfAbsent(player.getUUID(),player)==null,"One original saved observer is registered once");players.add(player);
        }
        Set<Long> forced(){var result=new TreeSet<Long>();for(long key:level.getForcedChunks())result.add(key);return result;}
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        /** Diagnostics only. The original exact native-envelope assertion
         * below this observation remains authoritative, including JSON bytes.
         * Parsed JSON equality describes a difference; it cannot admit resume. */
        void observeResumeEnvelope(SocietyServicesCarrier carrier){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("run",run);
            row.put("pid",ProcessHandle.current().pid());row.put("game_tick",level.getGameTime());row.put("boot_time",bootTime);
            try{
                row.put("carrier_null",carrier==null);
                row.put("services_null",carrier==null||carrier.hg$getServices()==null);
                row.put("quarantine_present",carrier!=null&&carrier.hg$getQuarantinedServices()!=null);
                var expected=witness.getCompound("services");var actual=services();
                // The independent gate reader pins this original owner path;
                // obtaining its path does not request or initialize SavedData.
                var nativeFile=ownerFile("hunter_society");var nativeRoot=read(nativeFile);
                var disk=nativeRoot.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
                row.put("native_owner_file",relative(nativeFile));row.put("native_owner_sha256",sha(nativeFile));
                row.put("expected_equals_native_disk",expected.equals(disk));row.put("expected_equals_reencoded",expected.equals(actual));
                row.put("native_disk_equals_reencoded",disk.equals(actual));
                var retained=new CompoundTag();retained.put("expected",expected.copy());retained.put("actual_reencoded",actual.copy());retained.put("native_disk",disk.copy());
                if(carrier!=null&&carrier.hg$getQuarantinedServices()!=null)retained.put("quarantine",carrier.hg$getQuarantinedServices().copy());
                var retainedPath=directory.resolve("resume-envelope-observation.nbt");
                if(Files.exists(retainedPath))throw new java.io.IOException("Envelope observation cannot replace earlier evidence");
                NbtIo.writeCompressed(retained,retainedPath);force(retainedPath);row.put("retained_nbt_sha256",sha(retainedPath));
                var keys=new TreeSet<String>();keys.addAll(expected.getAllKeys());keys.addAll(actual.getAllKeys());
                if(keys.size()>32)throw new IllegalStateException("Unexpectedly unbounded service domains");
                var domains=new LinkedHashMap<String,Object>();
                for(String key:keys){
                    var domain=new LinkedHashMap<String,Object>();var before=expected.get(key);var after=actual.get(key);
                    domain.put("expected_type",before==null?null:before.getId());domain.put("actual_type",after==null?null:after.getId());
                    domain.put("native_equal",Objects.equals(before,after));
                    if(before instanceof ByteArrayTag original&&after instanceof ByteArrayTag loaded){
                        byte[] a=original.getAsByteArray(),b=loaded.getAsByteArray();
                        domain.put("expected_bytes",a.length);domain.put("actual_bytes",b.length);
                        domain.put("expected_sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(a)));
                        domain.put("actual_sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b)));
                        if(Set.of("life","civic","citylife").contains(key))try{
                            domain.put("json_values_equal",Objects.equals(strictObservedJson(a),strictObservedJson(b)));
                        }catch(Exception invalid){domain.put("json_observation_error",invalid.toString());}
                    }
                    domains.put(key,domain);
                }
                row.put("domains",domains);
            }catch(Exception failure){row.put("observation_error",failure.toString());}
            try{
                String json=JSON.toJson(row);com.mojang.logging.LogUtils.getLogger().info("HG_CARGO_RESUME_ENVELOPE {}",json);
                var path=directory.resolve("resume-envelope-observation.json");
                Files.writeString(path,json+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);force(path);
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Cargo resume envelope observation_error {}",failure.toString());}
        }
        private static Object strictObservedJson(byte[] bytes)throws Exception{
            String text=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
            try(var reader=new com.google.gson.stream.JsonReader(new java.io.StringReader(text))){
                reader.setLenient(false);Object result=strictObservedJson(reader,new int[]{0},0);
                if(reader.peek()!=com.google.gson.stream.JsonToken.END_DOCUMENT)throw new java.io.IOException("Trailing JSON value");
                return result;
            }
        }
        private static Object strictObservedJson(com.google.gson.stream.JsonReader reader,int[] nodes,int depth)throws Exception{
            if(++nodes[0]>2_000_000||depth>64)throw new java.io.IOException("Observed JSON exceeds its structural bound");
            return switch(reader.peek()){
                case BEGIN_OBJECT->{
                    var object=new LinkedHashMap<String,Object>();reader.beginObject();
                    while(reader.hasNext()){
                        String key=reader.nextName();if(object.containsKey(key))throw new java.io.IOException("Duplicate observed JSON key");
                        object.put(key,strictObservedJson(reader,nodes,depth+1));
                    }
                    reader.endObject();yield object;
                }
                case BEGIN_ARRAY->{
                    var array=new ArrayList<Object>();reader.beginArray();
                    while(reader.hasNext())array.add(strictObservedJson(reader,nodes,depth+1));
                    reader.endArray();yield array;
                }
                case STRING->reader.nextString();
                case NUMBER->new java.math.BigDecimal(reader.nextString());
                case BOOLEAN->reader.nextBoolean();
                case NULL->{reader.nextNull();yield null;}
                default->throw new java.io.IOException("Unexpected observed JSON token");
            };
        }
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One original native Society file");return names.getFirst();}
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();}
        String relative(Path path){return world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\','/');}
        Map<String,String> ownerHashes()throws Exception {
            var paths=new TreeSet<Path>();paths.add(world.resolve("level.dat"));paths.add(ownerFile(societyName()));paths.add(ownerFile(InfrastructureSavedData.NAME));
            try(var files=Files.list(world.resolve("data"))){files.filter(p->p.getFileName().toString().endsWith(".dat")).forEach(paths::add);}
            for(var player:players)paths.add(world.resolve("playerdata").resolve(player.getUUID()+".dat"));
            for(long key:chunks){var pos=new ChunkPos(key);String name="r."+pos.getRegionX()+"."+pos.getRegionZ()+".mca";paths.add(world.resolve("region").resolve(name));var entities=world.resolve("entities").resolve(name);if(Files.isRegularFile(entities))paths.add(entities);}
            check(paths.size()<=256,"Bounded original native owner files");var result=new TreeMap<String,String>();for(var path:paths)result.put(relative(path),sha(path));return result;
        }
        void writeReport()throws Exception {var path=directory.resolve(stage+"-result.json");Files.writeString(path,JSON.toJson(report)+"\n");force(path);}
        void fail(Throwable failure){
            if(finished)return;stopping=true;if(failure==null)failure=new AssertionError("Unknown native confirmed-cargo restart failure");failure.printStackTrace();
            report.put("status","failed");report.put("failure",failure.toString());
            try{if(state!=null)report.put("failure_state",snapshot());}catch(Throwable observation){report.put("observation_error",observation.toString());failure.addSuppressed(observation);}
            try{writeReport();}catch(Throwable secondary){failure.addSuppressed(secondary);}Runtime.getRuntime().halt(74);
        }
    }
    private static Object value(Object owner,String name)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    private static void field(Object owner,String name,Object value)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);f.set(owner,value);}
    private static Object call(Object owner,String name)throws Exception{return call(owner,name,new Class<?>[0]);}
    private static Object call(Object owner,String name,Class<?>[] types,Object...args)throws Exception{var m=owner.getClass().getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(owner,args);}
    private static Set<Long> longSet(long[] values){var result=new TreeSet<Long>();for(long value:values)check(result.add(value),"Unique native saved chunk ticket");return result;}
    private static PlayerDataStorage playerStorage(MinecraftServer server)throws Exception{var f=PlayerList.class.getDeclaredField("playerIo");f.setAccessible(true);return (PlayerDataStorage)f.get(server.getPlayerList());}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(NBT_BUDGET));}
    private static void writeNbt(Path path,CompoundTag tag)throws Exception{check(!Files.exists(path),"Immutable actual stopped witness");NbtIo.writeCompressed(tag,path);force(path);}
    private static void force(Path path)throws Exception{try(var channel=FileChannel.open(path,StandardOpenOption.WRITE)){channel.force(true);}}
    private static String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
