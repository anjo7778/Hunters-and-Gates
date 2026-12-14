package com.huntersandgates.test;

import com.huntersandgates.worldgen.HybridStartupProfile;
import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** First physical construction component, not full transportation/city acceptance. No existing player save is admitted. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityConstructionNativeProbe {
    private static final boolean GEOGRAPHIC=Boolean.getBoolean("huntersgates.cityGeographicCandidate");
    private static final boolean REOPEN=Boolean.getBoolean("huntersgates.cityConstructionReopen");
    private static com.google.gson.JsonObject previous;
    private static String previousHash;
    private static final List<Map<String,Object>> CHECKS=new ArrayList<>();
    private static final List<net.minecraft.world.level.ChunkPos> chunks=new ArrayList<>();
    private static ServerLevel level;private static InfrastructurePlan.Facility hospital;
    private static NativeConstructionTrafficTrial trafficTrial;private static boolean trafficCompleted;
    private static NativeOriginalBuildingProof.Selection originalBuilding;
    private static NativeElevatedCrossingProof.Sample elevatedCrossing;
    private static final List<net.minecraft.world.level.ChunkPos> geographicChunks=new ArrayList<>();
    private static int geographicCursor;
    private static NativeGeographicGradeProof gradeProof;
    private static NativeTellusTerrainPair terrainPair;private static BlockPos roadSample;private static String firstHospitalHash;
    private static long began;private static Map<String,Object> startupObservation=Map.of();private static int cursor,waiting;private static boolean started,finished;
    private CityConstructionNativeProbe(){}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private static final com.google.gson.Gson PROFILE_JSON = new com.google.gson.Gson();

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void profileStartup(net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) {
        if (!Boolean.getBoolean("huntersgates.cityConstructionNative")
                || !GEOGRAPHIC) return;
        NationalStartupIo.start(FMLPaths.GAMEDIR.get().resolve("tellus/cache"));
        HybridStartupProfile.start(row -> {
            NationalStartupIo.boundary((String)row.get("phase"));
            var report = new LinkedHashMap<>(row);
            report.put("source", System.getProperty("huntersgates.cityProviderNativeSource", "local"));
            report.put("mode", REOPEN ? "reopen" : "fresh");
            com.mojang.logging.LogUtils.getLogger().info("HG_GEO_PROFILE {}", PROFILE_JSON.toJson(report));
        });
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel world && world.dimension().equals(Level.OVERWORLD))
            HybridStartupProfile.phase("spawn_event");
    }

    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void afterSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel world && world.dimension().equals(Level.OVERWORLD))
            HybridStartupProfile.phase("spawn_preparation", Map.of("event_canceled", event.isCanceled()));
    }

    @SubscribeEvent
    public static void stopProfile(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        HybridStartupProfile.finish("stopped_before_start");
        var partial = NationalStartupIo.stop();
        if (!partial.isEmpty()) com.mojang.logging.LogUtils.getLogger().info("HG_ABORTED_IO {}", PROFILE_JSON.toJson(partial));
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void begin(LevelEvent.Load event){
        if(Boolean.getBoolean("huntersgates.cityConstructionNative")&&event.getLevel() instanceof ServerLevel candidate&&candidate.dimension().equals(Level.OVERWORLD)){
            began=System.nanoTime();
            HybridStartupProfile.phase("level_load");
        }
    }
    @SubscribeEvent public static void start(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.cityConstructionNative"))return;
        level=event.getServer().overworld();
        startupObservation=Map.of(
                "jvm_uptime_at_server_started_ms",java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime(),
                "level_load_to_server_started_ms",(System.nanoTime()-began)/1_000_000,
                "loaded_chunks_at_server_started",level.getChunkSource().getLoadedChunksCount());
        HybridStartupProfile.finish("server_started");
        try{
            require(Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-provider-native.marker")),"Only the marked isolated native fixture is admitted");
            require(ModernWorldServer.enabled(level)&&WorldCityServer.usesNativeProvider(level),"The original HG activation transaction did not enable the selected native construction profile");
            NativeTransportServiceComponentGameTests.verifyConnectedComponents();
            CHECKS.add(Map.of("name","native_fleet_assignments_reject_disconnected_country_hubs","physical_movement_claim",false));
            var provider=CityGenerationProviders.forWorld(level).orElseThrow();var planning=provider.planning(level).orElseThrow();
            require(planning.fullInfrastructure(level),"Metadata-only/native geometry profiles cannot claim physical construction");
            var roads=RoadConstructionServer.planFor(level).orElseThrow();var facilities=InfrastructureServer.planFor(level).orElseThrow();
            var rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElseThrow();
            var geometry=WorldCityServer.planFor(level).orElseThrow();var terrain=WorldCityServer.terrainFor(level).orElseThrow();
            require(provider.configurationHash(level).equals(CityProviderServer.bindingFor(level).orElseThrow().configurationHash()),"Provider must bind before the full activation checkpoint saves all owners");
            var nativeGenerator=(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator)level.getChunkSource().getGenerator();
            require(nativeGenerator.externalConstruction(),"Explicit original native construction flag is required");
            for(var site:geometry.sites())if(terrain.admitted(site.countryId(),site.cityId())){
                var nativeSite=nativeGenerator.getContext(level).citySites.siteAt(site.centerX(),site.centerZ());
                require(nativeSite!=null&&nativeSite.level()==roads.cityGrade(site.countryId(),site.cityId()).orElseThrow(),"Final native city ground must use the original road owner's reconciled tier");
            }
        if(GEOGRAPHIC){
            var biomes=nativeGenerator.terrainDelegate().orElseThrow().getBiomeSource();
            require(biomes instanceof com.huntersandgates.cityprovider.NationalFeatureOrder.Source state
                    && state.hg$orderedFeatures()==facilities.orderedFeatures(),"Terrain feature policy mismatch");
            if(facilities.orderedFeatures()){
                var members=biomes.possibleBiomes();
                var reversed=new java.util.LinkedHashSet<>(List.copyOf(members).reversed());
                var ordered=com.huntersandgates.cityprovider.NationalFeatureOrder.ordered(reversed);
                require(ordered.equals(members)&&List.copyOf(ordered).equals(
                        List.copyOf(com.huntersandgates.cityprovider.NationalFeatureOrder.ordered(members))),
                        "Feature input membership or order drifted");
                var ids=ordered.stream().map(b->b.unwrapKey().orElseThrow().location().toString()).toList();
                require(ids.stream().sorted().toList().equals(ids),"Non-canonical native feature input");
            }
        }
        var activeOwners=new LinkedHashMap<String,Object>();
            activeOwners.putAll(Map.of("name","existing_owners_and_final_native_grades_active","city_sites",geometry.siteCount(),"admitted",terrain.admittedSiteCount(),"facilities",facilities.facilities().size(),"roads",roads.fingerprint(),"rail",rail.fingerprint(),"infrastructure",facilities.fingerprint()));
        if(NativeConstructionTrafficTrial.CORNERS)activeOwners.put("road_furniture",com.huntersandgates.transport.roads.RoadFurnitureServer.planFor(level).orElseThrow().fingerprint());
            if (GEOGRAPHIC && "national".equals(System.getProperty("huntersgates.cityGeographicPlan","national"))) {
                require(geometry.siteCount()==5 && terrain.admitted(0,0),
                        "The national benchmark must admit its capital and retain five planned sites");
                var reserved = new LinkedHashMap<String,Object>();
                for (var kind : List.of(FacilityKind.ASSOCIATION, FacilityKind.HOSPITAL,
                        FacilityKind.GOVERNMENT, FacilityKind.RAIL_STATION)) {
                    var facility = facilities.facilities().stream().filter(f -> f.countryId()==0
                            && f.cityId()==0 && f.kind()==kind).findFirst().orElseThrow(
                                    () -> new IllegalStateException("No capital reservation for "+kind));
                    var door = facility.entrance();
                    var street = roads.surface(door.getX(),door.getZ()).orElseThrow(
                            () -> new IllegalStateException("No road at "+facility.id()));
                    require(facility.groundY()==street.floorY(),"Unreachable capital threshold "+facility.id());
                    reserved.put(kind.name(),Map.of("id",facility.id(),"x",door.getX(),"z",door.getZ(),
                            "ground_y",facility.groundY(),"road_y",street.floorY()));
                }
                // Road plan and footprint evidence only. Ready service and staffing are distinct.
                activeOwners.put("capital_reservations",reserved);
                var spawn=level.getSharedSpawnPos();
                activeOwners.put("shared_spawn",List.of(spawn.getX(),spawn.getY(),spawn.getZ()));
            }
        CHECKS.add(activeOwners);
            verifyActualRoadsSurface();
            if(REOPEN){
                byte[] previousBytes=Files.readAllBytes(FMLPaths.GAMEDIR.get().resolve("city-construction-native-result.json"));
                previousHash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(previousBytes));
                previous=com.google.gson.JsonParser.parseString(new String(previousBytes,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                require(previous.get("status").getAsString().equals("passed")&&previous.get("native_stop_completed").getAsBoolean()
                        &&previous.get("mode").getAsString().equals("fresh")&&previous.get("source").getAsString().equals(System.getProperty("huntersgates.cityProviderNativeSource","local")),"Real reopen requires source-matched original successful fresh completion");
                require(WorldCityServer.terrainDiagnosticsFor(level).isEmpty(),"Reopen must restore the frozen city survey without sampling it again");
                String id="";for(var check:previous.getAsJsonArray("checks"))if(check.getAsJsonObject().get("name").getAsString().equals("actual_original_hospital_constructed_and_ready"))id=check.getAsJsonObject().get("facility").getAsString();
                final String originalId=id;hospital=facilities.facilities().stream().filter(f->f.id().equals(originalId)).findFirst().orElseThrow();
                require(InfrastructureServer.isReady(level,hospital.id()),"The actually built facility must restore through the original readiness owner");
                CHECKS.add(Map.of("name","real_reopen_restores_frozen_city_construction","same_facility",hospital.id(),"resurveyed_city_terrain",false));
            }else hospital=facilities.facilities().stream().filter(f->f.kind()==FacilityKind.HOSPITAL&&!InfrastructureServer.isReady(level,f.id())).findFirst().orElseThrow(()->new IllegalStateException("Fixture has no genuinely unbuilt hospital to exercise"));
            var waterways=com.huntersandgates.transport.service.WaterwayPlan.initialize(level,facilities,false);
            var raw=planning.captureRawColumns(level).orElseThrow();
            var probe=waterways.probes().stream().min((a,b)->{
                long da=Math.abs((long)a.x()-hospital.entrance().getX())+Math.abs((long)a.z()-hospital.entrance().getZ());
                long db=Math.abs((long)b.x()-hospital.entrance().getX())+Math.abs((long)b.z()-hospital.entrance().getZ());
                int compared=Long.compare(da,db);if(compared!=0)return compared;compared=Integer.compare(a.x(),b.x());return compared==0?Integer.compare(a.z(),b.z()):compared;
            }).orElse(null);
            int rawX=probe==null?hospital.footprint().minX():probe.x(),rawZ=probe==null?hospital.footprint().minZ():probe.z();
            int loaded=level.getChunkSource().getLoadedChunksCount();
            var actual=raw.column(rawX,rawZ);
            var original=nativeGenerator.terrainDelegate().orElseThrow().getBaseColumn(rawX,rawZ,
                    net.minecraft.world.level.LevelHeightAccessor.create(level.getMinBuildHeight(),level.getHeight()),level.getChunkSource().randomState());
            int matching=0;for(int y=level.getMinBuildHeight();y<level.getMaxBuildHeight();y++)if(actual.getBlock(y).equals(original.getBlock(y)))matching++;
            require(matching==level.getHeight()&&level.getChunkSource().getLoadedChunksCount()==loaded,"Water admission must retain actual original native fluid/air columns without loading chunks");
            CHECKS.add(Map.of("name","original_native_water_columns_retained","matching_blocks",matching,"height",level.getHeight(),"waterway_probes",waterways.probes().size(),"accepted_connections",waterways.connections().size(),"waterway_fingerprint",waterways.fingerprint()));
            if(GEOGRAPHIC){
                originalBuilding=NativeOriginalBuildingProof.select(level);
                elevatedCrossing=NativeElevatedCrossingProof.select(level,hospital.entrance());
                var selected=new LinkedHashSet<net.minecraft.world.level.ChunkPos>(originalBuilding.chunks());
                selected.add(new net.minecraft.world.level.ChunkPos(elevatedCrossing.road()));
                gradeProof=NativeGeographicGradeProof.begin(level,REOPEN?previous:null);
                selected.addAll(gradeProof.chunks());geographicChunks.addAll(selected);
            }
            var box=hospital.footprint();
            for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)chunks.add(new net.minecraft.world.level.ChunkPos(x,z));
            CHECKS.add(Map.of("name",REOPEN?"facility_ready_from_actual_previous_construction":"facility_is_not_ready_from_metadata","facility",hospital.id(),"required_chunks",chunks.size()));
            if(NativeTellusTerrainPair.ENABLED)terrainPair=NativeTellusTerrainPair.begin(level,roadSample,REOPEN?previous:null);
            started=true;
            var progress=new LinkedHashMap<String,Object>();progress.put("schema",GEOGRAPHIC?4:NativeTellusTerrainPair.ENABLED?3:2);progress.put("status","in_progress");progress.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));progress.put("checks",CHECKS);
            progress.put("routes_without_connected_depot",com.huntersandgates.transport.service.RailInfrastructureServer.routesWithoutConnectedDepot(level));write(progress);
        }catch(Throwable failure){finish(event.getServer(),failure);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beginTick(ServerTickEvent.Pre event) {
        if (started && !finished && GEOGRAPHIC && event.getServer()==level.getServer())
            NationalStartupIo.tickStart();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void endTick(ServerTickEvent.Post event) {
        if (started && !finished && GEOGRAPHIC && event.getServer()==level.getServer())
            NationalStartupIo.tickEnd();
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(!started||finished||event.getServer()!=level.getServer())return;
        try{
            require(System.nanoTime()-began<1_200_000_000_000L,"Native construction component exceeded twenty real minutes");
            if(cursor<chunks.size()){
                var position=chunks.get(cursor);var chunk=level.getChunk(position.x,position.z,ChunkStatus.FULL,true);
                require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)&&chunk.getData(InfrastructureServer.GENERATION_PROOF).equals("committed"),"Native override did not commit exactly one original HG FEATURES transaction");
                require(chunk.hasData(InfrastructureServer.CHUNK_PROOF)&&chunk.getData(InfrastructureServer.CHUNK_PROOF).equals(InfrastructureServer.planFor(level).orElseThrow().fingerprint()),"A FULL chunk lacks the actual original infrastructure construction receipt");
                if(terrainPair!=null)terrainPair.observeHospitalChunk(position,REOPEN);
                cursor++;return;
            }
            if(!InfrastructureServer.isReady(level,hospital.id())){require(++waiting<=100,"Actual chunk completion never reached the original facility-ready owner");return;}
            if(geographicCursor<geographicChunks.size()){
                var position=geographicChunks.get(geographicCursor);var chunk=level.getChunk(position.x,position.z,ChunkStatus.FULL,true);
                require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)&&"committed".equals(chunk.getData(InfrastructureServer.GENERATION_PROOF)),"Geographic original building/crossing lacks normal committed FULL generation");
                if(terrainPair!=null)terrainPair.observeAdditionalProtectedChunk(position,REOPEN);
                geographicCursor++;com.mojang.logging.LogUtils.getLogger().info("HG geographic construction: original building/crossing chunk {}/{} completed",geographicCursor,geographicChunks.size());return;
            }
            int beds=0,doors=0;var box=hospital.footprint();
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            for(int y=hospital.groundY();y<=hospital.groundY()+12;y++)for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++){
                var state=level.getBlockState(new BlockPos(x,y,z));if(state.getBlock() instanceof BedBlock)beds++;if(state.getBlock() instanceof DoorBlock)doors++;
                digest.update((state.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            require(beds>=2&&doors>=2,"Actual native hospital lacks its original furnished beds/entrance");
            for(var room:hospital.rooms()){
                var center=room.center();require(level.getBlockState(center).getCollisionShape(level,center).isEmpty()&&level.getBlockState(center.above()).getCollisionShape(level,center.above()).isEmpty(),"Original facility room has no actual standing body clearance: "+room.kind());
            }
            var entrance=hospital.entrance();
            var surface=RoadConstructionServer.planFor(level).orElseThrow().surface(entrance.getX(),entrance.getZ());
            require(surface.isPresent(),"The actual facility entrance is disconnected from the original road access plan");
            String physical=java.util.HexFormat.of().formatHex(digest.digest());
            if(REOPEN)for(var check:previous.getAsJsonArray("checks"))if(check.getAsJsonObject().get("name").getAsString().equals("actual_original_hospital_constructed_and_ready"))require(check.getAsJsonObject().get("block_sha256").getAsString().equals(physical),"Actual hospital blocks changed across save/new-server reopen");
            if(firstHospitalHash==null){firstHospitalHash=physical;
            CHECKS.add(Map.of("name","actual_original_hospital_constructed_and_ready","facility",hospital.id(),"full_chunks",chunks.size(),"beds",beds,"doors",doors,"rooms",hospital.rooms().size(),"block_sha256",physical));}
            require(firstHospitalHash.equals(physical),"A late native callback changed the original hospital blocks");
            if(terrainPair!=null){
                if(!terrainPair.ready())return;
                // Re-observe the original actual asphalt and hospital after the native deferred jobs.
                var oldRoad=roadSample;int checksBefore=CHECKS.size();verifyActualRoadsSurface();
                require(roadSample.equals(oldRoad),"Native terrain retirement changed the canonical road sample");CHECKS.remove(CHECKS.size()-1);
                require(CHECKS.size()==checksBefore,"Road observation cannot replace another evidence check");
                CHECKS.add(terrainPair.verify(REOPEN?previous:null));terrainPair.close();terrainPair=null;
            }
            if(NativeConstructionTrafficTrial.ENABLED&&!trafficCompleted){
                if(trafficTrial==null)trafficTrial=NativeConstructionTrafficTrial.begin(level,REOPEN?previous:null);
                var actual=trafficTrial.tick();if(actual==null)return;
                CHECKS.add(actual);trafficTrial=null;trafficCompleted=true;
            }
            if(GEOGRAPHIC){
                addGeographicPhysicalCheck(NativeGeographicPolicyProof.observe(level));
                addGeographicPhysicalCheck(NativeGeographicWaterProof.observe(level));
                addGeographicPhysicalCheck(gradeProof.observe(level,REOPEN?previous:null));
                addGeographicPhysicalCheck(NativeOriginalBuildingProof.observe(level,originalBuilding));
                addGeographicPhysicalCheck(NativeElevatedCrossingProof.observe(level,elevatedCrossing));
            }
            finish(event.getServer(),null);
        }catch(Throwable failure){finish(event.getServer(),failure);}
    }
    private static void addGeographicPhysicalCheck(Map<String,Object> check){
        if(REOPEN){
            var matches=new ArrayList<com.google.gson.JsonObject>();
            for(var old:previous.getAsJsonArray("checks")){var row=old.getAsJsonObject();if(row.get("name").getAsString().equals(check.get("name")))matches.add(row);}
            require(matches.size()==1&&matches.getFirst().equals(new com.google.gson.Gson().toJsonTree(check)),"Actual geographic policy, native building/crossing identity, plans or physical blocks changed across new-server save/reopen: "+check.get("name"));
        }
        CHECKS.add(check);
    }
    private static void verifyActualRoadsSurface(){
        var roads=RoadConstructionServer.planFor(level).orElseThrow();var facilities=InfrastructureServer.planFor(level).orElseThrow();
        var rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElseThrow();
        var terrain=WorldCityServer.terrainFor(level).orElseThrow();
        for(var site:WorldCityServer.planFor(level).orElseThrow().sites())if(terrain.admitted(site.countryId(),site.cityId()))
            for(int z=site.centerZ()-site.radius()+8;z<=site.centerZ()+site.radius()-8;z++)
                for(int x=site.centerX()-site.radius()+8;x<=site.centerX()+site.radius()-8;x++){
                    var column=roads.surface(x,z).orElse(null);
                    if(column==null||column.shoulder()||column.slab()||column.distanceFromCenter()!=2
                            ||facilities.reservesChunk(x>>4,z>>4)||rail.reservesChunk(x>>4,z>>4))continue;
                    var at=new net.minecraft.core.BlockPos(x,column.floorY(),z);
                    // Standard native FULL generation only: no direct builder, palette override or block injection.
                    var actualChunk=level.getChunk(x>>4,z>>4);
                    require(actualChunk.hasData(RoadConstructionServer.CHUNK_PROOF)&&roads.fingerprint().equals(actualChunk.getData(RoadConstructionServer.CHUNK_PROOF))
                            &&actualChunk.hasData(InfrastructureServer.GENERATION_PROOF)&&"committed".equals(actualChunk.getData(InfrastructureServer.GENERATION_PROOF)),
                            "Actual road lane must come through the canonical committed native FEATURES transaction");
                    var state=level.getBlockState(at);var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    var property=state.getBlock().getStateDefinition().getProperty("layers");
                    require(id.equals("roads:asphalt")&&property instanceof net.minecraft.world.level.block.state.properties.IntegerProperty layers
                            &&state.getValue(layers)==16,"Actual admitted road construction must use native full-layer Roads asphalt: "+at+" "+state);
                    require(level.getBlockState(at.above()).isAir()&&level.getBlockState(at.above(2)).isAir(),"Actual native driving lane retains full body clearance");
                    roadSample=at;
                    CHECKS.add(Map.of("name","actual_native_roads_surface_constructed","sample",List.of(x,at.getY(),z),"block",id,"layers",16,
                            "head_clear",true,"policy",com.huntersandgates.transport.roads.RoadSurfacePalette.ROADS_POLICY));
                    return;
                }
        throw new IllegalStateException("No admitted finite road lane available for actual generated-block proof");
    }
    private static void write(Map<String,Object> data)throws java.io.IOException{
        Files.writeString(FMLPaths.GAMEDIR.get().resolve(REOPEN?"city-construction-reopen-result.json":"city-construction-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
    }
    private static void finish(MinecraftServer server,Throwable failure){
        if(gradeProof!=null)gradeProof.close();
        if(finished)return;finished=true;
        NationalStartupIo.tickEnd();
        var io = NationalStartupIo.stop();
        if(terrainPair!=null){terrainPair.close();terrainPair=null;}
        var trafficFailure=failure!=null&&trafficTrial!=null?trafficTrial.diagnostics():Map.<String,Object>of();
        if(trafficTrial!=null){trafficTrial.close();trafficTrial=null;}
        var data=new LinkedHashMap<String,Object>();data.put("schema",GEOGRAPHIC?4:NativeTellusTerrainPair.ENABLED?3:2);data.put("native_version","7.3.1+hg.civilization.2");data.put("mode",REOPEN?"reopen":"fresh");data.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));data.put("status",failure==null?"awaiting_native_stop":"failed");data.put("checks",CHECKS);data.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);
        data.put("startup_observation",startupObservation);
        if (GEOGRAPHIC) data.put("geographic_io",io);
        data.put("geographic_candidate",GEOGRAPHIC);
        data.put("provider_configuration_hash",CityProviderServer.bindingFor(level).map(com.huntersandgates.worldgen.provider.CityProviderBinding::configurationHash).orElse(""));
        data.put("traffic_mode",NativeConstructionTrafficTrial.ENABLED);
        data.put("traffic_corners",NativeConstructionTrafficTrial.CORNERS);
        if(!trafficFailure.isEmpty())data.put("traffic_failure_diagnostics",trafficFailure);
        data.put("routes_without_connected_depot",com.huntersandgates.transport.service.RailInfrastructureServer.routesWithoutConnectedDepot(level));
        if(REOPEN&&previousHash!=null)data.put("previous_result_sha256",previousHash);
        if(failure!=null){data.put("error",failure.toString());failure.printStackTrace();}
        try{
            if(failure==null)NativeStopEvidence.observe(server,()->{
                try{
                    net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                    var files=new TreeMap<String,String>();
                    try(var paths=Files.list(server.getWorldPath(LevelResource.ROOT).resolve("data"))){
                        for(var path:paths.filter(p->p.getFileName().toString().startsWith("huntersgates_")&&p.toString().endsWith(".dat")).toList())files.put(path.getFileName().toString(),java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))));
                    }
                    data.put("saved_owner_sha256",files);data.put("native_stop_completed",true);data.put("status","passed");data.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);write(data);
                }catch(Exception failed){failed.printStackTrace();}
            });
            write(data);
        }catch(Exception failed){failed.printStackTrace();}finally{server.halt(false);}
    }
}
