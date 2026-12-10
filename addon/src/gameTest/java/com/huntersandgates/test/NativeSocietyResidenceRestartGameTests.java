package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Two ordinary dedicated JVMs retain the actual native owners of a declared
 * v6 apartment. Fresh fixture authoring is explicit; resume never constructs a
 * population, building, item or civilian body. The existing runtime publishes
 * the same transient UUIDs. Halt is requested while they remain asleep; the
 * original native shutdown drain owns bed release and entity retirement.
 * This is normal saved reopening, not natural generation or crash atomicity. */
public final class NativeSocietyResidenceRestartGameTests {
    private static final Gson JSON=new GsonBuilder().serializeNulls().disableHtmlEscaping().create();
    private static final int PHASE_TICKS=240,STABLE_TICKS=20;
    private static final long NBT_BUDGET=64L*1024*1024;
    private static final java.lang.reflect.Method STANDING=readMethod(CityResidenceActivity.class,"standing",ServerLevel.class,CityResidenceActivity.Assignment.class,Entity.class);
    private static final java.lang.reflect.Method ACTIVE_HOME=readMethod(CityResidenceActivity.class,"activeHome",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
    private static final java.lang.reflect.Method REAL_BED=readMethod(CityResidenceActivity.class,"realBed",ServerLevel.class,CityResidenceActivity.Assignment.class);
    private static final java.lang.reflect.Method READY_TO_SLEEP=readMethod(CityResidenceActivity.class,"readyToSleep",ServerLevel.class,CityResidenceActivity.Assignment.class,Villager.class,BlockPos.class);
    private static final java.lang.reflect.Method SAFE_SPAWN=readMethod(CityLifeService.class,"safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);
    private static Scenario active;
    private NativeSocietyResidenceRestartGameTests(){}

    public static void start(MinecraftServer server)throws Exception{
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated native process owns residence reopening");
        active=new Scenario(server);ResidenceRestartServer.observe(active::tick);
        if(active.stage.equals("resume")){active.resume();return;}
        var test=new TestFunction("residence_restart","huntersgates:residence_restart_checkpoint","huntersgates:empty",
                NativeFixtureReadiness.SETUP_TICK_BACKSTOP+PHASE_TICKS,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld())
                .newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo value){}
            @Override public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("Only the second JVM can qualify this saved checkpoint"));}
            @Override public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("No rerun replaces a retained residence world"));}
        });
        runner.start();
    }

    private static final class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;final String stage,run;final long bootTime;
        final Map<String,Object> report=new LinkedHashMap<>();final Set<Long> chunks=new TreeSet<>();
        final Map<UUID,CityResidenceActivity.Assignment> assignments=new LinkedHashMap<>();
        final Map<UUID,Villager> bodies=new LinkedHashMap<>();final Map<String,Long> publications=new LinkedHashMap<>();
        final Map<String,Map<String,Object>> publicationObservations=new TreeMap<>(),lastAwake=new TreeMap<>();
        final Map<Long,LevelChunk> retainedChunks=new LinkedHashMap<>();final Set<Long> unloadedChunks=new HashSet<>();
        final Map<String,Map<String,Object>> nativeLeaves=new TreeMap<>();final List<Map<String,Object>> nativeUnloads=new ArrayList<>();
        final Map<BlockPos,Integer> releasedTickets=new HashMap<>();
        final List<EmbeddedChannel> channels=new ArrayList<>();
        CityLifeState state;InfrastructureSavedData infrastructure;InfrastructurePlan.Facility apartment;
        NativeSocietyCityLifeGameTests.Fixture base;Object residence;TestHunters freshObserver;ServerPlayer observer;
        JsonObject baseline;CompoundTag witness,barrelsAtStart,bedsAtStop;Consumer<EntityJoinLevelEvent> publication;
        Consumer<EntityLeaveLevelEvent> leaving;Consumer<ChunkEvent.Unload> unloading;
        long preparedTick=-1,allSleepingTick=-1,stopRequestedTick=-1;boolean armed,bound,stopping,finished,nativeStopReturned;String callbackError;

        Scenario(MinecraftServer server)throws Exception{
            this.server=server;level=server.overworld();bootTime=level.getGameTime();directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();stage=System.getProperty("huntersgates.residenceRestartStage","");
            run=System.getProperty("huntersgates.residenceRestartRun","");UUID.fromString(run);
            check(List.of("checkpoint","resume").contains(stage)&&Files.readString(directory.resolve("residence-restart-run.marker")).trim().equals(run),"Exact same isolated host run and stage");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world")&&level.getSeed()==606
                    &&server.tickRateManager().tickrate()==20F,"Original disposable world, seed and unchanged native 20-TPS clock");
            check(!Files.exists(directory.resolve(stage+"-result.json")),"A process cannot overwrite earlier native evidence");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("pid",ProcessHandle.current().pid());
            report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());report.put("started",Instant.now().toString());
            report.put("world",world.toString());report.put("native_seed",level.getSeed());report.put("boot_time",bootTime);report.put("tick_rate",20);
            report.put("phase_tick_limit",PHASE_TICKS);report.put("stable_tick_limit",STABLE_TICKS);report.put("publications",publications);
            report.put("publication_observations",publicationObservations);report.put("last_awake_observations",lastAwake);
            report.put("native_leaves",nativeLeaves);report.put("native_chunk_unloads",nativeUnloads);
            report.put("scope","Declared v6 residence stops with twenty-four sleepers; native shutdown releases and retires them before same-world new-JVM recovery");
        }

        @SuppressWarnings("unchecked") void prepare(GameTestHelper helper){
            try{
                check(!Files.exists(directory.resolve("checkpoint.nbt")),"Fresh setup refuses an earlier checkpoint");
                var type=Class.forName("com.huntersandgates.test.NativeSocietyResidenceGameTests$Residence");
                var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);residence=constructor.newInstance(helper);
                base=(NativeSocietyCityLifeGameTests.Fixture)value(residence,"base");apartment=(InfrastructurePlan.Facility)value(residence,"apartment");
                state=base.state;infrastructure=base.active.get(level);check(infrastructure!=null&&infrastructure.healthy(),"Original declared residence infrastructure exists");
                level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);
                var box=apartment.footprint();
                for(int x=Math.floorDiv(box.minX(),16)-1;x<=Math.floorDiv(box.maxX(),16)+1;x++)
                    for(int z=Math.floorDiv(box.minZ(),16)-1;z<=Math.floorDiv(box.maxZ(),16)+1;z++){
                        var chunk=new ChunkPos(x,z);check(chunks.add(chunk.toLong()),"Unique declared residence chunk");level.setChunkForced(x,z,true);
                    }
                check(chunks.size()==16,"The original aligned apartment retains its bounded four-by-four native neighborhood");
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                freshObserver=TestHunters.unawakened(helper);observer=freshObserver.player;observer.setGameMode(GameType.CREATIVE);
                observer.setPos(Vec3.atBottomCenterOf(apartment.entrance()));level.addNewPlayer(observer);base.registerPlayer(observer);
                long started=System.nanoTime();
                NativeFixtureReadiness.run(helper,"residence_restart_checkpoint",this::ready,PHASE_TICKS,()->{
                    if(preparedTick>=0||stopping)return;
                    try{beginFresh();}catch(Throwable failure){fail(failure);}
                },()->{},()->NativeFixtureReadiness.describe(level,chunks,81,started));
            }catch(Throwable failure){fail(failure);}
        }

        void beginFresh()throws Exception{
            check(com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)&&SocietyServices.nativeData(server).isWorldAgeInitialized(),
                    "The original Society owner is ready before ordinary residence publication");
            // One declared initial night is fixture input. Both observed phases
            // subsequently retain ordinary time; resume never sets either clock.
            level.setDayTime(18_000);state.density(24);
            for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.HOME);
            bindAssignments();check(state.civilians().size()==24&&assignments.size()==24&&state.households().size()==12,"Only the original apartment cohort exists");
            var first=ResidentialFixtures.units(apartment).getFirst();var storage=barrel(first.storage().getFirst());
            check(storage!=null&&storage.isEmpty(),"The actual authored household barrel starts empty");
            var papers=new ItemStack(Items.PAPER,3);papers.set(DataComponents.CUSTOM_NAME,Component.literal("Residence restart "+run));
            var provenance=new CompoundTag();provenance.putString("run",run);provenance.putUUID("household",CityLifeState.identity("household:"+apartment.id()+":0"));
            papers.set(DataComponents.CUSTOM_DATA,CustomData.of(provenance));storage.setItem(0,papers);storage.setChanged();
            barrelsAtStart=barrels();baseline=new JsonObject();baseline.addProperty("facility",apartment.id());baseline.addProperty("plan",infrastructure.plan().fingerprint());
            baseline.addProperty("template",apartment.templateId());baseline.addProperty("money",state.totalGold());baseline.add("owners",owners());
            baseline.add("assignments",JSON.toJsonTree(assignmentRows()));baseline.addProperty("initial_day",18_000);
            report.put("fresh_fixture_constructions",1);report.put("fresh_night_changes",1);report.put("resume_night_changes",0);
            preparedTick=level.getGameTime();report.put("baseline",baseline);report.put("prepared_tick",preparedTick);
            bound=true;watch();armed=true;SocietyServices.changed(server);
        }

        @SuppressWarnings("unchecked") void resume()throws Exception{
            witness=read(directory.resolve("checkpoint.nbt"));baseline=JsonParser.parseString(new String(witness.getByteArray("baseline_json"),StandardCharsets.UTF_8)).getAsJsonObject();
            check(witness.getString("run").equals(run)&&witness.getString("stage").equals("checkpoint")&&witness.getLong("seed")==level.getSeed()
                    &&witness.getLong("saved_time")==bootTime&&witness.getLong("saved_day")==level.getDayTime(),"Ordinary Main reopened the same saved seed and both native clocks");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getServices()!=null&&carrier.hg$getQuarantinedServices()==null,"Original native Society loaded without reconstruction or quarantine");
            state=carrier.hg$getServices().cityLife();
            check(JsonParser.parseString(CityLifeCodec.encode(state)).equals(JsonParser.parseString(new String(witness.getCompound("services").getByteArray("citylife"),StandardCharsets.UTF_8))),
                    "The entire original saved CityLife module loads before ordinary projection");
            var factory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
            infrastructure=level.getDataStorage().get(factory,InfrastructureSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure")),
                    "The actual saved infrastructure policy, rooms and completion owner reload exactly");
            apartment=infrastructure.plan().facility(baseline.get("facility").getAsString()).orElseThrow();
            check(owners().equals(baseline.getAsJsonObject("owners"))&&state.totalGold()==baseline.get("money").getAsLong(),"Original household identities, homes and every city wallet load unchanged");
            for(long key:witness.getLongArray("chunks"))check(chunks.add(key)&&level.getForcedChunks().contains(key),"Only original saved native chunk tickets load the residence");
            check(chunks.size()==16&&forced().equals(longSet(witness.getLongArray("all_forced_chunks"))),"Resume adds no chunk tickets");
            check(state.civilians().stream().allMatch(p->level.getEntity(p.id())==null),"Transient civilian bodies are absent before ordinary view publication");
            barrelsAtStart=witness.getCompound("barrels").copy();loadPlayer(witness.getCompound("observer"));
            report.put("previous_witness_sha256",sha(directory.resolve("checkpoint.nbt")));report.put("exact_saved_citylife_loaded",true);
            report.put("exact_saved_infrastructure_loaded",true);report.put("original_forced_chunks_loaded",true);report.put("native_playerdata_loaded",true);
            report.put("original_bodies_absent",true);report.put("resume_fixture_constructions",0);report.put("resume_chunk_tickets_added",0);
            report.put("resume_item_assignments",0);report.put("resume_population_assignments",0);report.put("resume_night_changes",0);
            preparedTick=bootTime;report.put("baseline",baseline);report.put("prepared_tick",preparedTick);armed=true;
        }

        @SuppressWarnings("unchecked") void admitLoadedComponent()throws Exception{
            check(ready()&&barrels().equals(barrelsAtStart),"The actual original native containers, contents and components reload without replacement");
            assertFreeBeds();
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var installed=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);
            check(installed.get(level)==null||installed.get(level)==infrastructure,"No foreign infrastructure owner may be replaced");
            // Same component binding as the existing development restart host:
            // the owner came from native DataStorage, never a witness constructor.
            installed.put(level,infrastructure);bindAssignments();
            check(JSON.toJsonTree(assignmentRows()).equals(baseline.get("assignments")),"Every reopened identity retains the exact original room, bed and storage assignment");
            report.put("exact_native_barrels_loaded",true);report.put("native_bed_occupation_loaded_free",true);report.put("native_poi_tickets_loaded_free",true);
            report.put("native_entity_chunks_ready",true);report.put("component_bound_tick",level.getGameTime());watch();bound=true;
        }

        void tick(){
            if(!armed||stopping||finished)return;
            try{
                check(server.tickRateManager().tickrate()==20F&&level.getGameTime()-preparedTick<PHASE_TICKS,"The unchanged 240-tick residence observation limit and native clock apply");
                if(!bound){if(ready())admitLoadedComponent();return;}
                check(callbackError==null,"Native publication observation failed: "+callbackError);invariant();
                var present=liveBodies();boolean sleeping=present.size()==24;
                for(var body:present){
                    var prior=bodies.putIfAbsent(body.getUUID(),body);check(prior==null||prior==body,"A resident cannot be replaced during its bounded native activity");
                    var bed=assignments.get(body.getUUID()).bed();
                    if(!body.isSleeping())lastAwake.put(body.getUUID().toString(),diagnostic(body));
                    sleeping&=body.isSleeping()&&body.getSleepingPos().filter(bed::equals).isPresent()
                            &&level.getBlockState(bed).getValue(BedBlock.OCCUPIED)&&level.getPoiManager().getFreeTickets(bed)==0;
                }
                if(!sleeping){check(allSleepingTick<0,"Previously settled native beds cannot silently lose their occupants");return;}
                if(allSleepingTick<0){allSleepingTick=level.getGameTime();report.put("sleeping_observation",snapshot());}
                if(level.getGameTime()-allSleepingTick<STABLE_TICKS)return;
                check(publications.size()==24&&bodies.size()==24,"One native publication belongs to each of the original twenty-four UUIDs");
                report.put("stable_sleep_ticks",level.getGameTime()-allSleepingTick);stop();
            }catch(Throwable failure){fail(failure);}
        }

        void watch(){
            publication=event->{
                if(event.getLevel()!=level||!(event.getEntity() instanceof Villager body)||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return;
                try{check(assignments.containsKey(body.getUUID())&&publications.putIfAbsent(body.getUUID().toString(),level.getGameTime())==null,
                        "Only one publication of each original residence identity is permitted");
                    publicationObservations.put(body.getUUID().toString(),diagnostic(body));}
                catch(Throwable failure){callbackError=failure.toString();}
            };
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,publication);
        }

        void stop()throws Exception{
            stopping=true;invariant();report.put("before_retirement",snapshot());
            check(liveBodies().size()==24&&bodies.values().stream().allMatch(b->b.isSleeping()&&!b.isRemoved()),
                    "Normal shutdown is requested with every original civilian still asleep, never after explicit view discard");
            for(long key:chunks){
                var chunk=level.getChunkSource().getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
                check(chunk!=null&&retainedChunks.putIfAbsent(key,chunk)==null,"Retain only the exact currently loaded native chunk objects for passive shutdown observation");
            }
            stopRequestedTick=level.getGameTime();watchShutdown();
            report.put("retirement_owner","native_shutdown_drain");report.put("stop_requested_while_all_sleeping",true);
            report.put("explicit_view_discards",0);report.put("stop_requested_tick",stopRequestedTick);
            playerStorage(server).save(observer);SocietyServices.changed(server);
            report.put("baseline",baseline);report.put("prepared_tick",preparedTick);report.put("all_sleeping_tick",allSleepingTick);
            report.put("observer",observer.getUUID().toString());report.put("chunks",chunks.stream().map(k->List.of(ChunkPos.getX(k),ChunkPos.getZ(k))).toList());
            // Do not close the fresh component fixture: that would restore
            // earlier owners and erase the actual state the new JVM must load.
            NativeStopEvidence.observe(server,()->{try{finishSaved();}catch(Throwable failure){fail(failure);}});server.halt(false);
        }

        void watchShutdown(){
            leaving=event->{
                if(!stopping||event.getLevel()!=level||!(event.getEntity() instanceof Villager body)
                        ||bodies.get(body.getUUID())!=body)return;
                try{
                    var bed=assignments.get(body.getUUID()).bed();var home=body.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
                    var row=Map.<String,Object>of("tick",level.getGameTime(),"sleeping",body.isSleeping(),
                            "bed",body.getSleepingPos().map(NativeSocietyResidenceRestartGameTests::xyz).orElse(List.of()),
                            "registered",level.getEntity(body.getUUID())==body,"removed",body.isRemoved(),
                            "head_occupied",retainedChunk(bed).getBlockState(bed).getValue(BedBlock.OCCUPIED),
                            "foot_occupied",retainedChunk(bed.north()).getBlockState(bed.north()).getValue(BedBlock.OCCUPIED),
                            "home",home==null?List.of():xyz(home.pos()),"health",body.getHealth());
                    check(nativeLeaves.putIfAbsent(body.getUUID().toString(),row)==null&&level.getGameTime()==stopRequestedTick
                            &&body.isSleeping()&&!body.isRemoved()&&level.getEntity(body.getUUID())==body
                            &&body.getSleepingPos().filter(bed::equals).isPresent()&&home!=null&&home.dimension()==level.dimension()&&home.pos().equals(bed)
                            &&Boolean.TRUE.equals(row.get("head_occupied"))&&Boolean.TRUE.equals(row.get("foot_occupied")),
                            "The original native visibility-loss callback, before ordinary residence cleanup, must own each sleeping body exactly once");
                }catch(Throwable failure){callbackError=failure.toString();}
            };
            unloading=event->{
                if(!stopping||event.getLevel()!=level||!chunks.contains(event.getChunk().getPos().toLong()))return;
                try{
                    var position=event.getChunk().getPos();long key=position.toLong();
                    check(retainedChunks.get(key)==event.getChunk()&&unloadedChunks.add(key)&&level.getGameTime()==stopRequestedTick,
                            "Normal shutdown unloads each exact original native chunk once without advancing gameplay");
                    var beds=new ArrayList<Map<String,Object>>();
                    for(var home:assignments.values())if(ChunkPos.asLong(home.bed())==key){
                        var bed=home.bed();boolean head=retainedChunk(bed).getBlockState(bed).getValue(BedBlock.OCCUPIED);
                        boolean foot=retainedChunk(bed.north()).getBlockState(bed.north()).getValue(BedBlock.OCCUPIED);
                        int free=level.getPoiManager().getFreeTickets(bed);
                        check(!head&&!foot&&free==1&&releasedTickets.putIfAbsent(bed,free)==null,
                                "Both original bed halves and exactly one HOME ticket are released before native terrain and POI saving");
                        beds.add(Map.of("head",xyz(bed),"head_occupied",head,"foot_occupied",foot,"free_tickets",free));
                    }
                    nativeUnloads.add(Map.of("chunk",List.of(position.x,position.z),"tick",level.getGameTime(),"original_chunk",true,"beds",beds));
                }catch(Throwable failure){callbackError=failure.toString();}
            };
            // Observation only: HIGHEST records entry before the original
            // LOWEST residence leave hook; no callback wakes or removes a body.
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,EntityLeaveLevelEvent.class,leaving);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,ChunkEvent.Unload.class,unloading);
        }

        void finishSaved()throws Exception{
            nativeStopReturned=true;
            check(callbackError==null,"Original native shutdown observation failed: "+callbackError);
            check(level.getGameTime()==stopRequestedTick&&nativeLeaves.size()==24&&unloadedChunks.equals(chunks)&&releasedTickets.size()==24,
                    "The ordinary unchanged-clock shutdown drain visits every original sleeping body, terrain chunk and bed reservation");
            var removals=new TreeMap<String,String>();
            for(var body:bodies.values()){
                check(body.isRemoved()&&body.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK&&!body.isSleeping()
                        &&body.getSleepingPos().isEmpty()&&!body.getBrain().hasMemoryValue(MemoryModuleType.HOME),
                        "Native shutdown retires the same original body through its section owner, after ordinary residence release");
                removals.put(body.getUUID().toString(),body.getRemovalReason().name());
            }
            // The original chunk objects are passive references only. Never
            // query a level/chunk source after native close to acquire terrain.
            bedsAtStop=bedStates();
            check(bedsAtStop.size()==48&&bedsAtStop.getAllKeys().stream().allMatch(k->
                    "false".equals(bedsAtStop.getCompound(k).getCompound("state").getCompound("Properties").getString("occupied"))),
                    "Every observed original native bed half remains released after the successful stop");
            report.put("native_removals",removals);report.put("native_views_retired",removals.size());
            report.put("native_bed_occupation_released",true);report.put("native_poi_tickets_released",true);
            report.put("after_retirement",Map.of("tick",level.getGameTime(),"day",level.getDayTime(),"bodies",List.of(),
                    "occupied_beds",0,"reserved_beds",0,"people",state.civilians().size(),"households",state.households().size(),"money",state.totalGold()));
            check(owners().equals(baseline.getAsJsonObject("owners"))&&state.totalGold()==baseline.get("money").getAsLong(),"Normal shutdown retains original household and monetary owners");
            var nativeLevel=read(world.resolve("level.dat")).getCompound("Data");
            check(nativeLevel.getLong("Time")==level.getGameTime()&&nativeLevel.getLong("DayTime")==level.getDayTime(),"Actual native level.dat contains both stopping clocks");
            var nativeServices=read(ownerFile(societyName())).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            check(nativeServices.get("citylife").equals(services().get("citylife")),"Actual Society file saves the original residence state after its native shutdown leave callbacks");
            var nativeInfrastructure=infrastructure.save(new CompoundTag(),level.registryAccess());
            check(read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(nativeInfrastructure),"Native DataStorage saves the exact existing v6 infrastructure");
            var tag=new CompoundTag();tag.putString("run",run);tag.putString("stage",stage);tag.putLong("seed",level.getSeed());tag.putLong("saved_time",level.getGameTime());tag.putLong("saved_day",level.getDayTime());
            tag.putByteArray("baseline_json",JSON.toJson(baseline).getBytes(StandardCharsets.UTF_8));tag.put("services",nativeServices.copy());tag.put("infrastructure",nativeInfrastructure);
            tag.put("barrels",barrelsAtStart.copy());tag.put("beds",bedsAtStop.copy());tag.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
            tag.putLongArray("all_forced_chunks",forced().stream().mapToLong(Long::longValue).toArray());
            var savedPlayer=new CompoundTag();savedPlayer.putUUID("id",observer.getUUID());savedPlayer.putString("name",observer.getGameProfile().getName());savedPlayer.putLong("gold",PlayerGuildFunds.balance(observer));
            savedPlayer.putDouble("x",observer.getX());savedPlayer.putDouble("y",observer.getY());savedPlayer.putDouble("z",observer.getZ());savedPlayer.putInt("mode",observer.gameMode.getGameModeForPlayer().getId());tag.put("observer",savedPlayer);
            writeNbt(directory.resolve(stage+".nbt"),tag);report.put("status",stage.equals("checkpoint")?"checkpoint_saved":"passed");report.put("native_stop_returned",true);
            report.put("saved_time",level.getGameTime());report.put("saved_day",level.getDayTime());report.put("witness_sha256",sha(directory.resolve(stage+".nbt")));
            report.put("society_file",relative(ownerFile(societyName())));report.put("infrastructure_file",relative(ownerFile(InfrastructureSavedData.NAME)));
            report.put("owner_sha256",ownerHashes());report.put("finished",Instant.now().toString());writeReport();finished=true;
        }

        boolean ready(){return apartment!=null&&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)
                &&SocietyServices.nativeData(server).isWorldAgeInitialized()&&NativeFixtureReadiness.ready(level,chunks,81)
                &&ResidentialFixtures.units(apartment).stream().flatMap(u->u.beds().stream()).allMatch(b->level.getPoiManager().existsAtPosition(PoiTypes.HOME,b));}
        void bindAssignments(){
            for(var person:state.civilians())check(assignments.putIfAbsent(person.id(),CityResidenceActivity.assignment(level,state,person).orElseThrow())==null,"Unique canonical household assignment");
            check(assignments.values().stream().map(CityResidenceActivity.Assignment::bed).distinct().count()==24,"Distinct actual native bed heads");
        }
        List<Map<String,Object>> assignmentRows(){return assignments.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e->{
            var a=e.getValue();var r=a.unit().room();return Map.<String,Object>of("person",e.getKey().toString(),"household",state.civilian(e.getKey()).household().toString(),
                    "unit",a.unit().index(),"bed",xyz(a.bed()),"storage",a.storage().stream().map(NativeSocietyResidenceRestartGameTests::xyz).toList(),
                    "room",List.of(r.minX(),r.minY(),r.minZ(),r.maxX(),r.maxY(),r.maxZ()));}).toList();}
        JsonObject owners(){
            var city=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();var result=new JsonObject();
            for(String key:List.of("infrastructure","initialCapital","externalInflow","externalOutflow","publicFunds","properties","households","businesses","density"))result.add(key,city.get(key).deepCopy());
            var people=new JsonArray();for(var raw:city.getAsJsonArray("civilians")){var row=raw.getAsJsonObject().deepCopy();row.remove("position");row.remove("lastRoutineSlot");people.add(row);}result.add("civilians",people);return result;
        }
        void invariant(){
            check(state==CityLifeService.state(server)&&state.civilians().size()==24&&state.households().size()==12
                    &&owners().equals(baseline.getAsJsonObject("owners"))&&state.totalGold()==baseline.get("money").getAsLong(),"No population, home, property, health or wallet is recreated or changed");
            check(barrels().equals(barrelsAtStart),"Native household storage and all item components remain exact");
        }
        List<Villager> liveBodies(){
            var result=new ArrayList<Villager>();
            for(var person:state.civilians()){var entity=level.getEntity(person.id());if(entity==null)continue;
                check(entity instanceof Villager&&entity.isAlive()&&!entity.isRemoved()&&entity.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG),"Canonical household body uses the original native type and identity");
                var body=(Villager)entity;check(!body.isNoAi()&&!body.isNoGravity()&&!body.isPassenger(),"Ordinary native AI and physics own residence activity");result.add(body);}
            var visible=level.getEntitiesOfClass(Villager.class,apartment.usableBounds().inflate(8),b->b.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG));
            check(visible.size()==result.size()&&new HashSet<>(visible).equals(new HashSet<>(result)),"No duplicate or foreign civilian view occupies the apartment");return List.copyOf(result);
        }
        Map<String,Object> snapshot(){
            var live=liveBodies();for(var body:live)if(!body.isSleeping())lastAwake.put(body.getUUID().toString(),diagnostic(body));
            var rows=live.stream().map(b->Map.<String,Object>of("id",b.getUUID().toString(),"tick_count",b.tickCount,
                    "position",List.of(b.getX(),b.getY(),b.getZ()),"sleeping",b.isSleeping(),"bed",b.getSleepingPos().map(NativeSocietyResidenceRestartGameTests::xyz).orElse(List.of()),
                    "health",b.getHealth())).sorted(Comparator.comparing(row->row.get("id").toString())).toList();
            int occupied=0,taken=0;for(var unit:ResidentialFixtures.units(apartment))for(var bed:unit.beds()){
                if(level.getBlockState(bed).getValue(BedBlock.OCCUPIED))occupied++;if(level.getPoiManager().getFreeTickets(bed)==0)taken++;}
            return Map.of("tick",level.getGameTime(),"day",level.getDayTime(),"bodies",rows,"occupied_beds",occupied,"reserved_beds",taken,
                    "people",state.civilians().size(),"households",state.households().size(),"money",state.totalGold());
        }

        /** Bounded passive diagnostics: one publication and one last-awake row
         * per original UUID. These reads never call sleep/claim, navigation,
         * body placement, a clock setter or a chunk-acquiring API. */
        Map<String,Object> diagnostic(Villager body){
            var row=new LinkedHashMap<String,Object>();
            try{
                row.put("tick",level.getGameTime());row.put("tick_count",body.tickCount);
                row.put("position",vector(body.position()));row.put("velocity",vector(body.getDeltaMovement()));
                row.put("on_ground",body.onGround());row.put("pose",body.getPose().name());row.put("sleeping",body.isSleeping());
                row.put("sleeping_pos",body.getSleepingPos().map(NativeSocietyResidenceRestartGameTests::xyz).orElse(List.of()));
                row.put("health",body.getHealth());row.put("no_ai",body.isNoAi());row.put("no_gravity",body.isNoGravity());
                row.put("canonical",level.getEntity(body.getUUID())==body);row.put("passenger",body.isPassenger());
                row.put("attack_target",body.getTarget()==null?null:body.getTarget().getUUID().toString());
                var person=state.civilian(body.getUUID());var home=assignments.get(body.getUUID());
                if(person!=null){
                    var personRow=new LinkedHashMap<String,Object>();var saved=person.position();
                    personRow.put("position",saved==null?null:List.of(saved.x(),saved.y(),saved.z()));
                    personRow.put("routine",person.routine().name());personRow.put("home",person.home());personRow.put("location",person.location());
                    personRow.put("destination",person.destination());personRow.put("trip",person.trip()==null?null:person.trip().toString());
                    personRow.put("recovery_until",value(person,"recoveryUntil"));row.put("person",personRow);
                }
                var brain=body.getBrain();var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
                var navigation=body.getNavigation();var path=navigation.getPath();
                var brainPath=brain.getMemory(MemoryModuleType.PATH).orElse(null);
                var brainRow=new LinkedHashMap<String,Object>();
                brainRow.put("home",global(brain.getMemory(MemoryModuleType.HOME).orElse(null)));
                brainRow.put("job_site",global(brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null)));
                brainRow.put("potential_job_site",global(brain.getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).orElse(null)));
                brainRow.put("meeting_point",global(brain.getMemory(MemoryModuleType.MEETING_POINT).orElse(null)));
                brainRow.put("active_noncore",brain.getActiveNonCoreActivity().map(Object::toString).orElse("none"));
                brainRow.put("hurt_by",brain.hasMemoryValue(MemoryModuleType.HURT_BY));
                brainRow.put("nearest_hostile",brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE));
                brainRow.put("cannot_reach_since",brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(null));
                brainRow.put("last_slept",brain.getMemory(MemoryModuleType.LAST_SLEPT).orElse(null));
                brainRow.put("last_woken",brain.getMemory(MemoryModuleType.LAST_WOKEN).orElse(null));
                brainRow.put("walk_target",walk==null?null:Map.of("position",vector(walk.getTarget().currentPosition()),
                        "block",xyz(walk.getTarget().currentBlockPosition()),"close_enough",walk.getCloseEnoughDist(),"speed",walk.getSpeedModifier()));
                brainRow.put("path",pathDiagnostic(brainPath));brainRow.put("path_is_navigation",brainPath!=null&&brainPath==path);row.put("brain",brainRow);
                var navigationRow=new LinkedHashMap<String,Object>();navigationRow.put("done",navigation.isDone());
                navigationRow.put("cached_target",navigation.getTargetPos()==null?null:xyz(navigation.getTargetPos()));
                navigationRow.put("path",pathDiagnostic(path));row.put("navigation",navigationRow);
                var move=body.getMoveControl();row.put("move_control",Map.of("wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),
                        "has_wanted",move.hasWanted(),"speed",move.getSpeedModifier()));
                if(home!=null){
                    var bed=home.bed();var room=home.unit().room();
                    row.put("assignment",Map.of("unit",home.unit().index(),"bed",xyz(bed),
                            "room",List.of(room.minX(),room.minY(),room.minZ(),room.maxX(),room.maxY(),room.maxZ())));
                    var target=(BlockPos)STANDING.invoke(null,level,home,body);
                    row.put("standing",target==null?null:xyz(target));row.put("real_bed",REAL_BED.invoke(null,level,home));
                    row.put("canonical_active_home",ACTIVE_HOME.invoke(null,level,state,person,body)!=null);
                    var candidates=new ArrayList<Map<String,Object>>();
                    for(var direction:List.of(Direction.EAST,Direction.WEST,Direction.SOUTH,Direction.NORTH)){
                        var pos=bed.relative(direction);var candidate=new LinkedHashMap<String,Object>();
                        candidate.put("position",xyz(pos));candidate.put("inside_room",room.bounds().contains(Vec3.atBottomCenterOf(pos)));
                        boolean loaded=level.hasChunkAt(pos)&&level.hasChunkAt(pos.above())&&level.hasChunkAt(pos.below());candidate.put("loaded",loaded);
                        if(loaded){
                            var bounds=new AABB(pos.getX()+.2,pos.getY(),pos.getZ()+.2,pos.getX()+.8,pos.getY()+1.95,pos.getZ()+.8);
                            candidate.put("block",level.getBlockState(pos).toString());candidate.put("above",level.getBlockState(pos.above()).toString());
                            candidate.put("below",level.getBlockState(pos.below()).toString());candidate.put("below_sturdy",level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP));
                            candidate.put("no_collision",level.noCollision(body,bounds));candidate.put("liquid",level.containsAnyLiquid(bounds));
                            var entities=level.getEntities(body,bounds,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity);
                            candidate.put("living_count",entities.size());candidate.put("living",entities.stream().limit(8).map(e->e.getUUID().toString()).toList());
                            candidate.put("safe_spawn",SAFE_SPAWN.invoke(null,level,pos,body));
                        }
                        candidates.add(candidate);
                    }
                    row.put("standing_candidates",candidates);
                    boolean loaded=loadedBetween(body.blockPosition(),bed);row.put("admission_read_envelope_loaded",loaded);
                    // This private predicate only reads admission conditions;
                    // maySleep and claimHome would mutate native POI claims.
                    row.put("read_only_ready_to_sleep",loaded?READY_TO_SLEEP.invoke(null,level,home,body,target):null);
                }
            }catch(Throwable failure){row.put("diagnostic_error",failure.toString());}
            return row;
        }

        boolean loadedBetween(BlockPos from,BlockPos to){
            int minX=Math.min(from.getX(),to.getX())>>4,maxX=Math.max(from.getX(),to.getX())>>4;
            int minZ=Math.min(from.getZ(),to.getZ())>>4,maxZ=Math.max(from.getZ(),to.getZ())>>4;
            if((long)(maxX-minX+1)*(maxZ-minZ+1)>16)return false;
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
                if(!chunks.contains(ChunkPos.asLong(x,z))||level.getChunkSource().getChunkNow(x,z)==null)return false;
            return true;
        }
        void assertFreeBeds(){for(var unit:ResidentialFixtures.units(apartment))for(var bed:unit.beds())check(
                !level.getBlockState(bed).getValue(BedBlock.OCCUPIED)&&!level.getBlockState(bed.north()).getValue(BedBlock.OCCUPIED)
                        &&level.getPoiManager().getFreeTickets(bed)==1,"Each retired native bed pair and original POI ticket is free");}
        LevelChunk retainedChunk(BlockPos position){var chunk=retainedChunks.get(ChunkPos.asLong(position));check(chunk!=null,"Original stopped chunk reference is missing");return chunk;}
        CompoundTag bedStates(){var result=new CompoundTag();for(var unit:ResidentialFixtures.units(apartment))for(var head:unit.beds())for(var bed:List.of(head,head.north())){
            var row=new CompoundTag();row.putInt("x",bed.getX());row.putInt("y",bed.getY());row.putInt("z",bed.getZ());row.put("state",NbtUtils.writeBlockState(retainedChunk(bed).getBlockState(bed)));result.put(bed.toShortString(),row);}return result;}
        BarrelBlockEntity barrel(BlockPos pos){var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);return chunk!=null&&chunk.getBlockEntities().get(pos) instanceof BarrelBlockEntity b?b:null;}
        CompoundTag barrels(){var result=new CompoundTag();for(var unit:ResidentialFixtures.units(apartment))for(var pos:unit.storage()){
            var barrel=barrel(pos);check(barrel!=null,"The original loaded native household barrel exists");result.put(Integer.toString(unit.index()),barrel.saveWithFullMetadata(level.registryAccess()));}return result;}

        @SuppressWarnings("unchecked") void loadPlayer(CompoundTag saved)throws Exception{
            var profile=new GameProfile(saved.getUUID("id"),saved.getString("name"));var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);observer=new ServerPlayer(server,level,profile,cookie.clientInformation());
            var connection=new Connection(PacketFlow.SERVERBOUND);channels.add(new EmbeddedChannel(connection));NetworkRegistry.configureMockConnection(connection);
            observer.connection=new ServerGamePacketListenerImpl(server,connection,observer,cookie);var loaded=server.getPlayerList().load(observer);
            check(loaded.isPresent(),"The original observer playerdata exists");observer.loadGameTypes(loaded.orElseThrow());
            check(observer.position().equals(new Vec3(saved.getDouble("x"),saved.getDouble("y"),saved.getDouble("z")))&&PlayerGuildFunds.balance(observer)==saved.getLong("gold")
                    &&observer.gameMode.getGameModeForPlayer().getId()==saved.getInt("mode")&&observer.isCreative()&&!observer.isSpectator(),"Native observer position, mode and wallet load without assignment");
            level.addNewPlayer(observer);var field=PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);
            var accounts=(Map<UUID,ServerPlayer>)field.get(server.getPlayerList());check(accounts.putIfAbsent(observer.getUUID(),observer)==null,"Only the original saved observer is registered once");
        }
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        Set<Long> forced(){var result=new TreeSet<Long>();for(long key:level.getForcedChunks())result.add(key);return result;}
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One original native Society SavedData owner");return names.getFirst();}
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();}
        String relative(Path path){return world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\','/');}
        Map<String,String> ownerHashes()throws Exception{
            var paths=new TreeSet<Path>();paths.add(world.resolve("level.dat"));paths.add(ownerFile(societyName()));paths.add(ownerFile(InfrastructureSavedData.NAME));
            try(var files=Files.list(world.resolve("data"))){files.filter(p->p.getFileName().toString().endsWith(".dat")).forEach(paths::add);}
            paths.add(world.resolve("playerdata").resolve(observer.getUUID()+".dat"));
            for(long key:chunks){var chunk=new ChunkPos(key);String name="r."+chunk.getRegionX()+"."+chunk.getRegionZ()+".mca";
                for(String owner:List.of("region","entities","poi")){var path=world.resolve(owner).resolve(name);if(Files.isRegularFile(path))paths.add(path);}}
            check(paths.size()<=256,"Bounded actual native residence files");var result=new TreeMap<String,String>();for(var path:paths)result.put(relative(path),sha(path));return result;
        }
        void writeReport()throws Exception{var path=directory.resolve(stage+"-result.json");Files.writeString(path,JSON.toJson(report)+"\n");force(path);}
        void fail(Throwable failure){
            if(finished)return;stopping=true;if(failure==null)failure=new AssertionError("Unknown residence restart failure");failure.printStackTrace();
            report.put("status","failed");report.put("failure",failure.toString());
            try{if(bound&&!nativeStopReturned)report.put("failure_state",snapshot());}catch(Throwable observation){report.put("observation_error",observation.toString());}
            try{writeReport();}catch(Throwable secondary){failure.addSuppressed(secondary);}Runtime.getRuntime().halt(74);
        }
    }
    private static List<Integer> xyz(BlockPos pos){return List.of(pos.getX(),pos.getY(),pos.getZ());}
    private static List<Double> vector(Vec3 pos){return List.of(pos.x,pos.y,pos.z);}
    private static Map<String,Object> global(GlobalPos position){return position==null?null:Map.of("dimension",position.dimension().location().toString(),"position",xyz(position.pos()));}
    private static Map<String,Object> pathDiagnostic(net.minecraft.world.level.pathfinder.Path path){
        if(path==null)return null;var row=new LinkedHashMap<String,Object>();int next=path.getNextNodeIndex();
        row.put("target",xyz(path.getTarget()));row.put("can_reach",path.canReach());row.put("done",path.isDone());
        row.put("nodes",path.getNodeCount());row.put("next_index",next);
        row.put("next",next>=0&&next<path.getNodeCount()?xyz(path.getNode(next).asBlockPos()):null);
        row.put("end",path.getEndNode()==null?null:xyz(path.getEndNode().asBlockPos()));return row;
    }
    private static java.lang.reflect.Method readMethod(Class<?> owner,String name,Class<?>...arguments){
        try{var method=owner.getDeclaredMethod(name,arguments);method.setAccessible(true);return method;}
        catch(ReflectiveOperationException failure){throw new IllegalStateException("Missing passive residence diagnostic method: "+name,failure);}
    }
    private static Object value(Object owner,String name)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    private static void field(Object owner,String name,Object value)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);f.set(owner,value);}
    private static Set<Long> longSet(long[] values){var result=new TreeSet<Long>();for(long value:values)check(result.add(value),"Unique saved native chunk ticket");return result;}
    private static PlayerDataStorage playerStorage(MinecraftServer server)throws Exception{var f=PlayerList.class.getDeclaredField("playerIo");f.setAccessible(true);return (PlayerDataStorage)f.get(server.getPlayerList());}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(NBT_BUDGET));}
    private static void writeNbt(Path path,CompoundTag tag)throws Exception{check(!Files.exists(path),"Immutable actual stopped witness");NbtIo.writeCompressed(tag,path);force(path);}
    private static void force(Path path)throws Exception{try(var channel=FileChannel.open(path,StandardOpenOption.WRITE)){channel.force(true);}}
    private static String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
