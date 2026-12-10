package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;

/** Three normal dedicated JVMs: partially burned native inputs, real exhaustion,
 * then the same exhausted save. Only the first process constructs a fixture.
 * The explicit water callback qualifies utility custody, not a rendered journey,
 * a generated city, crash atomicity or an ordinary player purchase. */
public final class NativeSocietyMunicipalRestartGameTests {
    private static final Gson JSON=new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
    private static final int STAGE_TICKS=2000;
    private static Scenario active;
    private NativeSocietyMunicipalRestartGameTests() {}

    public static void start(MinecraftServer server)throws Exception {
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated server owns the municipal component");
        active=new Scenario(server);MunicipalRestartServer.observe(active::tick);
        if(!active.stage.equals("burning")){active.resume();return;}
        var test=new TestFunction("municipal_restart","huntersgates:municipal_restart_checkpoint","huntersgates:empty",
                NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STAGE_TICKS+1,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld())
                .newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo value) {}
            @Override public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("An unfinished native checkpoint is not a completed GameTest"));}
            @Override public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("A rerun cannot replace this native world"));}
        });
        runner.start();
    }

    private static final class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;
        final String stage,run;final long bootTime;
        final Map<String,Object> report=new LinkedHashMap<>();
        final Set<Long> chunks=new TreeSet<>();
        final List<Map<String,Object>> events=new ArrayList<>();
        NativeSocietyMunicipalGenerationGameTests.OperatingFixture fixture;
        NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture plant;
        CityLifeState.Civilian worker;CityLifeState.Business company;
        Villager body;Vec3 previousPosition;double walked,largestStep;
        final List<ServerPlayer> players=new ArrayList<>();final List<EmbeddedChannel> channels=new ArrayList<>();
        CityLifeState state;InfrastructureSavedData infrastructure;InfrastructurePlan plan;ModernWorldSavedData activation;
        InfrastructurePlan.Facility source,hospital;
        CompoundTag witness,baselineFunds,baselinePolicy,baselineOperator;
        CompoundTag stoppedWitness;
        Map<String,Object> stoppedResources,stoppedFunds,stoppedPolicy,stoppedOperator;
        Path societyFile,infrastructureFile,activationFile;
        final Set<Path> requiredOwnerFiles=new TreeSet<>(),optionalOwnerFiles=new TreeSet<>();
        long fuelStarted=-1,lastTick=-1,exhaustedAt=-1;int settlements,denied;
        boolean armed,stopping,finished,firstCargoDelivered;

        Scenario(MinecraftServer server)throws Exception {
            this.server=server;level=server.overworld();bootTime=level.getGameTime();
            directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.municipalRestartStage","");run=System.getProperty("huntersgates.municipalRestartRun","");UUID.fromString(run);
            check(List.of("burning","exhausted","reopen").contains(stage),"An exact municipal host stage is required");
            check(Files.readString(directory.resolve("municipal-restart-run.marker")).trim().equals(run),"Same isolated host run marker");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only the disposable native component world is in scope");
            check(server.tickRateManager().tickrate()==20F,"The ordinary 20-TPS native clock is unchanged");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("pid",ProcessHandle.current().pid());
            report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());report.put("started",Instant.now().toString());
            report.put("world",world.toString());report.put("native_seed",level.getSeed());report.put("boot_time",bootTime);report.put("tick_rate",20);
            report.put("scope","Authored v5 utility component; finite native furnace and water custody across normal stop/reopen; no generated city, crash or rendered journey claim");
            report.put("events",events);check(!Files.exists(directory.resolve(stage+"-result.json")),"A process cannot replace a prior result");
        }

        void prepare(GameTestHelper helper) {
            try {
                check(!Files.exists(directory.resolve("burning.nbt"))&&!Files.exists(directory.resolve("exhausted.nbt")),"Fresh setup refuses prior custody evidence");
                // Fresh declared component input: this no-city/no-transport
                // world has generation explicitly off. Persist the existing
                // activation owner's off policy before any physical checkpoint.
                // Never synthesize or repair this record on a reopened world.
                var activationFactory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
                check(level.getDataStorage().get(activationFactory,ModernWorldSavedData.NAME)==null
                                &&!ModernWorldServer.enabled(level),"Fresh authored setup refuses an existing activation owner");
                activation=ModernWorldSavedData.disabled();level.getDataStorage().set(ModernWorldSavedData.NAME,activation);
                report.put("declared_modern_generation",false);
                plant=new NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture(helper);fixture=plant.utilities;
                state=plant.state;plan=plant.plan;source=plant.source;hospital=plan.facility("f/0/1/hospital/0").orElseThrow();
                infrastructure=fixture.original.active.get(level);check(infrastructure!=null,"Original native infrastructure owns the fixture");
                level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);chunks.addAll(plant.chunks);
                for(var f:plan.allWaterFacilities()){
                    for(var cell:MunicipalWaterFixtures.cells(f))fixture.author(f,cell.position());
                    for(var pos:MunicipalWaterFixtures.operatingPositions(f))fixture.author(f,pos);
                }
                // Declared initial component conditions, never reapplied after load.
                for(var person:state.civilians())if(person!=plant.worker)
                    NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(person,"routine",CityLifeState.Routine.SHELTERED);
                // Select the declared employee before the ordinary civilian
                // cursor can staff these new facilities during chunk readiness.
                plant.employ();worker=plant.worker;company=state.business(plant.employer.id());
                NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                SocietyServices.state(server).advancePolicyRevision();SocietyServices.changed(server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                level.setWeatherParameters(10_000,0,false,false);
                NativeFixtureReadiness.run(helper,"municipal_restart_native_equipment",
                        ()->NativeFixtureReadiness.ready(level,chunks,81)&&fixture.original.data.isWorldAgeInitialized()
                                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server),STAGE_TICKS,
                        ()->{try{if(!armed)begin(helper);}catch(Throwable failure){fail(failure);}},()->{},this::diagnostic);
            }catch(Throwable failure){fail(failure);}
        }

        void begin(GameTestHelper helper)throws Exception {
            check(stage.equals("burning")&&fuelStarted<0,"Only first-process setup may supply inputs");
            for(int bank=0;bank<3;bank++){
                var furnace=furnace(bank);check(furnace.isEmpty(),"Authored plant has no free furnace stock");
                furnace.setItem(0,new ItemStack(Items.COBBLESTONE,9));furnace.setItem(1,new ItemStack(Items.COAL));furnace.setChanged();
            }
            check(filter().isEmpty()&&total("clean")==0&&total("sewage")==0&&total("rain")==0,"Authored waterworks has no free resources");
            level.setBlock(MunicipalWaterFixtures.cistern(source,0),MunicipalWaterFixtures.contents(2),3);
            level.setBlock(MunicipalWaterFixtures.wastewater(source,0),MunicipalWaterFixtures.contents(1),3);
            level.setBlock(MunicipalWaterFixtures.collector(source,0),MunicipalWaterFixtures.contents(1),3);
            filter().setItem(0,new ItemStack(Items.CHARCOAL,2));filter().setChanged();
            plant.onDutyAt(MunicipalRepairSupply.locker(source),true);plant.watch(helper);
            worker=plant.worker;body=plant.body;company=state.business(plant.employer.id());
            NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
            // Fresh login establishes its normal listener before this one initial
            // authored viewpoint is selected. No later process assigns position.
            plant.observer.player.setPos(Vec3.atBottomCenterOf(plant.stance(MunicipalRepairSupply.locker(source))));
            players.add(plant.observer.player);previousPosition=body.position();
            // The ordinary daily business restock transfers existing company
            // cash to the treasury. Complete this declared fresh-only setup
            // before using treasury deltas to count actual plant work fees;
            // no native furnace, public barrel or filter input is supplied here.
            for(var business:state.businesses())state.restock(business.facility(),CityLifeService.cycle(server));
            baselineFunds=funds();baselinePolicy=policy();baselineOperator=operatorAccounts();fuelStarted=level.getGameTime();
            check(baselineOperator.getLong("last_paid_cycle")<CityLifeService.cycle(server),"The first actual operator delivery is still unpaid");
            report.put("declared_initial_resources",resources());report.put("initial_resources",resources());
            report.put("setup_process_only",true);report.put("initial_funds",fundSummary());report.put("initial_policy",policySummary());report.put("initial_operator",operatorSummary());
            event("finite_inputs");armed=true;
        }

        void tick() {
            if(!armed||stopping||finished)return;
            try {
                long now=level.getGameTime();
                check(lastTick<0||now==lastTick+1,"Native observer sees each unchanged ordinary tick exactly once");lastTick=now;
                check(server.tickRateManager().tickrate()==20F&&!level.isRaining(),"Native clock and declared initial clear-weather bound remain unchanged");
                check(state==SocietyServices.state(server).cityLife()&&policy().equals(baselinePolicy),"Original saved owner and policy remain authoritative");
                assertAccounts();observeWorker();
                check(now-(stage.equals("burning")?fuelStarted:bootTime)<STAGE_TICKS,"Finite utility continuation exceeded its original native tick budget");
                if(!NativeFixtureReadiness.ready(level,chunks,81))return;
                var generation=MunicipalGeneration.reading(level,source);
                if(stage.equals("burning")){
                    if(generation.activeMask()==7&&settlements==0){check(settle(),"One original admitted clean-water settlement succeeds");event("first_water_settlement");}
                    var job=job();
                    if(job==null||job.phase()!=MunicipalPlantCustody.Phase.CARRY)return;
                    check(now-fuelStarted>=200&&now-fuelStarted<800&&job.work()==MunicipalPlantCustody.Work.OUTPUT
                            &&job.item().equals("minecraft:stone")&&job.count()>0&&deliveredBatches()==0,
                            "Checkpoint retains the first real unpaid native output pickup");
                    check(generation.activeMask()==7&&settlements==1,"Checkpoint retains the actual partially burning banks");
                    for(int bank=0;bank<3;bank++){
                        var f=furnace(bank);var tag=f.saveWithoutMetadata(level.registryAccess());
                        check(f.getItem(0).is(Items.COBBLESTONE)&&f.getItem(0).getCount()>=6&&f.getItem(0).getCount()<=8&&f.getItem(1).isEmpty()
                                &&(f.getItem(2).isEmpty()||f.getItem(2).is(Items.STONE))&&tag.getInt("BurnTime")>0&&tag.getInt("BurnTime")<1600
                                &&tag.getInt("CookTime")>=0,"Checkpoint owns native partially used fuel, recipe input, progress and real output");
                    }
                    check(total("clean")==3&&total("sewage")==1&&total("rain")==0&&filterCount()==0,"Ordinary water cadence consumed exactly its two charcoal and transferred two finite levels");
                    assertMaterials(false);event("partial_burn_checkpoint");stop();
                }else if(stage.equals("exhausted")){
                    if(!firstCargoDelivered&&deliveredBatches()>0){
                        check(stockStone()>=witness.getInt("saved_cargo")&&walked>=4,"The original saved output reached native stock by actual walking");
                        firstCargoDelivered=true;report.put("first_cargo_delivered",true);report.put("first_delivery_tick",now);event("original_saved_cargo_delivered");
                    }
                    if(settlements<4&&generation.activeMask()==7&&MunicipalWaterService.reading(server,hospital.id()).available()){
                        check(settle(),"Loaded native clean water is consumed once");event("resumed_water_settlement");
                    }
                    if(settlements==4){check(!settle(),"An exhausted native clean tank denies the callback");denied++;}
                    if(generation.activeMask()!=0)return;
                    if(exhaustedAt<0){exhaustedAt=now;event("native_fuel_exhausted");}
                    if(now-exhaustedAt<20||now-bootTime<220)return;
                    assertExhausted();check(firstCargoDelivered,"Saved output was delivered once before the finite fuel ended");event("exhausted_checkpoint");stop();
                }else{
                    assertExhausted();check(!settle(),"Exhausted reopen cannot execute another settlement callback");denied++;
                    if(now-bootTime<220)return;
                    event("exhausted_reopen_stable");stop();
                }
            }catch(Throwable failure){fail(failure);}
        }

        boolean settle()throws Exception {
            var method=MunicipalWaterService.class.getDeclaredMethod("settle",MinecraftServer.class,String.class,BooleanSupplier.class);method.setAccessible(true);
            int before=settlements;
            boolean result=(Boolean)method.invoke(null,server,hospital.id(),(BooleanSupplier)()->{settlements++;return true;});
            check(settlements==before+(result?1:0),"A denied service cannot invoke its callback");return result;
        }

        void assertExhausted(){
            check(settlements==4&&total("clean")==0&&total("sewage")==4&&total("rain")==0&&filterCount()==0,"Exhausted native vessel custody is exact");
            check(MunicipalGeneration.reading(level,source).activeMask()==0&&!MunicipalPowerService.reading(server,hospital.id()).available()
                    &&!MunicipalWaterService.reading(server,hospital.id()).available(),"A saved active observation cannot power or water an exhausted source");
            for(int bank=0;bank<3;bank++){
                var f=furnace(bank);var tag=f.saveWithoutMetadata(level.registryAccess());
                check(f.getItem(0).is(Items.COBBLESTONE)&&f.getItem(0).getCount()==1&&f.getItem(1).isEmpty()
                        &&(f.getItem(2).isEmpty()||f.getItem(2).is(Items.STONE))&&f.getItem(2).getCount()<=8&&tag.getInt("BurnTime")==0&&tag.getInt("CookTime")==0,
                        "Each finite native furnace consumed one coal, smelted eight items and kept its final unprocessed input");
            }
            assertMaterials(true);
        }

        @SuppressWarnings("unchecked") void resume()throws Exception {
            String prior=stage.equals("exhausted")?"burning":"exhausted";witness=read(directory.resolve(prior+".nbt"));
            check(run.equals(witness.getString("run"))&&witness.getLong("seed")==level.getSeed()&&bootTime==witness.getLong("saved_time"),"Normal Main loaded the exact saved native clock and seed");
            var activationFactory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
            activation=level.getDataStorage().get(activationFactory,ModernWorldSavedData.NAME);
            check(activationSnapshot().equals(witness.getCompound("modern_activation")),"Original explicit generation-off checkpoint loaded unchanged");
            report.put("exact_saved_modern_activation_loaded",true);
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null&&services().equals(witness.getCompound("services")),"Complete native service envelope loaded without reconstruction or quarantine");
            state=carrier.hg$getServices().cityLife();worker=state.civilian(witness.getUUID("worker"));
            check(worker!=null,"The original saved civilian owns the same utility operation");company=state.business(worker.workplace());
            check(company!=null,"The original saved employer remains present");
            var factory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
            infrastructure=level.getDataStorage().get(factory,InfrastructureSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure")),"Exact native saved infrastructure loaded without resurvey");
            plan=infrastructure.plan();source=plan.facility(witness.getString("source")).orElseThrow();hospital=plan.facility(witness.getString("hospital")).orElseThrow();
            check(source.municipalOperatingUtilities()&&hospital.municipalOperatingUtilities(),"The original versioned municipal endpoints remain enrolled");
            for(long key:witness.getLongArray("chunks")){
                chunks.add(key);check(level.getForcedChunks().contains(key),"Resume may use only the originally saved forced chunk tickets");
                level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));
            }
            check(cells().equals(witness.getCompound("cells")),"Native block states, furnace inventories/burn progress and filter storage reload exactly");
            check(JsonParser.parseString(JSON.toJson(resources())).equals(JsonParser.parseString(witness.getString("resources_json"))),"Actual loaded resource observations match the stopped witness exactly");
            baselineFunds=witness.getCompound("baseline_funds");baselinePolicy=witness.getCompound("baseline_policy");baselineOperator=witness.getCompound("baseline_operator");
            check(funds().equals(witness.getCompound("funds"))&&policy().equals(baselinePolicy),"Exact saved finite funds and policies loaded");
            assertAccounts();
            fuelStarted=witness.getLong("fuel_started");settlements=witness.getInt("settlements");
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var active=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);
            check(active.get(level)==null||active.get(level)==infrastructure,"No foreign infrastructure view is replaced");
            report.put("previous_witness_sha256",sha(directory.resolve(prior+".nbt")));
            report.put("exact_saved_services_loaded",true);report.put("exact_saved_infrastructure_loaded",true);
            report.put("exact_saved_native_cells_loaded",true);report.put("original_forced_tickets_loaded",true);
            report.put("initial_resources",resources());report.put("initial_funds",fundSummary());report.put("initial_policy",policySummary());
            report.put("initial_services_sha256",shaText(services().toString()));report.put("initial_infrastructure_sha256",shaText(witness.getCompound("infrastructure").toString()));
            report.put("initial_settlements",settlements);report.put("setup_process_only",false);report.put("initial_operator",operatorSummary());
            check(level.getEntity(worker.id())==null,"Civilian views are transient; resume cannot inject or require the old body");
            report.put("original_body_absent",true);
            for(var raw:witness.getList("players",Tag.TAG_COMPOUND))loadPlayer((CompoundTag)raw);
            report.put("native_playerdata_loaded",true);
            // This attaches the exact loaded native owner after every save check;
            // it does not construct a fixture or assign any gameplay resource.
            active.put(level,infrastructure);event("exact_native_load");armed=true;
        }

        void stop()throws Exception {
            stopping=true;SocietyServices.changed(server);infrastructure.setDirty();
            // Native stop closes every chunk provider before its RETURN hook.
            // Capture immutable observations while their original owners are
            // still live. The callback below then verifies the actual stopped
            // disk files without asking a closed world to load another chunk.
            stoppedResources=resources();stoppedFunds=fundSummary();stoppedPolicy=policySummary();stoppedOperator=operatorSummary();
            societyFile=ownerFile(societyName());infrastructureFile=ownerFile(InfrastructureSavedData.NAME);activationFile=ownerFile(ModernWorldSavedData.NAME);
            var saved=new CompoundTag();saved.putString("run",run);saved.putLong("seed",level.getSeed());saved.putLong("saved_time",level.getGameTime());
            saved.putString("source",source.id());saved.putString("hospital",hospital.id());saved.put("services",services().copy());
            saved.put("infrastructure",infrastructure.save(new CompoundTag(),level.registryAccess()).copy());saved.put("modern_activation",activationSnapshot().copy());
            saved.put("cells",cells());saved.putString("resources_json",JSON.toJson(stoppedResources));saved.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
            saved.put("baseline_funds",baselineFunds.copy());saved.put("baseline_policy",baselinePolicy.copy());saved.put("baseline_operator",baselineOperator.copy());saved.put("funds",funds());
            saved.putUUID("worker",worker.id());saved.putInt("saved_cargo",cargoStone());saved.putLong("fuel_started",fuelStarted);saved.putInt("settlements",settlements);
            var observers=new ListTag();for(var player:players){var row=new CompoundTag();row.putUUID("id",player.getUUID());row.putString("name",player.getGameProfile().getName());
                row.putLong("gold",PlayerGuildFunds.balance(player));row.putDouble("x",player.getX());row.putDouble("y",player.getY());row.putDouble("z",player.getZ());observers.add(row);}
            saved.put("players",observers);stoppedWitness=saved;
            // This immutable diagnostic is deliberately separate from the
            // completed witness. It proves only what was observed before the
            // stop request, even if native shutdown or a later equality fails.
            var request=new CompoundTag();request.putInt("schema",1);request.putString("run",run);request.putString("stage",stage);
            request.putString("status","incomplete_stop_request");request.putBoolean("native_stop_returned",false);
            request.put("snapshot",saved.copy());request.put("native_bodies",nativeBodiesAtStop());
            Path requestPath=directory.resolve(stage+"-request.nbt");check(!Files.exists(requestPath),"A stop-request diagnostic is immutable");
            NbtIo.writeCompressed(request,requestPath);force(requestPath);
            report.put("stop_request_artifact",requestPath.getFileName().toString());report.put("stop_request_sha256",sha(requestPath));
            requiredOwnerFiles.add(world.resolve("level.dat"));requiredOwnerFiles.add(societyFile);requiredOwnerFiles.add(infrastructureFile);requiredOwnerFiles.add(activationFile);requiredOwnerFiles.add(world.resolve("data/chunks.dat"));
            for(var player:players)requiredOwnerFiles.add(world.resolve("playerdata").resolve(player.getUUID()+".dat"));
            for(long key:chunks){var chunk=new ChunkPos(key);var region="r."+chunk.getRegionX()+"."+chunk.getRegionZ()+".mca";
                requiredOwnerFiles.add(world.resolve("region").resolve(region));optionalOwnerFiles.add(world.resolve("entities").resolve(region));
                optionalOwnerFiles.add(world.resolve("region").resolve("c."+chunk.x+"."+chunk.z+".mcc"));}
            report.put("capture_phase","stop_request_before_native_shutdown");report.put("stop_requested_time",saved.getLong("saved_time"));
            report.put("resources",stoppedResources);report.put("funds",stoppedFunds);report.put("policy",stoppedPolicy);report.put("operator",stoppedOperator);
            report.put("fuel_started",fuelStarted);report.put("source_facility",source.id());report.put("plan",plan.fingerprint());report.put("worker",worker.id());
            report.put("walked",walked);report.put("largest_step",largestStep);report.put("settlements",settlements);report.put("denied_settlements",denied);
            report.put("power_observation",state.municipalPowerObservation(source.id()));report.put("water_observation",state.municipalWaterObservation(source.id()));
            for(var player:players)playerStorage(server).save(player);
            NativeStopEvidence.observe(server,()->{try{finishSaved();}catch(Throwable failure){fail(failure);}});server.halt(false);
        }

        void finishSaved()throws Exception {
            check(stoppedWitness!=null,"Only an observed live stop request can produce a stopped witness");
            var saved=stoppedWitness.copy();
            Path requestPath=directory.resolve(stage+"-request.nbt");
            check(sha(requestPath).equals(report.get("stop_request_sha256")),"The original incomplete stop request remains byte-for-byte immutable");
            var request=read(requestPath);
            check(request.contains("schema",Tag.TAG_INT)&&request.getInt("schema")==1&&request.getString("run").equals(run)&&request.getString("stage").equals(stage)
                    &&request.getString("status").equals("incomplete_stop_request")&&request.contains("native_stop_returned",Tag.TAG_BYTE)
                    &&request.getByte("native_stop_returned")==0&&request.contains("snapshot",Tag.TAG_COMPOUND)
                    &&request.getCompound("snapshot").equals(stoppedWitness),"The original request is only an unchanged pre-stop observation");
            report.put("native_departure_projection_verified",false);
            // Derive the expected copy solely from the immutable live observation,
            // before reading either actual stopped SavedData owner.
            var projectedServices=nativeDepartureServices(request);
            check(read(world.resolve("level.dat")).getCompound("Data").getLong("Time")==saved.getLong("saved_time"),"Native level.dat saved the stop-request clock without another native tick");
            var nativeServices=read(societyFile).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            var nativeInfrastructure=read(infrastructureFile).getCompound("data");var nativeActivation=read(activationFile).getCompound("data");
            boolean servicesMatch=nativeServices.equals(projectedServices);
            boolean infrastructureMatch=nativeInfrastructure.equals(saved.getCompound("infrastructure"));boolean activationMatch=nativeActivation.equals(saved.getCompound("modern_activation"));
            report.put("saved_services_match_stop_request",nativeServices.equals(saved.getCompound("services")));
            report.put("saved_services_match_native_departure_projection",servicesMatch);report.put("saved_infrastructure_match_stop_request",infrastructureMatch);
            if(!servicesMatch||!infrastructureMatch||!activationMatch){
                var actual=new CompoundTag();actual.putInt("schema",1);actual.putString("run",run);actual.putString("stage",stage);
                actual.putString("status","failed_owner_comparison");actual.putBoolean("native_stop_return_observed",true);
                actual.put("services",nativeServices.copy());actual.put("infrastructure",nativeInfrastructure.copy());actual.put("modern_activation",nativeActivation.copy());
                actual.put("expected_native_departure_services",projectedServices.copy());
                Path actualPath=directory.resolve(stage+"-saved-owner-diagnostic.nbt");check(!Files.exists(actualPath),"A saved-owner diagnostic is immutable");
                NbtIo.writeCompressed(actual,actualPath);force(actualPath);
                report.put("saved_owner_diagnostic_artifact",actualPath.getFileName().toString());report.put("saved_owner_diagnostic_sha256",sha(actualPath));
                var differences=new ArrayList<Map<String,Object>>();
                tagDifferences(projectedServices,nativeServices,"/services",0,differences);
                tagDifferences(saved.getCompound("infrastructure"),nativeInfrastructure,"/infrastructure",0,differences);tagDifferences(saved.getCompound("modern_activation"),nativeActivation,"/modern_activation",0,differences);
                report.put("saved_owner_differences",differences);report.put("saved_owner_difference_limit_reached",differences.size()>=64);
            }
            check(servicesMatch,"Native DataStorage persisted exactly the independently observed native departure projection and every other services byte");
            check(infrastructureMatch,"Native DataStorage persisted the exact stop-request infrastructure");check(activationMatch,"Native DataStorage persisted the original explicit generation-off owner");
            report.put("native_departure_projection_verified",true);saved.put("services",projectedServices);
            verifyStoppedCells(saved.getCompound("cells"));
            for(var raw:saved.getList("players",Tag.TAG_COMPOUND)){var row=(CompoundTag)raw;
                row.put("native_data",read(world.resolve("playerdata").resolve(row.getUUID("id")+".dat")));}
            Path path=directory.resolve(stage+".nbt");check(!Files.exists(path),"A stopped witness is immutable");NbtIo.writeCompressed(saved,path);force(path);
            report.put("status",stage.equals("reopen")?"passed":stage+"_saved");report.put("native_stop_returned",true);report.put("saved_time",saved.getLong("saved_time"));
            report.put("native_cells_verified_from_disk",true);report.put("no_native_ticks_after_stop_request",true);
            report.put("services_sha256",shaText(nativeServices.toString()));report.put("infrastructure_sha256",shaText(nativeInfrastructure.toString()));
            report.put("witness_sha256",sha(path));report.put("owner_sha256",ownerHashes());report.put("finished",Instant.now().toString());writeReport();finished=true;
        }

        ListTag nativeBodiesAtStop(){
            var rows=new ListTag();
            for(var person:state.civilians()){
                var entity=level.getEntity(person.id());if(!(entity instanceof Villager nativeBody))continue;
                var row=new CompoundTag();row.putUUID("logical_id",person.id());row.putUUID("native_id",nativeBody.getUUID());
                row.putBoolean("operator",person.id().equals(worker.id()));row.putLong("observed_tick",level.getGameTime());
                row.putBoolean("civilian_tag",nativeBody.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG));
                row.putBoolean("alive",nativeBody.isAlive());row.putBoolean("removed",nativeBody.isRemoved());
                row.putInt("block_x",nativeBody.getBlockX());row.putInt("block_y",nativeBody.getBlockY());row.putInt("block_z",nativeBody.getBlockZ());
                row.putDouble("x",nativeBody.getX());row.putDouble("y",nativeBody.getY());row.putDouble("z",nativeBody.getZ());
                row.putFloat("health",nativeBody.getHealth());rows.add(row);
            }
            return rows;
        }

        /** Original CityLifeService.leaving copies the final native block position
         * and ceil-clamped health. Project only those four observed integer scalars
         * in an expected copy; retain every other JSON byte and NBT field. This
         * never synchronizes a live civilian or writes a native SavedData owner. */
        CompoundTag nativeDepartureServices(CompoundTag request)throws Exception {
            var snapshot=request.getCompound("snapshot");
            check(request.contains("native_bodies",Tag.TAG_LIST)&&request.getList("native_bodies",Tag.TAG_COMPOUND).size()==1,
                    "This authored component has exactly one observed original native operator");
            var body=request.getList("native_bodies",Tag.TAG_COMPOUND).getCompound(0);
            check(snapshot.hasUUID("worker")&&body.hasUUID("logical_id")&&body.hasUUID("native_id")
                    &&body.getUUID("logical_id").equals(snapshot.getUUID("worker"))&&body.getUUID("native_id").equals(snapshot.getUUID("worker")),
                    "Observed logical and native UUIDs both identify the original operator");
            for(String key:List.of("operator","civilian_tag","alive","removed"))
                check(body.contains(key,Tag.TAG_BYTE)&&body.getByte(key)==(key.equals("removed")?0:1),"Only the tagged alive nonremoved operator can be projected");
            check(snapshot.contains("saved_time",Tag.TAG_LONG)&&body.contains("observed_tick",Tag.TAG_LONG)
                    &&body.getLong("observed_tick")==snapshot.getLong("saved_time"),"The native body observation is from the exact stop-request tick");
            for(String axis:List.of("x","y","z")){
                check(body.contains("block_"+axis,Tag.TAG_INT)&&body.contains(axis,Tag.TAG_DOUBLE)&&Double.isFinite(body.getDouble(axis))
                        &&Math.floor(body.getDouble(axis))==body.getInt("block_"+axis),"Typed native block coordinates equal the finite observed exact position");
                int coordinate=body.getInt("block_"+axis);check(coordinate>=(axis.equals("y")?-64:-2_000_000)
                        &&coordinate<=(axis.equals("y")?4095:2_000_000),"Native departure position stays within the original civilian codec bounds");
            }
            check(body.contains("health",Tag.TAG_FLOAT)&&Float.isFinite(body.getFloat("health"))&&body.getFloat("health")>0,
                    "The observed alive native operator has typed finite positive health");
            int health=Math.clamp((int)Math.ceil(body.getFloat("health")),0,20);
            var services=snapshot.getCompound("services").copy();
            check(services.contains("citylife",Tag.TAG_BYTE_ARRAY),"Original services own the exact saved citylife bytes");
            byte[] original=services.getByteArray("citylife");check(original.length>0&&original.length<=CityLifeCodec.MAX_BYTES,"Original citylife bytes are bounded");
            String text=new String(original,StandardCharsets.UTF_8);var parsed=JsonParser.parseString(text);
            check(parsed.isJsonObject()&&Arrays.equals(original,JSON.toJson(parsed).getBytes(StandardCharsets.UTF_8)),
                    "The unchanged original citylife JSON has an exact canonical byte representation");
            var root=parsed.getAsJsonObject();check(root.has("civilians")&&root.get("civilians").isJsonArray(),"Original civilian records remain an array");
            var civilians=root.getAsJsonArray("civilians");var identities=new HashSet<UUID>();int operatorIndex=-1;
            int rowOffset=jsonMemberOffset(root,"civilians")+1,operatorOffset=-1;
            for(int index=0;index<civilians.size();index++){
                var value=civilians.get(index);check(value.isJsonObject(),"Every original civilian record is an object");var row=value.getAsJsonObject();
                check(row.has("id")&&row.get("id").isJsonPrimitive()&&row.getAsJsonPrimitive("id").isString(),"Every original civilian has its string identity");
                String id=row.get("id").getAsString();var uuid=UUID.fromString(id);
                check(id.equals(uuid.toString())&&identities.add(uuid),"Original civilian identities are canonical and unique");
                if(uuid.equals(body.getUUID("logical_id"))){operatorIndex=index;operatorOffset=rowOffset;}
                rowOffset+=JSON.toJson(row).length()+1;
            }
            check(operatorIndex>=0,"The independently observed native operator exists exactly once in the saved civilians");
            var operator=civilians.get(operatorIndex).getAsJsonObject();check(operator.has("position")&&operator.get("position").isJsonObject(),"The original operator has an existing saved position");
            var position=operator.getAsJsonObject("position");check(position.keySet().equals(Set.of("x","y","z")),"Only the three existing civilian position scalars are present");
            int beforeX=jsonInteger(position,"x",-2_000_000,2_000_000),beforeY=jsonInteger(position,"y",-64,4095),beforeZ=jsonInteger(position,"z",-2_000_000,2_000_000);
            int beforeHealth=jsonInteger(operator,"health",0,20),positionOffset=operatorOffset+jsonMemberOffset(operator,"position");
            var changes=new ArrayList<>(List.of(
                    new JsonScalar(positionOffset+jsonMemberOffset(position,"x"),Integer.toString(beforeX),Integer.toString(body.getInt("block_x"))),
                    new JsonScalar(positionOffset+jsonMemberOffset(position,"y"),Integer.toString(beforeY),Integer.toString(body.getInt("block_y"))),
                    new JsonScalar(positionOffset+jsonMemberOffset(position,"z"),Integer.toString(beforeZ),Integer.toString(body.getInt("block_z"))),
                    new JsonScalar(operatorOffset+jsonMemberOffset(operator,"health"),Integer.toString(beforeHealth),Integer.toString(health))));
            changes.sort(Comparator.comparingInt(JsonScalar::offset).reversed());var projected=new StringBuilder(text);int previous=text.length();
            for(var change:changes){
                check(change.offset()>=0&&change.offset()+change.before().length()<=previous
                        &&text.startsWith(change.before(),change.offset()),"Each projected scalar occupies its exact disjoint original JSON token");
                projected.replace(change.offset(),change.offset()+change.before().length(),change.after());previous=change.offset();
            }
            byte[] expected=projected.toString().getBytes(StandardCharsets.UTF_8);check(expected.length<=CityLifeCodec.MAX_BYTES,"Expected departure bytes retain the original codec bound");
            services.putByteArray("citylife",expected);
            report.put("native_departure_projection",List.of(Map.of("logical_id",body.getUUID("logical_id").toString(),"native_id",body.getUUID("native_id").toString(),
                    "civilian_index",operatorIndex,"observed_tick",body.getLong("observed_tick"),"position_before",Map.of("x",beforeX,"y",beforeY,"z",beforeZ),
                    "position_expected",Map.of("x",body.getInt("block_x"),"y",body.getInt("block_y"),"z",body.getInt("block_z")),"health_before",beforeHealth,"health_expected",health)));
            return services;
        }
        private record JsonScalar(int offset,String before,String after) {}
        int jsonMemberOffset(JsonObject object,String name){
            int offset=1;for(var entry:object.entrySet()){
                int prefix=JSON.toJson(entry.getKey()).length()+1;if(entry.getKey().equals(name))return offset+prefix;
                offset+=prefix+JSON.toJson(entry.getValue()).length()+1;
            }throw new AssertionError("A projected scalar must already exist in the original JSON object");
        }
        int jsonInteger(JsonObject object,String name,int minimum,int maximum){
            var value=object.get(name);check(value!=null&&value.isJsonPrimitive()&&value.getAsJsonPrimitive().isNumber(),"A projected source field is an existing JSON number");
            int number=value.getAsBigDecimal().intValueExact();check(number>=minimum&&number<=maximum&&JSON.toJson(value).equals(Integer.toString(number)),
                    "A projected source field is an exact bounded integer token");return number;
        }

        /** Diagnostics never participate in admission: exact native equality
         * above remains authoritative, including byte order in JSON domains. */
        void tagDifferences(Tag expected,Tag actual,String path,int depth,List<Map<String,Object>> rows)throws Exception{
            if(Objects.equals(expected,actual)||rows.size()>=64)return;
            if(depth<32&&expected instanceof CompoundTag left&&actual instanceof CompoundTag right){
                var keys=new TreeSet<String>(left.getAllKeys());keys.addAll(right.getAllKeys());
                for(String key:keys){tagDifferences(left.get(key),right.get(key),path+"/"+pointer(key),depth+1,rows);if(rows.size()>=64)return;}
                return;
            }
            if(depth<32&&expected instanceof ListTag left&&actual instanceof ListTag right){
                for(int i=0;i<Math.max(left.size(),right.size())&&rows.size()<64;i++)
                    tagDifferences(i<left.size()?left.get(i):null,i<right.size()?right.get(i):null,path+"/"+i,depth+1,rows);
                return;
            }
            if(expected instanceof ByteArrayTag left&&actual instanceof ByteArrayTag right){
                byte[] before=left.getAsByteArray(),after=right.getAsByteArray();
                rows.add(Map.of("path",path,"kind","byte_array","expected_bytes",before.length,"actual_bytes",after.length,
                        "expected_sha256",shaBytes(before),"actual_sha256",shaBytes(after)));
                if(depth<32&&before.length<=8*1024*1024&&after.length<=8*1024*1024){
                    try{jsonDifferences(JsonParser.parseString(new String(before,StandardCharsets.UTF_8)),
                            JsonParser.parseString(new String(after,StandardCharsets.UTF_8)),path+"/decoded_json",depth+1,rows);}
                    catch(RuntimeException notJson){/* Exact original bytes remain in the two immutable NBT diagnostics. */}
                }
                return;
            }
            rows.add(Map.of("path",path,"kind","nbt","expected",brief(expected),"actual",brief(actual)));
        }
        void jsonDifferences(JsonElement expected,JsonElement actual,String path,int depth,List<Map<String,Object>> rows){
            if(Objects.equals(expected,actual)||rows.size()>=64)return;
            if(depth<32&&expected!=null&&actual!=null&&expected.isJsonObject()&&actual.isJsonObject()){
                var left=expected.getAsJsonObject();var right=actual.getAsJsonObject();var keys=new TreeSet<String>(left.keySet());keys.addAll(right.keySet());
                for(String key:keys){jsonDifferences(left.get(key),right.get(key),path+"/"+pointer(key),depth+1,rows);if(rows.size()>=64)return;}
                return;
            }
            if(depth<32&&expected!=null&&actual!=null&&expected.isJsonArray()&&actual.isJsonArray()){
                var left=expected.getAsJsonArray();var right=actual.getAsJsonArray();
                for(int i=0;i<Math.max(left.size(),right.size())&&rows.size()<64;i++)
                    jsonDifferences(i<left.size()?left.get(i):null,i<right.size()?right.get(i):null,path+"/"+i,depth+1,rows);
                return;
            }
            rows.add(Map.of("path",path,"kind","json","expected",brief(expected),"actual",brief(actual)));
        }
        String pointer(String value){return value.replace("~","~0").replace("/","~1");}
        String brief(Object value){String text=value==null?"<missing>":value.toString();return text.length()<=512?text:text.substring(0,512)+" [truncated]";}

        /** Read native region bytes after successful shutdown. No RegionFile or
         * chunk owner is opened for writing, and no closed level is queried. */
        CompoundTag stoppedChunk(ChunkPos chunk)throws Exception {
            Path region=world.resolve("region").resolve("r."+chunk.getRegionX()+"."+chunk.getRegionZ()+".mca");
            try(var input=new RandomAccessFile(region.toFile(),"r")){
                input.seek(4L*((chunk.x&31)+(chunk.z&31)*32));int location=input.readInt();
                int sector=location>>>8,sectors=location&255;
                check(sector>=2&&sectors>0&&(long)(sector+sectors)*4096<=input.length(),"Original stopped region has a bounded actual chunk sector");
                input.seek((long)sector*4096);int length=input.readInt(),compression=input.readUnsignedByte();
                check(length>0&&length<=sectors*4096-4,"Original stopped chunk length fits its native sectors");
                byte[] payload;
                if((compression&128)!=0){
                    check(length==1,"External native chunk has only its original region pointer");
                    Path external=world.resolve("region").resolve("c."+chunk.x+"."+chunk.z+".mcc");
                    check(Files.size(external)<=16L*1024*1024,"Bounded original external native chunk");payload=Files.readAllBytes(external);
                }else{payload=new byte[length-1];input.readFully(payload);}
                var version=RegionFileVersion.fromId(compression&127);check(version!=null,"Original stopped chunk uses a known native codec");
                try(var decoded=new DataInputStream(version.wrap(new ByteArrayInputStream(payload)))){
                    var tag=NbtIo.read(decoded,NbtAccounter.create(128L*1024*1024));
                    check(tag.getInt("xPos")==chunk.x&&tag.getInt("zPos")==chunk.z,"Native region retains the original chunk identity");return tag;
                }
            }
        }
        void verifyStoppedCells(CompoundTag expected)throws Exception {
            var chunksRead=new HashMap<Long,CompoundTag>();var sections=new HashMap<String,PalettedContainer<BlockState>>();
            var codec=PalettedContainer.codecRW(Block.BLOCK_STATE_REGISTRY,BlockState.CODEC,PalettedContainer.Strategy.SECTION_STATES,Blocks.AIR.defaultBlockState());
            for(String key:expected.getAllKeys()){
                var pos=BlockPos.of(Long.parseLong(key));var chunk=new ChunkPos(pos);var tag=chunksRead.get(chunk.toLong());
                if(tag==null){tag=stoppedChunk(chunk);chunksRead.put(chunk.toLong(),tag);}
                int sectionY=Math.floorDiv(pos.getY(),16);String sectionKey=chunk.toLong()+":"+sectionY;var states=sections.get(sectionKey);
                if(states==null){
                    CompoundTag section=null;for(var raw:tag.getList("sections",Tag.TAG_COMPOUND)){
                        var candidate=(CompoundTag)raw;if(candidate.getByte("Y")==sectionY){section=candidate;break;}}
                    check(section!=null&&section.contains("block_states",Tag.TAG_COMPOUND),"Original native section owns every witnessed utility cell");
                    states=codec.parse(NbtOps.INSTANCE,section.getCompound("block_states")).getOrThrow();sections.put(sectionKey,states);
                }
                var actual=states.get(pos.getX()&15,pos.getY()&15,pos.getZ()&15);var cell=expected.getCompound(key);
                check(BlockState.CODEC.encodeStart(NbtOps.INSTANCE,actual).getOrThrow().equals(cell.get("block")),"Stopped native region preserves the exact utility block state at "+pos);
                CompoundTag entity=null;for(var raw:tag.getList("block_entities",Tag.TAG_COMPOUND)){
                    var candidate=(CompoundTag)raw;if(candidate.getInt("x")==pos.getX()&&candidate.getInt("y")==pos.getY()&&candidate.getInt("z")==pos.getZ()){
                        check(entity==null,"One original native block entity owns a witnessed cell");entity=candidate.copy();}}
                if(cell.contains("entity",Tag.TAG_COMPOUND)){
                    check(entity!=null&&!entity.getBoolean("keepPacked"),"The stopped chunk owns the fully saved original block entity");
                    entity.remove("keepPacked");check(entity.equals(cell.getCompound("entity")),"Stopped native region preserves exact furnace, stock and filter NBT at "+pos);
                }else check(entity==null,"No unexpected block entity replaces an original native utility cell");
            }
        }

        MunicipalPlantCustody.Job job(){return NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture.jobs(state).stream().filter(j->j.facility().equals(source.id())).findFirst().orElse(null);}
        int cargoStone(){var job=job();if(job==null)return 0;
            check(job.work()==MunicipalPlantCustody.Work.OUTPUT&&job.item().equals("minecraft:stone")
                    &&job.facility().equals(job.supplier())&&(job.phase()==MunicipalPlantCustody.Phase.CARRY||job.phase()==MunicipalPlantCustody.Phase.PICKUP),
                    "No undeclared plant input, return or uncertain custody is admitted");return job.count();}
        int stockStone(){var pos=MunicipalRepairSupply.locker(source);var entity=level.getBlockEntity(pos);
            check(entity instanceof BarrelBlockEntity,"The original public output stock remains present");var stock=(BarrelBlockEntity)entity;int count=0;
            for(int i=0;i<stock.getContainerSize();i++){var item=stock.getItem(i);check(item.isEmpty()||item.is(Items.STONE),"No undeclared material enters original output stock");count+=item.getCount();}return count;}
        void assertMaterials(boolean exhausted){
            int raw=0,output=0;for(int bank=0;bank<3;bank++){raw+=furnace(bank).getItem(0).getCount();output+=furnace(bank).getItem(2).getCount();}
            check(raw+output+stockStone()+cargoStone()==27,"Original raw input, native output, public stock and saved cargo retain exactly twenty-seven material units");
            if(exhausted)check(raw==3&&output+stockStone()+cargoStone()==24,"Only the three actual consumed coal can produce the final twenty-four stone");
        }
        long deliveredBatches(){return baselineFunds==null?0:baselineFunds.getLong("public")-state.publicBalance(0);}
        CompoundTag operatorAccounts()throws Exception {
            var tag=new CompoundTag();tag.putLong("worker_gold",worker.gold());tag.putLong("employer_cash",company.cash());
            tag.putLong("wages",company.totalWages());tag.putLong("last_paid_cycle",number(worker,"lastPaidCycle"));tag.putLong("work_cycle",CityLifeService.cycle(server));return tag;
        }
        Map<String,Object> operatorSummary()throws Exception {
            var result=new LinkedHashMap<String,Object>();result.put("worker",worker.id().toString());result.put("employer",worker.workplace());
            var tag=operatorAccounts();for(String key:tag.getAllKeys())result.put(key,tag.getLong(key));result.put("delivered_batches",deliveredBatches());
            var job=job();Object pending=null;
            if(job!=null)pending=Map.of("facility",job.facility(),"supplier",job.supplier(),"worker",job.worker().toString(),"work",job.work().name(),
                    "bank",job.bank(),"item",job.item(),"phase",job.phase().name(),"count",job.count());
            result.put("job",pending);return result;
        }
        void assertAccounts()throws Exception {
            var actual=funds();for(String key:baselineFunds.getAllKeys())if(!key.equals("public"))
                check(actual.getLong(key)==baselineFunds.getLong(key),"Native plant work conserves actual total funds and original external-flow accounts");
            long deliveries=deliveredBatches(),wage=deliveries>0?45:0;
            check(deliveries>=0&&deliveries<=24&&CityLifeService.cycle(server)==baselineOperator.getLong("work_cycle")
                    &&worker.gold()==baselineOperator.getLong("worker_gold")+wage&&company.totalWages()==baselineOperator.getLong("wages")+wage
                    &&company.cash()==baselineOperator.getLong("employer_cash")+deliveries-wage
                    &&number(worker,"lastPaidCycle")== (deliveries>0?CityLifeService.cycle(server):baselineOperator.getLong("last_paid_cycle")),
                    "Each actual output deposit pays its original one-gold work fee and the existing same-cycle wage at most once");
            check(deliveries==0?stockStone()==0:stockStone()>=deliveries&&stockStone()<=deliveries*8,"Every paid output batch has real finite stock custody");
        }
        void observeWorker(){
            var entity=level.getEntity(worker.id());if(entity==null)return;
            check(entity instanceof Villager,"Original civilian retains its native view type");var actual=(Villager)entity;
            check(actual.isAlive()&&!actual.isRemoved()&&!actual.isNoAi()&&!actual.isNoGravity()&&!actual.isPassenger(),"Saved operator uses ordinary native movement");
            if(body==null){body=actual;previousPosition=body.position();report.put("normal_view_materialized_tick",level.getGameTime());}
            check(body==actual,"One original logical worker owns its unique native view");
            double distance=body.position().distanceTo(previousPosition);walked+=distance;largestStep=Math.max(largestStep,distance);previousPosition=body.position();
            check(distance<=1.5,"No synthetic operator arrival or implausible movement is accepted");
        }
        void loadPlayer(CompoundTag saved)throws Exception {
            Path file=world.resolve("playerdata").resolve(saved.getUUID("id")+".dat");
            check(read(file).equals(saved.getCompound("native_data")),"Original observer playerdata bytes retain their stopped native owner");
            var profile=new GameProfile(saved.getUUID("id"),saved.getString("name"));var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            var player=new ServerPlayer(server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            channels.add(new EmbeddedChannel(connection));NetworkRegistry.configureMockConnection(connection);
            player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
            // The normal login lifecycle reads the original player file and
            // registers all server/level presence owners. No wallet, position,
            // equipment, health, mode or capability is assigned on reopen.
            server.getPlayerList().placeNewPlayer(connection,player,cookie);
            check(server.getPlayerList().getPlayer(player.getUUID())==player&&PlayerGuildFunds.balance(player)==saved.getLong("gold")
                    &&player.getX()==saved.getDouble("x")&&player.getY()==saved.getDouble("y")&&player.getZ()==saved.getDouble("z"),
                    "Normal login loaded the same UUID, saved viewpoint and original wallet");
            players.add(player);
        }

        FurnaceBlockEntity furnace(int bank){var entity=level.getBlockEntity(MunicipalPlantFixtures.furnace(source,bank));check(entity instanceof FurnaceBlockEntity,"Original native furnace remains present");return (FurnaceBlockEntity)entity;}
        BarrelBlockEntity filter(){var entity=level.getBlockEntity(MunicipalWaterFixtures.filterStorage(source));check(entity instanceof BarrelBlockEntity,"Original filter barrel remains present");return (BarrelBlockEntity)entity;}
        List<Integer> levels(String kind){var values=new ArrayList<Integer>();for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
            var pos=switch(kind){case "clean"->MunicipalWaterFixtures.cistern(source,i);case "sewage"->MunicipalWaterFixtures.wastewater(source,i);case "rain"->MunicipalWaterFixtures.collector(source,i);default->throw new IllegalArgumentException(kind);};
            var block=level.getBlockState(pos);check(MunicipalWaterFixtures.tank(block),"Original native vessel remains present");values.add(MunicipalWaterFixtures.waterLevel(block));}return values;}
        int total(String kind){return levels(kind).stream().mapToInt(Integer::intValue).sum();}
        int filterCount(){int count=0;var barrel=filter();for(int i=0;i<barrel.getContainerSize();i++){var stack=barrel.getItem(i);check(stack.isEmpty()||stack.is(Items.CHARCOAL),"No undeclared filter stock");count+=stack.getCount();}return count;}
        Map<String,Object> stack(ItemStack stack){return Map.of("item",stack.isEmpty()?"":BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),"count",stack.getCount());}
        Map<String,Object> resources(){
            var rows=new ArrayList<Map<String,Object>>();for(int bank=0;bank<3;bank++){
                var furnace=furnace(bank);var tag=furnace.saveWithoutMetadata(level.registryAccess());var row=new LinkedHashMap<String,Object>();
                row.put("input",stack(furnace.getItem(0)));row.put("fuel",stack(furnace.getItem(1)));row.put("output",stack(furnace.getItem(2)));
                row.put("burn",tag.getInt("BurnTime"));row.put("cook",tag.getInt("CookTime"));row.put("cook_total",tag.getInt("CookTimeTotal"));rows.add(row);
            }
            return Map.of("furnaces",rows,"clean",levels("clean"),"sewage",levels("sewage"),"rain",levels("rain"),"charcoal",filterCount(),"stock_stone",stockStone(),"cargo_stone",cargoStone());
        }
        CompoundTag cells(){
            var positions=new TreeSet<BlockPos>(Comparator.comparingLong(BlockPos::asLong));
            for(var facility:plan.facilities()){
                MunicipalPowerFixtures.cells(facility).forEach(c->positions.add(c.position()));MunicipalPlantFixtures.residentialLamps(facility).forEach(positions::add);
                MunicipalWaterFixtures.cells(facility).forEach(c->positions.add(c.position()));positions.addAll(MunicipalWaterFixtures.operatingPositions(facility));
            }
            positions.add(MunicipalRepairSupply.locker(source));positions.add(MunicipalRepairSupply.locker(plan.facility(worker.workplace()).orElseThrow()));
            var result=new CompoundTag();for(var pos:positions){var cell=new CompoundTag();cell.put("block",BlockState.CODEC.encodeStart(NbtOps.INSTANCE,level.getBlockState(pos)).getOrThrow());
                var entity=level.getBlockEntity(pos);if(entity!=null)cell.put("entity",entity.saveWithFullMetadata(level.registryAccess()));result.put(Long.toString(pos.asLong()),cell);}return result;
        }
        CompoundTag funds(){var tag=new CompoundTag();tag.putLong("money",state.totalGold());tag.putLong("public",state.publicBalance(0));tag.putLong("initial_capital",state.initialCapital());tag.putLong("external_inflow",state.externalInflow());tag.putLong("external_outflow",state.externalOutflow());return tag;}
        Map<String,Object> fundSummary(){var result=new TreeMap<String,Object>();var tag=funds();for(String key:tag.getAllKeys())result.put(key,tag.getLong(key));return result;}
        CompoundTag policy(){var tag=new CompoundTag();var services=SocietyServices.state(server);tag.putLong("revision",services.policyRevision());tag.putInt("density",state.density());tag.putBoolean("autonomous_summits",services.autonomousSummits());tag.putBoolean("autonomous_tactics",services.autonomousTactics());return tag;}
        Map<String,Object> policySummary(){var tag=policy();return Map.of("revision",tag.getLong("revision"),"density",tag.getInt("density"),"autonomous_summits",tag.getBoolean("autonomous_summits"),"autonomous_tactics",tag.getBoolean("autonomous_tactics"));}
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One native Society SavedData file");return names.getFirst();}
        CompoundTag activationSnapshot(){
            check(activation!=null&&activation.healthy()&&!activation.enabled()&&!ModernWorldServer.enabled(level)
                            &&!ModernWorldServer.usesCanonicalFeatures(level)&&!ModernWorldServer.usesCanonicalFeatureLight(level),
                    "Authored utilities retain their explicit generation-off policy; no generated activation is claimed");
            return activation.save(new CompoundTag(),level.registryAccess());
        }
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();}
        Map<String,String> ownerHashes()throws Exception {
            var paths=new TreeSet<Path>(requiredOwnerFiles);for(var path:optionalOwnerFiles)if(Files.isRegularFile(path))paths.add(path);
            var result=new TreeMap<String,String>();for(var path:paths){check(path.toAbsolutePath().normalize().startsWith(world),"Original saved owner stays inside this world");result.put(world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\','/'),sha(path));}return result;
        }
        void event(String name){events.add(Map.of("name",name,"tick",level.getGameTime(),"settlements",settlements));}
        String diagnostic(){return "stage="+stage+"/tick="+(stopping&&stoppedWitness!=null?stoppedWitness.getLong("saved_time"):level.getGameTime())+"/fuel_started="+fuelStarted+"/settlements="+settlements;}
        void writeReport()throws Exception {var path=directory.resolve(stage+"-result.json");Files.writeString(path,new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report)+"\n");force(path);}
        void fail(Throwable failure){if(finished)return;boolean afterStopRequest=stopping;stopping=true;failure.printStackTrace();try{
            report.put("status","failed");report.put("failure",failure.toString());report.put("diagnostic",diagnostic());
            if(afterStopRequest){
                if(stoppedFunds!=null)report.put("failure_funds",stoppedFunds);
                if(stoppedOperator!=null)report.put("failure_operator",stoppedOperator);
                if(stoppedResources!=null)report.put("failure_resources",stoppedResources);
            }else{
                if(state!=null)report.put("failure_funds",fundSummary());
                if(worker!=null&&company!=null)report.put("failure_operator",operatorSummary());
                if(source!=null)report.put("failure_resources",resources());
            }writeReport();
        }catch(Throwable evidenceFailure){failure.addSuppressed(evidenceFailure);evidenceFailure.printStackTrace();}Runtime.getRuntime().halt(74);}
    }
    private static long number(Object value,String name)throws Exception{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);return ((Number)field.get(value)).longValue();}
    private static PlayerDataStorage playerStorage(MinecraftServer server)throws Exception{var field=PlayerList.class.getDeclaredField("playerIo");field.setAccessible(true);return (PlayerDataStorage)field.get(server.getPlayerList());}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(128L*1024*1024));}
    private static void force(Path path)throws Exception{try(var channel=FileChannel.open(path,StandardOpenOption.WRITE)){channel.force(true);}}
    private static String sha(Path path)throws Exception{var digest=MessageDigest.getInstance("SHA-256");try(var input=Files.newInputStream(path)){byte[] buffer=new byte[1024*1024];for(int n;(n=input.read(buffer))!=-1;)digest.update(buffer,0,n);}return HexFormat.of().formatHex(digest.digest());}
    private static String shaText(String text)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
    private static String shaBytes(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
