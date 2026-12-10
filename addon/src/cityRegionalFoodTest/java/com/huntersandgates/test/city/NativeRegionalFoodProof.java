package com.huntersandgates.test.city;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.food.*;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.roads.NativeStreetStrip.Point;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.worldgen.provider.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Separate opt-in normal dedicated process; excluded from production jars.
 * The original CityWorld generator owns every native parking, road and retail
 * block. The actual original Food queue builds all nineteen normal premises.
 * Finite initial beds occupy only original empty supported HouseLot cells.
 * Existing native registration, normal hiring, observed walking and actual
 * funded wages supply the original receiver; no employee fields are assigned. */
@Mod(value="huntersgates_regional_food_test",dist=Dist.DEDICATED_SERVER)
public final class NativeRegionalFoodProof {
    private static NativeRegionalFoodProof active;
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    private static final String DISTRICT="regional_native";
    private static final int MAX_CHUNKS=144,MAX_ATTEMPTS=64,HOLD_TICKS=40;
    private final String phase=System.getProperty("huntersgates.regionalFoodPhase","");
    private final String source=System.getProperty("huntersgates.regionalFoodSource","");
    private final String commodityMode=System.getProperty("huntersgates.regionalFoodCommodity","food");
    private final String metadataOnlyValue=System.getProperty("huntersgates.regionalFoodMetadataOnly","false");
    private final boolean metadataOnly=metadataOnlyValue.equals("true");
    private final String reportPhase=metadataOnly?"metadata":phase;
    private final String session=UUID.randomUUID().toString(),startedUtc=Instant.now().toString();
    private final Path directory=FMLPaths.GAMEDIR.get();
    private final List<String> checks=new ArrayList<>();
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final List<NativeParkingEndpoint> parking=new ArrayList<>();
    private final Set<NativeParkingEndpoint> sourceParking=new HashSet<>();
    private final List<NativeStorefrontEndpoint> storefronts=new ArrayList<>();
    private NativeStorefrontEndpoint home;
    private RegionalFoodEmployeeFixture originalEmployee;
    private int homeObservations,homeObserverCalls;
    private final List<Map<String,Object>> homeAttempts=new ArrayList<>(),homeFurniture=new ArrayList<>();
    private record MeasuredScene(NativeParkingEndpoint source,NativeParkingEndpoint destination,
            NativeStorefrontEndpoint shop,FoodSavedData.District district,RoadVehicleRoute.Path road) {}
    private final List<MeasuredScene> measuredScenes=new ArrayList<>();
    private MeasuredScene activeScene;
    private int sceneCaseCursor;
    private boolean measuredAllocation,sceneSelected;
    private final Map<BlockPos,FoodDistrictBuilder.Approval> districtPreflights=new HashMap<>();
    private final List<Map<String,Object>> sceneAdmissions=new ArrayList<>();
    private List<ChunkPos> probeChunks=List.of();
    private Set<ChunkPos> frozenScene=Set.of();
    private final Set<ChunkPos> physicalProbes=new LinkedHashSet<>();
    private boolean observingPhysicalQuery,physicalProbeOverflow;
    private long physicalChunkQueries;
    private final List<NativeRegionalParkingCandidates.Candidate> candidates=new ArrayList<>();
    private final List<Map<String,Object>> parkingAttempts=new ArrayList<>();
    private final List<Map<String,Object>> placementFailures=new ArrayList<>(),pedestrianSteps=new ArrayList<>(),storefrontAttempts=new ArrayList<>();
    private final List<Map<String,Object>> deliveries=new ArrayList<>();
    private final Map<String,String> initialNativeScenes=new LinkedHashMap<>(),startupOwners=new LinkedHashMap<>();
    private final Map<String,Object> observations=new LinkedHashMap<>(),closure=new LinkedHashMap<>();
    private MinecraftServer server;private ServerLevel level;private CityGenerationProvider provider;
    private InfrastructurePlan plan;private InfrastructurePlan.Facility origin,destination,store;
    private ChunkPos preferredSource,preferredDestination,preferredStorefront;
    private FoodSavedData.District district;private FoodDistrictPlan.Site warehouse;
    private CompletableFuture<?> pending;private ProofPlayer owner,observer;
    private NativeRegionalFoodJourney journey;private JsonObject prior,priorStop;
    private NativeRegionalReceiverObservation receiverPublication;
    private UUID receiver,ownerId,observerId;private String runId;
    private BlockPos obstruction;
    private long started,wageBefore,reopenedWaitStarted;private int stage,cursor,attempts,holdTicks,settleTicks,reportedStage=-1,receiverPublications;
    private boolean finished,passed,receiverPublicationTransferred,metadataComplete;

    public NativeRegionalFoodProof(){
        require(Set.of("fresh","reopen").contains(phase),"Regional native phase must be fresh or reopen");
        require(source.equals("local")||source.matches("[a-f0-9]{40}"),"Regional native source is unavailable");
        require(Set.of("food","paper","book").contains(commodityMode),"Regional commodity mode must be food, paper or book");
        require(Set.of("true","false").contains(metadataOnlyValue),"Regional metadata-only diagnostic must be true or false");
        require(!metadataOnly||phase.equals("fresh"),"Regional metadata-only discovery cannot reopen or qualify acceptance");
        NeoForge.EVENT_BUS.addListener(this::aboutToStart);NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::stopped);
        active=this;
    }
    /** The test-only mixin observes the original read-only approval return.
     * It cannot replace the result, commission the queue or issue stock. */
    public static void observeOriginalCommissioning(ServerLevel level,FoodDistrictPlan plan,FoodDistrictBuilder.Approval approval){
        var proof=active;
        if(proof==null||proof.finished||!proof.phase.equals("fresh")||proof.level!=level||proof.district==null
                ||!proof.district.fingerprint.equals(plan.fingerprint()))return;
        var owner=FoodRuntime.existingData(level.getServer());if(owner==null)return;
        var queued=owner.districts().stream().filter(d->d.id.equals(DISTRICT)).findFirst().orElse(null);
        if(queued==null)return;
        var row=new LinkedHashMap<String,Object>();row.put("approved",approval.allowed());row.put("reason",approval.reason());
        row.put("fingerprint",plan.fingerprint());row.put("sites",plan.sites().size());row.put("placements",plan.placements().size());
        row.put("queue_cursor",queued.nextBlock);row.put("commissioned",queued.commissioned);row.put("tick",level.getGameTime());
        row.put("bootstrap_absent",plan.sites().stream().allMatch(s->owner.economy().business(s.id())==null));
        proof.observations.put("original_pre_bootstrap_approval",row);
    }
    /** Records successful original callbacks without supplying or changing
     * their result. Body observations are taken before the caller can unload. */
    public static void observeOriginalCarrierHandoff(ServerLevel level,TransportState.Trip trip,UUID vehicle,String leg,boolean accepted){
        var proof=active;
        if(!accepted||proof==null||proof.finished||proof.level!=level||proof.journey==null)return;
        proof.journey.observeHandoff(trip,vehicle,leg);
    }
    /** Observe the actual original transient-view publication before physics.
     * This callback never creates a body or changes its pose. */
    public static void observeOriginalReceiverPublication(ServerLevel level,CityLifeState.Civilian person,BlockPos spawn,
            net.minecraft.world.entity.npc.Villager body){
        var proof=active;
        if(proof==null||proof.finished||!proof.phase.equals("reopen")||proof.level!=level||body==null
                ||proof.receiver==null||!proof.receiver.equals(person.id()))return;
        proof.receiverPublications++;
        if(proof.receiverPublication==null)proof.receiverPublication=new NativeRegionalReceiverObservation(level,person,spawn,body);
    }
    /** Test-only read observation. Failed/unloaded native queries consume the
     * same scene ledger as a successful physical observation. No return value,
     * ticket, load request or native acceptance result is changed here. */
    public static void observeOriginalChunkQuery(ServerLevel level,int x,int z){
        if(level==null||!level.getServer().isSameThread())return;
        var proof=active;if(proof==null||proof.finished||proof.level!=level||!proof.observingPhysicalQuery)return;
        proof.physicalChunkQueries++;
        var cp=new ChunkPos(x,z);
        if(!proof.physicalProbes.contains(cp)){
            if(proof.physicalProbes.size()>=MAX_CHUNKS){
                if(!proof.physicalProbeOverflow)proof.observations.put("first_excess_physical_probe",List.of(x,z));
                proof.physicalProbeOverflow=true;
            }
            else proof.physicalProbes.add(cp);
        }
    }
    private <T>T physical(java.util.function.Supplier<T> query){
        require(server.isSameThread(),"Explicit native physical observation must remain on the server thread");
        boolean previous=observingPhysicalQuery;observingPhysicalQuery=true;
        try{return query.get();}finally{
            observingPhysicalQuery=previous;
            observations.put("physical_query_chunks",physicalProbes.stream().map(c->List.of(c.x,c.z)).toList());
            observations.put("physical_chunk_query_observations",physicalChunkQueries);
            require(!physicalProbeOverflow,"Native physical probes exceeded the single144-chunk scene ledger");
            if(!frozenScene.isEmpty())require(frozenScene.containsAll(physicalProbes),
                    "A native physical observation escaped the frozen regional scene");
        }
    }
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
    private static JsonObject read(Path file)throws Exception{
        require(Files.isRegularFile(file)&&!Files.isSymbolicLink(file)&&Files.size(file)<8*1024*1024,"Missing bounded native report "+file);
        return JSON.fromJson(Files.readString(file),JsonObject.class);
    }
    private void aboutToStart(ServerAboutToStartEvent event){
        server=event.getServer();started=System.nanoTime();
        try{
            runId=Files.readString(directory.resolve("regional-food-fixture.marker")).strip();UUID.fromString(runId);
            require(!Files.exists(directory.resolve("regional-food-"+reportPhase+".json")),"Preserve the previous native phase report");
            if(metadataOnly)require(!Files.exists(directory.resolve("regional-food-metadata-stopped.json")),"Preserve the previous metadata stop receipt");
            var sourceManifest=read(directory.resolve("regional-food-source.json"));
            require(source.equals(sourceManifest.get("source").getAsString()),"Native source manifest differs from this process");
            require(commodityMode.equals(sourceManifest.get("commodity_mode").getAsString()),"Native commodity mode differs from its prepared source manifest");
            var preparedMetadata=sourceManifest.get("metadata_only");
            require(preparedMetadata==null||preparedMetadata.isJsonPrimitive()&&preparedMetadata.getAsJsonPrimitive().isBoolean(),
                    "Native metadata-only manifest flag must be Boolean");
            require(metadataOnly==(preparedMetadata!=null&&preparedMetadata.getAsBoolean()),
                    "Native metadata-only mode differs from its prepared source manifest");
            if(phase.equals("reopen")){
                prior=read(directory.resolve("regional-food-fresh.json"));priorStop=read(directory.resolve("regional-food-fresh-stopped.json"));
                require(prior.get("status").getAsString().equals("passed")&&priorStop.get("status").getAsString().equals("passed")
                                &&source.equals(prior.get("source").getAsString())&&runId.equals(prior.get("run_id").getAsString())
                                &&commodityMode.equals(prior.get("commodity_mode").getAsString())
                                &&ProcessHandle.current().pid()!=prior.get("process_id").getAsLong()
                                &&!session.equals(prior.get("session").getAsString()),
                        "Regional reopen requires the distinct stopped process and its unchanged original world");
                require(hash(directory.resolve("regional-food-fresh.json")).equals(priorStop.get("report_sha256").getAsString()),
                        "The original pre-stop observations changed");
                for(var entry:priorStop.getAsJsonObject("owners_sha256").entrySet()){
                    String actual=hash(world().resolve(entry.getKey()));
                    require(actual.equals(entry.getValue().getAsString()),"An original saved owner changed before native reopening: "+entry.getKey());
                    startupOwners.put(entry.getKey(),actual);
                }
                checks.add("original_owner_bytes_verified_before_native_load");checks.add("distinct_normal_process");
            }
        }catch(Exception failure){throw new IllegalStateException("Native regional startup evidence rejected",failure);}
    }
    private void started(ServerStartedEvent event){
        if(event.getServer()!=server)return;level=server.overworld();
        try{
            require(server.isDedicatedServer()&&CityWorldAPI.isCityWorld(level),"Regional proof requires the real dedicated CityWorld generator");
            provider=CityProviderServer.publishedProvider(level).orElseThrow();
            var binding=CityProviderServer.bindingFor(level).orElseThrow();
            require(binding.provider().equals("huntersgates:cityworld")&&binding.seed()==9&&!ModernWorldServer.enabled(level),
                    "The ordinary original CityWorld provider must own the scene");
            if(phase.equals("fresh")){
                require(InfrastructureServer.planFor(level).isEmpty()&&FoodRuntime.data(server).districts().isEmpty(),
                        "Fresh regional world already contains commissioned owners");
                int loaded=level.getChunkSource().getLoadedChunksCount();var forced=new HashSet<>(level.getForcedChunks());
                require(NativeParkingObservation.observe(level,new Point(120_000,-120_000),new Point(120_016,-120_000)).isEmpty()
                                &&NativeStorefrontObservation.observe(level,7500,-7500).isEmpty()
                                &&loaded==level.getChunkSource().getLoadedChunksCount()&&forced.equals(new HashSet<>(level.getForcedChunks())),
                        "Cold inspection requested chunks or created a native endpoint");
                checks.add("cold_observation_requested_no_chunks_or_tickets");
                pending=CompletableFuture.supplyAsync(()->NativeRegionalFoodScenePlanner.discover(level));stage=0;
            }else{
                for(var value:prior.getAsJsonArray("chunks")){var pair=value.getAsJsonArray();chunks.add(new ChunkPos(pair.get(0).getAsInt(),pair.get(1).getAsInt()));}
                require(chunks.size()==MAX_CHUNKS&&new HashSet<>(chunks).size()==MAX_CHUNKS,"Saved regional chunk bound changed");
                frozenScene=Set.copyOf(chunks);physicalProbes.addAll(chunks);
                plan=InfrastructureServer.planFor(level).orElseThrow();
                require(plan.fingerprint().equals(prior.get("infrastructure").getAsString()),"Original regional infrastructure identity changed");
                origin=plan.facility(prior.get("origin").getAsString()).orElseThrow();destination=plan.facility(prior.get("destination_parking").getAsString()).orElseThrow();
                store=plan.facility(prior.get("store").getAsString()).orElseThrow();
                home=plan.facility(prior.get("home").getAsString()).orElseThrow().storefront();
                require(home!=null&&home.use() instanceof NativeBuildingUse.Home
                                &&CityLifeService.state(server).nativeHomeFounded(home.facilityId()),
                        "The same original native receiver household did not restore");
                district=FoodRuntime.data(server).districts().stream().filter(d->d.id.equals(DISTRICT)).findFirst().orElseThrow();
                warehouse=district.plan().sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
                receiver=UUID.fromString(prior.get("receiver").getAsString());ownerId=UUID.fromString(prior.get("owner").getAsString());observerId=UUID.fromString(prior.get("observer").getAsString());
                for(var item:prior.getAsJsonArray("deliveries"))deliveries.add(JSON.fromJson(item,LinkedHashMap.class));
                var at=prior.getAsJsonObject("closure").getAsJsonArray("block");obstruction=new BlockPos(at.get(0).getAsInt(),at.get(1).getAsInt(),at.get(2).getAsInt());
                closure.putAll(JSON.fromJson(prior.getAsJsonObject("closure"),LinkedHashMap.class));
                stage=1;
            }
        }catch(Throwable failure){finish(failure);}
    }

    @SuppressWarnings("unchecked") private void tick(ServerTickEvent.Post event){
        if(server!=event.getServer()||level==null||finished)return;
        try{
            if(reportedStage!=stage||level.getGameTime()%400==0){
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_REGIONAL_FOOD_PROGRESS phase={} stage={} loaded={} attempts={} completed={} tick={}",
                        phase,stage,cursor,attempts,deliveries.size(),level.getGameTime());reportedStage=stage;
            }
            require(System.nanoTime()-started<1_200_000_000_000L,"Native regional proof exceeded its20-minute bound at stage "+stage);
            if(!frozenScene.isEmpty())require(chunks.size()==MAX_CHUNKS&&frozenScene.equals(new HashSet<>(chunks)),
                    "The frozen regional scene ledger changed after physical allocation");
            if(owner!=null)owner.acknowledge();if(observer!=null)observer.acknowledge();
            if(originalEmployee!=null&&stage<=4)originalEmployee.observe();
            require(receiverPublications<=1,"Original receiver was republished repeatedly in the loaded cold scene");
            if(receiverPublication!=null&&!receiverPublicationTransferred)receiverPublication.observe(level);
            if(stage==0){
                if(!pending.isDone())return;var selection=(NativeRegionalFoodScenePlanner.Selection)pending.join();pending=null;
                observations.put("metadata_scene_selection",selection.observations());
                preferredSource=selection.source();preferredDestination=selection.destination();preferredStorefront=selection.storefront();
                if(metadataOnly){finishMetadata(selection,null);return;}
                // The normal nineteen-site Food plan needs its full footprint.
                // Existing parking-only 49-chunk acceptance is unchanged.
                chunks.addAll(selection.chunks());probeChunks=List.copyOf(chunks);physicalProbes.addAll(chunks);
                require(!chunks.isEmpty()&&chunks.size()<=MAX_CHUNKS&&new HashSet<>(chunks).size()==chunks.size(),
                        Objects.toString(selection.observations().get("failure"),
                                "No bounded native metadata neighborhood contains a chargeable endpoint and road probe"));stage=1;
            }else if(stage==1){
                if(cursor==chunks.size()){
                    if(chunks.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(80))))return;
                    if(phase.equals("reopen")){cursor=0;prepareReopened();stage=10;}
                    else if(!measuredAllocation){cursor=0;candidates();stage=2;}
                    else if(!sceneSelected){
                        if(selectScene()){sceneSelected=true;freezeSelectedScene();}
                        else reserveNextMeasuredScene();
                    }else{selectOriginalResidence();commission();stage=3;}return;
                }
                var cp=chunks.get(cursor);
                if(pending==null){pending=provider.planLot(level,cp);return;}
                if(!pending.isDone())return;pending.join();pending=null;cursor++;
                level.setChunkForced(cp.x,cp.z,true);level.getChunk(cp.x,cp.z,ChunkStatus.FULL,true);
            }else if(stage==2){
                if(cursor<candidates.size()&&attempts<MAX_ATTEMPTS){
                    var c=candidates.get(cursor++);attempts++;
                    var endpoint=physical(()->NativeParkingObservation.observe(level,c.service(),c.berth())).orElse(null);
                    var receipt=c.receipt();receipt.put("attempt",attempts);receipt.put("native_observed",endpoint!=null);
                    if(endpoint!=null){
                        if(parking.size()<16&&!parking.contains(endpoint))parking.add(endpoint);
                        boolean retained=parking.contains(endpoint);receipt.put("retained_endpoint",retained);
                        receipt.put("native_endpoint",endpoint);
                        if(retained&&c.role()==NativeRegionalParkingCandidates.Role.SOURCE)sourceParking.add(endpoint);
                    }
                    parkingAttempts.add(receipt);
                    return;
                }
                allocateMeasuredScene();stage=1;
            }else if(stage==3){
                var saved=FoodRuntime.data(server);var actual=saved.districts().stream().filter(d->d.id.equals(DISTRICT)).findFirst().orElseThrow();
                if(!actual.commissioned)return;district=actual;
                var qualified=observations.get("original_pre_bootstrap_approval");
                require(qualified instanceof Map<?,?> approval&&Boolean.TRUE.equals(approval.get("approved"))
                                &&Boolean.FALSE.equals(approval.get("commissioned"))&&Boolean.TRUE.equals(approval.get("bootstrap_absent"))
                                &&district.fingerprint.equals(approval.get("fingerprint"))
                                &&Objects.equals(approval.get("queue_cursor"),district.plan().placements().size()),
                        "The complete normal district lacked original physical approval before its original bootstrap");
                require(district.plan().sites().size()==FoodEconomy.BusinessKind.values().length&&district.plan().sites().size()==19
                                &&district.nextBlock==district.plan().placements().size(),"Food queue did not construct the complete normal district");
                for(var site:district.plan().sites())require(FoodProductionSites.ready(level,site)&&saved.economy().business(site.id())!=null
                                &&saved.economy().business(site.id()).position().equals(FoodRuntime.position(level,site.counter())),
                        "A commissioned normal Food business lost its exact original physical counter");
                preserveNativeScenes();checks.add("normal_nineteen_site_food_queue_physically_commissioned");
                require(originalEmployee!=null&&CityLifeService.state(server).nativeHomeFounded(home.facilityId()),
                        "The Food receiver lacks its actual original registered native household");stage=4;
            }else if(stage==4){
                var city=CityLifeService.state(server);receiver=originalEmployee.qualified();
                if(receiver==null||city.business(store.id()).totalWages()<=wageBefore)return;
                observations.put("employee_scope","declared_finite_beds_in_original_native_home; autonomous_original_household_hiring_commute_and_wages");
                observations.put("original_employee_qualification",originalEmployee.receipt(receiver));
                checks.add("original_native_household_autonomously_hired_and_physically_commuted");
                observations.put("employee_paid_wages",city.business(store.id()).totalWages()-wageBefore);
                checks.add("original_citylife_employee_materialized_and_paid_by_native_runtime");
                savedOwners();
                var result=physical(()->commodityMode.equals("food")
                        ?NativeRegionalFoodFreight.enroll(server.createCommandSourceStack().withPermission(4),store.id(),warehouse.id(),origin.id(),destination.id(),1000)
                        :NativeRegionalFoodFreight.enrollGoods(server.createCommandSourceStack().withPermission(4),store.id(),warehouse.id(),origin.id(),destination.id(),1000,"minecraft:"+commodityMode));
                require(result.ok(),"Original regional enrollment refused the actual scene: "+result.message());
                checks.add("explicit_native_regional_enrollment");
                var initial=initialGood();
                if(commodityMode.equals("food")||city.business(store.id()).stock().getOrDefault(initial,0)>0)deplete(initial,8);
                else observations.put("initial_empty_good",initial.item());
                stage=5;
            }else if(stage==5){
                var manifest=pendingManifest();if(manifest==null)return;
                journey=new NativeRegionalFoodJourney(level,manifest,receiver,warehouse,origin,destination,store,frozenScene);stage=6;
            }else if(stage==6){
                journey.observe();
                if(journey.complete()){
                    deliveries.add(journey.receipt());checks.add("native_delivery_"+deliveries.size()+"_original_primaries_verified");
                    var commodity=journey.manifest.commodity();journey=null;
                    deplete(Arrays.stream(CityLifeState.Good.values()).filter(g->g.item().equals(commodity)).findFirst().orElseThrow(),8);stage=5;
                }else if(deliveries.size()==2&&journey.driving()&&journey.truckTravelled()>2){closeDestination();stage=7;}
            }else if(stage==7)holdBeforeStop();
            else if(stage==10){if(reopened())stage=8;}
            else if(stage==8)holdAfterReopen();
            else if(stage==9){
                journey.observe();
                if(journey.complete()){
                    deliveries.add(journey.receipt());checks.add("same_original_ticket_completed_after_exact_physical_restore");
                    preserveNativeScenes();finish(null);
                }
            }
        }catch(Throwable failure){finish(failure);}
    }

    private void candidates(){
        var nativeLots=new ArrayList<Map<String,Object>>();
        var available=new LinkedHashMap<ChunkPos,CityGenerationProvider.Lot>();
        var ordered=new ArrayList<>(chunks);
        ordered.sort(Comparator.comparingInt(cp->cp.equals(preferredSource)?0:cp.equals(preferredDestination)?1:cp.equals(preferredStorefront)?2:3));
        for(var cp:ordered){
            var lot=provider.peekLot(level,cp).orElse(null);if(lot==null)continue;
            available.put(cp,lot);
            nativeLots.add(Map.of("id",lot.id(),"chunk",List.of(cp.x,cp.z),"type",lot.nativeType(),
                    "interior",lot.interior(),"road",lot.road(),"street_level",lot.streetLevel(),
                    "schematic",lot.schematic().orElse(""),"retail",lot.retail().map(r->r.scale()+":"+r.trade()).orElse("")));
            if(provider.nativeStorefrontLot(lot)){
                var observed=physical(()->NativeStorefrontObservation.observe(level,cp.x,cp.z));
                boolean retained=observed.isPresent()&&storefronts.size()<16;
                if(retained)storefronts.add(observed.orElseThrow());
                storefrontAttempts.add(Map.of("lot",lot.id(),"chunk",List.of(cp.x,cp.z),"present",observed.isPresent(),"retained",retained));
                observations.put("storefront_attempts",storefrontAttempts);
                observations.put("storefront_accepted",storefrontAttempts.stream().filter(r->Boolean.TRUE.equals(r.get("present"))).count());
                observations.put("storefront_retained",storefronts.size());
            }
        }
        // Use only actual doors from the already charged probe. No physical
        // scan of every parking column precedes the bounded native calls.
        var sides=new ArrayList<NativeRegionalParkingCandidates.Side>();int originalSides=0;
        for(var entry:available.entrySet()){
            var cp=entry.getKey();if(!provider.nativeParkingLot(entry.getValue()))continue;
            for(int[] d:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}){
                var road=new ChunkPos(cp.x+d[0],cp.z+d[1]);
                var originalRoad=available.get(road);if(originalRoad==null||!originalRoad.road())continue;
                originalSides++;
                if(sides.size()<NativeRegionalParkingCandidates.MAX_SIDES)sides.add(new NativeRegionalParkingCandidates.Side(cp,road));
            }
        }
        candidates.addAll(NativeRegionalParkingCandidates.select(sides,storefronts));
        require(candidates.size()<=MAX_ATTEMPTS,"Candidate roles exceeded the original64 parking observation bound");
        observations.put("parking_candidate_policy",Map.of("maximum_source_calls",32,"maximum_receiving_calls",32,
                "maximum_total_calls",MAX_ATTEMPTS,"maximum_retained_endpoints",16,
                "original_cardinal_road_sides",originalSides,"retained_road_side_groups",sides.size(),
                "receiving_stencil_points",8,"all_parking_column_scan",false,"only_source_role_anchors_food",true));
        observations.put("parking_candidate_hypotheses",candidates.stream().map(NativeRegionalParkingCandidates.Candidate::receipt).toList());
        observations.put("parking_candidate_attempts",parkingAttempts);
        observations.put("original_native_lot_inventory",nativeLots);
        require(!candidates.isEmpty()&&!storefronts.isEmpty(),"The bounded unchanged native scene has no observed parking/storefront candidates");
    }
    /** Spend the unchanged pair budget across distinct native lots before
     * trying another service-column variant of the first observed lot. */
    private List<NativeParkingEndpoint> balancedParking(){
        var byLot=new LinkedHashMap<String,List<NativeParkingEndpoint>>();
        for(var endpoint:parking)byLot.computeIfAbsent(endpoint.lotId(),ignored->new ArrayList<>()).add(endpoint);
        var ordered=new ArrayList<NativeParkingEndpoint>();
        for(int index=0;index<parking.size();index++)for(var variants:byLot.values())
            if(index<variants.size())ordered.add(variants.get(index));
        return ordered;
    }
    /** Charge every physical probe before adding the actual full-plan and
     * pedestrian search union. The ledger is append-only and frozen here,
     * before a Food queue, employed receiver or regional route can move. */
    private void allocateMeasuredScene(){
        int checked=0,roadRejected=0,lastMileRejected=0,protectedRejected=0;
        var ordered=balancedParking();var required=new LinkedHashSet<>(physicalProbes);
        var proposals=new HashMap<BlockPos,FoodSavedData.District>();
        var originChoices=new HashMap<NativeParkingEndpoint,List<BlockPos>>();
        var accepted=new ArrayList<Map<String,Object>>();var budgetRejected=new ArrayList<Map<String,Object>>();
        observations.put("original_observed_parking",parking);
        observations.put("original_observed_storefronts",storefronts.stream().map(s->Map.of("id",s.facilityId(),
                "lot",s.lotId(),"entrance",coordinates(s.entrance()))).toList());
        observations.put("district_origin_policy",Map.of("translations",List.of("east_legacy","west","south"),
                "maximum_distinct_origins",MAX_ATTEMPTS,"normal_plan_rotated",false,
                "transfer_authority","original FoodRegionalTransfer selection; legacy point retained when legal",
                "protected_native_volumes_unchanged",true));
        pairs:for(int offset=1;offset<ordered.size();offset++)for(int index=0;index<ordered.size();index++){
            var a=ordered.get(index);var b=ordered.get((index+offset)%ordered.size());
            if(!sourceParking.contains(a)||a.lotId().equals(b.lotId()))continue;
            if(checked>=MAX_ATTEMPTS)break pairs;
            observations.put("native_pair_checks",++checked);
            var path=physical(()->NativeRoadNavigation.discover(level,
                    new com.huntersandgates.transport.RoadNetworkPlan.Point(a.berth().x(),a.berth().z()),
                    new com.huntersandgates.transport.RoadNetworkPlan.Point(b.berth().x(),b.berth().z()),3)).orElse(null);
            required.addAll(physicalProbes);
            require(required.size()<=MAX_CHUNKS,"Later native probes exhausted the retained scene and its admitted full-plan union");
            if(path==null||path.distance()<24||path.distance()>128){roadRejected++;continue;}
            require(physicalProbes.containsAll(NativeRegionalFoodScenePlanner.roadCoverage(path)),"Observed road columns escaped native query accounting");
            for(var shop:storefronts){
                double last=shop.entrance().distSqr(serviceCell(b));
                if(last<=9||last>24*24){lastMileRejected++;continue;}
                for(var proposedOrigin:originChoices.computeIfAbsent(a,NativeRegionalFoodProof::districtOrigins)){
                    if(!proposals.containsKey(proposedOrigin)&&proposals.size()>=MAX_ATTEMPTS)continue;
                    var proposed=proposals.computeIfAbsent(proposedOrigin,p->new FoodSavedData.District(DISTRICT,level.dimension().location().toString(),p));
                    var sourceSite=proposed.plan().sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
                    var sourceService=serviceCell(a);
                    if(FoodRegionalTransfer.select(proposed.plan(),sourceSite.loadingDock(),sourceService).isEmpty())continue;
                    boolean protectedVolume=proposed.plan().placements().stream().anyMatch(p->a.footprint().contains(p.position().getX(),p.position().getZ())
                            ||b.footprint().contains(p.position().getX(),p.position().getZ())||shop.footprint().contains(p.position().getX(),p.position().getZ()));
                    if(protectedVolume){protectedRejected++;continue;}
                    var coverage=NativeRegionalFoodScenePlanner.guardCoverage(chunks,proposed.plan(),
                            serviceCell(a),serviceCell(b),shop.entrance());
                    var expanded=new LinkedHashSet<>(required);expanded.addAll(coverage.required());
                    expanded.addAll(NativeRegionalFoodScenePlanner.roadSearchCoverage(path));
                    if(expanded.size()>MAX_CHUNKS){
                        if(budgetRejected.size()<MAX_ATTEMPTS)budgetRejected.add(Map.of("origin",coordinates(proposed.origin),
                                "source_service",a.service(),"destination_service",b.service(),"doorway",coordinates(shop.entrance()),
                                "retained_probe_and_case_union",expanded.size(),"coverage",coverage.receipt()));continue;
                    }
                    measuredScenes.add(new MeasuredScene(a,b,shop,proposed,path));
                    if(accepted.size()<MAX_ATTEMPTS)accepted.add(Map.of("origin",coordinates(proposed.origin),"source_service",a.service(),
                            "destination_service",b.service(),"doorway",coordinates(shop.entrance()),"road",path.references(),
                            "last_mile_squared",last,"retained_probe_and_case_union",expanded.size(),"coverage",coverage.receipt()));
                }
            }
        }
        observations.put("measured_scene_cases",accepted);observations.put("measured_scene_budget_rejections",budgetRejected);
        observations.put("distinct_district_origins_considered",proposals.size());
        observations.put("measured_scene_rejections",Map.of("road",roadRejected,"last_mile",lastMileRejected,"protected_native_footprint",protectedRejected));
        require(physicalChunkQueries>0,"Original native physical chunk observation hook was not executed");
        if(measuredScenes.isEmpty()){
            String failedStage=!budgetRejected.isEmpty()?"scene_union_budget":protectedRejected>0?"protected_native_footprint":lastMileRejected>0?"last_mile_distance":"native_road";
            observations.put("measured_scene_failure_stage",failedStage);
            throw new IllegalStateException("Native endpoint selection failed at "+failedStage+" before Food commissioning: road_rejections="+roadRejected
                    +", last_mile_rejections="+lastMileRejected+", protected_native_footprint_rejections="+protectedRejected
                    +", scene_budget_rejections="+budgetRejected.size()+", explicitly_loaded_chunks="+chunks.size()+", charged_query_chunks="+physicalProbes.size());
        }
        checks.add("native_endpoints_observed_before_scene_allocation");
        // Rank each independent hypothesis using only already retained native
        // metadata. An unvisited alternate plan does not consume scene chunks.
        var scores=new HashMap<BlockPos,int[]>();
        for(var measured:measuredScenes)scores.computeIfAbsent(measured.district().origin,
                ignored->knownOccupancy(measured.district().plan()));
        measuredScenes.sort(Comparator.comparingInt((MeasuredScene m)->scores.get(m.district().origin)[0])
                .thenComparingInt(m->scores.get(m.district().origin)[1])
                .thenComparingInt(m->m.district().origin.getY())
                .thenComparingInt(m->m.district().origin.getX()).thenComparingInt(m->m.district().origin.getZ()));
        observations.put("scene_hypothesis_order",measuredScenes.stream().limit(MAX_ATTEMPTS).map(m->Map.of(
                "origin",coordinates(m.district().origin),"known_occupied_columns",scores.get(m.district().origin)[0],
                "unknown_columns",scores.get(m.district().origin)[1])).toList());
        observations.put("scene_admission_attempts",sceneAdmissions);
        measuredAllocation=true;reserveNextMeasuredScene();
    }
    private int[] knownOccupancy(FoodDistrictPlan plan){
        var known=new HashMap<ChunkPos,String>();
        if(observations.get("metadata_scene_selection") instanceof Map<?,?> metadata
                &&metadata.get("original_lot_metadata_observations") instanceof List<?> rows)
            for(var entry:rows)if(entry instanceof Map<?,?> row&&Boolean.TRUE.equals(row.get("known"))
                    &&row.get("chunk") instanceof List<?> pair&&pair.size()==2
                    &&pair.get(0) instanceof Number x&&pair.get(1) instanceof Number z&&row.get("native_type") instanceof String type)
                known.put(new ChunkPos(x.intValue(),z.intValue()),type);
        var columns=new HashSet<Long>();int occupied=0,unknown=0;
        for(var placement:plan.placements()){
            var pos=placement.position();if(!columns.add(BlockPos.asLong(pos.getX(),0,pos.getZ())))continue;
            String type=known.get(new ChunkPos(pos));
            if(type==null)unknown++;else if(!Set.of("NatureLot","VanillaNatureLot").contains(type))occupied++;
        }
        return new int[]{occupied,unknown};
    }
    /** Append only a selected candidate's requested chunks. Failed physical
     * preflights retain all their loaded/query coordinates in later attempts. */
    private void reserveNextMeasuredScene(){
        while(sceneCaseCursor<measuredScenes.size()){
            var next=measuredScenes.get(sceneCaseCursor++);var rejected=districtPreflights.get(next.district().origin);
            if(rejected!=null&&!rejected.allowed())continue;
            var coverage=NativeRegionalFoodScenePlanner.guardCoverage(chunks,next.district().plan(),
                    serviceCell(next.source()),serviceCell(next.destination()),next.shop().entrance());
            var required=new LinkedHashSet<>(physicalProbes);required.addAll(chunks);required.addAll(coverage.required());
            required.addAll(NativeRegionalFoodScenePlanner.roadSearchCoverage(next.road()));
            if(required.size()>MAX_CHUNKS)continue;
            var receipt=new LinkedHashMap<String,Object>();receipt.put("origin",coordinates(next.district().origin));
            receipt.put("retained_chunks_before",chunks.size());receipt.put("declared_chunks",required.stream().map(c->List.of(c.x,c.z)).toList());
            receipt.put("required_total",required.size());receipt.put("status","awaiting_original_preflight");sceneAdmissions.add(receipt);
            int alreadyLoaded=chunks.size();var additions=new ArrayList<>(required);additions.removeAll(chunks);
            additions.sort(Comparator.comparingInt((ChunkPos c)->c.z).thenComparingInt(c->c.x));chunks.addAll(additions);
            physicalProbes.addAll(required);cursor=alreadyLoaded;activeScene=next;return;
        }
        throw new IllegalStateException("No remaining measured full district fits the retained144-chunk ledger and original preflight: "+placementFailures);
    }
    private void freezeSelectedScene(){
        var required=new LinkedHashSet<>(physicalProbes);required.addAll(chunks);
        probeChunks=List.copyOf(required);int necessary=required.size(),alreadyLoaded=chunks.size();
        // Retain the existing exactly144 fixture gate. Spare declared chunks
        // are selected now, not in response to a moving actor or a failed path.
        for(int radius=0;required.size()<MAX_CHUNKS&&radius<=MAX_CHUNKS;radius++)
            for(int z=preferredSource.z-radius;z<=preferredSource.z+radius&&required.size()<MAX_CHUNKS;z++)
                for(int x=preferredSource.x-radius;x<=preferredSource.x+radius&&required.size()<MAX_CHUNKS;x++)
                    if(Math.max(Math.abs(x-preferredSource.x),Math.abs(z-preferredSource.z))==radius)required.add(new ChunkPos(x,z));
        var additions=new ArrayList<>(required);additions.removeAll(chunks);
        additions.sort(Comparator.comparingInt((ChunkPos c)->c.z).thenComparingInt(c->c.x));chunks.addAll(additions);
        frozenScene=Set.copyOf(chunks);cursor=alreadyLoaded;
        require(chunks.size()==MAX_CHUNKS&&frozenScene.size()==MAX_CHUNKS&&frozenScene.containsAll(probeChunks),
                "Physical scene allocation lost a charged probe or exceeded its original144 distinct chunks");
        observations.put("scene_allocation",Map.of("probe_chunks",probeChunks.stream().map(c->List.of(c.x,c.z)).toList(),
                "required_chunks_before_padding",necessary,"final_chunks",MAX_CHUNKS,"maximum_chunks",MAX_CHUNKS,
                "measured_cases",measuredScenes.size(),"frozen_before_commission",true,"adaptive_loading_during_movement",false,
                "body_search_radius",40,"target_search_radius",8,"query_observations",physicalChunkQueries));
        checks.add("all_probe_chunks_retained_in_frozen_scene");
    }
    /** Translate the same complete original layout; no rotation, substituted
     * site, cleared terrain or new road is used. All translations share the
     * existing64 distinct-origin cap and the same physical scene ledger. */
    private static BlockPos serviceCell(NativeParkingEndpoint endpoint){
        return new BlockPos(endpoint.service().x(),(int)Math.ceil(endpoint.service().y()),endpoint.service().z());
    }
    private static List<BlockPos> districtOrigins(NativeParkingEndpoint endpoint){
        return NativeRegionalFoodDistrictOrigins.all(serviceCell(endpoint));
    }

    private boolean selectScene(){
        for(var measured:List.of(activeScene)){
            var receipt=sceneAdmissions.getLast();receipt.put("status","original_physical_admission_rejected");
            var a=measured.source();var b=measured.destination();var shop=measured.shop();var proposed=measured.district();
            if(!physical(()->NativeParkingObservation.matches(level,a)&&NativeParkingObservation.matches(level,b)
                    &&NativeStorefrontObservation.matches(level,shop)&&NativeRoadNavigation.restore(level,measured.road().references()).isPresent()))continue;
            var coverage=NativeRegionalFoodScenePlanner.guardCoverage(chunks,proposed.plan(),
                    serviceCell(a),serviceCell(b),shop.entrance());
            require(coverage.covered()&&new HashSet<>(chunks).containsAll(NativeRegionalFoodScenePlanner.roadSearchCoverage(measured.road())),
                    "The selected regional scene omitted an admitted native search or normal Food placement");
            var validation=districtPreflights.get(proposed.origin);boolean first=validation==null;
            if(first){validation=physical(()->FoodDistrictBuilder.preflight(level,proposed.plan()));districtPreflights.put(proposed.origin,validation);}
            if(!validation.allowed()){
                if(first&&placementFailures.size()<MAX_ATTEMPTS)placementFailures.add(Map.of("origin",coordinates(proposed.origin),"reason",validation.reason(),
                        "obstruction",validation.obstruction()==null?List.of():coordinates(validation.obstruction())));continue;
            }
            var sourceSite=proposed.plan().sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
            var sourceService=serviceCell(a);
            var steps=declaredSteps(proposed.plan(),sourceSite,sourceService);
            var blockedStep=steps.stream().filter(p->a.footprint().contains(p.getX(),p.getZ())
                    ||b.footprint().contains(p.getX(),p.getZ())||shop.footprint().contains(p.getX(),p.getZ())
                    ||!physical(()->clearSupportedStep(p))).findFirst();
            if(blockedStep.isPresent()){
                if(placementFailures.size()<MAX_ATTEMPTS)placementFailures.add(Map.of("origin",coordinates(proposed.origin),
                        "reason","Declared three-block approach is not clear and supported outside the native volumes",
                        "obstruction",coordinates(blockedStep.orElseThrow())));
                continue;
            }
            district=proposed;warehouse=district.plan().sites().stream().filter(s->s.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
            observations.put("native_walk_search_coverage",coverage.receipt());
            plan=NativeParkingCommissioning.draft(level,List.of(a,b));origin=plan.facility(a.facilityId()).orElseThrow();destination=plan.facility(b.facilityId()).orElseThrow();
            // Registration publishes this exact generated retail endpoint later.
            storefronts.clear();storefronts.add(shop);receipt.put("status","original_physical_admission_accepted");return true;
        }
        return false;
    }

    /** A read-only metadata shortlist inside the already frozen144 chunks.
     * Reuse the original population proof's finite empty-cell bed fixture;
     * no new lot query, scene, chunk, clock or employee assignment is added. */
    private void selectOriginalResidence(){
        if(home!=null)return;
        var retail=storefronts.getFirst();var candidates=new ArrayList<CityGenerationProvider.Lot>();
        for(var cp:chunks){
            var lot=provider.peekLot(level,cp).orElse(null);
            if(lot!=null&&provider.nativeHomeLot(lot)
                    &&cp.getMiddleBlockPosition(lot.streetLevel()+1).distSqr(retail.entrance())<=64*64){
                boolean covered=true;
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(!frozenScene.contains(new ChunkPos(cp.x+dx,cp.z+dz)))covered=false;
                if(covered)candidates.add(lot);
            }
        }
        candidates.sort(Comparator.comparingDouble((CityGenerationProvider.Lot l)->l.chunk().getMiddleBlockPosition(l.streetLevel()+1).distSqr(retail.entrance()))
                .thenComparingInt(l->l.chunk().x).thenComparingInt(l->l.chunk().z));
        observations.put("native_home_attempts",homeAttempts);observations.put("declared_native_home_furniture",homeFurniture);
        observations.put("native_home_scope","at most16already-loaded original HouseLots; shared original finite32-arrangement initial-bed fixture; original144chunks and20minutes unchanged");
        for(var lot:candidates.stream().limit(16).toList()){
            homeObservations++;var attempt=new LinkedHashMap<String,Object>();attempt.put("chunk",List.of(lot.chunk().x,lot.chunk().z));
            attempt.put("lot",lot.id());attempt.put("type",lot.nativeType());homeAttempts.add(attempt);
            var furnished=NativeHomeFurniture.furnish(level,lot,e->e.site().equals(retail.site())
                            &&e.entrance().distSqr(retail.entrance())>9&&e.entrance().distSqr(retail.entrance())<=48*48
                            &&district.plan().placements().stream().noneMatch(p->e.footprint().contains(p.position().getX(),p.position().getZ()))
                            &&declaredSteps(district.plan(),warehouse,serviceCell(origin.nativeEndpoint())).stream().noneMatch(p->e.footprint().contains(p.getX(),p.getZ()))
                            &&NativeRegionalFoodScenePlanner.guardCoverage(chunks,district.plan(),serviceCell(origin.nativeEndpoint()),
                                    serviceCell(destination.nativeEndpoint()),e.entrance()).covered(),
                    ()->{homeObserverCalls++;return physical(()->NativeStorefrontObservation.observeHome(level,lot.chunk().x,lot.chunk().z));});
            attempt.put("native_observed",furnished!=null);
            if(furnished==null)continue;
            home=furnished.endpoint();attempt.put("selected",home.facilityId());
            for(var entry:furnished.placed().entrySet())homeFurniture.add(Map.of("position",coordinates(entry.getKey()),
                    "before",furnished.before().get(entry.getKey()).toString(),"after",entry.getValue().toString()));
            require(homeFurniture.size()<=4,"Only two finite initial beds may furnish the original home");
            return;
        }
        throw new IllegalStateException("The frozen native scene has no physically equipped original home within48blocks and existing walk-search coverage: "+homeAttempts);
    }

    private void commission()throws Exception{
        ownerId=UUID.randomUUID();observerId=UUID.randomUUID();owner=new ProofPlayer(ownerId,"HG_Regional");owner.login();
        server.getPlayerList().op(owner.player.getGameProfile());
        owner.setup(origin.servicePosition());
        var command=server.createCommandSourceStack().withPermission(4);
        var result=physical(()->NativeParkingCommissioning.commission(command,plan,plan.fingerprint()));
        require(result.ok(),"Actual native parking commission failed: "+result.message());
        var retail=storefronts.getFirst();var registered=physical(()->NativeStorefrontRegistration.register(command,retail.chunkX(),retail.chunkZ()));
        require(registered.ok(),"Original native storefront registration failed: "+registered.message());
        plan=InfrastructureServer.planFor(level).orElseThrow();store=plan.facility(retail.facilityId()).orElseThrow();
        require(CityLifeService.state(server).civilians().isEmpty(),"Fresh regional receipt must not replace an existing workforce");
        wageBefore=CityLifeService.state(server).business(store.id()).totalWages();
        var founded=physical(()->NativeStorefrontRegistration.registerHome(command,home.chunkX(),home.chunkZ()));
        require(founded.ok(),"Original native household registration failed: "+founded.message());
        plan=InfrastructureServer.planFor(level).orElseThrow();
        originalEmployee=new RegionalFoodEmployeeFixture(level,plan.facility(home.facilityId()).orElseThrow(),store);
        checks.add("actual_native_home_registered_without_declared_employee_fields");
        for(var facility:List.of(origin,destination,store,plan.facility(home.facilityId()).orElseThrow())){
            require(InfrastructureServer.isReady(level,facility.id()),"An original native endpoint is not ready before Food construction");
            initialNativeScenes.put(facility.id(),scene(facility));
        }
        checks.add("actual_generated_parking_and_storefront_commissioned");
        observer=new ProofPlayer(observerId,"HG_Receiving");observer.login();observer.setup(store.servicePosition());
        require(PlayerGuildFunds.add(owner.player,1000),"Declared original retail buyer funds were unavailable");
        owner.setup(Vec3.atBottomCenterOf(district.origin.offset(-8,0,-8)));
        require(server.getCommands().getDispatcher().execute("hgfood enable",owner.player.createCommandSourceStack())==1,
                "Original Food controller enable command failed");
        require(server.getCommands().getDispatcher().execute("hgfood district "+DISTRICT,owner.player.createCommandSourceStack())==1,
                "Original Food district command failed");
        var queued=FoodRuntime.data(server).districts().stream().filter(d->d.id.equals(DISTRICT)).findFirst().orElseThrow();
        require(queued.fingerprint.equals(district.fingerprint)&&!queued.commissioned&&queued.nextBlock==0,
                "The actual original Food command did not enqueue the exact full normal plan");
        constructPedestrianStep();owner.setup(origin.servicePosition());
        observations.put("full_food_plan",Map.of("fingerprint",district.fingerprint,"origin",coordinates(district.origin),
                "sites",district.plan().sites().size(),"placements",district.plan().placements().size()));
    }
    private static List<BlockPos> declaredSteps(FoodDistrictPlan plan,FoodDistrictPlan.Site source,BlockPos terminal){
        var transfer=FoodRegionalTransfer.select(plan,source.loadingDock(),terminal).orElseThrow();
        int dx=terminal.getX()-transfer.getX(),dz=terminal.getZ()-transfer.getZ();
        int stepX=Math.abs(dx)>=Math.abs(dz)?Integer.signum(dx):0;
        int stepZ=stepX==0?Integer.signum(dz):0;
        require(stepX!=0||stepZ!=0,"The native parking service cannot occupy the original district transfer");
        var columns=new HashSet<Long>();
        for(var placement:plan.placements())columns.add(BlockPos.asLong(placement.position().getX(),0,placement.position().getZ()));
        var edge=transfer;
        for(int distance=0;columns.contains(BlockPos.asLong(edge.getX(),0,edge.getZ()))&&distance<24;distance++)edge=edge.offset(stepX,0,stepZ);
        require(!columns.contains(BlockPos.asLong(edge.getX(),0,edge.getZ())),"The approach must leave the original footprint within24 blocks");
        var result=new ArrayList<BlockPos>();
        for(int side=-1;side<=1;side++){
            var point=edge.below(2).offset(-stepZ*side,0,stepX*side);
            require(!columns.contains(BlockPos.asLong(point.getX(),0,point.getZ())),"Declared approach must remain outside the complete original Food plan");
            result.add(point);
        }
        return List.copyOf(result);
    }
    private boolean clearSupportedStep(BlockPos pos){
        return level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()
                &&level.getBlockState(pos.below()).isCollisionShapeFullBlock(level,pos.below())
                &&level.getBlockState(pos.above()).isAir()&&level.getBlockState(pos.above(2)).isAir();
    }
    private void constructPedestrianStep(){
        var position=origin.servicePosition();
        var terminal=new BlockPos((int)Math.floor(position.x),(int)Math.ceil(position.y),(int)Math.floor(position.z));
        for(var pos:declaredSteps(district.plan(),warehouse,terminal)){
            require(!origin.footprint().contains(pos.getX(),pos.getZ())&&!destination.footprint().contains(pos.getX(),pos.getZ())
                            &&!store.footprint().contains(pos.getX(),pos.getZ())&&clearSupportedStep(pos),
                    "Declared pedestrian step lacks clear supported space outside the protected native volumes");
            require(level.setBlock(pos,Blocks.SMOOTH_STONE.defaultBlockState(),2),"Declared pedestrian step was not placed");
            pedestrianSteps.add(Map.of("position",coordinates(pos),"before","minecraft:air","after","minecraft:smooth_stone"));
        }
    }

    private void deplete(CityLifeState.Good good,int quantity){
        owner.setup(store.servicePosition());
        var before=CityLifeService.state(server).business(store.id()).stock().getOrDefault(good,0);
        int count=Math.min(quantity,before);require(count>0,"The original store has no paid retail stock to create repeated demand");
        var bought=CityLifeService.buyGoods(owner.player,store.id(),good.name().toLowerCase(Locale.ROOT),count);
        require(bought.ok()&&CityLifeService.state(server).business(store.id()).stock().getOrDefault(good,0)==before-count,
                "Repeated demand did not use the original paid retail transaction: "+bought.message());
        owner.setup(origin.servicePosition());
    }
    private CityLifeState.Good initialGood(){
        return switch(commodityMode){case "paper"->CityLifeState.Good.PRESS_PAPER;case "book"->CityLifeState.Good.PRESS_BOOK;default->CityLifeState.Good.BREAD;};
    }
    private FoodEconomy.CitySupplyManifest pendingManifest(){
        var economy=FoodRuntime.data(server).economy();
        var manifest=commodityMode.equals("food")?economy.pendingCitySupply(store.id()):economy.pendingExternalSupply(store.id());
        require(manifest==null||commodityMode.equals("food")||manifest.commodity().equals("minecraft:"+commodityMode),
                "The original pending shipment differs from this declared commodity mode");
        return manifest;
    }
    private void savedOwners(){server.saveEverything(false,true,true);IOUtilities.waitUntilIOWorkerComplete();}
    private void closeDestination(){
        var column=destination.nativeEndpoint().service();obstruction=new BlockPos(column.x(),(int)Math.ceil(column.y()),column.z());
        require(level.getBlockState(obstruction).isAir()&&level.getEntities(null,new net.minecraft.world.phys.AABB(obstruction)).isEmpty(),
                "Native closure probe must not replace an occupied block or entity");
        require(level.setBlock(obstruction,Blocks.CHEST.defaultBlockState(),2)&&!InfrastructureServer.isReady(level,destination.id()),
                "Actual endpoint headroom damage did not suspend native destination readiness");
        closure.put("block",coordinates(obstruction));closure.put("original","minecraft:air");closure.put("closed","minecraft:chest");
        checks.add("actual_destination_parking_headroom_closure");
    }
    private Map<String,Object> custody(){
        var trip=TransportService.trip(server,journey.freight.tripId());var vehicle=TransportService.state(server).vehicle(journey.vehicle());
        require(trip!=null&&!trip.terminal()&&trip.materialized()&&vehicle!=null&&level.getEntity(journey.entity()) instanceof AutomobileEntity,
                "Physical closure lost the original unfinished ticket and freight body");
        var body=(AutomobileEntity)level.getEntity(journey.entity());
        return Map.of("ticket",trip.id().toString(),"vehicle",vehicle.id().toString(),"entity",body.getUUID().toString(),
                "fare",trip.paid(),"refundable",trip.refundable(),"elapsed",trip.elapsed(),"position",coordinates(body.position()),
                "progress",body.getPersistentData().getDouble("huntersgates_progress"),"generation",body.getPersistentData().getLong("huntersgates_generation"),
                "cargo",trip.cargo());
    }
    private void holdBeforeStop(){
        journey.observe();require(!journey.complete(),"A physically closed destination accepted the original regional cargo");
        var body=(AutomobileEntity)level.getEntity(journey.entity());
        if(Math.abs(body.getHSpeed())>=.02||body.getDeltaMovement().horizontalDistanceSqr()>=1e-10
                ||!journey.driverSettledAtDock()){settleTicks=0;return;}
        if(settleTicks++==0){closure.put("held",custody());return;}
        require(JSON.toJsonTree(custody()).equals(JSON.toJsonTree(closure.get("held"))),"Original closed native ticket or physical cargo advanced during its hold");
        if(settleTicks<=HOLD_TICKS)return;
        closure.put("receiver",NativeRegionalReceiverObservation.saved(level,receiver));
        checks.add("original_receiver_cell_saved_before_stop");
        closure.put("fresh_hold_ticks",HOLD_TICKS);checks.add("original_freight_held_at_real_endpoint_closure");finish(null);
    }
    private void prepareReopened(){
        require(level.getBlockState(obstruction).is(Blocks.CHEST)&&!InfrastructureServer.isReady(level,destination.id()),
                "Original physical closure changed across the process restart");
        owner=new ProofPlayer(ownerId,"HG_Regional");owner.login();owner.setup(origin.servicePosition());
        observer=new ProofPlayer(observerId,"HG_Receiving");observer.login();observer.setup(store.servicePosition());
        reopenedWaitStarted=level.getGameTime();
        initialNativeScenes.putAll(JSON.fromJson(prior.getAsJsonObject("original_native_scenes"),LinkedHashMap.class));
    }
    private boolean reopened(){
        require(level.getGameTime()-reopenedWaitStarted<=400,"Original native receiver was not republished within400 loaded ticks");
        var unfinished=prior.getAsJsonObject("unfinished_journey");
        var originalDriver=level.getEntity(UUID.fromString(unfinished.get("courier").getAsString()));
        var originalReceiver=CityLifeService.transitBody(level,receiver);
        if(originalDriver instanceof net.minecraft.world.entity.Mob body)NativeRegionalFoodScenePlanner.requireLoadedWalk(level,frozenScene,body);
        if(originalReceiver!=null)NativeRegionalFoodScenePlanner.requireLoadedWalk(level,frozenScene,originalReceiver);
        if(receiverPublication==null||CityLifeService.transitBody(level,receiver)==null
                ||level.getEntity(UUID.fromString(unfinished.get("courier").getAsString()))==null
                ||level.getEntity(UUID.fromString(unfinished.get("entity").getAsString()))==null)return false;
        require(receiverPublications==1,"Original receiver was published more than once during the loaded cold scene");
        receiverPublication.verify(prior.getAsJsonObject("closure").getAsJsonObject("receiver"),receiver);
        var manifest=pendingManifest();require(manifest!=null,"Original reserved cargo disappeared during native reload");
        journey=new NativeRegionalFoodJourney(level,manifest,receiver,warehouse,origin,destination,store,frozenScene,unfinished,receiverPublication.resume());
        observations.put("original_receiver_publication",receiverPublication.receipt(level));receiverPublicationTransferred=true;
        checks.add("original_receiver_republished_at_saved_cell");
        require(JSON.toJsonTree(custody()).equals(prior.getAsJsonObject("closure").get("held")),
                "Cold restart changed original ticket, fare, exact cargo, vehicle generation or pose");
        checks.add("same_original_cargo_ticket_fare_and_vehicle_after_native_reopen");
        return true;
    }
    private void holdAfterReopen(){
        journey.observe();require(!journey.complete()&&JSON.toJsonTree(custody()).equals(prior.getAsJsonObject("closure").get("held")),
                "Saved physical closure did not hold the original regional cargo after reopen");
        if(++holdTicks<HOLD_TICKS)return;
        require(level.getBlockState(obstruction).is(Blocks.CHEST)&&level.getBlockEntity(obstruction) instanceof net.minecraft.world.Container container&&container.isEmpty(),
                "Exact restoration cannot discard a changed closure block or its contents");
        require(level.setBlock(obstruction,Blocks.AIR.defaultBlockState(),2)&&InfrastructureServer.isReady(level,destination.id()),
                "Exact original native headroom restoration did not restore the same endpoint");
        closure.put("reopen_hold_ticks",HOLD_TICKS);checks.add("original_physical_closure_held_after_native_reopen");
        checks.add("exact_original_headroom_restoration");stage=9;
    }

    private String scene(InfrastructurePlan.Facility f)throws Exception{
        var s=new StringBuilder();int base=f.groundY();
        for(int y=base;y<=base+8;y++)for(int z=f.footprint().minZ();z<=f.footprint().maxZ();z++)for(int x=f.footprint().minX();x<=f.footprint().maxX();x++){
            var pos=new BlockPos(x,y,z);var block=level.getBlockState(pos);
            // Opening a real door does not alter its original structural identity.
            if(block.getBlock() instanceof DoorBlock)block=block.setValue(DoorBlock.OPEN,false).setValue(DoorBlock.POWERED,false);
            s.append(pos.asLong()).append(':').append(block).append('\n');var container=level.getBlockEntity(pos);
            if(container!=null)s.append(container.saveWithFullMetadata(level.registryAccess())).append('\n');
        }
        return digest(s.toString().getBytes(StandardCharsets.UTF_8));
    }
    private void preserveNativeScenes()throws Exception{
        for(var f:List.of(origin,destination,store,plan.facility(home.facilityId()).orElseThrow()))require(initialNativeScenes.get(f.id()).equals(scene(f)),
                "Regional setup or delivery rewrote an original native parking/storefront volume: "+f.id());
    }
    private List<String> ownerFiles()throws Exception{
        var files=new ArrayList<>(List.of("data/"+CityProviderServer.CHECKPOINT+".dat","data/"+InfrastructureSavedData.NAME+".dat",
                "data/hunter_society.dat","data/"+FoodSavedData.NAME+".dat","data/"+NativeStorefrontSavedData.NAME+".dat"));
        if(ownerId!=null)files.add("playerdata/"+ownerId+".dat");if(observerId!=null)files.add("playerdata/"+observerId+".dat");
        var entities=world().resolve("entities");
        if(Files.isDirectory(entities))try(var paths=Files.list(entities)){
            var regions=paths.filter(p->p.getFileName().toString().matches("r\\.-?[0-9]+\\.-?[0-9]+\\.mca")).sorted().toList();
            require(regions.size()<=32,"Regional entity checkpoint exceeded its declared native region bound");
            for(var region:regions)files.add("entities/"+region.getFileName());
        }
        return files;
    }
    private Path world(){return server.getWorldPath(LevelResource.ROOT);}
    private static String digest(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private static String hash(Path path)throws Exception{
        require(Files.isRegularFile(path)&&!Files.isSymbolicLink(path),"Original checkpoint unavailable: "+path);
        try(var input=Files.newInputStream(path)){var md=MessageDigest.getInstance("SHA-256");var buffer=new byte[65536];int n;
            while((n=input.read(buffer))>=0)if(n>0)md.update(buffer,0,n);return HexFormat.of().formatHex(md.digest());}
    }
    private static List<Integer> coordinates(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private static List<Double> coordinates(Vec3 p){return List.of(p.x,p.y,p.z);}
    /** A completed metadata search is never regional acceptance. Stop before
     * the first scene allocation, retaining bounded failures as observations. */
    private void finishMetadata(NativeRegionalFoodScenePlanner.Selection selection,Throwable failure){
        if(finished)return;finished=true;passed=false;Throwable observed=failure;
        try{
            try{
                require(metadataOnly&&phase.equals("fresh")&&stage==0&&chunks.isEmpty()&&physicalProbes.isEmpty()
                                &&physicalChunkQueries==0&&attempts==0&&sceneAdmissions.isEmpty()&&measuredScenes.isEmpty()
                                &&districtPreflights.isEmpty()&&deliveries.isEmpty()&&plan==null&&district==null&&journey==null
                                &&owner==null&&observer==null,
                        "Metadata-only diagnostic entered physical regional work");
                require(observed!=null||selection!=null,"Metadata diagnostic completed without an original planner result");
            }catch(Throwable scopeFailure){if(observed==null)observed=scopeFailure;else observed.addSuppressed(scopeFailure);}
            try{if(owner!=null){owner.close();owner=null;}if(observer!=null){observer.close();observer=null;}}
            catch(Throwable closeFailure){if(observed==null)observed=closeFailure;else observed.addSuppressed(closeFailure);}
            metadataComplete=observed==null;
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("phase","metadata");
            row.put("status",metadataComplete?"diagnostic_complete":"failed");
            row.put("metadata_only",true);row.put("diagnostic_only",true);row.put("passed",false);
            row.put("acceptance_eligible",false);row.put("acceptance_qualified",false);row.put("physical_approval",false);
            row.put("source",source);row.put("run_id",runId);row.put("session",session);row.put("process_id",ProcessHandle.current().pid());
            row.put("started_utc",startedUtc);row.put("seed",level==null?null:level.getSeed());row.put("commodity_mode",commodityMode);
            row.put("scope","original metadata hypotheses only; ordinary server startup and saving remain; no physical approval or regional acceptance");
            row.put("restart_scope","normal_stop");row.put("stage",stage);row.put("checks",checks);
            Object discoveryFailure=selection==null?null:selection.observations().get("failure");
            row.put("discovery_result",selection==null?"not_completed":discoveryFailure!=null?"failed":selection.chunks().isEmpty()?"no_candidate":"hypothesis");
            row.put("discovery_failure",discoveryFailure);row.put("observations",observations);
            row.put("chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());
            row.put("physical_query_chunks",physicalProbes.stream().map(c->List.of(c.x,c.z)).toList());
            row.put("physical_chunk_query_observations",physicalChunkQueries);row.put("physical_scene_cases",sceneAdmissions.size());
            row.put("maximum_chunks",MAX_CHUNKS);row.put("maximum_parking_observations",MAX_ATTEMPTS);
            row.put("parking_observations",attempts);row.put("deliveries",deliveries);
            row.put("failure",observed==null?null:observed.toString());
            Files.writeString(directory.resolve("regional-food-metadata.json"),JSON.toJson(row),StandardOpenOption.CREATE_NEW);
            if(metadataComplete)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_REGIONAL_FOOD_METADATA_COMPLETE discovery={}",row.get("discovery_result"));
            else com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_REGIONAL_FOOD_METADATA_FAILED",observed);
        }catch(Exception error){throw new IllegalStateException("Cannot preserve native regional metadata diagnostic",error);}
        finally{if(server!=null)server.halt(false);}
    }
    private void finish(Throwable failure){
        if(metadataOnly){finishMetadata(null,failure);return;}
        if(finished)return;finished=true;Throwable observed=failure;
        try{
            try{if(owner!=null){owner.close();owner=null;}if(observer!=null){observer.close();observer=null;}}
            catch(Throwable closeFailure){if(observed==null)observed=closeFailure;else observed.addSuppressed(closeFailure);}
            passed=observed==null;report(observed);
            if(passed)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_REGIONAL_FOOD_PASSED phase={} checks={}",phase,checks);
            else com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_REGIONAL_FOOD_FAILED",observed);
        }finally{if(server!=null)server.halt(false);}
    }
    private void report(Throwable failure){
        try{
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status",passed?"passed":"failed");row.put("phase",phase);
            row.put("source",source);row.put("run_id",runId);row.put("session",session);row.put("process_id",ProcessHandle.current().pid());row.put("started_utc",startedUtc);
            row.put("commodity_mode",commodityMode);
            row.put("restart_scope","normal_stop");row.put("renewable_input_harvest_qualified",false);
            row.put("abrupt_crash_livestock_consumption_qualified",false);
            row.put("checks",checks);row.put("stage",stage);row.put("chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());
            row.put("maximum_chunks",MAX_CHUNKS);row.put("maximum_parking_observations",MAX_ATTEMPTS);row.put("parking_observations",attempts);
            row.put("infrastructure",plan==null?null:plan.fingerprint());row.put("origin",origin==null?null:origin.id());
            row.put("destination_parking",destination==null?null:destination.id());row.put("store",store==null?null:store.id());
            row.put("home",home==null?null:home.facilityId());row.put("home_lot_attempts",homeObservations);row.put("home_observer_calls",homeObserverCalls);
            row.put("owner",ownerId);row.put("observer",observerId);row.put("receiver",receiver);row.put("observations",observations);
            row.put("full_district_preflight_rejections",placementFailures);row.put("declared_pedestrian_steps",pedestrianSteps);
            row.put("original_native_scenes",initialNativeScenes);row.put("startup_owner_sha256",startupOwners);
            row.put("deliveries",deliveries);row.put("closure",closure);row.put("unfinished_journey",journey==null?null:journey.receipt());
            var food=server==null?null:FoodRuntime.existingData(server);
            row.put("original_regional_custody",food==null?List.of():food.economy().regionalShipments());
            row.put("failure",failure==null?null:failure.toString());
            Files.writeString(directory.resolve("regional-food-"+phase+".json"),JSON.toJson(row));
        }catch(Exception error){throw new IllegalStateException("Cannot preserve native regional observations",error);}
    }
    private void stopped(ServerStoppedEvent event){
        if(event.getServer()!=server||!finished)return;
        try{
            var owners=new TreeMap<String,String>();var absentOwners=new ArrayList<String>();
            for(var name:ownerFiles()){
                var path=world().resolve(name);
                // A failed read-only site search can stop before the original
                // infrastructure owner exists. Preserve that failure honestly;
                // a passed qualification still requires every original owner.
                if(!passed&&!Files.exists(path)){absentOwners.add(name);continue;}
                owners.put(name,hash(path));
            }
            var copies=new TreeMap<String,String>();
            for(var name:List.of("data/"+FoodSavedData.NAME+".dat","data/hunter_society.dat","data/"+InfrastructureSavedData.NAME+".dat",
                    "data/"+NativeStorefrontSavedData.NAME+".dat","data/"+CityProviderServer.CHECKPOINT+".dat")){
                if(!passed&&!owners.containsKey(name))continue;
                var target=directory.resolve("checkpoints").resolve(reportPhase).resolve(name);
                require(!Files.exists(target),"Preserve original immutable native checkpoint evidence");Files.createDirectories(target.getParent());
                Files.copy(world().resolve(name),target);require(hash(target).equals(owners.get(name)),"Original checkpoint copy changed bytes");
                copies.put(name,hash(target));
            }
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);
            row.put("status",metadataOnly?(metadataComplete?"diagnostic_complete":"failed"):(passed?"passed":"failed"));row.put("phase",reportPhase);
            if(metadataOnly){
                row.put("metadata_only",true);row.put("diagnostic_only",true);row.put("passed",false);
                row.put("acceptance_eligible",false);row.put("acceptance_qualified",false);row.put("normal_stop_observed",true);
            }
            row.put("source",source);row.put("run_id",runId);row.put("session",session);row.put("process_id",ProcessHandle.current().pid());
            row.put("owners_sha256",owners);row.put("absent_owners",absentOwners);row.put("level_sha256",hash(world().resolve("level.dat")));
            row.put("checkpoint_copies_sha256",copies);
            row.put("report_sha256",hash(directory.resolve("regional-food-"+reportPhase+".json")));
            Files.writeString(directory.resolve("regional-food-"+reportPhase+"-stopped.json"),JSON.toJson(row));
        }catch(Exception failure){throw new IllegalStateException("Cannot qualify the actual regional process stop",failure);}
    }
    /** Supported mock network transport; the actual Survival player, login,
     * original native wallet and normal playerdata lifecycle remain unchanged. */
    private final class ProofPlayer implements AutoCloseable{
        final ServerPlayer player;final Connection connection;final EmbeddedChannel channel;final CommonListenerCookie cookie;boolean online;
        ProofPlayer(UUID id,String name){
            var profile=new GameProfile(id,name);var initial=CommonListenerCookie.createInitial(profile,false);
            cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            player=new ServerPlayer(server,level,profile,cookie.clientInformation());connection=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(connection);
            NetworkRegistry.configureMockConnection(connection);player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
        }
        void login(){server.getPlayerList().placeNewPlayer(connection,player,cookie);online=true;player.setGameMode(GameType.SURVIVAL);
            require(!player.isCreative()&&!player.isSpectator(),"Native observer was not an actual Survival player");acknowledge();}
        void setup(Vec3 position){require(!player.isPassenger(),"Fixture setup cannot relocate a passenger");player.teleportTo(level,position.x,position.y,position.z,0,0);acknowledge();}
        void acknowledge(){channel.runPendingTasks();channel.checkException();Object packet;
            while((packet=channel.readOutbound())!=null){
                if(packet instanceof ClientboundPlayerPositionPacket move)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                else if(packet instanceof ClientboundKeepAlivePacket keep)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
            }
        }
        @Override public void close(){if(online){server.getPlayerList().remove(player);online=false;}player.discard();channel.finishAndReleaseAll();}
    }
}
