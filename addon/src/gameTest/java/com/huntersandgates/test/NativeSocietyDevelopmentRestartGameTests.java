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

/** A controlled component: the default authored full-shop fixture reaches
 * its second real pickup; normal native stop saves unpaid custody. A second
 * ordinary JVM loads that same world and consumes its saved 17-item stack.
 * The explicit growth scenario instead checkpoints the automatic annex's
 * first paid foundation cell and its remaining 33 carried smooth stone.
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
        final String stage,run,scenario;
        final boolean growth;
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
        Map<String,Object> stoppedGrowth;
        List<Map<String,Object>> stoppedCells;
        Villager body;
        Vec3 previousPosition;
        Map<String,Integer> savedStock;
        long buildStarted,buildCycle,lastPlacement,baselineMoney,workerGold,wages;
        int priorCursor,priorCargo;
        double walked,largestStep;
        boolean armed,stopping,finished;
        boolean growthViewsAttached;
        int savedGrowthDensity;
        long savedGrowthPersonCursor;
        long lastProgressTick=-1;
        int progressRecords;
        final Deque<Map<String,Object>> resumeMovement=new ArrayDeque<>();
        long lastResumeObservation=-1;

        Scenario(MinecraftServer server) throws Exception {
            this.server=server;level=server.overworld();bootTime=level.getGameTime();
            directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.developmentRestartStage","");
            scenario=System.getProperty("huntersgates.developmentRestartScenario","original");
            check(List.of("original","growth").contains(scenario),"Only the explicit original or growth restart scenario is supported");growth=scenario.equals("growth");
            run=System.getProperty("huntersgates.developmentRestartRun","");
            UUID.fromString(run);
            check(List.of("checkpoint","resume").contains(stage),"An exact host stage is required");
            check(Files.readString(directory.resolve("development-restart-run.marker")).trim().equals(run),"Same host run marker");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only this disposable component world is in scope");
            check(server.tickRateManager().tickrate()==20F,"The normal 20-TPS clock is unchanged");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("scenario",scenario);
            report.put("pid",ProcessHandle.current().pid());report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("started",Instant.now().toString());report.put("world",world.toString());
            report.put("native_seed",level.getSeed());report.put("boot_time",bootTime);report.put("tick_rate",20);
            report.put("scope",growth?"Authored original prerequisites and finite annex inputs; automatic reservation and first paid foundation cell; normal stop/reopen of the same annex and33 held items; exact already-loaded infrastructure and immutable road view reattachment only; no generated-world activation or full-annex completion"
                    :"Authored finite full-shop input; normal stop/reopen of partial project and unpaid cargo; exact loaded infrastructure view reattachment only");
            report.put("build_tick_limit",BUILD_TICKS);report.put("resume_tick_limit",RESUME_TICKS);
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
                var type=Class.forName(journeyClass().getName()+"$Journey");
                var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
                journey=constructor.newInstance(helper);
                state=(CityLifeState)value(journey,"state");infrastructure=(InfrastructureSavedData)value(journey,"infrastructure");
                source=(InfrastructurePlan.Facility)value(journey,"source");target=(InfrastructurePlan.Facility)value(journey,"target");
                steps=(List<DevelopmentBlueprint.Step>)value(journey,"steps");worker=(CityLifeState.Civilian)value(journey,"worker");
                company=(CityLifeState.Business)value(journey,"company");stock=(BarrelBlockEntity)value(journey,"sourceStock");
                chunks.addAll((Set<Long>)value(journey,"chunks"));
                for(var viewer:(List<TestHunters>)value(journey,"viewers"))players.add(viewer.player);
                var activeRoads=(Map<ServerLevel,?>)(growth?value(value(journey,"fixture"),"roadActive"):value(journey,"activeRoads"));
                roads=(RoadConstructionSavedData)value(activeRoads.get(level),"data");
                if(growth)check(((RoadSurfacePalette)value(activeRoads.get(level),"palette")).policy().equals(RoadSurfacePalette.legacy().policy()),
                        "The observed original annex road view uses its declared legacy surface palette");
                // The existing controlled fixture's exact owners join native
                // DataStorage once, before work. Resume never constructs these.
                level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);
                level.getDataStorage().set(RoadConstructionSavedData.NAME,roads);
                call(journey,"start");armed=true;
                report.put("setup",growth?"Unchanged automatic651-item annex journey and actual128 additional retail sales; original paidSHOP/0 prerequisite only; no later fixture material, account or geometry assignments"
                        :"Unchanged six-template, 393-item, three-customer full-shop fixture; no later material or account assignments");
            } catch(Throwable failure){fail(failure);}
        }

        void tick() {
            if(!armed||stopping)return;
            try {
                check(server.tickRateManager().tickrate()==20F,"Native clock rate remains 20 TPS");
                if(stage.equals("checkpoint")) {
                    checkpointProgress(false,null);
                    check(!(boolean)value(journey,"closed"),"Original journey cleanup did not replace active owners");
                    if(growth&&number(journey,"started")>=0)check(level.getGameTime()-number(journey,"started")<BUILD_TICKS,
                            "The annex's early restart cut retains this component's original23999-tick total-work deadline");
                    project=selectedProject();
                    if(project==null||project.cursor()!=checkpointCursor()||cargo()!=checkpointCargo()||number(journey,"pickups")!=checkpointPickups()
                            ||growth&&number(journey,"observedCursor")!=checkpointCursor())return;
                    check(cargoItem().equals(checkpointItem())
                            &&project.escrow()==commitment()-checkpointCursor()&&!project.commissioned(),"The exact selected native prefix retains its unpaid original carried stack");
                    body=(Villager)value(journey,"body");buildStarted=number(journey,"started");buildCycle=number(journey,"buildCycle");
                    check(body!=null&&worker.id().equals(project.worker()),"Original worker owns this unfinished project");
                    savedStock=sourceMaterials();baselineMoney=money();workerGold=worker.gold();wages=company.totalWages();
                    check(savedStock.values().stream().mapToInt(Integer::intValue).sum()==remainingSource()&&workerGold==245&&wages==45,
                            "Placed and carried inputs leave the exact remaining finite source stock and one ordinary wage");
                    if(growth){checkGrowthIdentity();report.put("growth_admission",growthAdmission());}
                    stop();
                } else observeResume();
            } catch(Throwable failure){fail(failure);}
        }

        @SuppressWarnings("unchecked") void resume() throws Exception {
            witness=read(directory.resolve("checkpoint.nbt"));
            check(witness.contains("scenario",Tag.TAG_STRING)?scenario.equals(witness.getString("scenario")):!growth,
                    "The explicit restart scenario matches its stopped native witness");
            check(run.equals(witness.getString("run"))&&witness.getLong("seed")==level.getSeed()
                    &&bootTime==witness.getLong("saved_time"),"Normal Main reopened the exact saved world clock and seed");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null,"Saved native Society loaded without reconstruction or quarantine");
            check(services().equals(witness.getCompound("services")),"The full saved service envelope, project, cargo and accounts loaded exactly");
            state=carrier.hg$getServices().cityLife();project=selectedProject();
            if(growth){
                savedGrowthDensity=state.density();savedGrowthPersonCursor=number(state,"personCursor");
                report.put("saved_presence",Map.of("density",savedGrowthDensity,"person_cursor",savedGrowthPersonCursor));
            }
            check(project!=null&&project.cursor()==checkpointCursor()&&cargo()==checkpointCargo()&&project.escrow()==commitment()-checkpointCursor()
                    &&cargoItem().equals(checkpointItem())&&project.worker()!=null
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
            check(steps.size()==expectedSteps()&&worker!=null&&company!=null&&project.anchor().equals(source.id()),"Original local anchor and exact scenario blueprint are unchanged");
            for(long key:witness.getLongArray("chunks")) {
                chunks.add(key);check(level.getForcedChunks().contains(key),"Original saved fixture tickets survive; resume creates none");
                var chunk=level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));
                var proofs=witness.getCompound("road_chunk_proofs");String id=Long.toString(key);
                if(growth)check(chunk.hasData(RoadConstructionServer.CHUNK_PROOF)==proofs.contains(id),"The annex road's saved proof presence and absence both reload exactly");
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
            if(growth){
                checkGrowthIdentity();
                check(com.google.gson.JsonParser.parseString(new GsonBuilder().create().toJson(growthIdentity()))
                                .equals(com.google.gson.JsonParser.parseString(witness.getString("growth_identity_json"))),
                        "Native loaded annex manifest, reservation fingerprint, search cursor and originalSHOP/0 checkpoint match exactly");
                check(com.google.gson.JsonParser.parseString(new GsonBuilder().create().toJson(nativeCells()))
                                .equals(com.google.gson.JsonParser.parseString(new String(witness.getByteArray("native_cells_json"),java.nio.charset.StandardCharsets.UTF_8))),
                        "Every saved paid and unpaid annex cell loads exactly before any active view is attached");
                report.put("growth_admission",com.google.gson.JsonParser.parseString(witness.getString("growth_admission_json")));
                report.put("exact_saved_growth_loaded",true);report.put("exact_saved_native_cells_loaded",true);
            }
            report.put("checkpoint_nbt_sha256",sha(directory.resolve("checkpoint.nbt")));
            report.put("exact_saved_services_loaded",true);report.put("exact_saved_infrastructure_loaded",true);
            report.put("native_playerdata_loaded",true);report.put("same_logical_worker",worker.id());
            report.put("saved_time",bootTime);report.put("build_started",buildStarted);report.put("build_cycle",buildCycle);
            report.put("initial_cursor",checkpointCursor());report.put("initial_cargo",checkpointCargo());report.put("initial_escrow",commitment()-checkpointCursor());
            report.put("initial_money",baselineMoney);report.put("original_body_absent",true);
            // Admit the exact loaded component view only after every saved
            // owner, native chunk, prefix and player account has been checked.
            if(growth){
                check(active.get(level)==null&&RoadConstructionServer.planFor(level).isEmpty()&&RoadConstructionServer.checkpointFor(level).isEmpty(),
                        "Deferred growth activation requires absent views and never removes an existing native owner");
            }else active.put(level,infrastructure);
            armed=true;
        }

        void observeResume() throws Exception {
            resumeProgress(false,null);
            long now=level.getGameTime();
            check(now-bootTime<RESUME_TICKS&&now-buildStarted<BUILD_TICKS&&CityLifeService.cycle(server)==buildCycle,
                    "Recovery must consume the saved stack within 2400 new real ticks and the unchanged original 23999-tick build window");
            check(state==SocietyServices.state(server).cityLife()&&selectedProject()==project&&worker.id().equals(project.worker())
                    &&project.repairIndex()==-1&&!(boolean)value(project,"cargoReturn")&&!project.commissioned(),"Original unfinished owner and cargo purpose remain stable");
            check(state.business(target.id())==null&&state.property(target.id())==null&&!InfrastructureServer.isReady(level,target.id()),
                    "A partial paid prefix cannot register a shop or retail readiness");
            check(sourceMaterials().equals(savedStock)&&money()==baselineMoney&&worker.gold()==workerGold&&company.totalWages()==wages,
                    "Resume conserves material and monetary custody without another pickup or wage");
            assertMaterials();
            if(growth&&!growthViewsAttached&&!activateLoadedGrowthViews())return;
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
                        &&paid>=now-1&&paid<=now&&project.escrow()==commitment()-cursor,"Each actual resumed placement consumes one item and one saved escrow coin at native cadence");
                var step=steps.get(priorCursor);
                check(step.cells().stream().allMatch(cell->DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state())),"Every paid resumed cell exists in the actual native world");
                var placement=new LinkedHashMap<String,Object>(Map.of("tick",now,"paid_tick",paid,"cursor",cursor,"cargo",cargo,"escrow",project.escrow(),"money",money()));
                if(growth){placement.put("item",BuiltInRegistries.ITEM.getKey(step.item()).toString());placement.put("position",position(step.position()));}
                placements.add(placement);
                lastPlacement=paid;priorCursor=cursor;priorCargo=cargo;
            } else check(cargo==priorCargo,"No cargo disappears without an actual paid step");
            if(cursor==finalCursor()){check(cargo==0&&placements.size()==checkpointCargo()&&walked>1,"The entire selected saved stack is physically installed once");stop();}
        }

        void assertMaterials() throws Exception {
            var remaining=new TreeMap<>(savedStock);
            for(int i=0;i<project.cursor();i++)remaining.merge(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString(),1,Integer::sum);
            if(cargo()>0)remaining.merge(cargoItem(),cargo(),Integer::sum);
            @SuppressWarnings("unchecked") var original=(Map<String,Integer>)callStatic(journeyClass(),"materials");
            check(remaining.equals(original),"The scenario's original finite inputs equal actual supplier stock plus carried unpaid items plus paid blueprint units");
            check(project.escrow()==commitment()-project.cursor(),"Original capital and unpaid labor stay in their persisted project escrow");
            for(int i=0;i<project.cursor();i++)for(var cell:steps.get(i).cells())
                check(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),"Original paid prefix survives and remains physically present");
        }

        void stop() throws Exception {
            stopping=true;
            if(growth){checkGrowthIdentity();assertMaterials();stoppedGrowth=growthIdentity();stoppedCells=nativeCells();}
            roadProofs=new CompoundTag();
            for(long key:chunks){var chunk=level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));if(chunk.hasData(RoadConstructionServer.CHUNK_PROOF))roadProofs.putString(Long.toString(key),chunk.getData(RoadConstructionServer.CHUNK_PROOF));}
            if(growth&&stage.equals("resume"))check(roadProofs.equals(witness.getCompound("road_chunk_proofs")),"Resumed annex work cannot generate or change native road proof tags");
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
            check(state==SocietyServices.state(server).cityLife()&&selectedProject()==project,"Original owners survive through normal shutdown");
            int expected=stage.equals("checkpoint")?checkpointCursor():finalCursor();
            check(project.cursor()==expected&&cargo()==finalCursor()-expected&&project.escrow()==commitment()-expected
                    &&money()==baselineMoney&&sourceMaterials().equals(savedStock),"No trailing shutdown step changes the selected custody boundary");
            if(growth){checkGrowthIdentity();check(growthIdentity().equals(stoppedGrowth),"Normal shutdown cannot change the saved annex identity or search cursor");}
            var savedLevel=read(world.resolve("level.dat")).getCompound("Data");
            check(savedLevel.getLong("Time")==level.getGameTime(),"Native level.dat saved the actual stopping clock");
            var nativeServices=read(ownerFile(societyName())).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            check(nativeServices.equals(services()),"Actual native Society file owns the exact stopped service envelope");
            check(read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(infrastructure.save(new CompoundTag(),level.registryAccess()))
                    &&read(ownerFile(RoadConstructionSavedData.NAME)).getCompound("data").equals(roads.save(new CompoundTag(),level.registryAccess())),"Native DataStorage wrote the exact original infrastructure and road owners");
            if(stage.equals("checkpoint")) {
                if(growth)report.put("saved_presence",Map.of("density",state.density(),"person_cursor",number(state,"personCursor")));
                witness=new CompoundTag();witness.putString("run",run);witness.putString("scenario",scenario);witness.putLong("seed",level.getSeed());witness.putLong("saved_time",level.getGameTime());
                witness.put("services",nativeServices.copy());witness.put("infrastructure",infrastructure.save(new CompoundTag(),level.registryAccess()));
                witness.put("roads",roads.save(new CompoundTag(),level.registryAccess()));witness.putString("society_name",societyName());
                witness.putUUID("worker",worker.id());witness.putInt("worker_x",worker.position().x());witness.putInt("worker_y",worker.position().y());witness.putInt("worker_z",worker.position().z());
                witness.putLong("build_started",buildStarted);witness.putLong("build_cycle",buildCycle);witness.putLong("last_placement",number(project,"lastBuildTick"));
                witness.putLong("worker_gold",workerGold);witness.putLong("wages",wages);witness.putLong("money",baselineMoney);
                witness.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
                witness.put("road_chunk_proofs",roadProofs.copy());witness.put("source_barrel",stock.saveWithFullMetadata(level.registryAccess()));
                if(growth){
                    var gson=new GsonBuilder().create();witness.putString("growth_identity_json",gson.toJson(stoppedGrowth));
                    // All654 native cell rows exceed one NBT UTF string's
                    // 65535-byte bound; retain their exact UTF-8 bytes instead.
                    witness.putByteArray("native_cells_json",gson.toJson(stoppedCells).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    witness.putString("growth_admission_json",gson.toJson(report.get("growth_admission")));
                }
                var viewers=new ListTag();for(var player:players){var row=new CompoundTag();row.putUUID("id",player.getUUID());row.putString("name",player.getGameProfile().getName());row.putLong("gold",PlayerGuildFunds.balance(player));viewers.add(row);}witness.put("players",viewers);
                writeNbt(directory.resolve("checkpoint.nbt"),witness);
            }
            report.put("status",stage.equals("checkpoint")?"checkpoint_saved":"passed");report.put("native_stop_returned",true);
            report.put("saved_time",level.getGameTime());report.put("cursor",project.cursor());report.put("cargo",cargo());report.put("cargo_item",cargoItem());
            report.put("escrow",project.escrow());report.put("money",money());report.put("worker_gold",worker.gold());report.put("wages",company.totalWages());
            report.put("source_items",sourceMaterials().values().stream().mapToInt(Integer::intValue).sum());report.put("worker",worker.id());
            if(growth){
                report.put("growth",stoppedGrowth);report.put("native_cells",stoppedCells);report.put("source_materials",sourceMaterials());
                var proofs=new TreeMap<String,String>();for(String key:roadProofs.getAllKeys())proofs.put(key,roadProofs.getString(key));report.put("road_chunk_proofs",proofs);
                report.put("target",target.id());report.put("supplier",source.id());report.put("anchor",project.anchor());
                report.put("expected_steps",expectedSteps());report.put("expected_commitment",commitment());
            }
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

        Class<?> journeyClass(){return growth?NativeSocietyGrowthJourneyGameTests.class:NativeSocietyDevelopmentJourneyGameTests.class;}
        CityLifeState.DevelopmentProject selectedProject(){return state==null?null:growth?state.development("f/0/0/shop/1"):state.development();}
        int checkpointCursor(){return growth?1:2;}
        int checkpointCargo(){return growth?33:17;}
        int checkpointPickups(){return growth?1:2;}
        int finalCursor(){return checkpointCursor()+checkpointCargo();}
        int expectedSteps(){return growth?651:393;}
        int remainingSource(){return growth?617:374;}
        long commitment(){return growth?5_651:5_393;}
        String checkpointItem(){return growth?"minecraft:smooth_stone":"minecraft:white_concrete";}

        void checkGrowthIdentity() throws Exception {
            var plan=infrastructure.plan();var reservation=plan.growthReservation("f/0/0/shop/1").orElseThrow();
            var original=state.development("f/0/0/shop/0");
            check(target.id().equals("f/0/0/shop/1")&&target.equals(reservation.facility())&&project==selectedProject()
                    &&state.development()!=project&&state.developments().size()==2&&project.steps()==651&&project.observedSales()==256
                    &&project.supplier().equals(source.id())&&project.anchor().equals(source.id())
                    &&reservation.supplier().equals(source.id())&&reservation.anchor().equals(source.id())
                    &&Objects.equals(value(project,"reservationFingerprint"),reservation.fingerprint()),
                    "The explicit annex project, rather than legacySHOP/0, retains the same exact saved reservation authority");
            check(original!=null&&original.commissioned()&&original.steps()==393&&original.cursor()==393&&original.escrow()==0
                    &&number(original,"cargoCount")==0&&original.worker()==null&&original.observedSales()==128
                    &&state.property(original.facility())!=null&&state.business(original.facility())!=null&&infrastructure.ready(original.facility()),
                    "The separately declared paid originalSHOP/0 checkpoint remains commissioned and unchanged");
            check(plan.growthReservations().size()==1&&plan.generationPlan().facility(target.id()).isEmpty()
                    &&plan.fingerprint().equals(plan.generationPlan().fingerprint())&&plan.fingerprint().equals(state.infrastructureFingerprint())
                    &&reservation.roadFingerprint().equals(roads.snapshot().fingerprint())
                    &&plan.generationPlan().roadFingerprint().equals(roads.snapshot().graph())
                    &&plan.generationPlan().geometryFingerprint().equals(roads.snapshot().geometry()),
                    "Append-only geometry preserves the exact original generation and frozen native road owners");
            var saved=infrastructure.save(new CompoundTag(),level.registryAccess());
            check(saved.getList("growth_search",Tag.TAG_COMPOUND).stream().map(raw->(CompoundTag)raw).anyMatch(row->row.getInt("country")==0
                    &&row.getInt("city")==0&&row.getString("kind").equals("SHOP")
                    &&row.getInt("cursor")==infrastructure.growthSearchCursor(target.site(),FacilityKind.SHOP)),
                    "The actual bounded automatic search cursor is present in its original native owner");
        }

        Map<String,Object> growthIdentity() throws Exception {
            var plan=infrastructure.plan();var reservation=plan.growthReservation(target.id()).orElseThrow();var b=target.footprint();
            var row=new LinkedHashMap<String,Object>();row.put("target",target.id());row.put("supplier",source.id());row.put("anchor",reservation.anchor());
            row.put("reservation_fingerprint",reservation.fingerprint());row.put("project_reservation_fingerprint",value(project,"reservationFingerprint"));
            row.put("infrastructure_fingerprint",plan.fingerprint());row.put("generation_fingerprint",plan.generationPlan().fingerprint());
            row.put("growth_fingerprint",plan.growthFingerprint());row.put("road_fingerprint",roads.snapshot().fingerprint());row.put("road_palette",RoadSurfacePalette.legacy().policy());
            row.put("growth_reservations",plan.growthReservations().size());row.put("search_cursor",infrastructure.growthSearchCursor(target.site(),FacilityKind.SHOP));
            var searches=new ArrayList<Map<String,Object>>();for(var raw:infrastructure.save(new CompoundTag(),level.registryAccess()).getList("growth_search",Tag.TAG_COMPOUND)){
                var search=(CompoundTag)raw;searches.add(Map.of("country",search.getInt("country"),"city",search.getInt("city"),"kind",search.getString("kind"),"cursor",search.getInt("cursor")));
            }row.put("growth_search",searches);row.put("frontage",position(reservation.frontage()));row.put("entrance",position(target.entrance()));
            row.put("footprint",List.of(b.minX(),b.minZ(),b.maxX(),b.maxZ()));row.put("ground_y",target.groundY());row.put("facing",target.facing().name());row.put("template_policy",target.templateId());
            row.put("development_ids",state.developments().stream().map(CityLifeState.DevelopmentProject::facility).sorted().toList());
            var original=state.development("f/0/0/shop/0");row.put("original_shop",Map.of("facility",original.facility(),"steps",original.steps(),"cursor",original.cursor(),
                    "cargo",number(original,"cargoCount"),"escrow",original.escrow(),"commissioned",original.commissioned(),"observed_sales",original.observedSales(),
                    "property",state.property(original.facility())!=null,"business",state.business(original.facility())!=null));return row;
        }

        Map<String,Object> growthAdmission() throws Exception {
            var result=new LinkedHashMap<String,Object>();
            for(String key:List.of("prerequisite","demand","reservation","opening","purchases","events"))result.put(key,value(journey,key));
            result.put("wage_receipts",value(journey,"wageReceipts"));
            result.put("pickups",number(journey,"pickups"));result.put("observed_cursor",number(journey,"observedCursor"));return result;
        }

        /** Native block loading precedes entity-section activation. Keep this
         * component's views absent until all original forced sections are ready,
         * so the saved presence scan cannot consume its cursor during that gap.
         * Waiting stays inside observeResume's unchanged native deadlines. */
        @SuppressWarnings("unchecked") boolean activateLoadedGrowthViews() throws Exception {
            check(growth&&!growthViewsAttached&&InfrastructureServer.planFor(level).isEmpty()
                    &&RoadConstructionServer.planFor(level).isEmpty()&&RoadConstructionServer.checkpointFor(level).isEmpty(),
                    "Only absent growth component views may wait for native activation");
            check(state.density()==savedGrowthDensity&&number(state,"personCursor")==savedGrowthPersonCursor
                    &&project.cursor()==checkpointCursor()&&cargo()==checkpointCargo()
                    &&worker.position().equals(new CityLifeState.Position(witness.getInt("worker_x"),witness.getInt("worker_y"),witness.getInt("worker_z")))
                    &&level.getEntity(worker.id())==null,
                    "Native activation preserves original density, person cursor, worker position and unpaid custody without publishing a body");
            int y=worker.position().y();
            if(!NativeFixtureReadiness.ready(level,chunks,y))return false;
            var feet=new BlockPos(worker.position().x(),y,worker.position().z());
            long loaded=chunks.stream().filter(level::areEntitiesLoaded).count();
            long ticking=chunks.stream().filter(key->level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(key)*16+8,y,ChunkPos.getZ(key)*16+8))).count();
            boolean feetLoaded=level.areEntitiesLoaded(new ChunkPos(feet).toLong()),feetTicking=level.isPositionEntityTicking(feet);
            check(!chunks.isEmpty()&&chunks.contains(new ChunkPos(feet).toLong())&&chunks.stream().allMatch(level.getForcedChunks()::contains)
                    &&loaded==chunks.size()&&ticking==chunks.size()&&feetLoaded&&feetTicking,
                    "Every original saved forced section, including the original worker, is natively loaded and entity ticking before activation");
            checkGrowthIdentity();
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var active=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);
            check(active.putIfAbsent(level,infrastructure)==null,"The same loaded infrastructure owner attaches once without replacing another view");
            attachLoadedGrowthRoadView();
            var reservation=infrastructure.plan().growthReservation(target.id()).orElseThrow();
            check(InfrastructureGrowthPlanner.accessReady(level,reservation)&&InfrastructureGeneration.developmentClear(level,target,steps,project.cursor()),
                    "The exact loaded road and actual untouched annex cells satisfy their original production access guards");
            long now=level.getGameTime();
            report.put("native_growth_activation",Map.of("tick",now,"wait_ticks",now-bootTime,"chunk_count",chunks.size(),
                    "entities_loaded",loaded,"entity_ticking",ticking,"person_cursor",number(state,"personCursor"),"density",state.density(),
                    "saved_feet_entities_loaded",feetLoaded,"saved_feet_entity_ticking",feetTicking));
            report.put("native_growth_access_ready_after_reload",true);growthViewsAttached=true;return true;
        }

        /** Attach only a read-only index of the exact already-loaded native
         * checkpoint. This controlled flat-world component does not run the
         * full-world activation coordinator or recreate any saved owner. */
        @SuppressWarnings("unchecked") void attachLoadedGrowthRoadView() throws Exception {
            check(RoadConstructionServer.planFor(level).isEmpty()&&RoadConstructionServer.checkpointFor(level).isEmpty(),
                    "An existing ordinary native road owner may never be overwritten by this component view");
            RoadConstructionPlan.validate(roads.snapshot());
            var constructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);constructor.setAccessible(true);
            var plan=(RoadConstructionPlan)constructor.newInstance(roads.snapshot());
            for(long key:roads.save(new CompoundTag(),level.registryAccess()).getLongArray("completed"))check(plan.reservesChunk(ChunkPos.getX(key),ChunkPos.getZ(key)),
                    "Every existing road completion belongs to the unchanged loaded snapshot");
            var field=RoadConstructionServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);var active=(Map<ServerLevel,Object>)field.get(null);
            var type=Class.forName("com.huntersandgates.transport.roads.RoadConstructionServer$Active");
            var view=type.getDeclaredConstructor(RoadConstructionPlan.class,RoadConstructionSavedData.class,RoadConstructionServer.Diagnostics.class,RoadSurfacePalette.class);view.setAccessible(true);
            check(active.putIfAbsent(level,view.newInstance(plan,roads,new RoadConstructionServer.Diagnostics(false,0,0),RoadSurfacePalette.legacy()))==null,
                    "Only an absent immutable road view can attach to its already-loaded original SavedData owner");
            check(RoadConstructionServer.checkpointFor(level).orElseThrow()==roads&&RoadConstructionServer.planFor(level).orElseThrow().snapshot().equals(roads.snapshot()),
                    "Reattachment introduces no survey, generation, new road receipt or replacement saved data");
            report.put("loaded_immutable_road_view_reattached",true);
        }

        List<Map<String,Object>> nativeCells(){
            var result=new ArrayList<Map<String,Object>>();
            for(int i=0;i<steps.size();i++)for(var cell:steps.get(i).cells()){
                var p=cell.position();check(level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null,"Every annex evidence cell is already natively loaded");
                var actual=level.getBlockState(p);boolean paid=i<project.cursor();
                check(paid?DevelopmentBlueprint.matches(actual,cell.state()):actual.isAir(),"Only the exact paid prefix may exist in the annex");
                check(actual.hasBlockEntity()==(level.getBlockEntity(p)!=null),"Native annex cell evidence includes its real block entity ownership");
                var properties=new TreeMap<String,String>();for(var property:actual.getProperties())property(properties,actual,property);
                var row=new LinkedHashMap<String,Object>();row.put("step",i);row.put("item",BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString());
                row.put("position",position(p));row.put("paid",paid);row.put("block",BuiltInRegistries.BLOCK.getKey(actual.getBlock()).toString());row.put("properties",properties);
                row.put("expected_block",BuiltInRegistries.BLOCK.getKey(cell.state().getBlock()).toString());row.put("block_entity",actual.hasBlockEntity());result.add(row);
            }check(result.size()==654,"The entire exact annex footprint exposes654 native blueprint cells");return List.copyOf(result);
        }
        private static <T extends Comparable<T>> void property(Map<String,String> result,net.minecraft.world.level.block.state.BlockState state,
                net.minecraft.world.level.block.state.properties.Property<T> property){result.put(property.getName(),property.getName(state.getValue(property)));}
        private static List<Integer> position(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}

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
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("run",run);row.put("stage",stage);row.put("scenario",scenario);
            row.put("tick",now);row.put("event",forceCapture?"existing_failure":"ordinary_progress");
            if(failure!=null)row.put("failure",failure.toString());
            try{row.put("journey_diagnostics",call(journey,"diagnostics"));}
            catch(Exception|Error diagnosticFailure){row.put("journey_diagnostic_error",diagnosticFailure.toString());}
            var current=selectedProject();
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
            row.put("schema",1);row.put("run",run);row.put("stage",stage);row.put("scenario",scenario);row.put("tick",now);
            row.put("event",forceCapture?"existing_failure":"ordinary_progress");
            row.put("elapsed_resume",now-bootTime);row.put("elapsed_build",now-buildStarted);
            if(failure!=null)row.put("failure",failure.toString());
            var current=selectedProject();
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
            // Read the original presence owner and publication predicates only.
            // No view allocation, density/cursor change or chunk request belongs
            // to this diagnostic snapshot. Compact rows stay bounded at64 IDs.
            if(growth){
                var presence=new LinkedHashMap<String,Object>();
                var sections=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level).hg$entitySections();
                var materializedField=CityLifeService.class.getDeclaredField("MATERIALIZED");materializedField.setAccessible(true);
                var materialized=(Map<?,?>)materializedField.get(null);var owned=materialized.get(server);
                Set<?> originalIds=owned instanceof Set<?> values?values:Set.of();var identities=new ArrayList<UUID>();
                var iterator=originalIds.iterator();for(int i=0;i<64&&iterator.hasNext();i++){var id=iterator.next();if(id instanceof UUID uuid)identities.add(uuid);}
                identities.sort(Comparator.naturalOrder());
                presence.put("density",state==null?-1:state.density());presence.put("person_cursor",state==null?-1:number(state,"personCursor"));
                presence.put("materialized_count",originalIds.size());presence.put("materialized_rows_complete",originalIds.size()<=64);
                presence.put("materialized_columns",List.of("id","known","visible","visible_alive","visible_removed","visible_civilian_tag"));
                var nativeViews=new ArrayList<List<Object>>();
                for(int i=0;i<Math.min(64,identities.size());i++){
                    var id=identities.get(i);var visible=level.getEntity(id);
                    nativeViews.add(List.of(id.toString(),sections.isLoaded(id),visible!=null,visible!=null&&visible.isAlive(),
                            visible!=null&&visible.isRemoved(),visible!=null&&visible.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)));
                }
                presence.put("materialized",nativeViews);
                var lastTickField=CityLifeService.class.getDeclaredField("LAST_TICK");lastTickField.setAccessible(true);
                var lastTick=((Map<?,?>)lastTickField.get(null)).get(server);presence.put("last_city_service_tick",lastTick==null?-1:lastTick);
                var activePlan=InfrastructureServer.planFor(level).orElse(null);
                presence.put("infrastructure",Map.of("active",activePlan!=null,
                        "same_loaded_plan",infrastructure!=null&&activePlan==infrastructure.plan(),
                        "active_fingerprint",activePlan==null?"":activePlan.fingerprint(),
                        "city_fingerprint",state==null?"":state.infrastructureFingerprint(),
                        "binding_matches",activePlan!=null&&state!=null&&activePlan.fingerprint().equals(state.infrastructureFingerprint())));
                if(worker!=null){
                    presence.put("worker_known",sections.isLoaded(worker.id()));presence.put("worker_in_materialized",originalIds.contains(worker.id()));
                    var saved=worker.position();
                    if(saved!=null){
                        var feet=new BlockPos(saved.x(),saved.y(),saved.z());
                        boolean loaded=level.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4)!=null;
                        Object safe="not_checked_unloaded";
                        if(loaded){
                            var predicate=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);
                            predicate.setAccessible(true);safe=predicate.invoke(null,level,feet,null);
                        }
                        presence.put("saved_feet",Map.of("position",List.of(feet.getX(),feet.getY(),feet.getZ()),"chunk_loaded",loaded,
                                "entities_loaded",sections.areEntitiesLoaded(new ChunkPos(feet).toLong()),
                                "entity_ticking",level.isPositionEntityTicking(feet),"safe_spawn",safe,
                                "may_publish",CityLifeService.mayPublishView(level,worker.id(),feet),"support",resumeBlock(feet.below())));
                    }
                    var location=activePlan==null?null:activePlan.facility(worker.location()).orElse(null);
                    if(location!=null){
                        var entrance=location.entrance();var point=entity==null?Vec3.atCenterOf(entrance):entity.position();
                        var nearest=level.players().stream().filter(player->!player.isSpectator()).mapToDouble(player->player.distanceToSqr(point)).min();
                        presence.put("location_gate",Map.of("facility",location.id(),"entrance",List.of(entrance.getX(),entrance.getY(),entrance.getZ()),
                                "entrance_loaded",level.hasChunkAt(entrance),"visibility_point",vector(point),"level_players",level.players().size(),
                                "near_player",nearest.isPresent()&&nearest.getAsDouble()<=64*64,
                                "nearest_nonspectator_distance_squared",nearest.isPresent()?nearest.getAsDouble():"none"));
                    }
                }
                row.put("presence",presence);
            }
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
