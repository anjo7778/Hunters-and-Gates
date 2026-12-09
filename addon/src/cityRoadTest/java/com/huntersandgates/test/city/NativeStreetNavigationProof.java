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
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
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
    private final Map<String,Object> surfaceControls=new LinkedHashMap<>();
    private final Map<String,Object> nativeElevation=new LinkedHashMap<>();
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
        var straight=new ArrayList<List<Point>>();var turning=new ArrayList<List<Point>>();
        for(var a:centers)for(var b:centers) {
            int distance=Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z());
            if(distance>=48&&distance<=80)(a.x()==b.x()||a.z()==b.z()?straight:turning).add(List.of(a,b));
        }
        var byDistance=Comparator.<List<Point>>comparingInt(pair->Math.abs(pair.getFirst().x()-pair.getLast().x())+Math.abs(pair.getFirst().z()-pair.getLast().z()));
        straight.sort(byDistance);turning.sort(byDistance);
        // A native intersection can have non-asphalt markings. Keep actual
        // straight-road candidates in the same finite budget so untraversable
        // turns cannot consume every discovery attempt before a valid street.
        for(int index=0;searches.size()<MAX_SEARCHES&&(index<straight.size()||index<turning.size());index++) {
            if(index<straight.size())searches.add(straight.get(index));
            if(searches.size()<MAX_SEARCHES&&index<turning.size())searches.add(turning.get(index));
        }
        require(!searches.isEmpty(),"Native generated district has no bounded road endpoints");stage=3;
    }
    private void verifyRoad() {
        require(route.nativeObserved()&&route.nativeHalfWidth()==3&&NativeRoadNavigation.matchesProvider(level,route),"Shared path does not retain the admitted provider");
        require(route.references().equals(NativeRoadNavigation.restore(level,route.references()).orElseThrow().references()),"Current route does not exactly reconstruct");
        verifyOriginalMarkingsAndSidewalks();
        double testDistance=originalAsphaltSection();
        var sample=route.sample(testDistance,0);var position=new Vec3(sample.x(),sample.y(),sample.z());
        var floor=BlockPos.containing(sample.x(),sample.y()-1e-7,sample.z());var top=floor.above();
        var original=level.getBlockState(floor);var above=level.getBlockState(top);
        require(BuiltInRegistries.BLOCK.getKey(original.getBlock()).toString().equals("roads:asphalt")&&above.isAir(),"Measured road must consist of original generated Roads asphalt and air");
        verifyNativeElevation(floor,sample.y());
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
        var off=route.sample(testDistance,2);var changed=BlockPos.containing(off.x(),off.y()-1e-7,off.z());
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
    private void verifyNativeElevation(BlockPos pavement,double routeSurface) {
        var chunkPos=new ChunkPos(pavement);
        require(chunks.contains(chunkPos),"Native elevation control must stay inside the original loaded fixture");
        var chunk=level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
        require(chunk!=null,"Native elevation control cannot load another chunk");
        var context=((CityWorldChunkGenerator)level.getChunkSource().getGenerator()).getContext(level);
        require(context.vanillaLand&&context.citySites!=null,"The elevation regression requires actual native terrain sites");
        var raw=CityWorldAPI.lotAtIfPlanned(level,chunkPos.getMiddleBlockPosition(64)).orElseThrow();
        var sites=context.citySites;
        // Read the verdict already established by genuine world generation.
        // siteAt/influencing can plan terrain and are deliberately not used.
        var verdict=sites.knownVerdictAt(chunkPos.getMiddleBlockX(),chunkPos.getMiddleBlockZ());
        require(verdict!=null&&verdict.site()!=null,"The original generated road lacks a known native site verdict");
        var site=verdict.site();int shift=sites.shift(site);
        long dx=(long)chunkPos.getMiddleBlockX()-site.centreX(),dz=(long)chunkPos.getMiddleBlockZ()-site.centreZ();
        long reach=(long)site.reach()+12;
        require(dx*dx+dz*dz<=reach*reach,"The cached native site does not influence the original road chunk");
        var translated=provider.peekLot(level,chunkPos).orElseThrow();
        var state=chunk.getBlockState(pavement);var boxes=state.getCollisionShape(chunk,pavement).toAabbs();
        require(isAsphalt(state)&&boxes.size()==1,"Elevation must be measured from an original native Roads surface");
        var box=boxes.getFirst();int layers=(int)Math.round(box.maxY*16);
        require(box.minX==0&&box.minY==0&&box.minZ==0&&box.maxX==1&&box.maxZ==1
                &&layers>0&&layers<=16&&Math.abs(box.maxY-layers/16.0)<1e-7,"Original pavement has no exact flat collision surface");
        int physicalSurface=pavement.getY()*16+layers;
        var column=NativeProviderStreetObservation.observeColumns(level,binding,
                List.of(new NativeStreetStrip.Point(pavement.getX(),pavement.getZ()))).orElseThrow().getFirst();
        nativeElevation.put("native_base_level",raw.streetLevel());nativeElevation.put("native_context_level",context.streetLevel);
        nativeElevation.put("site_level",site.level());nativeElevation.put("site_center",List.of(site.centreX(),site.centreZ()));
        nativeElevation.put("site_reach",site.reach());nativeElevation.put("native_shift",shift);
        nativeElevation.put("provider_street_level",translated.streetLevel());nativeElevation.put("position",List.of(pavement.getX(),pavement.getY(),pavement.getZ()));
        nativeElevation.put("block","roads:asphalt");nativeElevation.put("layers",layers);
        nativeElevation.put("surface16",physicalSurface);nativeElevation.put("bound_reason",column.reason().name());
        require(raw.isRoad()&&translated.road()&&shift!=0
                &&site.level()-context.streetLevel==shift
                &&raw.streetLevel()+shift==translated.streetLevel(),"Provider hint must translate the original native base by its actual nonzero site shift");
        require(Math.abs((long)pavement.getY()-translated.streetLevel())<=4
                &&column.reason()==NativeStreetStrip.Reason.CLEAR&&column.surface16()==physicalSurface
                &&Math.abs(routeSurface-physicalSurface/16.0)<1e-7,"Independent physical pavement, bound observation and shared route height must agree");
        if(prior!=null)require(JSON.toJsonTree(nativeElevation).equals(prior.get("native_elevation")),
                "Original native base, site shift, provider hint or measured road surface changed after real save/reopen");
        checks.add("native_shifted_road_elevation");
    }
    private void verifyOriginalMarkingsAndSidewalks() {
        var materials=provider.streetSurfaceMaterials(level);
        // These are the pinned native modern-palette fallbacks. Read original
        // generated columns in the already bounded fixture, never construct a
        // marking or sidewalk to stand in for provider generation.
        for(var chunkPos:chunks) {
            var lot=provider.peekLot(level,chunkPos).orElse(null);
            if(lot==null||!lot.road())continue;
            var chunk=level.getChunkSource().getChunkNow(chunkPos.x,chunkPos.z);
            require(chunk!=null,"Material controls cannot load additional native chunks");
            int lower=Math.max(chunk.getMinBuildHeight(),lot.streetLevel()-4);
            int upper=Math.min(chunk.getMaxBuildHeight()-1,lot.streetLevel()+4);
            for(int localZ=0;localZ<16;localZ++)for(int localX=0;localX<16;localX++) {
                int x=chunkPos.getMinBlockX()+localX,z=chunkPos.getMinBlockZ()+localZ;
                boolean interior=localX>=3&&localX<13&&localZ>=3&&localZ<13;
                for(int y=upper;y>=lower;y--) {
                    var position=new BlockPos(x,y,z);var state=chunk.getBlockState(position);
                    if(!surfaceControls.containsKey("marking")&&interior&&state.is(Blocks.QUARTZ_BLOCK)) {
                        var column=NativeProviderStreetObservation.observeColumns(level,binding,
                                List.of(new NativeStreetStrip.Point(x,z))).orElseThrow().getFirst();
                        if(column.reason()!=NativeStreetStrip.Reason.CLEAR||column.surface16()!=(y+1)*16)continue;
                        require(materials.test(state),"The bound native line palette rejected an original generated marking");
                        var unbound=NativeProviderStreetObservation.inspectColumn(chunk,x,z,lot.streetLevel());
                        require(unbound.reason()!=NativeStreetStrip.Reason.CLEAR,"Unbound asphalt inspection must not acquire the native marking exception");
                        surfaceControls.put("marking",Map.of("block","minecraft:quartz_block","position",List.of(x,y,z),
                                "surface16",column.surface16(),"bound_reason",column.reason().name(),"unbound_reason",unbound.reason().name()));
                    }
                    if(!surfaceControls.containsKey("sidewalk")&&!interior&&y>=lot.streetLevel()&&state.is(Blocks.STONE_SLAB)) {
                        require(!materials.test(state),"The provider's original sidewalk cannot become a road surface");
                        var column=NativeProviderStreetObservation.observeColumns(level,binding,
                                List.of(new NativeStreetStrip.Point(x,z))).orElseThrow().getFirst();
                        require(column.reason()!=NativeStreetStrip.Reason.CLEAR,"An original generated sidewalk cannot acquire native road clearance");
                        surfaceControls.put("sidewalk",Map.of("block","minecraft:stone_slab","position",List.of(x,y,z),
                                "bound_reason",column.reason().name()));
                    }
                    if(surfaceControls.size()==2) {checks.add("native_markings_allowed_sidewalks_denied");return;}
                }
            }
        }
        throw new IllegalStateException("The bounded native district did not provide original clear markings and denied sidewalks for material controls");
    }
    private double originalAsphaltSection() {
        // Original native crosswalk markings may occur at the route midpoint.
        // Exercise layer damage on real asphalt from this measured route,
        // without replacing a marking or adding pavement to make a test pass.
        for(int distance=2;distance<=route.distance()-2;distance++) {
            var center=route.sample(distance,0);var off=route.sample(distance,2);
            var floor=BlockPos.containing(center.x(),center.y()-1e-7,center.z());
            var side=BlockPos.containing(off.x(),off.y()-1e-7,off.z());
            if(!floor.equals(side)&&isAsphalt(level.getBlockState(floor))&&isAsphalt(level.getBlockState(side))
                    &&level.getBlockState(floor.above()).isAir()
                    &&AutomobilityAdapter.clearObservedRoad(level,route,new Vec3(center.x(),center.y(),center.z()),2.5,3))return distance;
        }
        throw new IllegalStateException("The actual observed road has no original asphalt section for center and off-center physical controls");
    }
    private static boolean isAsphalt(net.minecraft.world.level.block.state.BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("roads:asphalt");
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
            if(!surfaceControls.isEmpty())record.put("surface_controls",surfaceControls);
            if(!nativeElevation.isEmpty())record.put("native_elevation",nativeElevation);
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
