package com.huntersandgates.test.city;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.NativeProviderStreetObservation;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.service.NativeRoadNavigation;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Actual generated roads, production binding/navigation, native wheels and two
 * dedicated processes. This proves a road component, not paid service admission. */
@Mod(value="huntersgates_city_road_test",dist=Dist.DEDICATED_SERVER)
public final class NativeStreetNavigationProof {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_CHUNKS=49, MAX_SEARCHES=96, MAX_DRIVE_TICKS=1750;
    private final String phase=System.getProperty("huntersgates.cityRoadNativePhase","");
    private final String source=System.getProperty("huntersgates.cityRoadNativeSource","");
    private final String session=UUID.randomUUID().toString();
    private final Path directory=FMLPaths.GAMEDIR.get();
    private final List<String> checks=new ArrayList<>();
    private final List<ChunkPos> chunks=new ArrayList<>(),ownedTickets=new ArrayList<>();
    private final List<List<Point>> searches=new ArrayList<>();
    private final Map<String,Object> movement=new LinkedHashMap<>();
    private MinecraftServer server;
    private ServerLevel level;
    private CityGenerationProvider provider;
    private CityProviderBinding binding;
    private RoadVehicleRoute.Path route;
    private JsonObject prior;
    private CompletableFuture<?> pending;
    private int stage,chunkCursor,searchCursor,driveTicks,parkedTicks;
    private long started,stageStarted;
    private String runId;
    private boolean finished,passed;
    private AutomobileEntity automobile;
    private Vec3 previous;
    private double progress=2,travelled,maximumStep;

    public NativeStreetNavigationProof() {
        require(phase.equals("fresh")||phase.equals("reopen"),"Isolated road phase is missing");
        require(source.matches("[a-f0-9]{40}"),"Native street proof requires an exact source commit");
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::stopped);
    }
    private static void require(boolean condition,String reason) { if(!condition)throw new IllegalStateException(reason); }
    private static JsonObject read(Path file)throws Exception {
        require(Files.isRegularFile(file)&&!Files.isSymbolicLink(file)&&Files.size(file)<4*1024*1024,"Missing/unbounded native evidence: "+file.getFileName());
        return JSON.fromJson(Files.readString(file),JsonObject.class);
    }
    private void started(ServerStartedEvent event) {
        server=event.getServer();level=server.overworld();started=stageStarted=System.nanoTime();
        try {
            require(server.isDedicatedServer(),"Native street proof requires a dedicated process");
            runId=Files.readString(directory.resolve("city-road-native.marker")).trim();UUID.fromString(runId);
            var manifest=read(directory.resolve("city-road-source.json"));
            require(manifest.get("source_commit").getAsString().equals(source)&&manifest.get("run_id").getAsString().equals(runId),"Source manifest and disposable run differ");
            require(CityWorldAPI.isCityWorld(level),"The actual Overworld must use the selected CityWorld generator");
            binding=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("The production owner did not admit the native Overworld"));
            provider=CityProviderServer.publishedProvider(level).orElseThrow();
            require(binding.provider().equals("huntersgates:cityworld")&&binding.dimension().equals("minecraft:overworld")&&binding.seed()==9,"Wrong exact native provider identity");
            require(binding.configurationHash().equals(provider.configurationHash(level)),"Live generator configuration differs from its saved binding");
            checkColdQuery();
            if(phase.equals("reopen")) {
                prior=read(directory.resolve("city-road-fresh.json"));
                var stopped=read(directory.resolve("city-road-fresh-stopped.json"));
                require(prior.get("status").getAsString().equals("passed")&&stopped.get("status").getAsString().equals("passed"),"The original native process did not complete and stop");
                require(source.equals(prior.get("source").getAsString())&&runId.equals(prior.get("run_id").getAsString())
                        &&!session.equals(prior.get("session").getAsString())&&ProcessHandle.current().pid()!=prior.get("process_id").getAsLong(),"Reopen must be a distinct process on the exact source and save");
                require(JSON.toJsonTree(bindingData()).equals(prior.get("binding")),"The actual saved provider binding changed after restart");
                require(hash(levelPath().resolve("data").resolve(CityProviderServer.CHECKPOINT+".dat")).equals(stopped.get("binding_file_sha256").getAsString()),"The original binding checkpoint differs before reopen");
                for(var entry:prior.getAsJsonArray("loaded_chunks")) {
                    var pair=entry.getAsJsonArray();chunks.add(new ChunkPos(pair.get(0).getAsInt(),pair.get(1).getAsInt()));
                }
                require(chunks.size()>0&&chunks.size()<=MAX_CHUNKS,"Saved fixture chunk bound changed");
                checks.add("same_saved_binding");checks.add("distinct_process_reopened");stage=2;
            } else {
                checks.add("admitted_cityworld_overworld");
                pending=CompletableFuture.supplyAsync(()->{
                    var center=CityWorldAPI.nearestCity(level,BlockPos.ZERO,4096,120_000L).orElseThrow();
                    var roads=CityWorldAPI.findLots(level,center,lot->lot.isRoad()&&lot.naturePercent()<.6,512,1,60_000L);
                    require(!roads.isEmpty(),"Bounded actual CityWorld search found no urban road");return roads.getFirst();
                });stage=1;
            }
            report("running",null);
        } catch(Throwable failure) { finish(failure); }
    }
    private void checkColdQuery() {
        var a=new Point(999_999,-999_999);var b=new Point(a.x()+16,a.z());
        var chunk=new ChunkPos(a.x()>>4,a.z()>>4);int loaded=level.getChunkSource().getLoadedChunksCount();
        var forced=new java.util.HashSet<Long>();level.getForcedChunks().forEach((long key)->forced.add(key));
        require(level.getChunkSource().getChunkNow(chunk.x,chunk.z)==null,"Cold query control was already loaded");
        require(NativeRoadNavigation.discover(level,a,b,3).isEmpty(),"Unloaded pavement cannot produce a path");
        var after=new java.util.HashSet<Long>();level.getForcedChunks().forEach((long key)->after.add(key));
        require(loaded==level.getChunkSource().getLoadedChunksCount()&&forced.equals(after)
                &&level.getChunkSource().getChunkNow(chunk.x,chunk.z)==null,"Observation loaded or ticketed a chunk");
        checks.add("cold_query_no_chunk_load");
    }
    private void tick(ServerTickEvent.Post event) {
        if(server==null||event.getServer()!=server||finished)return;
        try {
            require(System.nanoTime()-started<900_000_000_000L,"Native street component exceeded its 15-minute wall bound at stage "+stage);
            if(stage==1) {
                if(!pending.isDone())return;var road=(LotInfo)pending.join();pending=null;
                for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++)chunks.add(new ChunkPos(road.chunk().x+x,road.chunk().z+z));
                require(chunks.size()==MAX_CHUNKS,"Fixture loading must stay bounded");stage=2;
            } else if(stage==2) {
                if(chunkCursor==chunks.size()) { prepareRoutes();return; }
                if(pending==null) { pending=provider.planLot(level,chunks.get(chunkCursor));return; }
                if(!pending.isDone())return;pending.join();pending=null;
                var chunk=chunks.get(chunkCursor++);
                if(!level.getForcedChunks().contains(chunk.toLong())) {level.setChunkForced(chunk.x,chunk.z,true);ownedTickets.add(chunk);}
                // Only this explicitly bounded fixture setup loads native chunks.
                // Production discovery and clearance never acquire these tickets.
                level.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,true);
            } else if(stage==3) {
                require(searchCursor<searches.size(),"No actual 48-block, seven-column-wide asphalt route in the bounded generated district; examined "+searchCursor+" endpoint pairs");
                var pair=searches.get(searchCursor++);var candidate=NativeRoadNavigation.discover(level,pair.getFirst(),pair.getLast(),3).orElse(null);
                if(candidate==null||candidate.distance()<48)return;
                route=candidate;checks.add("native_route_discovered");verifyRoad();stage=4;stageStarted=System.nanoTime();report("running",null);
            } else if(stage==4) {
                require(System.nanoTime()-stageStarted<180_000_000_000L,"Native road chunks did not become entity ticking");
                if(chunks.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(80))))return;
                var at=route.sample(2,2);var next=route.sample(3,2);var position=new Vec3(at.x(),at.y(),at.z());
                require(AutomobilityAdapter.clearObservedRoad(level,route,position,2.5,3),"The original native vehicle start has no current physical clearance");
                float yaw=(float)Math.toDegrees(-Math.atan2(next.x()-at.x(),next.z()-at.z()));
                automobile=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_taxi",position,yaw,true);
                require(level.addFreshEntity(automobile),"The original native automobile could not join the generated street");
                previous=automobile.position();movement.put("vehicle_uuid",automobile.getUUID().toString());movement.put("initial_position",coordinates(previous));
                stage=5;
            } else if(stage==5) drive();
        } catch(Throwable failure) { finish(failure); }
    }
    private void prepareRoutes()throws Exception {
        if(phase.equals("reopen")) {
            var references=new ArrayList<String>();prior.getAsJsonObject("route").getAsJsonArray("references").forEach(v->references.add(v.getAsString()));
            route=NativeRoadNavigation.restore(level,references).orElseThrow(()->new IllegalStateException("The exact saved path did not restore from original native blocks"));
            require(JSON.toJsonTree(routeData()).equals(prior.get("route")),"Original route references, measured heights or geometry changed after real save/reopen");
            checks.add("exact_saved_route_restored");verifyRoad();finish(null);return;
        }
        var centers=new ArrayList<Point>();
        for(var chunk:chunks)if(provider.peekLot(level,chunk).map(CityGenerationProvider.Lot::road).orElse(false)) {
            centers.add(new Point(chunk.getMinBlockX()+8,chunk.getMinBlockZ()+8));
            centers.add(new Point(chunk.getMinBlockX()+7,chunk.getMinBlockZ()+7));
        }
        for(var a:centers)for(var b:centers) {
            int distance=Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z());
            if(distance>=48&&distance<=80)searches.add(List.of(a,b));
        }
        searches.sort(Comparator.<List<Point>>comparingInt(pair->pair.getFirst().x()!=pair.getLast().x()
                &&pair.getFirst().z()!=pair.getLast().z()?0:1).thenComparingInt(pair->Math.abs(pair.getFirst().x()-pair.getLast().x())+Math.abs(pair.getFirst().z()-pair.getLast().z())));
        if(searches.size()>MAX_SEARCHES)searches.subList(MAX_SEARCHES,searches.size()).clear();
        require(!searches.isEmpty(),"Native generated district has no bounded road endpoints");stage=3;
    }
    private void verifyRoad() {
        require(route.nativeObserved()&&route.nativeHalfWidth()==3&&NativeRoadNavigation.matchesProvider(level,route),"Shared path does not retain the admitted provider");
        require(route.references().equals(NativeRoadNavigation.restore(level,route.references()).orElseThrow().references()),"Current route does not exactly reconstruct");
        var sample=route.sample(route.distance()/2.0,0);var position=new Vec3(sample.x(),sample.y(),sample.z());
        var floor=BlockPos.containing(sample.x(),sample.y()-1e-7,sample.z());var top=floor.above();
        var original=level.getBlockState(floor);var above=level.getBlockState(top);
        require(BuiltInRegistries.BLOCK.getKey(original.getBlock()).toString().equals("roads:asphalt")&&above.isAir(),"Measured road must consist of original generated Roads asphalt and air");
        require(AutomobilityAdapter.clearObservedRoad(level,route,position,2.5,3),"Original road has no live clearance");
        try {
            level.setBlock(top,Blocks.CHEST.defaultBlockState(),2);
            require(!AutomobilityAdapter.clearObservedRoad(level,route,position,2.5,3)
                    &&NativeRoadNavigation.restore(level,route.references()).isEmpty()
                    &&level.getBlockState(top).is(Blocks.CHEST),"Actual inventory headroom obstruction must deny without being repaired");
            level.setBlock(top,above,2);level.setBlock(floor,Blocks.AIR.defaultBlockState(),2);
            require(!AutomobilityAdapter.clearObservedRoad(level,route,position,2.5,3)
                    &&NativeRoadNavigation.restore(level,route.references()).isEmpty()&&level.getBlockState(floor).isAir(),"Removed native pavement must deny without being reconstructed");
        } finally {level.setBlock(floor,original,2);level.setBlock(top,above,2);}
        require(AutomobilityAdapter.clearObservedRoad(level,route,position,2.5,3)
                &&NativeRoadNavigation.restore(level,route.references()).isPresent(),"Only original physical restoration restores clearance");
        checks.add("live_pavement_and_headroom_denial");
        var off=route.sample(route.distance()/2.0,2);var changed=BlockPos.containing(off.x(),off.y()-1e-7,off.z());
        var before=level.getBlockState(changed);var property=before.getBlock().getStateDefinition().getProperty("layers");
        require(property instanceof IntegerProperty,"The actual Roads surface must expose its native layer state");
        var layers=(IntegerProperty)property;int value=before.getValue(layers);
        try {
            level.setBlock(changed,before.setValue(layers,value==16?15:value+1),2);
            require(NativeRoadNavigation.restore(level,route.references()).isEmpty(),"A changed off-center height cannot restore the old surface fingerprint");
            require(!NativeRoadNavigation.traversableLoaded(level,route,List.of(new NativeStreetStrip.Point(changed.getX(),changed.getZ()))),"Live observed height must match the saved exact surface");
        } finally {level.setBlock(changed,before,2);}
        require(NativeRoadNavigation.restore(level,route.references()).map(path->path.fingerprint().equals(route.fingerprint())).orElse(false),"Exact height restoration must restore only the original route");
        var wrong=new ArrayList<>(route.references());wrong.set(wrong.size()-2,wrong.get(wrong.size()-2).replace(route.nativeProviderFingerprint(),"f".repeat(64)));
        require(NativeRoadNavigation.restore(level,wrong).isEmpty(),"Another provider binding cannot restore this road");
        checks.add("exact_surface_change_denial");checks.add("wrong_provider_denied");
    }
    private void drive() {
        require(++driveTicks<MAX_DRIVE_TICKS,"Native automobile did not finish the generated route within the original handling tick bound");
        require(level.getEntity(automobile.getUUID())==automobile&&!automobile.isRemoved()&&!automobile.isNoGravity(),"Continuous motion must belong to the original native automobile with gravity");
        double step=automobile.position().distanceTo(previous);maximumStep=Math.max(maximumStep,step);travelled+=step;previous=automobile.position();
        require(step<2,"Native vehicle motion was discontinuous");
        progress=route.project(automobile.getX(),automobile.getZ(),progress);
        boolean stopping=progress>=route.distance()-AutomobilityAdapter.parkingApproach(automobile);
        if(stopping) {AutomobilityAdapter.halt(automobile);parkedTicks=Math.abs(automobile.getHSpeed())<.02?parkedTicks+1:0;}
        else {
            var target=RoadTrafficServer.lookAhead(route,progress,automobile);var point=new Vec3(target.x(),target.y(),target.z());
            AutomobilityAdapter.steer(automobile,point,!AutomobilityAdapter.clearObservedRoad(level,route,point,
                    Math.max(2.5,automobile.getBbWidth()),Math.max(3,automobile.getBbHeight())));
        }
        if(parkedTicks<20)return;
        require(progress>=route.distance()-12&&travelled>=route.distance()-14&&Math.abs(automobile.getHSpeed())<.02,"Generated-road vehicle did not traverse and brake at the actual destination approach");
        movement.put("ticks",driveTicks);movement.put("travelled",travelled);movement.put("maximum_step",maximumStep);movement.put("progress",progress);
        movement.put("final_position",coordinates(automobile.position()));movement.put("final_speed",automobile.getHSpeed());movement.put("parked_ticks",parkedTicks);
        checks.add("native_vehicle_continuous_motion");finish(null);
    }
    private Map<String,Object> bindingData() {return Map.of("provider",binding.provider(),"version",binding.version(),"seed",binding.seed(),"dimension",binding.dimension(),"configuration",binding.configurationHash());}
    private Map<String,Object> routeData() {
        var samples=new ArrayList<Map<String,Object>>();
        for(int part=0;part<=4;part++)for(double lane:new double[]{-2,0,2}) {
            var s=route.sample(route.distance()*part/4.0,lane);samples.add(Map.of("x",s.x(),"y",s.y(),"z",s.z(),"distance",s.distance(),"segment",s.segment(),"lane",lane));
        }
        return Map.of("fingerprint",route.fingerprint(),"provider",route.nativeProviderFingerprint(),"distance",route.distance(),"references",route.references(),"samples",samples);
    }
    private static List<Double> coordinates(Vec3 value) {return List.of(value.x,value.y,value.z);}
    private Path levelPath() {return server.getWorldPath(LevelResource.ROOT);}
    private static String hash(Path path)throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private void finish(Throwable failure) {
        if(finished)return;finished=true;passed=failure==null;
        try {
            if(automobile!=null) {AutomobilityAdapter.halt(automobile);automobile.hitboxes.forEach(Entity::discard);automobile.discard();}
            if(level!=null)for(var chunk:ownedTickets)level.setChunkForced(chunk.x,chunk.z,false);
            report(passed?"passed":"failed",failure);
            if(failure!=null)com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_STREET_NAVIGATION_FAILED",failure);
            else com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_STREET_NAVIGATION_PASSED phase={} checks={}",phase,checks);
        } finally {if(server!=null)server.halt(false);}
    }
    private void report(String status,Throwable failure) {
        try {
            var record=new LinkedHashMap<String,Object>();record.put("schema",1);record.put("status",status);record.put("phase",phase);record.put("source",source);
            record.put("scope","provider-bound native road discovery, physical clearance and vehicle component; no paid-service admission");
            record.put("run_id",runId);record.put("session",session);record.put("process_id",ProcessHandle.current().pid());record.put("recorded_utc",Instant.now().toString());
            record.put("elapsed_ms",(System.nanoTime()-started)/1_000_000);record.put("checks",List.copyOf(checks));record.put("loaded_chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());
            if(binding!=null)record.put("binding",bindingData());if(route!=null)record.put("route",routeData());if(!movement.isEmpty())record.put("movement",movement);
            if(failure!=null)record.put("error",failure.toString());
            Files.writeString(directory.resolve("city-road-"+phase+".json"),JSON.toJson(record));
        } catch(Exception error) {throw new IllegalStateException("Cannot retain native street evidence",error);}
    }
    private void stopped(ServerStoppedEvent event) {
        if(event.getServer()!=server||!finished)return;
        try {
            var bindingFile=levelPath().resolve("data").resolve(CityProviderServer.CHECKPOINT+".dat");
            var levelFile=levelPath().resolve("level.dat");
            require(Files.isRegularFile(bindingFile)&&Files.isRegularFile(levelFile),"Native stop did not preserve world/provider checkpoints");
            Files.writeString(directory.resolve("city-road-"+phase+"-stopped.json"),JSON.toJson(Map.of(
                    "schema",1,"status",passed?"passed":"failed","phase",phase,"source",source,"run_id",runId,"session",session,
                    "process_id",ProcessHandle.current().pid(),"binding_file_sha256",hash(bindingFile),"level_file_sha256",hash(levelFile))));
        } catch(Exception failure) {throw new IllegalStateException("Cannot prove the actual native server stop",failure);}
    }
}
