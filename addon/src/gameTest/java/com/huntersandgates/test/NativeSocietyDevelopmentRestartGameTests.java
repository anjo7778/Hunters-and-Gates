package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.InvocationTargetException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** A controlled component: the unchanged authored full-shop fixture reaches
 * its second real pickup; normal native stop saves unpaid custody. A second
 * ordinary JVM loads that same world and consumes its saved 17-item stack.
 * This does not certify generated-world activation, crash atomicity, an entire
 * commissioned shop, or continuity of the transient physical civilian view. */
public final class NativeSocietyDevelopmentRestartGameTests {
    private static final int RESUME_TICKS=2_400, BUILD_TICKS=23_999;
    private static final long NBT_BUDGET=768L*1024*1024;
    private static Scenario active;
    private NativeSocietyDevelopmentRestartGameTests() {}

    public static void start(MinecraftServer server) throws Exception {
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),
                "One ordinary dedicated native process owns this component");
        active=new Scenario(server);
        DevelopmentRestartServer.observe(active::tick);
        if(active.stage.equals("resume")){active.resume();return;}
        var test=new TestFunction("development_restart","huntersgates:development_restart_checkpoint",
                "huntersgates:empty",NativeFixtureReadiness.SETUP_TICK_BACKSTOP+48_002,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),
                server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo value) {}
            @Override public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("The intentional unfinished checkpoint cannot be a full-shop GameTest pass"));}
            @Override public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("No rerun may replace a failed native world"));}
        });
        runner.start();
    }

    private static final class Scenario {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory,world;
        final String stage,run;
        final long bootTime;
        final Map<String,Object> report=new LinkedHashMap<>();
        final List<Map<String,Object>> placements=new ArrayList<>();
        final List<ServerPlayer> players=new ArrayList<>();
        final List<EmbeddedChannel> channels=new ArrayList<>();
        final Set<Long> chunks=new TreeSet<>();
        Object journey;
        CityLifeState state;
        CityLifeState.DevelopmentProject project;
        CityLifeState.Civilian worker;
        CityLifeState.Business company;
        InfrastructureSavedData infrastructure;
        RoadConstructionSavedData roads;
        InfrastructurePlan.Facility source,target;
        List<DevelopmentBlueprint.Step> steps;
        BarrelBlockEntity stock;
        CompoundTag witness,roadProofs;
        Villager body;
        Vec3 previousPosition;
        Map<String,Integer> savedStock;
        long buildStarted,buildCycle,lastPlacement,baselineMoney,workerGold,wages;
        int priorCursor,priorCargo;
        double walked,largestStep;
        boolean armed,stopping,finished;
        long lastProgressTick=-1;
        int progressRecords;
        final Deque<Map<String,Object>> resumeMovement=new ArrayDeque<>();
        long lastResumeObservation=-1;

        Scenario(MinecraftServer server) throws Exception {
            this.server=server;level=server.overworld();bootTime=level.getGameTime();
            directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.developmentRestartStage","");
            run=System.getProperty("huntersgates.developmentRestartRun","");
            UUID.fromString(run);
            check(List.of("checkpoint","resume").contains(stage),"An exact host stage is required");
            check(Files.readString(directory.resolve("development-restart-run.marker")).trim().equals(run),"Same host run marker");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only this disposable component world is in scope");
            check(server.tickRateManager().tickrate()==20F,"The normal 20-TPS clock is unchanged");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);
            report.put("pid",ProcessHandle.current().pid());report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("started",Instant.now().toString());report.put("world",world.toString());
            report.put("native_seed",level.getSeed());report.put("boot_time",bootTime);report.put("tick_rate",20);
            report.put("scope","Authored finite full-shop input; normal stop/reopen of partial project and unpaid cargo; exact loaded infrastructure view reattachment only");
            report.put("placements",placements);
            check(!Files.exists(directory.resolve(stage+"-result.json")),"A process may not overwrite a prior result");
            if(stage.equals("resume"))for(String name:List.of("resume-progress.jsonl","resume-movement-latest.json","resume-movement-latest.tmp"))
                check(!Files.exists(directory.resolve(name)),"Resume evidence refuses an earlier run's file: "+name);
            if(stage.equals("checkpoint"))for(String name:List.of("checkpoint-progress.jsonl","checkpoint-movement-latest.json","checkpoint-movement-latest.tmp"))
                check(!Files.exists(directory.resolve(name)),"Fresh progress evidence refuses an earlier run's file: "+name);
        }

        @SuppressWarnings("unchecked") void prepare(GameTestHelper helper) {
            try {
                check(!Files.exists(directory.resolve("checkpoint.nbt")),"Fresh setup refuses prior custody evidence");
                var type=Class.forName(NativeSocietyDevelopmentJourneyGameTests.class.getName()+"$Journey");
                var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
                journey=constructor.newInstance(helper);
                state=(CityLifeState)value(journey,"state");infrastructure=(InfrastructureSavedData)value(journey,"infrastructure");
                source=(InfrastructurePlan.Facility)value(journey,"source");target=(InfrastructurePlan.Facility)value(journey,"target");
                steps=(List<DevelopmentBlueprint.Step>)value(journey,"steps");worker=(CityLifeState.Civilian)value(journey,"worker");
                company=(CityLifeState.Business)value(journey,"company");stock=(BarrelBlockEntity)value(journey,"sourceStock");
                chunks.addAll((Set<Long>)value(journey,"chunks"));
                for(var viewer:(List<TestHunters>)value(journey,"viewers"))players.add(viewer.player);
                var activeRoads=(Map<ServerLevel,?>)value(journey,"activeRoads");
                roads=(RoadConstructionSavedData)value(activeRoads.get(level),"data");
                // The existing controlled fixture's exact owners join native
                // DataStorage once, before work. Resume never constructs these.
                level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);
                level.getDataStorage().set(RoadConstructionSavedData.NAME,roads);
                call(journey,"start");armed=true;
                report.put("setup","Unchanged six-template, 393-item, three-customer full-shop fixture; no later material or account assignments");
            } catch(Throwable failure){fail(failure);}
        }

        void tick() {
            if(!armed||stopping)return;
            try {
                check(server.tickRateManager().tickrate()==20F,"Native clock rate remains 20 TPS");
                if(stage.equals("checkpoint")) {
                    checkpointProgress(false,null);
                    check(!(boolean)value(journey,"closed"),"Original journey cleanup did not replace active owners");
                    project=state.development();
                    if(project==null||project.cursor()!=2||cargo()!=17||number(journey,"pickups")!=2)return;
                    check(cargoItem().equals("minecraft:white_concrete")
                            &&project.escrow()==5_391&&!project.commissioned(),"The second observed native pickup carries exactly 17 unpaid original items");
                    body=(Villager)value(journey,"body");buildStarted=number(journey,"started");buildCycle=number(journey,"buildCycle");
                    check(body!=null&&worker.id().equals(project.worker()),"Original worker owns this unfinished project");
                    savedStock=sourceMaterials();baselineMoney=money();workerGold=worker.gold();wages=company.totalWages();
                    check(savedStock.values().stream().mapToInt(Integer::intValue).sum()==374&&workerGold==245&&wages==45,
                            "Two placed bars and 17 carried concrete leave exactly 374 source items and one ordinary wage");
                    stop();
                } else observeResume();
            } catch(Throwable failure){fail(failure);}
        }

        @SuppressWarnings("unchecked") void resume() throws Exception {
            witness=read(directory.resolve("checkpoint.nbt"));
            check(run.equals(witness.getString("run"))&&witness.getLong("seed")==level.getSeed()
                    &&bootTime==witness.getLong("saved_time"),"Normal Main reopened the exact saved world clock and seed");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null,"Saved native Society loaded without reconstruction or quarantine");
            check(services().equals(witness.getCompound("services")),"The full saved service envelope, project, cargo and accounts loaded exactly");
            state=carrier.hg$getServices().cityLife();project=state.development();
            check(project!=null&&project.cursor()==2&&cargo()==17&&project.escrow()==5_391
                    &&cargoItem().equals("minecraft:white_concrete")&&project.worker()!=null
                    &&project.worker().equals(witness.getUUID("worker")),"Original unpaid project custody survives the process boundary");
            var infraFactory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
            infrastructure=level.getDataStorage().get(infraFactory,InfrastructureSavedData.NAME);
            var roadFactory=new SavedData.Factory<RoadConstructionSavedData>(RoadConstructionSavedData::unreadableFile,RoadConstructionSavedData::load,null);
            roads=level.getDataStorage().get(roadFactory,RoadConstructionSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure"))
                    &&roads!=null&&roads.healthy()&&roads.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("roads")),
                    "Exact native saved reservation, completion and road owners reload without resurvey");
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var active=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);
            check(active.get(level)==null||active.get(level)==infrastructure,"No foreign active infrastructure may be replaced");
            source=infrastructure.plan().facility(project.supplier()).orElseThrow();
            target=infrastructure.plan().facility(project.facility()).orElseThrow();
            steps=DevelopmentBlueprint.steps(target);worker=state.civilian(project.worker());company=state.business(source.id());
            check(steps.size()==393&&worker!=null&&company!=null&&project.anchor().equals(source.id()),"Original local anchor and blueprint are unchanged");
            for(long key:witness.getLongArray("chunks")) {
                chunks.add(key);check(level.getForcedChunks().contains(key),"Original saved fixture tickets survive; resume creates none");
                var chunk=level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));
                var proofs=witness.getCompound("road_chunk_proofs");String id=Long.toString(key);
                if(proofs.contains(id))check(chunk.hasData(RoadConstructionServer.CHUNK_PROOF)
                        &&chunk.getData(RoadConstructionServer.CHUNK_PROOF).equals(proofs.getString(id)),"Original road proof is loaded from its native chunk");
            }
            stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
            check(stock!=null&&stock.saveWithFullMetadata(level.registryAccess()).equals(witness.getCompound("source_barrel")),"The actual source barrel reloads exactly");
            savedStock=sourceMaterials();buildStarted=witness.getLong("build_started");buildCycle=witness.getLong("build_cycle");
            baselineMoney=witness.getLong("money");workerGold=witness.getLong("worker_gold");wages=witness.getLong("wages");
            lastPlacement=number(project,"lastBuildTick");priorCursor=project.cursor();priorCargo=cargo();
            check(lastPlacement==witness.getLong("last_placement")&&worker.gold()==workerGold&&company.totalWages()==wages
                    &&worker.position().equals(new CityLifeState.Position(witness.getInt("worker_x"),witness.getInt("worker_y"),witness.getInt("worker_z"))),
                    "Saved logical worker position, native payment cycle and last placement are preserved");
            check(level.getEntity(worker.id())==null,"Civilian views are intentionally transient; resume does not require or inject an old body");
            for(var raw:witness.getList("players",Tag.TAG_COMPOUND))loadPlayer((CompoundTag)raw);
            check(money()==baselineMoney,"All actual loaded wallets and original monetary custodians agree with the checkpoint");
            assertMaterials();
            report.put("checkpoint_nbt_sha256",sha(directory.resolve("checkpoint.nbt")));
            report.put("exact_saved_services_loaded",true);report.put("exact_saved_infrastructure_loaded",true);
            report.put("native_playerdata_loaded",true);report.put("same_logical_worker",worker.id());
            report.put("saved_time",bootTime);report.put("build_started",buildStarted);report.put("build_cycle",buildCycle);
            report.put("initial_cursor",2);report.put("initial_cargo",17);report.put("initial_escrow",5_391);
            report.put("initial_money",baselineMoney);report.put("original_body_absent",true);
            // Admit the exact loaded component view only after every saved
            // owner, native chunk, prefix and player account has been checked.
            active.put(level,infrastructure);
            armed=true;
        }

        void observeResume() throws Exception {
            resumeProgress(false,null);
            long now=level.getGameTime();
            check(now-bootTime<RESUME_TICKS&&now-buildStarted<BUILD_TICKS&&CityLifeService.cycle(server)==buildCycle,
                    "Recovery must consume the saved stack within 2400 new real ticks and the unchanged original 23999-tick build window");
            check(state==SocietyServices.state(server).cityLife()&&state.development()==project&&worker.id().equals(project.worker())
                    &&project.repairIndex()==-1&&!(boolean)value(project,"cargoReturn")&&!project.commissioned(),"Original unfinished owner and cargo purpose remain stable");
            check(state.business(target.id())==null&&state.property(target.id())==null&&!InfrastructureServer.isReady(level,target.id()),
                    "A partial paid prefix cannot register a shop or retail readiness");
            check(sourceMaterials().equals(savedStock)&&money()==baselineMoney&&worker.gold()==workerGold&&company.totalWages()==wages,
                    "Resume conserves material and monetary custody without another pickup or wage");
            assertMaterials();
            var entity=level.getEntity(worker.id());
            if(entity==null)return;
            check(entity instanceof Villager,"Original logical civilian materializes through its ordinary native view owner");
            var current=(Villager)entity;
            check(current.isAlive()&&!current.isRemoved()&&!current.isNoAi()&&!current.isNoGravity()&&!current.isPassenger(),"Recovered labor uses ordinary living native movement");
            if(body==null){body=current;previousPosition=body.position();report.put("normal_view_materialized_tick",now);}
            check(current==body,"One ordinary materialized view performs the resumed prefix");
            double movement=body.position().distanceTo(previousPosition);walked+=movement;largestStep=Math.max(largestStep,movement);previousPosition=body.position();
            check(movement<=1.5,"No synthetic arrival or falling outside the original movement bound");
            check(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id()),"Original same-source local route remains authoritative");
            int cursor=project.cursor(),cargo=cargo();
            if(cursor!=priorCursor){
                long paid=number(project,"lastBuildTick");
                check(cursor==priorCursor+1&&cargo==priorCargo-1&&paid>lastPlacement&&paid-lastPlacement>=20
                        &&paid>=now-1&&paid<=now&&project.escrow()==5_393-cursor,"Each actual resumed placement consumes one item and one saved escrow coin at native cadence");
                var step=steps.get(priorCursor);
                check(step.cells().stream().allMatch(cell->DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state())),"Every paid resumed cell exists in the actual native world");
                placements.add(Map.of("tick",now,"paid_tick",paid,"cursor",cursor,"cargo",cargo,"escrow",project.escrow(),"money",money()));
                lastPlacement=paid;priorCursor=cursor;priorCargo=cargo;
            } else check(cargo==priorCargo,"No cargo disappears without an actual paid step");
            if(cursor==19){check(cargo==0&&placements.size()==17&&walked>1,"The entire saved 17-item stack is physically installed once");stop();}
        }

        void assertMaterials() throws Exception {
            var remaining=new TreeMap<>(savedStock);
            for(int i=0;i<project.cursor();i++)remaining.merge(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString(),1,Integer::sum);
            if(cargo()>0)remaining.merge(cargoItem(),cargo(),Integer::sum);
            @SuppressWarnings("unchecked") var original=(Map<String,Integer>)callStatic(NativeSocietyDevelopmentJourneyGameTests.class,"materials");
            check(remaining.equals(original),"393 original inputs equal actual supplier stock plus carried unpaid items plus paid blueprint units");
            check(project.escrow()==5_393-project.cursor(),"Original capital and unpaid labor stay in their persisted project escrow");
            for(int i=0;i<project.cursor();i++)for(var cell:steps.get(i).cells())
                check(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),"Original paid prefix survives and remains physically present");
        }

        void stop() throws Exception {
            stopping=true;
            roadProofs=new CompoundTag();
            for(long key:chunks){var chunk=level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));if(chunk.hasData(RoadConstructionServer.CHUNK_PROOF))roadProofs.putString(Long.toString(key),chunk.getData(RoadConstructionServer.CHUNK_PROOF));}
            for(var player:players)playerStorage(server).save(player);
            // NativeStopEvidence runs only after successful native stopServer
            // RETURN. No Journey.close, helper.succeed or replacement owner is
            // called at the intentional unfinished-project checkpoint.
            NativeStopEvidence.observe(server,()->{
                try{finishSaved();}catch(Throwable failure){fail(failure);}
            });
            server.halt(false);
        }

        void finishSaved() throws Exception {
            check(state==SocietyServices.state(server).cityLife()&&state.development()==project,"Original owners survive through normal shutdown");
            int expected=stage.equals("checkpoint")?2:19;
            check(project.cursor()==expected&&cargo()==19-expected&&project.escrow()==5_393-expected
                    &&money()==baselineMoney&&sourceMaterials().equals(savedStock),"No trailing shutdown step changes the selected custody boundary");
            var savedLevel=read(world.resolve("level.dat")).getCompound("Data");
            check(savedLevel.getLong("Time")==level.getGameTime(),"Native level.dat saved the actual stopping clock");
            var nativeServices=read(ownerFile(societyName())).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            check(nativeServices.equals(services()),"Actual native Society file owns the exact stopped service envelope");
            check(read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(infrastructure.save(new CompoundTag(),level.registryAccess()))
                    &&read(ownerFile(RoadConstructionSavedData.NAME)).getCompound("data").equals(roads.save(new CompoundTag(),level.registryAccess())),"Native DataStorage wrote the exact original infrastructure and road owners");
            if(stage.equals("checkpoint")) {
                witness=new CompoundTag();witness.putString("run",run);witness.putLong("seed",level.getSeed());witness.putLong("saved_time",level.getGameTime());
                witness.put("services",nativeServices.copy());witness.put("infrastructure",infrastructure.save(new CompoundTag(),level.registryAccess()));
                witness.put("roads",roads.save(new CompoundTag(),level.registryAccess()));witness.putString("society_name",societyName());
                witness.putUUID("worker",worker.id());witness.putInt("worker_x",worker.position().x());witness.putInt("worker_y",worker.position().y());witness.putInt("worker_z",worker.position().z());
                witness.putLong("build_started",buildStarted);witness.putLong("build_cycle",buildCycle);witness.putLong("last_placement",number(project,"lastBuildTick"));
                witness.putLong("worker_gold",workerGold);witness.putLong("wages",wages);witness.putLong("money",baselineMoney);
                witness.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
                witness.put("road_chunk_proofs",roadProofs.copy());witness.put("source_barrel",stock.saveWithFullMetadata(level.registryAccess()));
                var viewers=new ListTag();for(var player:players){var row=new CompoundTag();row.putUUID("id",player.getUUID());row.putString("name",player.getGameProfile().getName());row.putLong("gold",PlayerGuildFunds.balance(player));viewers.add(row);}witness.put("players",viewers);
                writeNbt(directory.resolve("checkpoint.nbt"),witness);
            }
            report.put("status",stage.equals("checkpoint")?"checkpoint_saved":"passed");report.put("native_stop_returned",true);
            report.put("saved_time",level.getGameTime());report.put("cursor",project.cursor());report.put("cargo",cargo());report.put("cargo_item",cargoItem());
            report.put("escrow",project.escrow());report.put("money",money());report.put("worker_gold",worker.gold());report.put("wages",company.totalWages());
            report.put("source_items",sourceMaterials().values().stream().mapToInt(Integer::intValue).sum());report.put("worker",worker.id());
            report.put("last_placement",number(project,"lastBuildTick"));report.put("build_started",buildStarted);report.put("build_cycle",buildCycle);
            report.put("walked",walked);report.put("largest_step",largestStep);report.put("checkpoint_nbt_sha256",sha(directory.resolve("checkpoint.nbt")));
            report.put("owner_sha256",ownerHashes());report.put("finished",Instant.now().toString());writeReport();finished=true;
        }

        @SuppressWarnings("unchecked") void loadPlayer(CompoundTag saved) throws Exception {
            var profile=new GameProfile(saved.getUUID("id"),saved.getString("name"));
            var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            var player=new ServerPlayer(server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            channels.add(new EmbeddedChannel(connection));NetworkRegistry.configureMockConnection(connection);
            player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
            check(server.getPlayerList().load(player).isPresent()&&PlayerGuildFunds.balance(player)==saved.getLong("gold"),"Same UUID reloads actual native playerdata and wallet");
            check(!player.isSpectator()&&!player.isCreative(),"Original survival observers reload without mode assignment");
            level.addNewPlayer(player);var field=PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);
            var accounts=(Map<UUID,ServerPlayer>)field.get(server.getPlayerList());check(accounts.putIfAbsent(player.getUUID(),player)==null,"One saved native player identity reconnects once");players.add(player);
        }

        Map<String,Integer> sourceMaterials(){var result=new TreeMap<String,Integer>();for(int i=0;i<stock.getContainerSize();i++){var stack=stock.getItem(i);if(!stack.isEmpty())result.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),Integer::sum);}return result;}
        int cargo()throws Exception{return (int)number(project,"cargoCount");}
        String cargoItem()throws Exception{return (String)value(project,"cargoItem");}
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One native Society SavedData file");return names.getFirst();}
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();}
        Map<String,String> ownerHashes()throws Exception {
            var paths=new TreeSet<Path>();paths.add(world.resolve("level.dat"));paths.add(ownerFile(societyName()));paths.add(ownerFile(InfrastructureSavedData.NAME));paths.add(ownerFile(RoadConstructionSavedData.NAME));
            for(var player:players)paths.add(world.resolve("playerdata").resolve(player.getUUID()+".dat"));
            for(long key:chunks){var p=new ChunkPos(key);var region=world.resolve("region").resolve("r."+p.getRegionX()+"."+p.getRegionZ()+".mca");paths.add(region);var entities=world.resolve("entities").resolve(region.getFileName());if(Files.isRegularFile(entities))paths.add(entities);}
            var hashes=new TreeMap<String,String>();for(var path:paths)hashes.put(world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\','/'),sha(path));return hashes;
        }
        long money(){
            long total=state.totalGold();var data=SocietyServices.nativeData(server);var ids=new HashSet<UUID>();
            for(var profile:data.allHunterProfiles())if(profile!=null&&profile.hunterId!=null){check(ids.add(profile.hunterId)&&profile.marketGold>=0,"Unique nonnegative original Hunter wallet");total=Math.addExact(total,profile.marketGold);}
            ids.clear();for(var player:players){check(ids.add(player.getUUID()),"Unique actual player wallet");total=Math.addExact(total,PlayerGuildFunds.balance(player));}
            for(var guild:net.solocraft.guild.GuildSavedData.get(level).allGuilds())total=Math.addExact(total,com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,data));
            var transport=TransportService.state(server);check(transport!=null,"Original transport custodian is loaded");
            for(var trip:transport.trips())total=Math.addExact(total,trip.refundable());
            var encoded=TransportCodec.encode(transport);for(String account:List.of("revenue","refunds"))for(var raw:encoded.getList(account,Tag.TAG_COMPOUND))total=Math.addExact(total,((CompoundTag)raw).getLong("amount"));
            var commerce=SocietyServices.state(server).commerce();for(var lot:commerce.lots()){if(lot.status==CommerceState.LotStatus.AUCTION&&lot.bidder!=null)total=Math.addExact(total,lot.bid);else check(lot.bid==0&&lot.bidder==null,"Closed lot cannot retain currency custody");}
            for(var payment:commerce.payments())total=Math.addExact(total,payment.amount);for(var order:commerce.orders())if(order.status==CommerceState.OrderStatus.WORKING)total=Math.addExact(total,order.fee);
            for(var contract:commerce.contracts())total=Math.addExact(total,contract.escrow);return Math.addExact(total,commerce.insuranceReserve());
        }
        /** Persist observations during the original ordinary run, because a
         * host timeout cannot execute fixture cleanup or normal-stop receipts.
         * Reuse the existing 256-row movement ring; never call its observer,
         * request a path, move a body, or change a gameplay owner. */
        @SuppressWarnings("unchecked") void checkpointProgress(boolean forceCapture,Throwable failure)throws Exception{
            if(!stage.equals("checkpoint")||journey==null)return;
            var actual=(Villager)value(journey,"body");long now=level.getGameTime();
            if(!forceCapture&&(actual==null||now%100!=0||now==lastProgressTick))return;
            if(progressRecords>=512)throw new java.io.IOException("Fresh restart progress exceeded its bounded record count");
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("run",run);row.put("stage",stage);
            row.put("tick",now);row.put("event",forceCapture?"existing_failure":"ordinary_progress");
            if(failure!=null)row.put("failure",failure.toString());
            try{row.put("journey_diagnostics",call(journey,"diagnostics"));}
            catch(Exception|Error diagnosticFailure){row.put("journey_diagnostic_error",diagnosticFailure.toString());}
            var current=state==null?null:state.development();
            row.put("project",current==null?Map.of("present",false):Map.of("present",true,"cursor",current.cursor(),
                    "cargo",number(current,"cargoCount"),"cargo_item",value(current,"cargoItem"),"escrow",current.escrow(),
                    "worker",String.valueOf(current.worker()),"last_build_tick",number(current,"lastBuildTick")));
            row.put("body",actual==null?Map.of("present",false):Map.of("present",true,"id",actual.getUUID().toString(),
                    "position",List.of(actual.getX(),actual.getY(),actual.getZ()),"on_ground",actual.onGround(),
                    "alive",actual.isAlive(),"removed",actual.isRemoved(),"passenger",actual.isPassenger(),
                    "no_ai",actual.isNoAi(),"no_gravity",actual.isNoGravity(),"published_lookup",level.getEntity(actual.getUUID())==actual));
            row.put("players",players.stream().map(player->Map.of("id",player.getUUID().toString(),
                    "position",List.of(player.getX(),player.getY(),player.getZ()),"alive",player.isAlive(),
                    "removed",player.isRemoved(),"spectator",player.isSpectator())).toList());
            var fixturePlan=(InfrastructurePlan)value(journey,"plan");
            row.put("saved_utility_observations",fixturePlan.powerFacilities().stream().map(facility->Map.of(
                    "facility",facility.id(),"power_mask",state.municipalPowerObservation(facility.id()),
                    "water",state.municipalWaterObservation(facility.id()))).toList());
            var civic=(InfrastructurePlan.Facility)value(journey,"civic");var feeds=new ArrayList<Map<String,Object>>();
            for(var cell:MunicipalPowerFixtures.cells(civic)){
                var position=cell.position();var saved=new LinkedHashMap<String,Object>();
                saved.put("position",List.of(position.getX(),position.getY(),position.getZ()));saved.put("bit",cell.bit());
                saved.put("expected",BuiltInRegistries.BLOCK.getKey(cell.block()).toString());
                var chunk=level.getChunkSource().getChunkNow(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
                saved.put("loaded",chunk!=null);
                if(chunk!=null){var block=chunk.getBlockState(position);saved.put("actual",block.toString());saved.put("exact_fixture_block",block.is(cell.block()));}
                feeds.add(saved);
            }
            row.put("government_feed_cells",feeds);
            var tail=(Collection<Map<String,Object>>)value(journey,"movementTail");
            if(tail.size()>256)throw new java.io.IOException("Original movement-ring bound changed");
            var observations=List.copyOf(tail);
            row.put("movement_rows",observations.size());
            if(!observations.isEmpty()){
                var latest=observations.getLast();var compact=new LinkedHashMap<String,Object>();
                for(String key:List.of("tick","entity_tick","position","preceding_observed_position","observed_tick_displacement", "delta_movement",
                        "on_ground","yaw","jumping","forward_input","strafe_input","fall_distance","native_profession","job","routine",
                        "work_target","navigation_done","native_cache_target","move_control","brain_walk_target","brain_look_target",
                        "brain_cannot_reach_since","brain_job_site","underfoot","feet_cell","nearby_collision_entity_count"))
                    if(latest.containsKey(key))compact.put(key,latest.get(key));
                for(String key:List.of("navigation_path","brain_path"))if(latest.get(key) instanceof Map<?,?> path){
                    var summary=new LinkedHashMap<Object,Object>(path);summary.remove("nodes");compact.put(key,summary);
                }
                row.put("latest_original_movement",compact);
            }
            var gson=new GsonBuilder().create();String line=gson.toJson(row)+"\n";
            if(line.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>16*1024)
                throw new java.io.IOException("Fresh restart progress row exceeded 16KiB");
            var snapshot=new LinkedHashMap<String,Object>(row);snapshot.put("last_native_movement_ticks",observations);
            snapshot.put("observation_scope","Existing Journey ring plus read-only body/player and already-loaded feed state; no path search or observation refresh");
            String full=gson.toJson(snapshot)+"\n";
            if(full.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>32*1024*1024)
                throw new java.io.IOException("Fresh restart movement receipt exceeded 32MiB");
            var temporary=directory.resolve("checkpoint-movement-latest.tmp");
            Files.writeString(temporary,full,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);force(temporary);
            Files.move(temporary,directory.resolve("checkpoint-movement-latest.json"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            var journal=directory.resolve("checkpoint-progress.jsonl");
            if(progressRecords==0)Files.writeString(journal,line,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            else Files.writeString(journal,line,StandardOpenOption.APPEND,StandardOpenOption.WRITE);
            force(journal);lastProgressTick=now;progressRecords++;
            com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_RESTART_PROGRESS {}",line.strip());
        }

        /** Resume has no Journey fixture. Capture its actual loaded owners
         * and current body before the original assertions, so a failed guard
         * or host timeout cannot discard transient movement evidence. */
        void resumeProgress(boolean forceCapture,Throwable failure)throws Exception{
            if(!stage.equals("resume"))return;
            long now=level.getGameTime();
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("run",run);row.put("stage",stage);row.put("tick",now);
            row.put("event",forceCapture?"existing_failure":"ordinary_progress");
            row.put("elapsed_resume",now-bootTime);row.put("elapsed_build",now-buildStarted);
            if(failure!=null)row.put("failure",failure.toString());
            var current=state==null?null:state.development();
            row.put("project",current==null?Map.of("present",false):Map.of("present",true,"cursor",current.cursor(),
                    "cargo",number(current,"cargoCount"),"cargo_item",value(current,"cargoItem"),"escrow",current.escrow(),
                    "worker",String.valueOf(current.worker()),"last_build_tick",number(current,"lastBuildTick"),
                    "same_loaded_owner",current==project));
            if(worker!=null)row.put("worker",Map.of("id",worker.id().toString(),"location",worker.location(),
                    "destination",worker.destination(),"trip",String.valueOf(worker.trip()),"routine",worker.routine().name(),
                    "health",worker.health(),"gold",worker.gold(),"logical_position",String.valueOf(worker.position())));
            if(state!=null)row.put("city_accounts",Map.of("total",state.totalGold(),"initial",state.initialCapital(),
                    "inflow",state.externalInflow(),"outflow",state.externalOutflow()));
            if(company!=null)row.put("supplier_accounts",Map.of("cash",company.cash(),"wages",company.totalWages(),"sales",company.totalSales()));
            if(stock!=null)row.put("source",Map.of("removed",stock.isRemoved(),"items",sourceMaterials()));
            var entity=worker==null?null:level.getEntity(worker.id());
            var actual=entity instanceof Villager villager?villager:null;
            row.put("body",actual==null?Map.of("present",false,"lookup_type",entity==null?"absent":entity.getType().toString())
                    :Map.of("present",true,"id",actual.getUUID().toString(),"position",vector(actual.position()),
                    "on_ground",actual.onGround(),"alive",actual.isAlive(),"removed",actual.isRemoved(),
                    "passenger",actual.isPassenger(),"no_ai",actual.isNoAi(),"no_gravity",actual.isNoGravity(),"same_body",actual==body));
            if(actual!=null){
                row.put("preceding_observed_position",previousPosition==null?List.of():vector(previousPosition));
                row.put("observed_tick_displacement",previousPosition==null?0:actual.position().distanceTo(previousPosition));
                row.put("delta_movement",vector(actual.getDeltaMovement()));row.put("yaw",actual.getYRot());
                row.put("jumping",resumeField(actual,"jumping"));row.put("forward_input",resumeField(actual,"zza"));
                row.put("fall_distance",resumeField(actual,"fallDistance"));
                row.put("native_profession",String.valueOf(BuiltInRegistries.VILLAGER_PROFESSION.getKey(actual.getVillagerData().getProfession())));
                var navigation=actual.getNavigation();var movement=actual.getMoveControl();
                row.put("navigation_done",navigation.isDone());row.put("native_cache_target",String.valueOf(navigation.getTargetPos()));
                row.put("navigation_path",resumePath(navigation.getPath()));
                row.put("move_control",Map.of("has_wanted",movement.hasWanted(),"operation",resumeField(movement,"operation"),"wanted",List.of(movement.getWantedX(),movement.getWantedY(),movement.getWantedZ()),"speed_modifier",movement.getSpeedModifier()));
                var brain=actual.getBrain();var walk=brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null);
                row.put("brain_walk_target",walk==null?Map.of("present",false):Map.of("present",true,"position",vector(walk.getTarget().currentPosition()),"speed_modifier",walk.getSpeedModifier(),"close_enough",walk.getCloseEnoughDist()));
                row.put("brain_path",resumePath(brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH).orElse(null)));
                row.put("brain_cannot_reach_since",brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
                row.put("feet",resumeBlock(actual.blockPosition()));row.put("underfoot",resumeBlock(actual.blockPosition().below()));
            }
            if(current!=null&&steps!=null&&current.cursor()<steps.size())row.put("work_target",resumeBlock(steps.get(current.cursor()).position()));
            row.put("players",players.stream().map(player->Map.of("id",player.getUUID().toString(),"position",vector(player.position()),
                    "alive",player.isAlive(),"removed",player.isRemoved(),"spectator",player.isSpectator())).toList());
            if(infrastructure!=null&&infrastructure.healthy()&&state!=null){
                var plan=infrastructure.plan();
                row.put("saved_utility_observations",plan.powerFacilities().stream().map(facility->Map.of("facility",facility.id(),
                        "power_mask",state.municipalPowerObservation(facility.id()),"water",state.municipalWaterObservation(facility.id()))).toList());
                var feeds=new ArrayList<Map<String,Object>>();
                for(var civic:plan.powerFacilities())if(civic.kind()==FacilityKind.GOVERNMENT)for(var cell:MunicipalPowerFixtures.cells(civic)){
                    var feed=new LinkedHashMap<>(resumeBlock(cell.position()));feed.put("bit",cell.bit());
                    feed.put("expected",BuiltInRegistries.BLOCK.getKey(cell.block()).toString());feeds.add(feed);
                }
                row.put("government_feed_cells",feeds);
                var water=new ArrayList<Map<String,Object>>();
                for(var civic:plan.powerFacilities())if(civic.kind()==FacilityKind.GOVERNMENT)for(var cell:MunicipalWaterFixtures.cells(civic))water.add(resumeBlock(cell.position()));
                row.put("government_water_cells",water);
            }
            // Replace the same tick on failure, retaining its pre-assertion
            // predecessor without counting two native observations.
            if(lastResumeObservation==now&&!resumeMovement.isEmpty())resumeMovement.removeLast();
            resumeMovement.addLast(row);while(resumeMovement.size()>256)resumeMovement.removeFirst();lastResumeObservation=now;
            if(!forceCapture&&(now%100!=0||now==lastProgressTick))return;
            if(progressRecords>=32)throw new java.io.IOException("Resume progress exceeded its bounded record count");
            var compact=new LinkedHashMap<>(row);
            for(String key:List.of("navigation_path","brain_path"))if(compact.get(key) instanceof Map<?,?> path){
                var summary=new LinkedHashMap<Object,Object>(path);summary.remove("nodes");compact.put(key,summary);
            }
            var gson=new GsonBuilder().create();String line=gson.toJson(compact)+"\n";
            if(line.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>16*1024)throw new java.io.IOException("Resume progress row exceeded 16KiB");
            var snapshot=new LinkedHashMap<>(compact);snapshot.put("last_native_movement_ticks",List.copyOf(resumeMovement));
            snapshot.put("observation_scope","Read-only loaded owners, native body/path/memories and already-loaded cells; no Journey fixture or path query");
            String full=gson.toJson(snapshot)+"\n";
            if(full.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>32*1024*1024)throw new java.io.IOException("Resume movement receipt exceeded32MiB");
            var temporary=directory.resolve("resume-movement-latest.tmp");
            Files.writeString(temporary,full,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);force(temporary);
            Files.move(temporary,directory.resolve("resume-movement-latest.json"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            var journal=directory.resolve("resume-progress.jsonl");
            if(progressRecords==0)Files.writeString(journal,line,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            else Files.writeString(journal,line,StandardOpenOption.APPEND,StandardOpenOption.WRITE);
            force(journal);lastProgressTick=now;progressRecords++;
            com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_RESTART_RESUME_PROGRESS {}",line.strip());
        }
        Map<String,Object> resumeBlock(BlockPos position){
            var row=new LinkedHashMap<String,Object>();row.put("position",List.of(position.getX(),position.getY(),position.getZ()));
            var chunk=level.getChunkSource().getChunkNow(Math.floorDiv(position.getX(),16),Math.floorDiv(position.getZ(),16));
            row.put("loaded",chunk!=null);
            if(chunk!=null){row.put("state",chunk.getBlockState(position).toString());row.put("block_entity",chunk.getBlockEntities().containsKey(position));}
            return row;
        }
        Map<String,Object> resumePath(net.minecraft.world.level.pathfinder.Path path){
            var row=new LinkedHashMap<String,Object>();row.put("present",path!=null);if(path==null)return row;
            row.put("identity",System.identityHashCode(path));row.put("target",String.valueOf(path.getTarget()));
            row.put("end",path.getEndNode()==null?"absent":String.valueOf(path.getEndNode().asBlockPos()));
            row.put("can_reach",path.canReach());row.put("done",path.isDone());row.put("node_count",path.getNodeCount());row.put("next_node_index",path.getNextNodeIndex());
            var nodes=new ArrayList<String>();for(int i=0;i<Math.min(512,path.getNodeCount());i++)nodes.add(String.valueOf(path.getNode(i).asBlockPos()));
            row.put("nodes",nodes);row.put("all_nodes_recorded",path.getNodeCount()<=512);return row;
        }
        private static Object resumeField(Object object,String name){
            for(Class<?> type=object.getClass();type!=null;type=type.getSuperclass()){
                try{var field=type.getDeclaredField(name);field.setAccessible(true);var value=field.get(object);return value==null?"null":value instanceof Enum<?>?value.toString():value;}
                catch(NoSuchFieldException next){/* Read the original declaring superclass only. */}
                catch(ReflectiveOperationException|RuntimeException failure){return "unreadable: "+failure;}
            }
            return "unavailable field: "+name;
        }
        private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}

        void writeReport()throws Exception{var path=directory.resolve(stage+"-result.json");Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");force(path);}
        void fail(Throwable failure){
            if(finished)return;stopping=true;failure.printStackTrace();
            try{checkpointProgress(true,failure);resumeProgress(true,failure);}catch(Throwable evidenceFailure){failure.addSuppressed(evidenceFailure);evidenceFailure.printStackTrace();}
            try{report.put("status","failed");report.put("failure",failure.toString());report.put("failed_time",level.getGameTime());writeReport();}
            catch(Throwable evidenceFailure){failure.addSuppressed(evidenceFailure);}
            Runtime.getRuntime().halt(74);
        }
    }

    private static Object value(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static long number(Object target,String name)throws Exception{return ((Number)value(target,name)).longValue();}
    private static Object call(Object target,String name)throws Exception{var method=target.getClass().getDeclaredMethod(name);method.setAccessible(true);try{return method.invoke(target);}catch(InvocationTargetException e){if(e.getCause() instanceof Error error)throw error;if(e.getCause() instanceof Exception error)throw error;throw e;}}
    private static Object callStatic(Class<?> type,String name)throws Exception{var method=type.getDeclaredMethod(name);method.setAccessible(true);return method.invoke(null);}
    private static PlayerDataStorage playerStorage(MinecraftServer server)throws Exception{var field=PlayerList.class.getDeclaredField("playerIo");field.setAccessible(true);return (PlayerDataStorage)field.get(server.getPlayerList());}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(NBT_BUDGET));}
    private static void writeNbt(Path path,CompoundTag tag)throws Exception{NbtIo.writeCompressed(tag,path);force(path);}
    private static void force(Path path)throws Exception{try(var channel=FileChannel.open(path,StandardOpenOption.WRITE)){channel.force(true);}}
    private static String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
