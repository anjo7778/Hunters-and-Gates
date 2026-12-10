package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;

/** Ordinary dedicated stop/reopen of the declared physical operating component.
 * Resume loads original owners and frozen decisions; it never authors cells,
 * creates a source, assigns observations, or re-runs the setup fixture. */
public final class NativeSocietyMunicipalConduitRestartGameTests {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static Scenario active;
    private NativeSocietyMunicipalConduitRestartGameTests(){}
    public static void start(MinecraftServer server)throws Exception{
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated native process is required");
        active=new Scenario(server);DevelopmentRestartServer.observe(active::tick);
        if(!active.stage.equals("checkpoint")){active.resume();return;}
        var test=new TestFunction("municipal_conduit_restart","huntersgates:municipal_conduit_restart_checkpoint","huntersgates:empty",1200,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld())
                .newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo value){}
            public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("An intentional normal-stop checkpoint is not a completed GameTest"));}
            public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("Failed original worlds cannot be reused"));}
        });
        runner.start();
    }
    private static final class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;
        final String stage,run;final boolean partitioned;final int selectedCountry;final long bootTime;final Map<String,Object> report=new LinkedHashMap<>();
        NativeMunicipalConduitGameTests.PhysicalSnapshot fresh;
        InfrastructureSavedData infrastructure;RoadConstructionSavedData roads;CityLifeState state;
        CompoundTag witness;Set<Long> chunks=new TreeSet<>();String clinic;boolean armed,stopping;int ticks;
        Scenario(MinecraftServer server)throws Exception{
            this.server=server;level=server.overworld();bootTime=level.getGameTime();directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.developmentRestartStage","");run=System.getProperty("huntersgates.developmentRestartRun","");
            String candidate=System.getProperty("huntersgates.municipalConduitCountryRestart","false");
            check(candidate.equals("true")||candidate.equals("false"),"Exact explicit country candidate selector required");
            partitioned=Boolean.parseBoolean(candidate);selectedCountry=partitioned?1:0;
            report.put("country_partitioned",partitioned);report.put("selected_country",selectedCountry);
            check(Set.of("checkpoint","resume","verify").contains(stage)&&run.matches("[a-zA-Z0-9-]{1,100}"),"Explicit bounded native restart stage and run required");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only the isolated native-world can be inspected");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("pid",ProcessHandle.current().pid());
            report.put("started",Instant.now().toString());report.put("scope","Declared physical clinic/plant component; original native owners and blocks across ordinary dedicated process boundaries. Natural generation, crash atomicity and municipal workforce repair are separate.");
        }
        void prepare(GameTestHelper helper){
            try{
                check(!Files.exists(directory.resolve("conduit-checkpoint.nbt")),"A fresh component refuses prior evidence");
                var activationFactory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
                check(level.getDataStorage().get(activationFactory,ModernWorldSavedData.NAME)==null
                        &&!com.huntersandgates.integration.SaveCheckpointGuard.mayHaveCheckpoint(world.resolve("data"),ModernWorldSavedData.NAME)
                        &&!com.huntersandgates.integration.SaveCheckpointGuard.hasModernDependents(world.resolve("data")),"Fresh declared component has no original activation or dependent physical checkpoint to overwrite");
                var activation=ModernWorldSavedData.disabled();level.getDataStorage().set(ModernWorldSavedData.NAME,activation);
                activation.save(ownerFile(ModernWorldSavedData.NAME).toFile(),level.registryAccess());
                net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                check(read(ownerFile(ModernWorldSavedData.NAME)).getCompound("data").equals(activation.save(new CompoundTag(),level.registryAccess())),"The explicit controlled-component generation policy is genuinely saved before physical dependents");
                fresh=NativeMunicipalConduitGameTests.physicalOperation(helper,true,null,false,partitioned,selectedCountry);
                infrastructure=fresh.infrastructure();roads=fresh.roads();state=fresh.owner().state;chunks.addAll(fresh.chunks());clinic=fresh.clinic();
                witness=new CompoundTag();witness.putInt("schema",1);witness.putString("run",run);witness.putLong("world_seed",level.getSeed());
                witness.put("country_decisions",new CountrySavedData(fresh.countries()).save(new CompoundTag(),level.registryAccess()));
                witness.put("terrain_decisions",WorldCitySavedData.createSurvey(fresh.cities(),fresh.terrain()).save(new CompoundTag(),level.registryAccess()));
                witness.putByteArray("graph_decisions",new Gson().toJson(fresh.graph().snapshot()).getBytes(java.nio.charset.StandardCharsets.UTF_8));witness.putLong("planning_seed",fresh.graph().snapshot().seed());
                witness.put("activation",activation.save(new CompoundTag(),level.registryAccess()));
                witness.putBoolean("country_partitioned",partitioned);witness.putInt("selected_country",selectedCountry);
                witness.putString("clinic",clinic);witness.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
                if(partitioned)witness.putIntArray("country_required",requiredFragments());
                armed=true;stop();
            }catch(Throwable failure){fail(failure);}
        }
        @SuppressWarnings("unchecked") void resume()throws Exception{
            witness=read(directory.resolve("conduit-checkpoint.nbt"));
            check(witness.getBoolean("country_partitioned")==partitioned&&witness.getInt("selected_country")==selectedCountry,"Original country candidate cannot change across native process boundaries");
            check(witness.getInt("schema")==1&&run.equals(witness.getString("run"))&&level.getSeed()==witness.getLong("world_seed")
                    &&bootTime==witness.getLong(stage.equals("verify")?"resume_saved_time":"checkpoint_saved_time"),"Original native world clock, seed and run survive the process boundary");
            var activation=level.getDataStorage().get(new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null),ModernWorldSavedData.NAME);
            check(activation!=null&&activation.healthy()&&!activation.enabled()
                    &&activation.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("activation"))
                    &&read(ownerFile(ModernWorldSavedData.NAME)).getCompound("data").equals(witness.getCompound("activation")),"The exact explicit saved component policy loads before physical owner publication");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getServices()!=null&&carrier.hg$getQuarantinedServices()==null,"Original Society owner loads without quarantine or replacement");
            state=carrier.hg$getServices().cityLife();
            check(services().equals(witness.getCompound("services"))&&CityLifeCodec.encode(state).equals(new String(witness.getByteArray("citylife"),java.nio.charset.StandardCharsets.UTF_8)),"Complete original service envelope, continuity observations, cistern levels and accounts load exactly");
            infrastructure=level.getDataStorage().get(new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null),InfrastructureSavedData.NAME);
            roads=level.getDataStorage().get(new SavedData.Factory<RoadConstructionSavedData>(RoadConstructionSavedData::unreadableFile,RoadConstructionSavedData::load,null),RoadConstructionSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&roads!=null&&roads.healthy()
                    &&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure"))
                    &&roads.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("roads")),"Original native infrastructure and road owners reload without construction");
            var countries=CountrySavedData.load(witness.getCompound("country_decisions"),level.registryAccess());
            var savedTerrain=WorldCitySavedData.load(witness.getCompound("terrain_decisions"),level.registryAccess());
            check(countries.healthy()&&savedTerrain.healthy(),"Frozen declared planning decisions remain readable");
            var terrain=savedTerrain.restoreSurvey(witness.getLong("planning_seed"),countries.state().countries());
            var cities=CitySitePlan.of(terrain.seed(),terrain.countries());
            var graph=RoadNetworkPlan.restore(new Gson().fromJson(new String(witness.getByteArray("graph_decisions"),java.nio.charset.StandardCharsets.UTF_8),RoadNetworkPlan.Snapshot.class),terrain.countries(),cities,terrain);
            var roadPlan=roads.restore(graph,cities,terrain,roads.snapshot().access(),roads.snapshot().streets());
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var published=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);
            check(published.get(level)==null||published.get(level)==infrastructure,"No unrelated active infrastructure can be replaced");
            published.put(level,infrastructure);MunicipalDistributionServer.initialize(level,infrastructure.plan(),roadPlan,graph,cities);
            clinic=witness.getString("clinic");for(long key:witness.getLongArray("chunks"))chunks.add(key);
            int before=level.getChunkSource().getLoadedChunksCount();assertCapacity();
            if(partitioned)check(Arrays.equals(witness.getIntArray("country_required"),requiredFragments()),"Exact original source and consumer dependencies rederive unchanged across native processes");
            check(level.getChunkSource().getLoadedChunksCount()==before,"Retained continuity rebinds to the exact layout without forcing chunks");
            check(CityLifeCodec.encode(state).equals(new String(witness.getByteArray("citylife"),java.nio.charset.StandardCharsets.UTF_8)),"Reading retained original continuity neither rewrites facts nor settles money");
            report.put("exact_saved_owners_loaded",true);report.put("retained_read_forced_no_chunks",true);armed=true;
        }
        void tick(){
            if(!armed||stopping)return;
            try{
                check(server.tickRateManager().tickrate()==20F,"Original 20 TPS clock remains unchanged");
                check(++ticks<=200,"Original loaded continuity inspection has a finite native tick guard");
                for(long key:chunks)level.getChunk((int)(key>>32),(int)key);
                assertCapacity();
                check(CityLifeCodec.encode(state).equals(new String(witness.getByteArray("citylife"),java.nio.charset.StandardCharsets.UTF_8)),"Loading the original physical cells preserves exactly the saved observation owner and accounts");
                report.put("loaded_original_chunks_verified",true);stop();
            }catch(Throwable failure){fail(failure);}
        }
        void assertCapacity(){
            var power=MunicipalPowerService.reading(server,clinic);var water=MunicipalWaterService.reading(server,clinic);
            check(power.available()&&power.capacity()==62&&water.available()&&water.capacity()==72,"Original physical source and clinic retain exact finite capacity: "+power+" / "+water);
        }
        int[] requiredFragments(){
            var layout=MunicipalDistributionServer.layoutFor(level,clinic).orElseThrow();
            var source=infrastructure.plan().facility(layout.source(clinic).orElseThrow()).orElseThrow();
            var required=new TreeMap<Integer,Integer>();
            for(var channel:MunicipalConduitGeometry.Channel.values()){
                int bit=MunicipalConduitNetworkLayout.bit(channel);
                for(int local:layout.connection(clinic,channel))required.merge(selectedCountry*MunicipalConduitNetworkLayout.MAX_FRAGMENTS+local,bit,(a,b)->a|b);
                int modules=channel==MunicipalConduitGeometry.Channel.ELECTRICITY?MunicipalPowerFixtures.feeds(source):MunicipalWaterFixtures.cisterns(source);
                for(int module=0;module<modules;module++)for(int local:layout.sourceModule(source.id(),channel,module))
                    required.merge(selectedCountry*MunicipalConduitNetworkLayout.MAX_FRAGMENTS+local,bit,(a,b)->a|b);
            }
            check(!required.isEmpty()&&required.size()<=MunicipalConduitNetworkLayout.MAX_FRAGMENTS,"Bounded exact original operating dependencies required");
            return required.entrySet().stream().flatMapToInt(e->java.util.stream.IntStream.of(e.getKey(),e.getValue())).toArray();
        }
        void stop(){
            stopping=true;NativeStopEvidence.observe(server,()->{try{saved();}catch(Throwable failure){fail(failure);}});server.halt(false);
        }
        void saved()throws Exception{
            check(state==SocietyServices.state(server).cityLife(),"Native shutdown preserves the exact original Citylife owner");
            check(read(world.resolve("level.dat")).getCompound("Data").getLong("Time")==level.getGameTime(),"Actual level.dat owns the stopping clock");
            var services=services();String city=CityLifeCodec.encode(state);
            String societyName=societyName();
            check(read(ownerFile(societyName)).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY).equals(services)
                    &&read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(infrastructure.save(new CompoundTag(),level.registryAccess()))
                    &&read(ownerFile(RoadConstructionSavedData.NAME)).getCompound("data").equals(roads.save(new CompoundTag(),level.registryAccess())),"Actual native DataStorage files equal the complete stopped owners");
            if(stage.equals("checkpoint")){
                witness.put("services",services);witness.putByteArray("citylife",city.getBytes(java.nio.charset.StandardCharsets.UTF_8));witness.put("infrastructure",infrastructure.save(new CompoundTag(),level.registryAccess()));
                witness.put("roads",roads.save(new CompoundTag(),level.registryAccess()));witness.putString("society_file",societyName);witness.putLong("checkpoint_saved_time",level.getGameTime());
            }else{
                check(city.equals(new String(witness.getByteArray("citylife"),java.nio.charset.StandardCharsets.UTF_8))&&services.equals(witness.getCompound("services")),"Normal reopen and shutdown never replay a source, payment or continuity observation");
                if(stage.equals("resume"))witness.putLong("resume_saved_time",level.getGameTime());
            }
            NbtIo.writeCompressed(witness,directory.resolve("conduit-checkpoint.nbt"));
            var hashes=new TreeMap<String,String>();
            for(var path:List.of(world.resolve("level.dat"),ownerFile(societyName),ownerFile(InfrastructureSavedData.NAME),ownerFile(RoadConstructionSavedData.NAME),ownerFile(ModernWorldSavedData.NAME)))hashes.put(world.relativize(path).toString().replace('\\','/'),sha(path));
            for(long key:chunks){int x=(int)(key>>32),z=(int)key;var path=world.resolve("region").resolve("r."+(x>>5)+"."+(z>>5)+".mca");check(Files.isRegularFile(path),"Original physical region saved");hashes.put(world.relativize(path).toString().replace('\\','/'),sha(path));}
            report.put("status",stage.equals("checkpoint")?"checkpoint_saved":"passed");report.put("native_stop_returned",true);
            report.put("saved_time",level.getGameTime());report.put("world_seed",level.getSeed());report.put("gold",state.totalGold());report.put("clinic",clinic);
            if(partitioned){
                var json=com.google.gson.JsonParser.parseString(city).getAsJsonObject();
                check(json.get("schema").getAsInt()==5&&clinic.startsWith("f/1/"),"Original second-country native candidate owns its exact schema");
                var network=json.getAsJsonObject("conduitNetwork");
                var claim=network.getAsJsonArray("countries").asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).filter(c->c.get("country").getAsInt()==selectedCountry).findFirst().orElseThrow();
                check(network.getAsJsonArray("observations").asList().stream().map(com.google.gson.JsonElement::getAsJsonObject).anyMatch(o->o.get("fragment").getAsInt()>=65536&&o.get("fragment").getAsInt()<131072),"Actual original second-country observations survive ordinary shutdown");
                report.put("country_geometry",claim.get("fingerprint").getAsString());report.put("country_fragments",claim.get("fragments").getAsInt());
                report.put("required_fragments",witness.getIntArray("country_required").length/2);
            }
            report.put("power_capacity",62);report.put("water_capacity",72);report.put("owner_sha256",hashes);report.put("witness_sha256",sha(directory.resolve("conduit-checkpoint.nbt")));
            report.put("finished",Instant.now().toString());writeReport();
        }
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One original native Society file");return names.getFirst();}
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath().toAbsolutePath().normalize();}
        void writeReport()throws Exception{Files.writeString(directory.resolve("municipal-conduit-"+stage+".json"),JSON.toJson(report)+"\n");}
        void fail(Throwable failure){failure.printStackTrace();report.put("status","failed");report.put("failure",failure.toString());try{writeReport();}catch(Exception other){failure.addSuppressed(other);}Runtime.getRuntime().halt(74);}
    }
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(128L*1024*1024));}
    private static String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
