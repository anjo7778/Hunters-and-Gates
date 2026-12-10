package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Normal dedicated server: GameTestServer omits extra dimensions. Never operates on player saves. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityProviderNativeProbe {
    private static final List<Map<String,Object>> CHECKS=new ArrayList<>();
    private static final List<Map<String,Object>> MARKET_FRONTAGE_CHECKS=new ArrayList<>();
    private static MinecraftServer server;
    private static ServerLevel city;
    private static CityGenerationProvider provider;
    private static CompletableFuture<?> pending;
    private static int phase;
    private static long started;
    private static boolean finished;
    private static final List<ChunkPos> architectureTickets=new ArrayList<>();
    private static final List<ChunkPos> observedAccessChunks=new ArrayList<>();
    private static net.minecraft.world.entity.npc.Villager walker;
    private static TestHunters architectureObserver;
    private static BlockPos preparedWalkStart;
    private static List<Long> architectureReadinessChunks=List.of();
    private static Map<String,Object> architectureReadiness;
    private static int architectureReadinessObservations;
    private static net.minecraft.world.phys.Vec3 walkStart;
    private static BlockPos walkGoal,landingGoal,lastIssuedWalkTarget;
    private static final boolean STREET_ACCESS=Boolean.getBoolean("huntersgates.cityArchitectureStreetProof");
    private static BlockPos streetDoor;
    private static List<List<Integer>> streetPath=List.of();
    private static net.minecraft.world.phys.Vec3 landingArrival;
    private static boolean landingOnGround;
    private static int walkLeg,walkCursor,lastWalkInputTick;
    private static List<BlockPos> walkRoute=List.of();
    private static List<BlockPos> walkCandidates;
    private static final List<BlockPos> observedSteps=new ArrayList<>();
    private static Map<String,Object> architectureObservation;
    private static Map<String,Object> roadObservation;
    private static int walkTicks,architectureVariant;
    private static List<BlockPos> marketBedFeet=List.of();
    private static final List<Map<String,Object>> walkTrace=new ArrayList<>();
    private static final List<Map<String,Object>> nativePathDenials=new ArrayList<>();
    private static final List<String> ARCHITECTURE=List.of("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01");
    private static final long FIXTURE_SEED=9L;
    private static final ChunkPos COLD=new ChunkPos(-131,227);
    private CityProviderNativeProbe(){}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(Boolean.getBoolean("huntersgates.cityFurnishingsProof")||!Boolean.getBoolean("huntersgates.cityProviderNative")||Boolean.getBoolean("huntersgates.cityFacilityNative")||Boolean.getBoolean("huntersgates.cityCivilizationNative")||Boolean.getBoolean("huntersgates.cityConstructionNative"))return;
        server=event.getServer();started=System.nanoTime();
        try{
            require(server.isDedicatedServer(),"Provider native proof requires a normal dedicated server");
            require(Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-provider-native.marker")),"Missing isolated native-test marker");
            require(server.overworld().getChunkSource().getGenerator() instanceof FlatLevelSource,"Unselected native main world is the fixture's real flat generator");
            require(CityGenerationProviders.forWorld(server.overworld()).isEmpty()&&CityProviderServer.bindingFor(server.overworld()).isEmpty(),"The adapter must not adopt a flat native world");
            CHECKS.add(Map.of("name","unselected_native_generator_not_adopted"));
            var key=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("huntersgates",Boolean.getBoolean("huntersgates.cityArchitectureProof")?"city_architecture_native_test":"city_provider_native_test"));
            city=server.getLevel(key);require(city!=null,"The ordinary native server must load its actual CityWorld dimension");
            require(server.overworld().getSeed()==FIXTURE_SEED&&city.getSeed()==FIXTURE_SEED,
                "The reproducible native component must retain its declared seed without changing its generator settings");
            provider=CityGenerationProviders.forWorld(city).orElseThrow();
            require(!city.hasChunk(COLD.x,COLD.z),"Metadata-only target starts unloaded");provider.peekLot(city,COLD);
            require(!city.hasChunk(COLD.x,COLD.z),"Nonblocking metadata must not request chunks");
            pending=provider.planLot(city,COLD);phase=1;report("running",null);
        }catch(Throwable failure){finish(failure);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(server==null||event.getServer()!=server||finished)return;
        try{
            require(System.nanoTime()-started<180_000_000_000L,"Bounded native provider proof timed out");
            if(!pending.isDone())return;
            if(phase==1){
                @SuppressWarnings("unchecked") var planned=(java.util.Optional<CityGenerationProvider.Lot>)pending.join();
                var lot=planned.orElseThrow();
                require(!city.hasChunk(COLD.x,COLD.z),"Async native planning must not materialize a terrain chunk");
                require(provider.peekLot(city,COLD).orElseThrow().equals(lot),"Native warm snapshot agrees with native async plan");
                require(lot.id().endsWith("/lot/-131/227")&&lot.district().endsWith("/district/-14/22"),"Stable lot/district identity must use negative-coordinate floor division");
                CHECKS.add(Map.of("name","native_planning_without_chunk_generation","lot",lot.id(),"district",lot.district()));
                pending=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(city,BlockPos.ZERO,entry->entry.isRoad()&&entry.naturePercent()<.6,512,1,30_000L));phase=2;report("running",null);
            }else if(phase==2){
                @SuppressWarnings("unchecked") var found=(List<LotInfo>)pending.join();require(!found.isEmpty(),"The bounded native plan must contain an urban road");
                var lot=found.getFirst();var chunk=lot.chunk();
                roadObservation=observeSelectedRoad(lot);report("running",null);
                var snapshot=provider.peekLot(city,chunk).orElseThrow();
                require(snapshot.road()&&snapshot.nativeType().equals(lot.lotClass()),"Provider snapshot must describe the actual native road");
                long before=System.nanoTime();var full=city.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,true);
                roadObservation.put("full_chunk_wait_wall_ms",(System.nanoTime()-before)/1_000_000);
                roadObservation.put("returned_chunk",List.of(full.getPos().x,full.getPos().z));
                roadObservation.put("returned_chunk_class",full.getClass().getName());
                roadObservation.put("returned_chunk_status",full.getPersistedStatus().toString());
                roadObservation.put("stage","full_chunk_returned");
                int paved=0,clear=0;Map<String,Integer> materials=new TreeMap<>();
                Map<Integer,Map<String,Integer>> scannedLayers=new TreeMap<>();
                roadObservation.put("scanned_blocks_by_y",scannedLayers);
                for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                    boolean pavement=false,walkable=false;
                    for(int y=snapshot.streetLevel()-3;y<=snapshot.streetLevel()+4;y++){
                        var pos=new BlockPos(x,y,z);var state=city.getBlockState(pos);var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                        scannedLayers.computeIfAbsent(y,ignored->new TreeMap<>()).merge(id,1,Integer::sum);
                        boolean made=id.equals("roads:asphalt")||id.contains("concrete")||id.contains("terracotta")||id.contains("quartz")||id.equals("minecraft:white_wool");
                        if(made){materials.merge(id,1,Integer::sum);pavement=true;}
                        if(made&&city.getBlockState(pos.above()).isAir()&&city.getBlockState(pos.above(2)).isAir())walkable=true;
                    }
                    if(pavement)paved++;if(walkable)clear++;
                }
                roadObservation.put("paved_columns",paved);roadObservation.put("clear_columns",clear);
                roadObservation.put("accepted_materials",Map.copyOf(materials));roadObservation.put("stage","scan_complete");
                require(paved>=32&&clear>=32,"Native FULL road lacks physical paving/clearance: paved="+paved+", clear="+clear+", materials="+materials);
                require(materials.getOrDefault("roads:asphalt",0)>=32,"The selected city palette must physically generate native Roads asphalt");
                require(provider.peekLot(city,chunk).orElseThrow().equals(snapshot),"Generated terrain must retain its original translated native metadata");
                CHECKS.add(Map.of("name","native_full_road_blocks_and_clearance","chunk",List.of(chunk.x,chunk.z),"native_base_street_level",lot.streetLevel(),"street_level",snapshot.streetLevel(),"paved_columns",paved,"clear_columns",clear,"materials",materials,"generation_wall_ms",(System.nanoTime()-before)/1_000_000));
                if(Boolean.getBoolean("huntersgates.cityArchitectureProof")){
                    require(net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_architecture"),"Original native architecture module is required");
                    var fingerprint=provider.configurationHash(city);
                    require(provider.version().contains("adapter-6-architecture-3")&&fingerprint.matches("[0-9a-f]{64}"),"Actual native material/library identity is absent");
                    var frontagePolicy=Class.forName("com.huntersandgates.cityprovider.CityMarketFrontagePolicy").getField("POLICY").get(null);
                    require(CityMarketFrontageNativeChecks.POLICY.equals(frontagePolicy),"Selected native runtime has a different market frontage policy");
                    CHECKS.add(Map.of("name","native_architecture_material_library_identity","provider",provider.version(),"configuration",fingerprint,"frontage_policy",frontagePolicy));
                    CityMarketFrontageNativeChecks.run(MARKET_FRONTAGE_CHECKS);
                    pending=findOriginalArchitecture();
                    phase=3;report("running",null);
                }else finish(null);
            }else if(phase==3){
                @SuppressWarnings("unchecked") var found=(List<LotInfo>)pending.join();
                require(!found.isEmpty(),"The native generator did not plan an original HG building within its bound");
                prepareArchitectureWalk(found.getFirst());phase=6;report("running",null);
            }else if(phase==6){
                // FULL terrain and an observer do not certify completed native entity loading.
                // The original whole-probe deadline also covers this nonblocking preparation.
                if(!observeArchitectureReadiness())return;
                admitArchitectureWalker();phase=4;report("running",null);
            }else if(phase==4){
                walkTicks++;
                require(walker!=null&&walker.isAlive()&&!walker.isNoAi(),"Native walker must retain ordinary AI during real physics settlement");
                require(walkTicks<=200,"Native walker did not settle on the actual sidewalk: ticks="+walker.tickCount+" position="+walker.position()+" entitiesLoaded="+city.areEntitiesLoaded(walker.chunkPosition().toLong())+" entityTicking="+city.isPositionEntityTicking(walker.blockPosition()));
                if(walkTicks%20==0)com.mojang.logging.LogUtils.getLogger().info("HG_ARCHITECTURE_NATIVE_READY wait={} actorTicks={} entityLoaded={} entityTicking={} onGround={}",walkTicks,walker.tickCount,city.areEntitiesLoaded(walker.chunkPosition().toLong()),city.isPositionEntityTicking(walker.blockPosition()),walker.onGround());
                if(walker.tickCount>=2&&walker.onGround()){
                    if(STREET_ACCESS)startStreetPath();else startArchitecturePath();walkTicks=0;phase=5;report("running",null);
                }
            }else if(phase==5){
                walkTicks++;driveNativeWalkInput();
                if(walkTicks%20==1&&walker!=null){
                    var current=walker.getNavigation().getPath();
                    var diagnostic=new java.util.LinkedHashMap<String,Object>(Map.of("tick",walkTicks,"issued_target",lastIssuedWalkTarget==null?"none":lastIssuedWalkTarget.toString(),"walk_cursor",walkCursor,"walk_leg",walkLeg,"position",walker.position().toString(),"on_ground",walker.onGround(),"velocity",walker.getDeltaMovement().toString(),"wanted_y",walker.getMoveControl().getWantedY(),"brain_goal",walker.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).map(value->value.getTarget().currentBlockPosition().toString()).orElse("none"),"path",current==null?"none":current.canReach()+" index="+current.getNextNodeIndex()+"/"+current.getNodeCount()+" target="+current.getTarget()+" end="+current.getEndNode()));
                    diagnostic.put("actor_ticks",walker.tickCount);diagnostic.put("entity_ticking",city.isPositionEntityTicking(walker.blockPosition()));
                    diagnostic.put("health",walker.getHealth());diagnostic.put("hurt_time",walker.hurtTime);diagnostic.put("day_time",city.getDayTime());
                    diagnostic.put("activities",walker.getBrain().getActiveActivities().toString());
                    diagnostic.put("brain_path",walker.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH).map(value->value.getTarget().toString()).orElse("none"));
                    diagnostic.put("door_open",streetDoor==null?"not_a_street_walk":city.getBlockState(streetDoor).getOptionalValue(net.minecraft.world.level.block.DoorBlock.OPEN).map(Object::toString).orElse("missing_or_changed"));
                    diagnostic.put("native_home",walker.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME).map(Object::toString).orElse("none"));
                    diagnostic.put("last_attacker",walker.getLastHurtByMob()==null?"none":walker.getLastHurtByMob().getType().toString());walkTrace.add(diagnostic);
                }
                require(walker!=null&&walker.isAlive()&&!walker.isNoAi(),"Native building walker must remain alive with ordinary AI");
                require(walkTicks<=400,"Directed native villager did not reach the upper home within 400 real server ticks: "+walker.position()+" goal="+walkGoal+" actorTicks="+walker.tickCount+" trace="+walkTrace);
                if(walker.onGround()&&walker.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(walkGoal))<2.25&&walker.getY()>=walkGoal.getY()-.1
                        &&(walkLeg!=-1||insideGroundDoor())){
                    if(walkLeg==-1){
                        var entry=new java.util.LinkedHashMap<String,Object>();
                        entry.put("name","native_villager_reaches_original_door_from_native_road_"+ARCHITECTURE.get(architectureVariant));
                        entry.put("actor_uuid",walker.getUUID().toString());entry.put("server_ticks",walkTicks);entry.put("actor_ticks",walker.tickCount);
                        entry.put("start",List.of(walkStart.x,walkStart.y,walkStart.z));entry.put("end",List.of(walker.getX(),walker.getY(),walker.getZ()));
                        entry.put("door",List.of(streetDoor.getX(),streetDoor.getY(),streetDoor.getZ()));entry.put("goal",List.of(walkGoal.getX(),walkGoal.getY(),walkGoal.getZ()));
                        var sourceAt=BlockPos.containing(walkStart);var sourceLot=provider.peekLot(city,new ChunkPos(sourceAt)).orElseThrow();
                        String sourceBlock=BuiltInRegistries.BLOCK.getKey(city.getBlockState(sourceAt.below()).getBlock()).toString();
                        require(sourceLot.road()&&sourceBlock.equals("roads:asphalt"),"The original physical street source changed during the visit");
                        entry.put("path",streetPath);entry.put("start_road_block",sourceBlock);entry.put("native_road_lot",sourceLot.road());entry.put("native_road_id",sourceLot.id());
                        entry.put("door_block",BuiltInRegistries.BLOCK.getKey(city.getBlockState(streetDoor).getBlock()).toString());
                        var box=walker.getBoundingBox();entry.put("body_box",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ));
                        entry.put("no_ai",walker.isNoAi());entry.put("no_gravity",walker.isNoGravity());entry.put("on_ground",walker.onGround());CHECKS.add(entry);
                        startArchitecturePath();report("running",null);return;
                    }
                    if(walkLeg==0){landingArrival=walker.position();landingOnGround=walker.onGround();startRoomPath();walkLeg=1;report("running",null);return;}
                    require(walker.tickCount>=10&&walker.position().distanceToSqr(walkStart)>=25,"Actual native body movement/ticks are required");
                    var completed=new java.util.LinkedHashMap<String,Object>(Map.of("name","native_villager_enters_and_reaches_upper_home_"+ARCHITECTURE.get(architectureVariant),"server_ticks",walkTicks,"actor_ticks",walker.tickCount,"start",List.of(walkStart.x,walkStart.y,walkStart.z),"end",List.of(walker.getX(),walker.getY(),walker.getZ()),"goal",List.of(walkGoal.getX(),walkGoal.getY(),walkGoal.getZ()),"no_ai",walker.isNoAi(),"native_visitor",Map.of("profession",BuiltInRegistries.VILLAGER_PROFESSION.getKey(walker.getVillagerData().getProfession()).toString(),"adult",!walker.isBaby()),"landing_on_ground",landingOnGround,"landing_arrival",List.of(landingArrival.x,landingArrival.y,landingArrival.z)));
                    if(ARCHITECTURE.get(architectureVariant).equals("hg_market_lane_homes_01")){
                        require(marketBedFeet.size()==8,"The actual eight native bed feet must remain attributed");
                        for(var at:marketBedFeet){
                            var foot=city.getBlockState(at);
                            require(foot.is(net.minecraft.world.level.block.Blocks.LIGHT_BLUE_BED)&&foot.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.FOOT,"A generated market-lane bed disappeared during native walking: "+at);
                            var head=city.getBlockState(at.relative(foot.getValue(net.minecraft.world.level.block.BedBlock.FACING)));
                            require(head.is(foot.getBlock())&&head.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD&&head.getValue(net.minecraft.world.level.block.BedBlock.FACING)==foot.getValue(net.minecraft.world.level.block.BedBlock.FACING)&&foot.canSurvive(city,at),"An actual native market-lane bed pair is incomplete: "+at);
                        }
                        completed.put("native_intact_bed_pairs",marketBedFeet.size());completed.put("native_bed_feet",marketBedFeet.stream().map(at->List.of(at.getX(),at.getY(),at.getZ())).toList());
                    }
                    completed.put("actor_uuid",walker.getUUID().toString());completed.put("directed_input",STREET_ACCESS?"vanilla_brain_and_path_navigation":"vanilla_brain_walk_target");completed.put("autonomous_civic_job_claim",false);completed.put("native_path_denials",List.copyOf(nativePathDenials));completed.put("native_walk_trace",List.copyOf(walkTrace));CHECKS.add(completed);
                    clearArchitectureWalk();
                    if(++architectureVariant<ARCHITECTURE.size()){
                        pending=findOriginalArchitecture();phase=3;report("running",null);
                    }else finish(null);
                }
            }
        }catch(Throwable failure){finish(failure);}
    }
    /** Observe the original selection before generation; diagnostics never admit a different lot. */
    private static Map<String,Object> observeSelectedRoad(LotInfo lot){
        var observed=new java.util.LinkedHashMap<String,Object>();
        observed.put("schema",1);observed.put("stage","selected_before_full_chunk");
        observed.put("seed",city.getSeed());observed.put("dimension",city.dimension().location().toString());
        var generator=city.getChunkSource().getGenerator();
        observed.put("generator_class",generator.getClass().getName());
        if(generator instanceof CityWorldChunkGenerator nativeGenerator)observed.put("native_vanilla_terrain",nativeGenerator.vanillaTerrain());
        CityProviderServer.bindingFor(city).ifPresent(binding->observed.put("provider_binding",Map.of(
                "provider",binding.provider(),"version",binding.version(),"seed",binding.seed(),
                "dimension",binding.dimension(),"configuration",binding.configurationHash())));
        observed.put("selection",Map.of("predicate","isRoad && naturePercent < 0.6","radius_blocks",512,"limit",1,"budget_ms",30_000));
        observed.put("chunk",List.of(lot.chunk().x,lot.chunk().z));
        observed.put("lot_class",lot.lotClass());observed.put("lot_style",lot.lotStyle().toString());
        observed.put("context_class",lot.contextClass());observed.put("context_family",String.valueOf(lot.contextFamily()));
        observed.put("nature_percent",lot.naturePercent());observed.put("road_count",lot.roadCount());
        observed.put("street_level",lot.streetLevel());observed.put("requested_chunk_status","FULL");
        observed.put("scan_min_y",lot.streetLevel()-3);observed.put("scan_max_y",lot.streetLevel()+4);
        observed.put("scope","Selected lot and the original eight-layer scan only; not a search for paving outside that window.");
        return observed;
    }
    private static CompletableFuture<List<LotInfo>> findOriginalArchitecture(){
        String name=ARCHITECTURE.get(architectureVariant);
        return CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(city,BlockPos.ZERO,entry->name.equals(entry.schematicName()),1024,1,30_000L));
    }
    private static void prepareArchitectureWalk(LotInfo lot){
        walkTicks=0;observedSteps.clear();walkTrace.clear();nativePathDenials.clear();observedAccessChunks.clear();
        architectureReadinessObservations=0;
        var chunk=lot.chunk();
        for(int z=chunk.z-1;z<=chunk.z+1;z++)for(int x=chunk.x-1;x<=chunk.x+1;x++){
            if(!city.getForcedChunks().contains(ChunkPos.asLong(x,z))){city.setChunkForced(x,z,true);architectureTickets.add(new ChunkPos(x,z));}
            city.getChunk(x,z,ChunkStatus.FULL,true);observedAccessChunks.add(new ChunkPos(x,z));
        }
        int minX=(chunk.x-1)*16,minZ=(chunk.z-1)*16,y=lot.streetLevel();
        var footprint=new java.util.HashSet<Long>();
        for(int z=chunk.z-1;z<=chunk.z+1;z++)for(int x=chunk.x-1;x<=chunk.x+1;x++){
            var at=new ChunkPos(x,z);
            if(CityWorldAPI.lotAtIfPlanned(city,at.getMiddleBlockPosition(y)).map(value->lot.schematicName().equals(value.schematicName())).orElse(false))footprint.add(at.toLong());
        }
        var doors=new ArrayList<BlockPos>();var beds=new ArrayList<BlockPos>();var bedFeet=new ArrayList<BlockPos>();var census=new TreeMap<String,Integer>();
        for(int yy=y;yy<=y+17;yy++)for(int z=minZ;z<minZ+48;z++)for(int x=minX;x<minX+48;x++){
            if(!footprint.contains(ChunkPos.asLong(x>>4,z>>4)))continue;
            var at=new BlockPos(x,yy,z);var state=city.getBlockState(at);String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            if(id.equals("minecraft:polished_andesite_stairs"))observedSteps.add(at);
            if(id.equals("minecraft:polished_andesite_stairs")||id.equals("minecraft:light_blue_bed")||id.equals("minecraft:birch_door")||id.equals("minecraft:furnace")||id.equals("minecraft:barrel"))census.merge(id,1,Integer::sum);
            if(state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock&&state.getValue(net.minecraft.world.level.block.DoorBlock.HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER&&yy<=y+2
                    &&city.canSeeSky(at.relative(state.getValue(net.minecraft.world.level.block.DoorBlock.FACING),3).above()))doors.add(at);
            if(state.is(net.minecraft.world.level.block.Blocks.LIGHT_BLUE_BED)&&state.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.FOOT)bedFeet.add(at.immutable());
            if(state.getBlock() instanceof net.minecraft.world.level.block.BedBlock&&yy>=y+5)for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL){
                var beside=at.relative(direction);if(clearStanding(beside))beds.add(beside);
            }
        }
        require(census.getOrDefault("minecraft:polished_andesite_stairs",0)>=20&&census.getOrDefault("minecraft:light_blue_bed",0)>=12&&census.getOrDefault("minecraft:barrel",0)>=6&&!doors.isEmpty()&&!beds.isEmpty(),"Native original building lacks required furniture/stairs/entrance: "+census);
        if(lot.schematicName().equals("hg_market_lane_homes_01")){
            require(census.getOrDefault("minecraft:light_blue_bed",0)==16&&bedFeet.size()==8,"All eight authored market-lane bed pairs must actually generate: "+census);
            marketBedFeet=List.copyOf(bedFeet);
        }
        // Cafe/public and residential/stair entrances have different purposes.
        // Choose the actual supported entry nearest the observed native lower flight
        // before the body is spawned; never reposition an admitted actor to force a path.
        int lowestStep=observedSteps.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        doors.sort(java.util.Comparator.comparingDouble(door->observedSteps.stream().filter(at->at.getY()==lowestStep).mapToDouble(door::distSqr).min().orElseThrow()));
        architectureObservation=new java.util.LinkedHashMap<>(Map.of("schematic",lot.schematicName(),"materials",census));
        if(STREET_ACCESS){
            architectureObservation.put("selected_native_chunk",List.of(chunk.x,chunk.z));
            architectureObservation.put("observed_schematic_chunks",footprint.stream().map(ChunkPos::new).map(at->List.of(at.x,at.z)).sorted(java.util.Comparator.comparing(Object::toString)).toList());
            architectureObservation.put("observed_ground_doors",doors.stream().map(at->Map.of("position",List.of(at.getX(),at.getY(),at.getZ()),"facing",city.getBlockState(at).getValue(net.minecraft.world.level.block.DoorBlock.FACING).toString())).toList());
            architectureObservation.put("native_access_perimeter",observeNativeAccessPerimeter(footprint));
            var preparedRoads=new ArrayList<List<Integer>>();
            for(var at:nativeAccessPerimeter(footprint)){
                if(!provider.peekLot(city,at).map(CityGenerationProvider.Lot::road).orElse(false))continue;
                if(!city.getForcedChunks().contains(at.toLong())){city.setChunkForced(at.x,at.z,true);architectureTickets.add(at);}
                city.getChunk(at.x,at.z,ChunkStatus.FULL,true);
                if(!observedAccessChunks.contains(at))observedAccessChunks.add(at);
                preparedRoads.add(List.of(at.x,at.z));
            }
            architectureObservation.put("actual_native_perimeter_roads_prepared",List.copyOf(preparedRoads));
        }
        walker=net.minecraft.world.entity.EntityType.VILLAGER.create(city);require(walker!=null,"Actual native villager factory is unavailable");
        for(var door:doors){
            var facing=city.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.FACING);
            var start=STREET_ACCESS?nativeRoadStart(door):door.relative(facing,2);
            if(start==null||!clearStanding(start))continue;
            if(STREET_ACCESS){
                require(city.getBlockState(start.below()).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("roads","asphalt"))),"The actual start is no longer native Roads asphalt");
                streetDoor=door;
            }
            architectureObserver=TestHunters.observerInLevel(city,start);
            preparedWalkStart=start.immutable();walkCandidates=List.copyOf(beds);
            architectureReadinessChunks=observedAccessChunks.stream().map(ChunkPos::toLong).toList();
            architectureReadiness=new java.util.LinkedHashMap<>(Map.of("schema",1,"start",List.of(start.getX(),start.getY(),start.getZ()),
                    "prepared_chunks",observedAccessChunks.stream().map(at->List.of(at.x,at.z)).toList(),
                    "history","first_and_latest","clock_scope","original_whole_probe","actor_admitted",false));
            architectureObservation.put("entrance",List.of(door.getX(),door.getY(),door.getZ()));
            var exterior=door.relative(facing,3).above();
            architectureObservation.put("entrance_facing",facing.toString());architectureObservation.put("entrance_exterior_sample",List.of(exterior.getX(),exterior.getY(),exterior.getZ()));
            architectureObservation.put("entrance_sky_visible",city.canSeeSky(exterior));architectureObservation.put("entrance_native_block",BuiltInRegistries.BLOCK.getKey(city.getBlockState(door).getBlock()).toString());
            observeArchitectureReadiness();
            return;
        }
        throw new IllegalStateException("No actual supported native sidewalk beside original entrance: "+lot.schematicName());
    }
    /** Observe only the already-prepared chunks; never requests chunks or changes native visibility. */
    private static boolean observeArchitectureReadiness(){
        boolean ready=NativeFixtureReadiness.ready(city,architectureReadinessChunks,preparedWalkStart.getY());
        var observation=Map.<String,Object>of("observation",++architectureReadinessObservations,"ready",ready,
                "native_state",NativeFixtureReadiness.describe(city,architectureReadinessChunks,preparedWalkStart.getY(),started));
        architectureReadiness.putIfAbsent("first",observation);architectureReadiness.put("latest",observation);
        architectureReadiness.put("observations",architectureReadinessObservations);
        architectureReadiness.put("intermediate_observations_omitted",Math.max(0,architectureReadinessObservations-2));
        architectureObservation.put("native_readiness",Map.copyOf(architectureReadiness));
        return ready;
    }
    private static void admitArchitectureWalker(){
        walker.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(preparedWalkStart));
        walker.finalizeSpawn(city,city.getCurrentDifficultyAt(preparedWalkStart),net.minecraft.world.entity.MobSpawnType.COMMAND,null);walker.setPersistenceRequired();
        // A directed visitor has no job assignment. Use vanilla's nonworking
        // adult profession so job-site acquisition cannot replace its visit.
        // Ordinary brain, body, gravity, door handling and tick budgets remain.
        walker.setVillagerData(walker.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.NITWIT));
        walker.refreshBrain(city); // Vanilla reinitialization for the selected initial profession, before admission.
        require(city.addFreshEntity(walker),"Actual native walker world admission failed");
        walkStart=walker.position();architectureReadiness.put("actor_admitted",true);
        architectureObservation.put("native_readiness",Map.copyOf(architectureReadiness));
    }
    private static net.minecraft.world.level.pathfinder.Path exactNativePath(BlockPos goal){
        // A directed task retires its previous navigation before planning; createPath
        // is stateful and may otherwise return an unrelated existing cached path.
        walker.getNavigation().stop();var path=walker.getNavigation().createPath(goal,0);
        if(path==null||!path.canReach()||path.getEndNode()==null||!goal.equals(path.getTarget())
                ||path.getEndNode().x!=goal.getX()||path.getEndNode().y!=goal.getY()||path.getEndNode().z!=goal.getZ())return null;
        return path;
    }
    private static List<List<Integer>> pathNodes(net.minecraft.world.level.pathfinder.Path path){
        var nodes=new ArrayList<List<Integer>>();
        for(int i=0;i<path.getNodeCount();i++){var node=path.getNode(i);nodes.add(List.of(node.x,node.y,node.z));}
        return List.copyOf(nodes);
    }
    private static void issueNativeWalk(BlockPos goal,net.minecraft.world.level.pathfinder.Path path){
        walkGoal=goal;walkCursor=0;lastWalkInputTick=-10;
        var route=new ArrayList<BlockPos>();for(int i=0;i<path.getNodeCount();i++){var at=path.getNode(i);route.add(new BlockPos(at.x,at.y,at.z));}
        walkRoute=List.copyOf(route);walker.getNavigation().stop();driveNativeWalkInput();
    }
    /** Same ordinary Brain walk-input pattern as the native layered-road fixture.
     * The caller supplies nearby nodes from the exact native path; no body motion,
     * flags, activity lists, native path budget or elapsed clock is changed. */
    private static void driveNativeWalkInput(){
        if(walker==null||walkRoute.isEmpty())return;
        if(STREET_ACCESS){
            // This fixture qualifies physical route following, not autonomous task selection.
            // Submit the actual native-computed path through the same navigation owner
            // used by normal goals. Native Brain door handling and body physics keep ticking.
            lastIssuedWalkTarget=walkGoal;
            var current=walker.getNavigation().getPath();
            boolean atGoal=walker.onGround()&&walker.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(walkGoal))<2.25
                    &&walker.getY()>=walkGoal.getY()-.1&&(walkLeg!=-1||insideGroundDoor());
            if(!atGoal&&walker.onGround()&&(current==null||!current.canReach()||!walkGoal.equals(current.getTarget()))&&walkTicks-lastWalkInputTick>=10){
                require(walker.getLastHurtByMob()==null&&walker.hurtTime==0,"Directed route qualification must not override a native emergency");
                lastWalkInputTick=walkTicks;
                var path=exactNativePath(walkGoal);
                if(path==null){nativePathDenials.add(Map.of("tick",walkTicks,"position",walker.position().toString(),"goal",walkGoal.toString(),"reason","no_complete_native_path_at_current_grounded_pose"));return;}
                walker.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,new net.minecraft.world.entity.ai.memory.WalkTarget(walkGoal,1.0F,0));
                walker.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH,path);
                if(!walker.getNavigation().moveTo(path,1.0D))nativePathDenials.add(Map.of("tick",walkTicks,"position",walker.position().toString(),"goal",walkGoal.toString(),"reason","native_navigation_declined_its_computed_path"));
                lastWalkInputTick=walkTicks;
            }
            return;
        }
        int before=walkCursor;
        for(int i=walkCursor;i<=Math.min(walkCursor+6,walkRoute.size()-1);i++)
            if(walker.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(walkRoute.get(i)))<=1.5625)walkCursor=i;
        if(before!=walkCursor||walkTicks-lastWalkInputTick>=10){
            var next=walkRoute.get(Math.min(walkCursor+3,walkRoute.size()-1));
            lastIssuedWalkTarget=next;walker.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,new net.minecraft.world.entity.ai.memory.WalkTarget(next,1.0F,0));
            lastWalkInputTick=walkTicks;
        }
    }
    private static List<ChunkPos> nativeAccessPerimeter(java.util.Set<Long> footprint){
        var chunks=footprint.stream().map(ChunkPos::new).toList();require(!chunks.isEmpty(),"Observed original schematic cells are required");
        int minX=chunks.stream().mapToInt(at->at.x).min().orElseThrow(),maxX=chunks.stream().mapToInt(at->at.x).max().orElseThrow();
        int minZ=chunks.stream().mapToInt(at->at.z).min().orElseThrow(),maxZ=chunks.stream().mapToInt(at->at.z).max().orElseThrow();
        require(maxX-minX<=2&&maxZ-minZ<=2,"Access observation must retain its original bounded footprint");
        var positions=new ArrayList<ChunkPos>();
        for(int z=minZ-1;z<=maxZ+1;z++)for(int x=minX-1;x<=maxX+1;x++)positions.add(new ChunkPos(x,z));
        return List.copyOf(positions);
    }
    /** Source-scoped metadata observation only: do not load or generate any perimeter chunk. */
    private static List<Map<String,Object>> observeNativeAccessPerimeter(java.util.Set<Long> footprint){
        var rows=new ArrayList<Map<String,Object>>();
        for(var at:nativeAccessPerimeter(footprint)){
            var metadata=provider.peekLot(city,at);var row=new java.util.LinkedHashMap<String,Object>();
            row.put("chunk",List.of(at.x,at.z));row.put("already_loaded",city.hasChunk(at.x,at.z));row.put("observed_schematic",footprint.contains(at.toLong()));
            row.put("planned",metadata.isPresent());metadata.ifPresent(value->{row.put("native_type",value.nativeType());row.put("native_road",value.road());row.put("native_id",value.id());});rows.add(row);
        }
        return List.copyOf(rows);
    }
    /** Read only the scene's actually generated native chunks; metadata alone cannot supply pavement. */
    private static BlockPos nativeRoadStart(BlockPos door){
        var positions=new ArrayList<BlockPos>();
        for(var chunk:observedAccessChunks){
            require(city.hasChunk(chunk.x,chunk.z),"The bounded access footprint must already be loaded");
            if(!provider.peekLot(city,chunk).map(CityGenerationProvider.Lot::road).orElse(false))continue;
            for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                var stand=new BlockPos(x,city.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z);
                double horizontal=(double)(x-door.getX())*(x-door.getX())+(double)(z-door.getZ())*(z-door.getZ());
                if(horizontal<64||horizontal>24*24||!clearStanding(stand))continue;
                if(BuiltInRegistries.BLOCK.getKey(city.getBlockState(stand.below()).getBlock()).toString().equals("roads:asphalt"))positions.add(stand);
            }
        }
        return positions.stream().min(java.util.Comparator.comparingDouble(door::distSqr)).orElse(null);
    }
    private static boolean insideGroundDoor(){
        if(!walker.blockPosition().equals(walkGoal))return false;
        var box=walker.getBoundingBox();int dx=walkGoal.getX()-streetDoor.getX(),dz=walkGoal.getZ()-streetDoor.getZ();
        if(dx<0)return box.maxX<=streetDoor.getX();if(dx>0)return box.minX>=streetDoor.getX()+1;
        if(dz<0)return box.maxZ<=streetDoor.getZ();return dz>0&&box.minZ>=streetDoor.getZ()+1;
    }
    private static void startStreetPath(){
        var facing=city.getBlockState(streetDoor).getValue(net.minecraft.world.level.block.DoorBlock.FACING);
        var inside=streetDoor.relative(facing.getOpposite());
        require(clearStanding(inside),"Original entrance must have real inside support and headroom");
        var path=exactNativePath(inside);
        require(path!=null&&path.getNodeCount()>=8,"No exact native path from the actual road to the original entrance");
        streetPath=pathNodes(path);issueNativeWalk(inside,path);walkLeg=-1;
    }
    private static void startArchitecturePath(){
        int upperY=walkCandidates.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        for(var stair:observedSteps){
            var landing=stair.above();if(landing.getY()!=upperY)continue;
            var path=exactNativePath(landing);if(path==null||path.getNodeCount()<8)continue;
            landingGoal=landing;walkLeg=0;issueNativeWalk(landing,path);
            var observation=new java.util.LinkedHashMap<String,Object>(architectureObservation);
            observation.put("initial_path_nodes",path.getNodeCount());observation.put("native_initial_path",pathNodes(path));
            observation.put("landing_goal",List.of(landing.getX(),landing.getY(),landing.getZ()));
            observation.put("ground_settlement_actor_ticks",walker.tickCount);architectureObservation=observation;
            return;
        }
        throw new IllegalStateException("No exact native route from the actual entrance to the observed upper landing: "+architectureObservation);
    }
    private static void startRoomPath(){
        for(var goal:walkCandidates.stream().filter(at->at.getY()==landingGoal.getY()).sorted(java.util.Comparator.comparingDouble(at->at.distSqr(landingGoal))).toList()){
            var path=exactNativePath(goal);if(path==null)continue;
            issueNativeWalk(goal,path);
            var observation=new java.util.LinkedHashMap<String,Object>(architectureObservation);
            observation.put("name","native_original_building_blocks_and_access_path_"+ARCHITECTURE.get(architectureVariant));
            observation.put("native_path_nodes",((Number)observation.get("initial_path_nodes")).intValue()+path.getNodeCount());
            observation.put("native_path_end",List.of(path.getEndNode().x,path.getEndNode().y,path.getEndNode().z));
            observation.put("native_room_path",pathNodes(path));observation.put("goal",List.of(goal.getX(),goal.getY(),goal.getZ()));CHECKS.add(Map.copyOf(observation));
            return;
        }
        throw new IllegalStateException("Actual upstairs landing has no native route to an upper room: "+walker.position()+" onGround="+walker.onGround()+" velocity="+walker.getDeltaMovement()+" trace="+walkTrace);
    }
    private static boolean clearStanding(BlockPos at){
        return city.getBlockState(at).isAir()&&city.getBlockState(at.above()).isAir()&&!city.getBlockState(at.below()).getCollisionShape(city,at.below()).isEmpty();
    }
    private static void clearArchitectureWalk(){
        if(walker!=null){walker.discard();walker=null;}
        if(architectureObserver!=null){architectureObserver.close();architectureObserver=null;}
        if(city!=null)for(var chunk:architectureTickets)city.setChunkForced(chunk.x,chunk.z,false);
        architectureTickets.clear();observedAccessChunks.clear();marketBedFeet=List.of();streetDoor=null;streetPath=List.of();
        preparedWalkStart=null;architectureReadinessChunks=List.of();architectureReadiness=null;
    }
    private static void finish(Throwable failure){
        finished=true;clearArchitectureWalk();
        try{
            report(failure==null?"passed":"failed",failure);
            if(failure!=null)com.mojang.logging.LogUtils.getLogger().error("HG_CITY_PROVIDER_NATIVE_FAILED",failure);
            else com.mojang.logging.LogUtils.getLogger().info("HG_CITY_PROVIDER_NATIVE_PASSED: {} native component checks",CHECKS.size());
        }finally{if(server!=null)server.halt(false);}
    }
    private static void report(String status,Throwable failure){
        try{
            var data=new java.util.LinkedHashMap<String,Object>();data.put("schema",1);data.put("status",status);data.put("street_access_mode",STREET_ACCESS);data.put("scope","native provider component only; not whole-city/NPC/transport/performance acceptance");
            data.put("fixture_seed",FIXTURE_SEED);data.put("native_seed",city==null?null:city.getSeed());
            data.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));data.put("updated_utc",Instant.now().toString());data.put("elapsed_ms",(System.nanoTime()-started)/1_000_000);data.put("checks",List.copyOf(CHECKS));
            if(Boolean.getBoolean("huntersgates.cityArchitectureProof"))data.put("market_frontage",Map.of("schema",1,"policy",CityMarketFrontageNativeChecks.POLICY,"checks",List.copyOf(MARKET_FRONTAGE_CHECKS)));
            if(architectureObservation!=null)data.put("architecture_observation",architectureObservation);
            if(roadObservation!=null)data.put("road_observation",roadObservation);
            if(failure!=null)data.put("error",failure.toString());
            Files.writeString(FMLPaths.GAMEDIR.get().resolve("city-provider-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
        }catch(Exception writeFailure){throw new IllegalStateException("Cannot preserve native provider proof",writeFailure);}
    }
}
