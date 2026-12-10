package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.MunicipalNaturalDepositProvenance;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.test.HuntersGatesTestMod;
import com.huntersandgates.test.NativeStopEvidence;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real FEATURES/chunk/primary component only. No worker, goods, wage,
 * commissioning or extraction acceptance is inferred from this observer. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class NativeNaturalCensusProbe {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.cityNaturalCensusProof");
    private static final boolean REOPEN=Boolean.getBoolean("huntersgates.cityConstructionReopen");
    private static final String SOURCE=System.getProperty("huntersgates.cityProviderNativeSource","");
    private static final String PHASE=REOPEN?"reopen":"fresh",SESSION=UUID.randomUUID().toString();
    private static final Path DIRECTORY=FMLPaths.GAMEDIR.get();
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final List<ChunkPos> CHUNKS=new ArrayList<>();
    private static final Set<ChunkPos> PINNED=new LinkedHashSet<>();
    private static final List<Map<String,Object>> OBSERVATIONS=new ArrayList<>();
    private static ServerLevel level;private static long began;private static int cursor;private static boolean finished;
    private static InfrastructurePlan.Facility donor;
    private static JsonObject previous;private static String previousHash,manifestHash;
    private static Object mutation=Map.of();
    private NativeNaturalCensusProbe(){}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    private static String hash(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void begin(LevelEvent.Load event){
        if(ENABLED&&event.getLevel() instanceof ServerLevel candidate&&candidate.dimension().equals(Level.OVERWORLD))began=System.nanoTime();
    }
    @SubscribeEvent public static void start(ServerStartedEvent event){
        if(!ENABLED)return;level=event.getServer().overworld();
        try{
            require(SOURCE.matches("[a-f0-9]{40}")&&Files.isRegularFile(DIRECTORY.resolve("city-provider-native.marker")),"Only clean committed isolated native fixtures are admitted");
            require(!Files.exists(DIRECTORY.resolve("natural-census-"+PHASE+".json")),"Preserve the original native report");
            manifestHash=hash(Files.readAllBytes(DIRECTORY.resolve("natural-census-inputs.json")));
            require(level.getSeed()==9&&ModernWorldServer.enabled(level)&&WorldCityServer.usesNativeProvider(level)
                    &&MunicipalNaturalDepositProvenance.captures(level),"The original full planned native activation must own generation");
            require(CityProviderServer.bindingFor(level).orElseThrow().configurationHash()
                    .equals(CityProviderServer.publishedProvider(level).orElseThrow().configurationHash(level)),"Original provider hash must bind before observation");
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            if(REOPEN){
                var bytes=Files.readAllBytes(DIRECTORY.resolve("natural-census-fresh.json"));previousHash=hash(bytes);
                previous=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
                require(previous.get("status").getAsString().equals("passed")&&previous.get("normal_stop_completed").getAsBoolean()
                        &&previous.get("source").getAsString().equals(SOURCE)
                        &&previous.get("process_id").getAsLong()!=ProcessHandle.current().pid()
                        &&!previous.get("session").getAsString().equals(SESSION),"Reopen must follow the original successful distinct process");
                donor=plan.facility(previous.get("donor").getAsString()).orElseThrow();
                for(var raw:previous.getAsJsonArray("chunks")){var cp=raw.getAsJsonArray();CHUNKS.add(new ChunkPos(cp.get(0).getAsInt(),cp.get(1).getAsInt()));}
                require(CHUNKS.size()==6&&new HashSet<>(CHUNKS).size()==6,"Reopen must retain the exact six original chunks");
            }else{
                for(var facility:plan.regionalRecoveryDonors()){
                    if(!facility.regionalExtraction())continue;
                    var candidates=new ArrayList<ChunkPos>();int cx=facility.terminal().getX()>>4,cz=facility.terminal().getZ()>>4;
                    for(int x=cx-5;x<=cx+5;x++)for(int z=cz-5;z<=cz+5;z++){
                        var cp=new ChunkPos(x,z);
                        if(MunicipalNaturalDepositProvenance.unreservedWilderness(level,x,z)&&level.getChunkSource().getChunkNow(x,z)==null
                                &&facility.terminal().distSqr(cp.getMiddleBlockPosition(facility.groundY()))<=96*96)candidates.add(cp);
                    }
                    candidates.sort(Comparator.comparingDouble(cp->facility.terminal().distSqr(cp.getMiddleBlockPosition(facility.groundY()))));
                    if(candidates.size()>=6){donor=facility;CHUNKS.addAll(candidates.subList(0,6));break;}
                }
                require(donor!=null&&CHUNKS.size()==6,"No original supplier has six prospective unreserved wilderness chunks inside96; no scan expands");
            }
        }catch(Throwable failure){finish(failure);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(ServerTickEvent.Post event){
        if(!ENABLED||level==null||finished||event.getServer()!=level.getServer())return;
        try{
            require(System.nanoTime()-began<1_200_000_000_000L,"Natural provenance component exceeded the original20-minute limit");
            var state=SocietyServices.publishedCityState(level.getServer()).orElse(null);
            if(state==null||!state.infrastructureFingerprint().equals(InfrastructureServer.planFor(level).orElseThrow().fingerprint()))return;
            if(cursor<CHUNKS.size()){
                var cp=CHUNKS.get(cursor);
                require(MunicipalNaturalDepositProvenance.unreservedWilderness(level,cp.x,cp.z),"Original protected reservations changed");
                // Fixture-only tickets, at most the six declared chunks.
                // Production discovery and extraction never force a chunk.
                if(!level.getForcedChunks().contains(cp.toLong())){
                    require(PINNED.size()<6,"Original fixture ticket cap exceeded");
                    level.setChunkForced(cp.x,cp.z,true);PINNED.add(cp);
                }
                var chunk=level.getChunk(cp.x,cp.z,ChunkStatus.FULL,true);
                var census=MunicipalNaturalDepositProvenance.observeExisting(level,chunk).orElseThrow(()->new IllegalStateException("Actual original FEATURES census did not survive native FULL chunk construction"));
                require(census.cells().size()<=32,"Original cell cap changed");
                int matching=0;
                for(int i=0;i<census.cells().size();i++){
                    var cell=census.cells().get(i);var at=new BlockPos((cp.x<<4)+cell.x(),cell.y(),(cp.z<<4)+cell.z());
                    if(census.live(i)){
                        require(BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(at).getBlock()).toString().equals(cell.block()),"Live original FEATURES witness does not match its actual block");matching++;
                    }
                }
                if(REOPEN){
                    var earlier=previous.getAsJsonArray("observations").get(cursor).getAsJsonObject();
                    require(census.raw().equals(earlier.get("final_census").getAsString()),"Original saved chunk census changed on distinct reopen");
                }
                var row=new LinkedHashMap<String,Object>();row.put("chunk",List.of(cp.x,cp.z));row.put("initial_census",census.raw());
                row.put("final_census",census.raw());row.put("matching_live_cells",matching);OBSERVATIONS.add(row);cursor++;return;
            }
            if(REOPEN){
                var old=previous.getAsJsonObject("mutation");int x=old.get("x").getAsInt(),z=old.get("z").getAsInt(),index=old.get("index").getAsInt();
                var census=MunicipalNaturalDepositProvenance.observeExisting(level,level.getChunkSource().getChunkNow(x,z)).orElseThrow();
                require(!census.live(index)&&MunicipalNaturalDepositProvenance.retiredIn(state,census,index),"Original retired cell revived across chunk/primary reopen");
                require(state.totalGold()==previous.get("total_gold").getAsLong(),"Read-only native provenance reopen changed original city money");
                mutation=old.deepCopy();finish(null);return;
            }
            for(int n=0;n<CHUNKS.size();n++){
                var cp=CHUNKS.get(n);var chunk=level.getChunkSource().getChunkNow(cp.x,cp.z);
                var census=MunicipalNaturalDepositProvenance.observeExisting(level,chunk).orElseThrow();
                for(int i=0;i<census.cells().size();i++){
                    if(!census.live(i)||MunicipalNaturalDepositProvenance.retiredIn(state,census,i))continue;
                    var cell=census.cells().get(i);var at=new BlockPos((cp.x<<4)+cell.x(),cell.y(),(cp.z<<4)+cell.z());var original=level.getBlockState(at);
                    // This is explicitly a fixture's external mutation, with
                    // no loot, worker attendance or material-production credit.
                    var before=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();long gold=state.totalGold();
                    require(level.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL),"Original native mutation did not remove its block");
                    var retired=MunicipalNaturalDepositProvenance.observeExisting(level,chunk).orElseThrow();
                    require(!retired.live(i)&&census.fingerprint().equals(retired.fingerprint())
                            &&MunicipalNaturalDepositProvenance.retiredIn(state,census,i),"Actual native mutation did not retire both original witnesses");
                    require(level.setBlock(at,original,Block.UPDATE_ALL),"Original fixture replacement did not complete");
                    require(!MunicipalNaturalDepositProvenance.observeExisting(level,chunk).orElseThrow().live(i),"Replacing the block reminted its original witness");
                    var after=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();before.remove("naturalDeposits");after.remove("naturalDeposits");
                    require(before.equals(after)&&state.totalGold()==gold,"Provenance mutation altered original economic state beyond depletion");
                    level.getServer().saveEverything(false,true,true);net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                    require(SocietyServices.checkpointPublishedCity(level.getServer(),state),"Actual existing original Society primary save/flush/readback failed");
                    var saved=SocietyServices.publishedCityCheckpoint(level.getServer()).orElseThrow();
                    require(MunicipalNaturalDepositProvenance.retiredIn(saved,census,i),"Actual primary readback lacks original retirement");
                    OBSERVATIONS.get(n).put("final_census",MunicipalNaturalDepositProvenance.observeExisting(level,chunk).orElseThrow().raw());
                    mutation=Map.of("x",cp.x,"z",cp.z,"index",i,"block",cell.block(),"position",List.of(at.getX(),at.getY(),at.getZ()),
                            "original_census",census.raw(),"immutable_sha256",census.fingerprint(),"economic_state_unchanged",true,"source","fixture_external_native_mutation_no_material_credit");
                    finish(null);return;
                }
            }
            throw new IllegalStateException("Six original generated chunks contain no available natural witnesses; no larger search is allowed");
        }catch(Throwable failure){finish(failure);}
    }
    private static void finish(Throwable failure){
        if(finished)return;finished=true;
        var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("phase",PHASE);report.put("source",SOURCE);
        report.put("status",failure==null?"awaiting_native_stop":"failed");report.put("scope","original_features_chunk_and_society_depletion_component");
        report.put("production_acceptance",false);report.put("process_id",ProcessHandle.current().pid());report.put("session",SESSION);
        report.put("observed_utc",Instant.now().toString());report.put("inputs_sha256",manifestHash==null?"":manifestHash);
        report.put("chunks",CHUNKS.stream().map(cp->List.of(cp.x,cp.z)).toList());report.put("observations",OBSERVATIONS);
        report.put("donor",donor==null?"":donor.id());report.put("mutation",mutation);report.put("total_gold",SocietyServices.publishedCityState(level.getServer()).map(CityLifeState::totalGold).orElse(-1L));report.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);
        if(REOPEN)report.put("previous_sha256",previousHash==null?"":previousHash);
        report.put("ticket_limit",6);report.put("owned_ticket_chunks",PINNED.stream().map(cp->List.of(cp.x,cp.z)).toList());
        for(var cp:PINNED)level.setChunkForced(cp.x,cp.z,false);
        report.put("remaining_owned_ticket_count",PINNED.stream().filter(cp->level.getForcedChunks().contains(cp.toLong())).count());
        if(failure!=null){report.put("failure",failure.toString());failure.printStackTrace();}
        try{
            if(failure==null)NativeStopEvidence.observe(level.getServer(),()->{
                try{
                    net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                    var files=new TreeMap<String,String>();
                    try(var paths=Files.list(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"))){
                        for(var path:paths.filter(p->p.toString().endsWith(".dat")&&(p.getFileName().toString().startsWith("huntersgates_")||p.getFileName().toString().equals("hunter_society.dat"))).toList())files.put(path.getFileName().toString(),hash(Files.readAllBytes(path)));
                    }
                    report.put("saved_owner_sha256",files);
                    report.put("normal_stop_completed",true);report.put("status","passed");report.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);write(report);
                }catch(Exception failed){failed.printStackTrace();}
            });
            write(report);
        }catch(Exception failed){failed.printStackTrace();}finally{level.getServer().halt(false);}
    }
    private static void write(Map<String,Object> report)throws Exception{
        Files.writeString(DIRECTORY.resolve("natural-census-"+PHASE+".json"),JSON.toJson(report)+"\n",StandardCharsets.UTF_8);
    }
}
