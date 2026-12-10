package com.huntersandgates.test.city;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.society.*;
import com.huntersandgates.worldgen.provider.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Independent normal-process fixture. Original lots and their untouched
 * structure are mandatory; declared furniture is placed only in existing
 * empty supported interior cells. The original owners alone found, hire,
 * publish, walk and pay residents. No test calls employ/payWork, changes a
 * person, spawns a resident, teleports a worker or manufactures an arrival. */
public final class NativePopulationProof {
    private static NativePopulationProof active;
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final List<Direction> HORIZONTAL=List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST);
    private static final String WITNESS="huntersgates:population_probe_body_witness";
    private static final int LOCAL_COMMUTE_RADIUS=96,MAX_SCENE_CHUNKS=196;
    private record Neighborhood(LotInfo home,LotInfo police,LotInfo workshop){}
    private record Furnished(NativeStorefrontEndpoint endpoint,Map<BlockPos,BlockState> before,Map<BlockPos,BlockState> placed){}
    private static final class Walk {
        final UUID person;UUID marker;Vec3 first,last,restorePosition;double distance,maximumStep;boolean pending,paid;long firstTick,paidTick,previousPaid=-1;String workplace="",job="";
        final List<Map<String,Object>> samples=new ArrayList<>(),publications=new ArrayList<>(),bodyObservations=new ArrayList<>();
        Map<String,Object> arrival=Map.of(),checkpointCut=Map.of();
        int publicationCount;
        Walk(UUID person){this.person=person;}
    }
    private final String phase=System.getProperty("huntersgates.storefrontPhase","");
    private final boolean naturalDaily=Boolean.getBoolean("huntersgates.populationDailySchedule");
    private DailySchedule daily;
    private String parentReportHash="";
    private boolean normalStopObserved;
    private boolean dailyPhase(){return phase.equals("home")||phase.equals("nextwork");}
    private final String source=System.getProperty("huntersgates.storefrontSource","");
    private final String session=UUID.randomUUID().toString();
    private final Path directory=FMLPaths.GAMEDIR.get();
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final List<String> checks=new ArrayList<>();
    private final List<Map<String,Object>> inventory=new ArrayList<>(),fixtures=new ArrayList<>(),premiseDiagnostics=new ArrayList<>();
    private List<Map<String,Object>> metadataSearch=List.of();private long metadataMillis;
    private Map<String,Object> metadataBounds=Map.of();
    private List<LotInfo> civicCandidates=List.of(),workshopCandidates=List.of();
    private Map<String,Object> workshopSelection=Map.of(),plazaObstructionControl=Map.of();
    private Map<String,Object> civicSelection=Map.of();
    private final Map<UUID,Walk> walks=new LinkedHashMap<>();
    private final List<Observer> observers=new ArrayList<>();
    private MinecraftServer server;private ServerLevel level;private CityGenerationProvider provider;
    private CompletableFuture<?> pending;private Neighborhood neighborhood;private JsonObject previous,stopped;
    private NativeStorefrontEndpoint home,police,workshop;
    private String infrastructure,rootHash,registryHash;private int stage,cursor,untrackedPublications;private long started,walkingStarted,lastProgress;private boolean finished,passed;
    NativePopulationProof(){
        require(Set.of("fresh","reopen","home","nextwork").contains(phase),"Unknown native population phase");
        require(!dailyPhase()||naturalDaily,"Daily stages require a source-bound natural daylight fixture");
        require(source.matches("[a-f0-9]{40}"),"Native population evidence requires its exact source commit");
        active=this;
        NeoForge.EVENT_BUS.addListener(this::started);NeoForge.EVENT_BUS.addListener(this::stopped);
    }
    /** Read-only RETURN observation. Publication is never travel credit and
     * this callback changes no original person, entity, result or position. */
    public static void observeOriginalPublication(ServerLevel level,CityLifeState.Civilian person,BlockPos spawn,Villager body){
        var proof=active;
        if(proof==null||proof.finished||proof.level!=level||body==null)return;
        var walk=proof.walks.get(person.id());
        if(walk==null){proof.untrackedPublications++;return;}
        walk.publicationCount++;
        if(walk.publications.size()>=2)return;
        var position=person.position();var row=new LinkedHashMap<String,Object>();
        row.put("person",person.id().toString());row.put("entity",body.getUUID().toString());row.put("tick",level.getGameTime());
        row.put("saved_cell",position==null?List.of():List.of(position.x(),position.y(),position.z()));
        row.put("spawn_cell",point(spawn));row.put("position",point(body.position()));row.put("loaded_bodies",loadedBodies(level,person.id()));
        walk.publications.add(row);
    }
    private static int loadedBodies(ServerLevel level,UUID person){
        int count=0;for(var body:level.getAllEntities())if(body.isAlive()&&body.getUUID().equals(person))count++;return count;
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private void started(ServerStartedEvent event){
        server=event.getServer();level=server.overworld();started=System.nanoTime();
        try{
            // The original SocietyBridgeEvents Post listener is already
            // registered at LOWEST. Pinned bus8.0.5 appends equal-priority
            // listeners, so observe only after that tick's original owners.
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Post.class,this::tick);
            require(server.isDedicatedServer()&&Files.isRegularFile(directory.resolve("population-fixture.marker")),"Missing declared native population fixture");
            require(!Files.exists(directory.resolve("population-"+phase+".json")),"Preserve the previous population result");
            provider=CityProviderServer.publishedProvider(level).orElseThrow();
            require(CityProviderServer.bindingFor(level).isPresent()&&!ModernWorldServer.enabled(level),"Original CityWorld must own all generated premises");
            if(phase.equals("fresh")){
                require(InfrastructureServer.planFor(level).isEmpty()&&city().civilians().isEmpty(),"Fresh population scene already owns premises or residents");
                int loaded=level.getChunkSource().getLoadedChunksCount();Set<Long> forced=forced();
                require(NativeStorefrontObservation.observeHome(level,120_000,-120_000).isEmpty()
                        &&NativeStorefrontObservation.observePolice(level,120_000,-120_000).isEmpty()
                        &&loaded==level.getChunkSource().getLoadedChunksCount()&&forced.equals(forced()),"Cold building observation loaded or fabricated native premises");
                checks.add("cold_home_and_police_observation_requested_no_chunks");
                pending=CompletableFuture.supplyAsync(()->NativePopulationMetadata.find(level,lots->cluster(lots).isPresent()));
            }else{
                String parent=phase.equals("home")?"reopen":phase.equals("nextwork")?"home":"fresh";
                previous=read(directory.resolve("population-"+parent+".json"));stopped=read(directory.resolve("population-"+parent+"-stopped.json"));
                parentReportHash=hash(directory.resolve("population-"+parent+".json"));
                require(previous.get("status").getAsString().equals("passed")&&stopped.get("status").getAsString().equals("passed")
                        &&source.equals(previous.get("source").getAsString())&&!session.equals(previous.get("session").getAsString())
                        &&ProcessHandle.current().pid()!=previous.get("process_id").getAsLong(),"Population reopen needs the distinct process after a completed passing stop");
                require(CityLifeCodec.encode(city()).equals(stopped.get("city_json").getAsString()),"Original household and person owner changed before fixture observation");
                infrastructure=previous.get("infrastructure").getAsString();rootHash=previous.get("infrastructure_primary_sha256").getAsString();registryHash=previous.get("registry_primary_sha256").getAsString();
                var plan=InfrastructureServer.planFor(level).orElseThrow();require(plan.fingerprint().equals(infrastructure),"Cold native root identity changed");
                home=plan.facility(previous.get("home_id").getAsString()).orElseThrow().storefront();
                police=plan.facility(previous.get("police_id").getAsString()).orElseThrow().storefront();
                workshop=plan.facility(previous.get("workshop_id").getAsString()).orElseThrow().storefront();
                for(var raw:previous.getAsJsonArray("chunks")){var p=raw.getAsJsonArray();chunks.add(new ChunkPos(p.get(0).getAsInt(),p.get(1).getAsInt()));}
                require(!chunks.isEmpty()&&chunks.size()<=196&&chunks.size()==new HashSet<>(chunks).size(),"Invalid original declared population scene");
                for(var raw:previous.getAsJsonArray("walks")){
                    var row=raw.getAsJsonObject();var walk=new Walk(UUID.fromString(row.get("person").getAsString()));
                    walk.workplace=row.get("workplace").getAsString();walk.job=row.get("job").getAsString();
                    var person=city().civilian(walk.person);require(person!=null&&person.position()!=null,"Original stopped commuter lacks its actual saved position");
                    walk.restorePosition=new Vec3(person.position().x()+.5,person.position().y(),person.position().z()+.5);
                    var savedPerson=java.util.stream.StreamSupport.stream(JSON.fromJson(stopped.get("city_json").getAsString(),JsonObject.class).getAsJsonArray("civilians").spliterator(),false)
                            .map(JsonElement::getAsJsonObject).filter(p->p.get("id").getAsString().equals(walk.person.toString())).findFirst().orElseThrow();
                    walk.previousPaid=savedPerson.get("lastPaidCycle").getAsLong();walk.paid=walk.previousPaid>=0;walks.put(walk.person,walk);
                }
                require(walks.size()==2&&city().households().size()==1&&city().civilians().size()==2&&city().nativeHomeFounded(home.facilityId()),"Original bounded household was not restored exactly");
                checks.addAll(List.of("distinct_normal_process","original_household_and_people_restored_before_fixture_loading"));
                // Original CityLife views are intentionally transient. The
                // original person and last actual position remain in Society;
                // normal publication alone may recreate that person's view.
                stage=1;
            }
            progress();
        }catch(Throwable failure){finish(failure);}
    }
    @SuppressWarnings("unchecked") private void tick(ServerTickEvent.Post event){
        if(event.getServer()!=server||level==null||finished)return;
        try{
            require(System.nanoTime()-started<1_200_000_000_000L,"Native population proof exceeded 20 minutes at stage "+stage);
            for(var observer:observers)observer.acknowledge();
            if(stage==0){
                if(!pending.isDone())return;var found=(NativePopulationMetadata.Result)pending.join();pending=null;
                metadataSearch=found.trace();metadataMillis=found.elapsedMillis();
                require(found.failure().isEmpty(),"Original bounded population metadata query failed: "+found.failure());
                choose(found.lots());stage=1;
            }else if(stage==1){
                if(cursor==chunks.size()){
                    if(chunks.stream().anyMatch(c->level.getChunkSource().getChunkNow(c.x,c.z)==null||!level.areEntitiesLoaded(c.toLong())))return;
                    if(phase.equals("fresh")){furnish();checkPlazaClearance();register();observePremises();walkingStarted=level.getGameTime();stage=2;}
                    else {reopened();observePremises();walkingStarted=level.getGameTime();
                        if(dailyPhase()){daily=new DailySchedule();stage=3;}else stage=2;}
                }else{
                    var cp=chunks.get(cursor);
                    if(pending==null){pending=provider.planLot(level,cp);return;}
                    if(!pending.isDone())return;pending.join();pending=null;cursor++;
                    level.setChunkForced(cp.x,cp.z,true);level.getChunk(cp.x,cp.z,ChunkStatus.FULL,true);
                }
            }else if(stage==2){
                observeWalks();
                if(phase.equals("fresh")&&walks.values().stream().allMatch(w->w.marker!=null&&w.distance>3
                        &&w.samples.stream().anyMatch(sample->!Objects.toString(sample.get("destination"),"").isEmpty()
                            &&Boolean.FALSE.equals(sample.get("navigation_done"))))
                        &&walks.values().stream().anyMatch(w->{var person=city().civilian(w.person);var target=InfrastructureServer.facility(level,person.workplace()).orElse(null);
                            return !person.destination().isEmpty()&&target!=null&&w.last.distanceTo(Vec3.atBottomCenterOf(target.entrance()))>6;})&&coherentStopCut()){
                    require(walks.values().stream().map(w->w.job).collect(java.util.stream.Collectors.toSet()).equals(Set.of("POLICE","ENGINEER")),"Original automatic hiring did not staff both eligible businesses");
                    checks.addAll(List.of("original_automatic_police_and_engineer_hiring","original_home_body_publication","same_original_bodies_started_real_local_walks",
                            "no_native_passenger_ticket_or_offscreen_arrival","no_wage_before_actual_workplace_arrival","stopped_with_original_observed_inflight_commuter",
                            "original_observed_cells_match_native_stop_cut"));
                    finish(null);return;
                }
                if(phase.equals("reopen")&&walks.values().stream().allMatch(w->w.paid&&w.marker!=null)&&coherentStopCut()){
                    require(walks.values().stream().map(w->w.job).collect(java.util.stream.Collectors.toSet()).equals(Set.of("POLICE","ENGINEER")),"Original automatic hiring did not staff both eligible businesses");
                    checks.addAll(List.of("same_original_people_republished_at_saved_actual_positions","cold_original_commute_resumed_with_actual_navigation",
                            "original_police_and_engineer_reached_their_ready_workplaces","no_native_passenger_ticket_or_offscreen_arrival",
                            "no_wage_before_actual_workplace_arrival","original_funded_employers_paid_after_actual_arrival","original_observed_cells_match_native_stop_cut"));
                    finish(null);return;
                }
                require(level.getGameTime()-walkingStarted<12_000,"Original residents did not physically reach and work at their local employers: "+walkRows());
            }else if(stage==3){
                if(daily.observe()&&coherentStopCut()){
                    checks.addAll(List.of("original_daily_people_and_employment_unchanged","daily_same_bodies_navigated_without_teleport_or_ticket",
                            "native_daylight_advanced_without_fixture_time_writes","daily_wages_require_actual_attendance_and_one_new_source_cycle",
                            phase.equals("home")?"original_workers_returned_to_ready_home_in_native_evening":"original_workers_commuted_next_native_workday_and_received_next_cycle_wages",
                            "original_observed_cells_match_native_stop_cut"));
                    finish(null);return;
                }
            }
            if(System.nanoTime()-lastProgress>30_000_000_000L)progress();
        }catch(Throwable failure){finish(failure);}
    }
    private void choose(List<LotInfo> lots){
        for(var lot:lots)inventory.add(Map.of("chunk",List.of(lot.chunk().x,lot.chunk().z),"type",lot.lotClass(),"interior",Objects.toString(lot.interior(),""),
                "street_level",lot.streetLevel(),"nature",lot.naturePercent(),"context",Objects.toString(lot.contextClass(),""),
                "family",Objects.toString(lot.contextFamily(),""),"schematic",Objects.toString(lot.schematicName(),""),"road",lot.isRoad()));
        var homes=lots.stream().filter(l->l.lotClass().equals("HouseLot")&&!l.isSchematic()).toList();
        var originalGovernments=lots.stream().filter(l->l.lotClass().equals("GovernmentBuildingLot")).toList();
        var governments=lots.stream().filter(l->l.lotClass().equals("GovernmentBuildingLot")&&Set.of("City hall","Courthouse").contains(l.interior())&&!l.isSchematic()).toList();
        var stores=lots.stream().filter(l->l.lotClass().equals("StoreBuildingLot")&&l.isShop()&&!l.isSchematic()).toList();
        neighborhood=cluster(lots).orElseThrow(
                ()->new IllegalStateException("The bounded original metadata search found no local native HouseLot/government/store cluster; homes="+homes.size()+", civic="+governments.size()+", stores="+stores.size()
                        +", government_lots="+originalGovernments.size()+", original_government_interiors="+originalGovernments.stream().map(g->Objects.toString(g.interior(),"")).distinct().toList()));
        var points=List.of(neighborhood.home.chunk(),neighborhood.police.chunk(),neighborhood.workshop.chunk());
        int minX=points.stream().mapToInt(p->p.x).min().orElseThrow()-3,maxX=points.stream().mapToInt(p->p.x).max().orElseThrow()+3;
        int minZ=points.stream().mapToInt(p->p.z).min().orElseThrow()-3,maxZ=points.stream().mapToInt(p->p.z).max().orElseThrow()+3;
        require((maxX-minX+1)*(maxZ-minZ+1)<=MAX_SCENE_CHUNKS,"Local native population rectangle exceeds declared 196-chunk bound");
        for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++)chunks.add(new ChunkPos(x,z));
        metadataBounds=Map.ofEntries(Map.entry("basis","Original inclusive lot footprints only; actual doors remain unqualified"),
                Map.entry("home_chunk",List.of(neighborhood.home.chunk().x,neighborhood.home.chunk().z)),
                Map.entry("police_chunk",List.of(neighborhood.police.chunk().x,neighborhood.police.chunk().z)),
                Map.entry("workshop_chunk",List.of(neighborhood.workshop.chunk().x,neighborhood.workshop.chunk().z)),
                Map.entry("home_police_minimum_distance_squared",minimumDoorDistanceSquared(neighborhood.home,neighborhood.police)),
                Map.entry("home_workshop_minimum_distance_squared",minimumDoorDistanceSquared(neighborhood.home,neighborhood.workshop)),
                Map.entry("home_police_center_distance_squared",256*distance(neighborhood.home,neighborhood.police)),
                Map.entry("home_workshop_center_distance_squared",256*distance(neighborhood.home,neighborhood.workshop)),
                Map.entry("declared_rectangle",List.of(minX,minZ,maxX,maxZ)),Map.entry("declared_chunks",chunks.size()),
                Map.entry("actual_door_distance_limit",LOCAL_COMMUTE_RADIUS));
        // This immutable rectangle is the entire physical search. Replacing
        // an unsuitable civic candidate never requests another native chunk.
        civicCandidates=governments.stream().filter(g->near(neighborhood.home,g)
                &&g.chunk().x>minX&&g.chunk().x<maxX&&g.chunk().z>minZ&&g.chunk().z<maxZ)
                .sorted(Comparator.comparingLong((LotInfo g)->distance(neighborhood.home,g))
                        .thenComparingInt(g->g.chunk().x).thenComparingInt(g->g.chunk().z)).limit(16).toList();
        workshopCandidates=stores.stream().filter(s->near(neighborhood.home,s)
                &&s.chunk().x>minX&&s.chunk().x<maxX&&s.chunk().z>minZ&&s.chunk().z<maxZ)
                .sorted(Comparator.comparingLong((LotInfo s)->distance(neighborhood.home,s))
                        .thenComparingInt(s->s.chunk().x).thenComparingInt(s->s.chunk().z)).limit(16).toList();
        checks.add("bounded_original_metadata_selected_real_house_store_and_eligible_government");
        progress();
    }
    private static Optional<Neighborhood> cluster(List<LotInfo> lots){
        var homes=lots.stream().filter(l->l.lotClass().equals("HouseLot")&&!l.isSchematic()).toList();
        var governments=lots.stream().filter(l->l.lotClass().equals("GovernmentBuildingLot")&&Set.of("City hall","Courthouse").contains(l.interior())&&!l.isSchematic()).toList();
        var stores=lots.stream().filter(l->l.lotClass().equals("StoreBuildingLot")&&l.isShop()&&!l.isSchematic()).toList();
        return homes.stream().flatMap(h->governments.stream().filter(g->near(h,g)).flatMap(g->stores.stream().filter(s->near(h,s))
                .map(s->new Neighborhood(h,g,s)))).filter(n->sceneSize(n)<=MAX_SCENE_CHUNKS)
                .min(Comparator.comparingLong(n->distance(n.home,n.police)+distance(n.home,n.workshop)));
    }
    private static long distance(LotInfo a,LotInfo b){long x=(long)a.chunk().x-b.chunk().x,z=(long)a.chunk().z-b.chunk().z;return x*x+z*z;}
    private static long minimumDoorDistanceSquared(LotInfo a,LotInfo b){
        // Doors are somewhere in each original inclusive 16x16 footprint.
        // Chunk centers cannot conservatively reject a 96m physical pair.
        long x=Math.max(0,16*Math.abs((long)a.chunk().x-b.chunk().x)-15);
        long z=Math.max(0,16*Math.abs((long)a.chunk().z-b.chunk().z)-15);
        return x*x+z*z;
    }
    private static boolean near(LotInfo a,LotInfo b){return !a.chunk().equals(b.chunk())
            &&minimumDoorDistanceSquared(a,b)<=(long)LOCAL_COMMUTE_RADIUS*LOCAL_COMMUTE_RADIUS;}
    private static long sceneSize(Neighborhood n){
        long width=Math.max(n.home.chunk().x,Math.max(n.police.chunk().x,n.workshop.chunk().x))
                -(long)Math.min(n.home.chunk().x,Math.min(n.police.chunk().x,n.workshop.chunk().x))+7;
        long depth=Math.max(n.home.chunk().z,Math.max(n.police.chunk().z,n.workshop.chunk().z))
                -(long)Math.min(n.home.chunk().z,Math.min(n.police.chunk().z,n.workshop.chunk().z))+7;
        return width*depth;
    }
    private void furnish(){
        var h=provider.peekLot(level,neighborhood.home.chunk()).orElseThrow();
        require(provider.nativeHomeLot(h),"Loaded original provider metadata did not authorize the declared home");
        int loadedBefore=level.getChunkSource().getLoadedChunksCount();var forcedBefore=forced();
        var attempted=new ArrayList<Map<String,Object>>();var selection=new LinkedHashMap<String,Object>();
        selection.put("initial_workshop_chunk",metadataBounds.get("workshop_chunk"));selection.put("selected_workshop_chunk",List.of());
        selection.put("declared_rectangle",metadataBounds.get("declared_rectangle"));selection.put("candidate_limit",16);
        selection.put("loaded_chunks_before",loadedBefore);selection.put("candidates",attempted);workshopSelection=selection;
        try{
            for(var candidate:workshopCandidates){
                var lot=provider.peekLot(level,candidate.chunk()).orElseThrow();
                require(provider.nativeStorefrontLot(lot)&&lot.nativeType().equals(candidate.lotClass())
                        &&lot.interior().equals(Objects.toString(candidate.interior(),"")),"Loaded original workshop metadata changed");
                var row=new LinkedHashMap<String,Object>();row.put("chunk",List.of(lot.chunk().x,lot.chunk().z));
                row.put("type",lot.nativeType());row.put("interior",lot.interior());attempted.add(row);
                var equipped=tryFurnishBuilding(lot,FacilityKind.WORKSHOP,true);
                if(equipped==null){row.put("outcome","physical_admission_failed");continue;}
                var employer=equipped.endpoint;row.put("door",point(employer.door()));
                // Before any property exists, furnish a genuinely accessible
                // bedroom whose independently observed entrance can reach this
                // employer. An out-of-range trial is restored before trying
                // another existing room. No building or saved endpoint moves.
                var residence=tryFurnishBuilding(h,FacilityKind.HOUSE,true,e->e.site().equals(employer.site())
                        &&e.door().distSqr(employer.door())<=LOCAL_COMMUTE_RADIUS*LOCAL_COMMUTE_RADIUS);
                if(residence==null){
                    equipped.before.forEach((at,state)->level.setBlock(at,state,2));
                    row.put("outcome","bounded_home_admission_failed");continue;
                }
                home=residence.endpoint;workshop=employer;
                row.put("home_door",point(home.door()));row.put("same_city",home.site().equals(workshop.site()));
                row.put("actual_home_distance_squared",home.door().distSqr(workshop.door()));row.put("outcome","selected");
                selection.put("selected_workshop_chunk",List.of(lot.chunk().x,lot.chunk().z));
                police=selectLoadedCivic();
                retainFurniture(residence,FacilityKind.HOUSE);retainFurniture(equipped,FacilityKind.WORKSHOP);
                require(home.site().equals(police.site())&&home.door().distSqr(police.door())<=LOCAL_COMMUTE_RADIUS*LOCAL_COMMUTE_RADIUS,
                        "Actual observed civic premises left the original bounded local employment geography");
                checks.add("original_native_structures_retained_with_declared_empty_cell_furniture");return;
            }
            throw new IllegalStateException("The original loaded population rectangle has no physically qualified home/workshop pair within 96 blocks: "+attempted);
        }finally{
            selection.put("loaded_chunks_after",level.getChunkSource().getLoadedChunksCount());selection.put("forced_chunks_unchanged",forcedBefore.equals(forced()));
            require(loadedBefore==level.getChunkSource().getLoadedChunksCount()&&forcedBefore.equals(forced()),"Workshop selection changed native chunk ownership");
        }
    }
    /** Before any economic owner exists, briefly obstruct one actual saved
     * plaza head cell. Restore its exact state in finally; no terrain is cleared,
     * road built, or failed scene admitted. The same receipt must fail then pass. */
    private void checkPlazaClearance(){
        if(workshop.plaza()==null)return;
        var access=workshop.plaza();var column=workshop.connector().stream()
                .filter(c->access.lots().stream().anyMatch(ref->ref.x()==(c.x()>>4)&&ref.z()==(c.z()>>4))).findFirst().orElseThrow();
        var at=new BlockPos(column.x(),Math.floorDiv(column.surface16()+15,16)+1,column.z());
        var before=level.getBlockState(at);int loaded=level.getChunkSource().getLoadedChunksCount();var forced=forced();
        var row=new LinkedHashMap<String,Object>();plazaObstructionControl=row;
        row.put("position",point(at));row.put("before_block",net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(before.getBlock()).toString());
        row.put("test_block","minecraft:stone");row.put("loaded_chunks_before",loaded);
        require(before.isAir()&&level.getBlockEntity(at)==null&&city().initialCapital()==0&&city().totalGold()==0&&city().civilians().isEmpty(),
                "Plaza obstruction control requires its actual empty head cell before original economic registration");
        boolean initial=NativeStorefrontObservation.matches(level,workshop);row.put("matches_before",initial);
        require(initial,"Original plaza receipt was not physically ready before its obstruction control");
        try{
            level.setBlock(at,Blocks.STONE.defaultBlockState(),2);
            require(level.getBlockState(at).is(Blocks.STONE),"Native obstruction was not actually placed");
            boolean blocked=NativeStorefrontObservation.matches(level,workshop);row.put("matches_blocked",blocked);
            require(!blocked,"Actual plaza head obstruction did not revoke its original native receipt");
        }finally{level.setBlock(at,before,2);}
        boolean restored=level.getBlockState(at).equals(before),matches=NativeStorefrontObservation.matches(level,workshop);
        row.put("block_restored_exactly",restored);row.put("matches_restored",matches);
        row.put("loaded_chunks_after",level.getChunkSource().getLoadedChunksCount());row.put("forced_chunks_unchanged",forced.equals(forced()));
        boolean empty=city().initialCapital()==0&&city().totalGold()==0&&city().civilians().isEmpty();row.put("economic_owners_empty_before_and_after",empty);
        require(restored&&matches&&empty&&loaded==level.getChunkSource().getLoadedChunksCount()&&forced.equals(forced()),
                "Plaza obstruction control changed original blocks, chunk ownership or economic owners");
        checks.add("original_plaza_obstruction_rejected_and_exactly_restored_before_registration");
    }
    private NativeStorefrontEndpoint selectLoadedCivic(){
        int loadedBefore=level.getChunkSource().getLoadedChunksCount();var forcedBefore=forced();
        var attempted=new ArrayList<Map<String,Object>>();var selection=new LinkedHashMap<String,Object>();
        selection.put("initial_police_chunk",metadataBounds.get("police_chunk"));selection.put("selected_police_chunk",List.of());
        selection.put("declared_rectangle",metadataBounds.get("declared_rectangle"));selection.put("candidate_limit",16);
        selection.put("loaded_chunks_before",loadedBefore);selection.put("candidates",attempted);civicSelection=selection;
        try{
            for(var candidate:civicCandidates){
                var lot=provider.peekLot(level,candidate.chunk()).orElseThrow();
                require(provider.nativeGovernmentLot(lot)&&lot.nativeType().equals(candidate.lotClass())
                        &&lot.interior().equals(candidate.interior()),"Loaded original civic metadata changed");
                var row=new LinkedHashMap<String,Object>();row.put("chunk",List.of(lot.chunk().x,lot.chunk().z));
                row.put("type",lot.nativeType());row.put("interior",lot.interior());attempted.add(row);
                var roads=new ArrayList<List<Integer>>();
                for(var direction:HORIZONTAL){
                    var cp=new ChunkPos(lot.chunk().x+direction.getStepX(),lot.chunk().z+direction.getStepZ());
                    require(chunks.contains(cp)&&level.getChunkSource().getChunkNow(cp.x,cp.z)!=null,"Civic selection escaped the original loaded scene");
                    var adjacent=provider.peekLot(level,cp).orElse(null);
                    if(adjacent!=null&&adjacent.road())roads.add(List.of(cp.x,cp.z));
                }
                row.put("adjacent_native_roads",roads);
                if(roads.isEmpty()){row.put("outcome","native_road_missing");continue;}
                var furnishing=tryFurnishBuilding(lot,FacilityKind.POLICE,false);
                if(furnishing==null){row.put("outcome","physical_admission_failed");continue;}
                var endpoint=furnishing.endpoint;double distance=home.door().distSqr(endpoint.door());
                row.put("door",point(endpoint.door()));row.put("actual_home_distance_squared",distance);row.put("same_city",home.site().equals(endpoint.site()));
                if(!home.site().equals(endpoint.site())||distance>LOCAL_COMMUTE_RADIUS*LOCAL_COMMUTE_RADIUS){
                    furnishing.before.forEach((at,state)->level.setBlock(at,state,2));row.put("outcome","local_geography_rejected");continue;
                }
                retainFurniture(furnishing,FacilityKind.POLICE);row.put("outcome","selected");
                selection.put("selected_police_chunk",List.of(lot.chunk().x,lot.chunk().z));
                checks.add("eligible_civic_selected_only_within_original_loaded_scene");return endpoint;
            }
            throw new IllegalStateException("The original loaded population rectangle contains no physically qualified eligible civic premises within 96 blocks: "+attempted);
        }finally{
            selection.put("loaded_chunks_after",level.getChunkSource().getLoadedChunksCount());selection.put("forced_chunks_unchanged",forcedBefore.equals(forced()));
            require(loadedBefore==level.getChunkSource().getLoadedChunksCount()&&forcedBefore.equals(forced()),"Civic selection changed native chunk ownership");
        }
    }
    private NativeStorefrontEndpoint furnishBuilding(CityGenerationProvider.Lot lot,FacilityKind kind){
        var furnishing=tryFurnishBuilding(lot,kind,true);
        require(furnishing!=null,"Actual native "+lot.nativeType()+" at "+lot.chunk()+" lacks the required complete reachable ground-floor furniture and road access");
        retainFurniture(furnishing,kind);return furnishing.endpoint;
    }
    private void retainFurniture(Furnished furnishing,FacilityKind kind){
        for(var entry:furnishing.placed.entrySet())fixtures.add(Map.of("use",kind.name(),"position",point(entry.getKey()),"before",furnishing.before.get(entry.getKey()).toString(),"after",entry.getValue().toString()));
    }
    private Furnished tryFurnishBuilding(CityGenerationProvider.Lot lot,FacilityKind kind,boolean diagnose){
        return tryFurnishBuilding(lot,kind,diagnose,e->true);
    }
    private Furnished tryFurnishBuilding(CityGenerationProvider.Lot lot,FacilityKind kind,boolean diagnose,
            java.util.function.Predicate<NativeStorefrontEndpoint> eligible){
        NativeStorefrontEndpoint observed=observe(lot.chunk(),kind);if(observed!=null&&eligible.test(observed))return new Furnished(observed,Map.of(),Map.of());
        int base=lot.streetLevel()+1;
        for(int y=base;y<=base+7;y++)for(int z=lot.chunk().getMinBlockZ();z<=lot.chunk().getMaxBlockZ();z++)for(int x=lot.chunk().getMinBlockX();x<=lot.chunk().getMaxBlockX();x++){
            var door=new BlockPos(x,y,z);var state=level.getBlockState(door);
            if(!(state.getBlock() instanceof DoorBlock)||state.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
            for(var direction:HORIZONTAL){
                if(direction.getAxis()!=state.getValue(DoorBlock.FACING).getAxis())continue;
                var cells=interior(lot.chunk(),door.relative(direction),door);if(cells.size()<6)continue;
                var furnishing=place(lot.chunk(),kind,door,cells,eligible);if(furnishing==null)continue;
                return furnishing;
            }
        }
        // Preserve the actual rejected scene after every unsuccessful furniture
        // arrangement was restored. This never plans metadata, loads terrain,
        // changes the original observer, or turns a diagnostic into admission.
        if(diagnose)try{premiseDiagnostics.add(premiseFailureSnapshot(lot,kind));}
        catch(Exception diagnostic){premiseDiagnostics.add(Map.of("kind",kind.name(),"chunk",List.of(lot.chunk().x,lot.chunk().z),"diagnostic_error",diagnostic.toString()));}
        return null;
    }
    /** Failure-only, bounded observation of already loaded native blocks. The
     * original 256-column observer and all acceptance limits remain unchanged.
     * Straight strips are diagnostic samples, not proposed connector paths. */
    private Map<String,Object> premiseFailureSnapshot(CityGenerationProvider.Lot lot,FacilityKind kind){
        int loadedBefore=level.getChunkSource().getLoadedChunksCount();var forcedBefore=forced();
        var row=new LinkedHashMap<String,Object>();row.put("kind",kind.name());row.put("chunk",List.of(lot.chunk().x,lot.chunk().z));
        row.put("scope","failure-only loaded block samples; no endpoint or path qualification");
        var nearby=new LinkedHashMap<ChunkPos,CityGenerationProvider.Lot>();var lots=new ArrayList<Map<String,Object>>();
        var positions=new ArrayList<ChunkPos>();positions.add(lot.chunk());
        for(var direction:HORIZONTAL)positions.add(new ChunkPos(lot.chunk().x+direction.getStepX(),lot.chunk().z+direction.getStepZ()));
        for(var cp:positions){
            var found=provider.peekLot(level,cp).orElse(null);if(found!=null)nearby.put(cp,found);
            var meta=new LinkedHashMap<String,Object>();meta.put("chunk",List.of(cp.x,cp.z));meta.put("loaded",level.getChunkSource().getChunkNow(cp.x,cp.z)!=null);
            meta.put("id",found==null?"":found.id());meta.put("type",found==null?"":found.nativeType());meta.put("interior",found==null?"":found.interior());
            meta.put("road",found!=null&&found.road());meta.put("street_level",found==null?null:found.streetLevel());
            meta.put("schematic",found==null?"":found.schematic().orElse(""));lots.add(meta);
        }
        row.put("cached_lots",lots);row.put("metadata_operation","five read-only provider.peekLot calls; no native lotAt or planning calls");
        var palettes=new LinkedHashMap<String,List<String>>();
        for(String name:List.of("palette/modern/street/surface","palette/modern/street/lines","palette/modern/street/sidewalk","palette/street/sidewalk")){
            var key=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cityworld",name));
            var blocks=new TreeSet<String>();
            for(var holder:net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTagOrEmpty(key))
                blocks.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(holder.value()).toString());
            palettes.put(name,List.copyOf(blocks));
        }
        row.put("loaded_street_palettes",palettes);
        var chunk=level.getChunkSource().getChunkNow(lot.chunk().x,lot.chunk().z);
        var doors=new ArrayList<Map<String,Object>>();var columns=new LinkedHashMap<BlockPos,Map<String,Object>>();
        var materials=provider.nativeParkingAccessMaterials(level,false);int lowerDoors=0;
        if(chunk!=null)for(int y=lot.streetLevel()+1;y<=lot.streetLevel()+8;y++)
            for(int z=lot.chunk().getMinBlockZ();z<=lot.chunk().getMaxBlockZ();z++)for(int x=lot.chunk().getMinBlockX();x<=lot.chunk().getMaxBlockX();x++){
                var door=new BlockPos(x,y,z);var state=chunk.getBlockState(door);
                if(!(state.getBlock() instanceof DoorBlock)||state.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
                lowerDoors++;if(doors.size()>=16)continue;
                doors.add(Map.of("position",point(door),"lower",state.toString(),"upper",chunk.getBlockState(door.above()).toString()));
                for(var direction:HORIZONTAL){
                    if(direction.getAxis()!=state.getValue(DoorBlock.FACING).getAxis())continue;
                    // Include both immediate sides and the first neighboring
                    // column; three lateral samples expose a pillar without
                    // fabricating a detour around it.
                    for(int distance=-1;distance<=16;distance++){
                        var at=door.relative(direction,distance);var cp=new ChunkPos(at);
                        if(Math.abs(cp.x-lot.chunk().x)+Math.abs(cp.z-lot.chunk().z)>1)break;
                        for(int lateral=-1;lateral<=1;lateral++){
                            var sample=at.relative(direction.getClockWise(),lateral);var sampleChunk=new ChunkPos(sample);
                            if(columns.size()>=256||columns.containsKey(sample)||Math.abs(sampleChunk.x-lot.chunk().x)+Math.abs(sampleChunk.z-lot.chunk().z)>1)continue;
                            var loaded=level.getChunkSource().getChunkNow(sampleChunk.x,sampleChunk.z);if(loaded==null)continue;
                            var nativeLot=nearby.get(sampleChunk);var column=new LinkedHashMap<String,Object>();
                            column.put("feet_cell",point(sample));column.put("lot_id",nativeLot==null?"":nativeLot.id());
                            column.put("metadata_allowed",nativeLot!=null&&(sampleChunk.equals(lot.chunk())?nativeLot.equals(lot):nativeLot.road()));
                            var cells=new ArrayList<Map<String,Object>>();
                            for(int supportY=Math.max(loaded.getMinBuildHeight()+1,y-4);supportY<=Math.min(loaded.getMaxBuildHeight()-3,y);supportY++){
                                var support=new BlockPos(sample.getX(),supportY,sample.getZ());var block=loaded.getBlockState(support);
                                var cell=new LinkedHashMap<String,Object>();cell.put("position",point(support));cell.put("state",block.toString());
                                cell.put("air",block.isAir());cell.put("fluid_empty",block.getFluidState().isEmpty());cell.put("block_entity",block.hasBlockEntity());
                                cell.put("native_road_material",materials.test(block));
                                cell.put("headroom",List.of(loaded.getBlockState(support.above()).toString(),loaded.getBlockState(support.above(2)).toString()));
                                cell.put("collision_boxes",block.getCollisionShape(loaded,support).toAabbs().stream()
                                        .map(box->List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ)).toList());
                                var stair=NativePedestrianSupport.straightStairSurface16(loaded,support);
                                cell.put("canonical_stair_surface16",stair.isPresent()?stair.getAsInt():null);cells.add(cell);
                            }
                            column.put("support_cells",cells);columns.put(sample,column);
                        }
                        if(distance>=0&&!cp.equals(lot.chunk()))break;
                    }
                }
            }
        row.put("lower_doors_seen",lowerDoors);row.put("doors",doors);row.put("columns",new ArrayList<>(columns.values()));
        row.put("maximum_recorded_doors",16);row.put("maximum_recorded_columns",256);
        row.put("loaded_chunks_before",loadedBefore);row.put("loaded_chunks_after",level.getChunkSource().getLoadedChunksCount());
        row.put("forced_chunks_unchanged",forcedBefore.equals(forced()));
        require(loadedBefore==level.getChunkSource().getLoadedChunksCount()&&forcedBefore.equals(forced()),"Premise failure diagnostic changed native chunk ownership");
        return row;
    }
    private List<BlockPos> interior(ChunkPos cp,BlockPos first,BlockPos door){
        var queue=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();var cells=new ArrayList<BlockPos>();
        if(!inside(cp,first)||!emptyRoom(first))return cells;queue.add(first);seen.add(first);
        while(!queue.isEmpty()&&seen.size()<=256){
            var at=queue.removeFirst();if(at.distManhattan(door)>=3)cells.add(at);
            for(var d:HORIZONTAL){var next=at.relative(d);if(inside(cp,next)&&seen.add(next)&&emptyRoom(next))queue.addLast(next);}
        }
        return cells;
    }
    private Furnished place(ChunkPos cp,FacilityKind kind,BlockPos door,List<BlockPos> cells,java.util.function.Predicate<NativeStorefrontEndpoint> eligible){
        var arrangements=new ArrayList<Map<BlockPos,BlockState>>();
        if(kind==FacilityKind.HOUSE){
            var pairs=new ArrayList<Map<BlockPos,BlockState>>();
            for(var foot:cells)for(var direction:List.of(Direction.NORTH,Direction.EAST)){
                var head=foot.relative(direction);if(!cells.contains(head)||head.distManhattan(door)<3)continue;
                pairs.add(Map.of(foot,Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART,BedPart.FOOT).setValue(BedBlock.FACING,direction),
                        head,Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART,BedPart.HEAD).setValue(BedBlock.FACING,direction)));
            }
            // A generated bedroom can already own one legitimate bed. Try a
            // bounded single-bed addition before two-bed empty-room layouts.
            pairs.stream().limit(16).forEach(arrangements::add);
            outer:for(int a=0;a<pairs.size();a++)for(int b=a+1;b<pairs.size();b++){
                var second=pairs.get(b);
                if(pairs.get(a).keySet().stream().anyMatch(p->second.keySet().stream().anyMatch(q->p.distManhattan(q)<2)))continue;
                var blocks=new LinkedHashMap<>(pairs.get(a));blocks.putAll(pairs.get(b));arrangements.add(blocks);if(arrangements.size()==32)break outer;
            }
        }else{
            var separated=new ArrayList<BlockPos>();for(var at:cells)if(separated.stream().allMatch(old->old.distManhattan(at)>=3))separated.add(at);
            outer:for(int a=0;a<separated.size();a++)for(int b=a+1;b<separated.size();b++){
                if(kind==FacilityKind.POLICE){arrangements.add(Map.of(separated.get(a),Blocks.LECTERN.defaultBlockState(),separated.get(b),Blocks.BELL.defaultBlockState()));if(arrangements.size()==32)break outer;}
                else for(int c=b+1;c<separated.size();c++){
                    arrangements.add(Map.of(separated.get(a),Blocks.CRAFTING_TABLE.defaultBlockState(),separated.get(b),Blocks.FURNACE.defaultBlockState(),separated.get(c),Blocks.ANVIL.defaultBlockState()));
                    if(arrangements.size()==32)break outer;
                }
            }
        }
        for(var blocks:arrangements){
            var before=new LinkedHashMap<BlockPos,BlockState>();
            for(var entry:blocks.entrySet()){
                require(level.getBlockState(entry.getKey()).isAir()&&level.getBlockEntity(entry.getKey())==null,"Furniture fixture may replace only empty native cells");
                before.put(entry.getKey(),level.getBlockState(entry.getKey()));level.setBlock(entry.getKey(),entry.getValue(),2);
            }
            var endpoint=observe(cp,kind);
            if(endpoint!=null&&eligible.test(endpoint)){
                var qualified=new HashSet<BlockPos>();
                if(endpoint.use()!=null)endpoint.use().fixtures().forEach(f->qualified.add(f.position()));
                if(endpoint.workshop()!=null)endpoint.workshop().stations().forEach(f->qualified.add(f.position()));
                if(qualified.containsAll(blocks.keySet()))return new Furnished(endpoint,Map.copyOf(before),Map.copyOf(blocks));
            }
            before.forEach((at,state)->level.setBlock(at,state,2));
        }
        return null;
    }
    private NativeStorefrontEndpoint observe(ChunkPos cp,FacilityKind kind){return switch(kind){
        case HOUSE->NativeStorefrontObservation.observeHome(level,cp.x,cp.z).orElse(null);
        case POLICE->NativeStorefrontObservation.observePolice(level,cp.x,cp.z).orElse(null);
        case WORKSHOP->NativeStorefrontObservation.observeWorkshop(level,cp.x,cp.z).orElse(null);
        default->throw new IllegalArgumentException("Unsupported population proof premises");
    };}
    private boolean emptyRoom(BlockPos at){
        var floor=level.getBlockState(at.below());
        if(!level.getBlockState(at).isAir()||!level.getBlockState(at.above()).isAir()||floor.hasBlockEntity()||!floor.getFluidState().isEmpty()||!floor.isCollisionShapeFullBlock(level,at.below()))return false;
        for(int dy=2;dy<=8;dy++){var roof=level.getBlockState(at.above(dy));if(!roof.hasBlockEntity()&&roof.getFluidState().isEmpty()&&roof.isCollisionShapeFullBlock(level,at.above(dy)))return true;}return false;
    }
    private static boolean inside(ChunkPos cp,BlockPos at){return at.getX()>>4==cp.x&&at.getZ()>>4==cp.z;}
    private void register()throws Exception{
        var owner=server.createCommandSourceStack().withPermission(4);var commands=server.getCommands().getDispatcher();
        require(city().properties().isEmpty()&&city().civilians().isEmpty()&&city().totalGold()==0,"Fresh original CityLife owner was already populated");
        require(!NativeStorefrontRegistration.registerHome(owner.withPermission(2),home.chunkX(),home.chunkZ()).ok(),"Permission two founded an original household");
        require(commands.execute("nativebuilding register-home "+home.chunkX()+" "+home.chunkZ(),owner)==1,"Original native home registration failed");
        require(city().nativeHomeFounded(home.facilityId())&&city().households().size()==1&&city().civilians().size()==2
                &&city().civilians().stream().allMatch(c->c.gold()==200&&c.location().equals(home.facilityId())&&c.workplace().isEmpty()&&c.position()==null&&level.getEntity(c.id())==null),"Home founding did not retain exactly two original unmaterialized adults and funded grants");
        require(city().civilians().stream().allMatch(c->c.job()==CityLifeState.Job.CLERK),"This original household includes a student; the declared two-worker scene cannot substitute or reclassify that resident");
        commands.execute("time set 1000",owner);commands.execute("gamerule doDaylightCycle "+naturalDaily,owner);commands.execute("gamerule doMobSpawning false",owner);
        require(commands.execute("nativebuilding register-police "+police.chunkX()+" "+police.chunkZ(),owner)==1
                &&commands.execute("nativestorefront register-workshop "+workshop.chunkX()+" "+workshop.chunkZ(),owner)==1,"Original civic/employer registrations failed");
        require(city().business(police.facilityId()).job()==CityLifeState.Job.POLICE&&city().business(workshop.facilityId()).job()==CityLifeState.Job.ENGINEER
                &&city().businesses().stream().allMatch(b->b.employees().isEmpty()&&b.totalWages()==0),"Fixture assigned original jobs or paid wages before normal lifecycle ticks");
        infrastructure=InfrastructureServer.planFor(level).orElseThrow().fingerprint();rootHash=hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat"));registryHash=hash(world().resolve("data/"+NativeStorefrontSavedData.NAME+".dat"));
        String before=CityLifeCodec.encode(city());var receipt=registry();
        require(receipt.getInt("schema")== (workshop.plaza()==null?3:4),"Premises did not retain their exact direct-road or plaza physical schema");
        for(var endpoint:List.of(home,police,workshop)){
            String command=endpoint==home?"nativebuilding register-home":endpoint==police?"nativebuilding register-police":"nativestorefront register-workshop";
            require(commands.execute(command+" "+endpoint.chunkX()+" "+endpoint.chunkZ(),owner)==1,"Original premise replay failed");
        }
        require(before.equals(CityLifeCodec.encode(city()))&&receipt.equals(registry()),"Original premise replay refilled a household, account or stock");
        var bedReceipt=((NativeBuildingUse.Home)home.use()).beds().getFirst();
        var bed=bedReceipt.head().position();var foot=bedReceipt.foot().position();
        var bedState=level.getBlockState(bed);var footState=level.getBlockState(foot);
        try{level.setBlock(bed,Blocks.AIR.defaultBlockState(),2);require(!InfrastructureServer.isReady(level,home.facilityId()),"Incomplete original bed retained native-home readiness");}
        finally{
            // Vanilla propagates a removed head to its foot even without the
            // neighbour notification flag. Restore the complete original pair
            // atomically with respect to shape updates, then verify both bytes.
            int flags=net.minecraft.world.level.block.Block.UPDATE_CLIENTS|net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
            level.setBlock(bed,bedState,flags);level.setBlock(foot,footState,flags);
        }
        require(level.getBlockState(bed).equals(bedState)&&level.getBlockState(foot).equals(footState),
                "Original complete bed was not exactly restored after the real missing-head control");
        var lectern=((NativeBuildingUse.Police)police.use()).lectern().position();var lecternState=level.getBlockState(lectern);
        try{level.setBlock(lectern,Blocks.AIR.defaultBlockState(),2);require(!InfrastructureServer.isReady(level,police.facilityId()),"Missing original civic equipment retained police readiness");}
        finally{level.setBlock(lectern,lecternState,2);}
        require(before.equals(CityLifeCodec.encode(city()))&&receipt.equals(registry()),"Exact fixture restoration changed original economic owners or receipts");
        for(var endpoint:List.of(home,police,workshop))require(InfrastructureServer.isReady(level,endpoint.facilityId()),
                "Exact fixture restoration failed original physical readiness: "+endpoint.facilityKind()+" "+endpoint.facilityId());
        for(var person:city().civilians())walks.put(person.id(),new Walk(person.id()));
        checks.addAll(List.of("actual_permission_four_home_civic_and_workshop_commands","permission_two_denied","exactly_one_original_household_and_two_funded_adults",
                "original_civic_and_workshop_accounts_without_assigned_employees","original_registration_replay_did_not_refill","missing_bed_or_civic_station_held_readiness","exact_restore_retained_original_owners"));
        conserve();progress();
    }
    /** Survival observers must not occupy any original pedestrian connector.
     * In particular, a two-column home connector has no third column: using
     * its first column blocks the exact return-home entrance. This searches
     * only a fixed3-block neighborhood of already declared loaded streets,
     * without placing blocks, loading a chunk or changing an original actor. */
    private BlockPos observerCell(NativeStorefrontEndpoint endpoint){
        var endpoints=List.of(home,police,workshop);var end=endpoint.connector().getLast();
        var candidates=new ArrayList<BlockPos>();int y=Math.floorDiv(end.surface16()+15,16);
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)for(int dy:new int[]{0,-1,1,-2,2,-3,3}){
            var at=new BlockPos(end.x()+dx,y+dy,end.z()+dz);
            if(!chunks.contains(new ChunkPos(at))||!level.hasChunkAt(at)||!level.hasChunkAt(at.above())||!level.hasChunkAt(at.below())
                    ||level.isOutsideBuildHeight(at)||level.isOutsideBuildHeight(at.above())||!level.getWorldBorder().isWithinBounds(at))continue;
            if(endpoints.stream().anyMatch(e->e.footprint().contains(at.getX(),at.getZ())
                    ||e.connector().stream().anyMatch(c->{long x=(long)c.x()-at.getX(),z=(long)c.z()-at.getZ();return x*x+z*z<4;})))continue;
            if(!level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP))continue;
            var volume=new net.minecraft.world.phys.AABB(at.getX()+.2,at.getY(),at.getZ()+.2,at.getX()+.8,at.getY()+1.95,at.getZ()+.8);
            if(!level.noCollision(null,volume)||level.containsAnyLiquid(volume)
                    ||!level.getEntities((net.minecraft.world.entity.Entity)null,volume,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())continue;
            candidates.add(at);
        }
        candidates.sort(Comparator.comparingDouble((BlockPos at)->at.distSqr(new BlockPos(end.x(),y,end.z())))
                .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getY));
        require(!candidates.isEmpty(),"No safe off-connector survival observer cell in the original fixed loaded neighborhood: "+endpoint.facilityKind());
        return candidates.getFirst();
    }
    private void observePremises(){
        for(var endpoint:List.of(home,police,workshop)){
            var at=observerCell(endpoint);
            var observer=new Observer(observers.size());observer.login(at);observers.add(observer);
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_POPULATION_OBSERVER_OFF_CONNECTOR kind={} position={} connector_columns={}",
                    endpoint.facilityKind(),at,endpoint.connector().size());
        }
    }
    private void observeWalks(){
        require(untrackedPublications==0,"Original population published an untracked resident");
        var rows=JSON.fromJson(CityLifeCodec.encode(city()),JsonObject.class).getAsJsonArray("civilians");
        for(var walk:walks.values()){
            var person=city().civilian(walk.person);require(person!=null&&person.home().equals(home.facilityId())&&person.trip()==null,"Original resident identity/home changed or native passenger ticket was admitted");
            var row=java.util.stream.StreamSupport.stream(rows.spliterator(),false).map(JsonElement::getAsJsonObject).filter(r->r.get("id").getAsString().equals(person.id().toString())).findFirst().orElseThrow();
            long paid=row.get("lastPaidCycle").getAsLong();var actual=level.getEntity(person.id());
            int loaded=loadedBodies(level,person.id());
            require(walk.bodyObservations.size()<12_000,"Native body observations escaped the original commute tick bound");
            walk.bodyObservations.add(Map.of("tick",level.getGameTime(),"entity",actual==null?"":actual.getUUID().toString(),"loaded_bodies",loaded));
            require(loaded==(actual==null?0:1),"Original worker body duplicated or differs from the native visible lookup");
            if(actual==null){require(walk.marker==null&&paid==walk.previousPaid,"Original walking body disappeared or offscreen work paid a resident");continue;}
            require(actual instanceof Villager&&actual.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG),"Actual resident body is not the original CityLife publication");
            var body=(Villager)actual;
            if(walk.marker==null){
                require(walk.publicationCount==1&&walk.publications.size()==1,"Original worker lacks one successful original publication observation");
                var publication=walk.publications.getFirst();
                var spawn=(List<?>)publication.get("spawn_cell");var published=(List<?>)publication.get("position");
                var saved=(List<?>)publication.get("saved_cell");
                require(publication.get("person").equals(person.id().toString())&&publication.get("entity").equals(person.id().toString())
                        &&publication.get("loaded_bodies").equals(1)
                        &&((Number)published.get(0)).doubleValue()==((Number)spawn.get(0)).doubleValue()+.5
                        &&((Number)published.get(1)).doubleValue()==((Number)spawn.get(1)).doubleValue()
                        &&((Number)published.get(2)).doubleValue()==((Number)spawn.get(2)).doubleValue()+.5,
                        "Original worker publication changed its UUID, native cell or exact position");
                if(phase.equals("reopen"))require(saved.equals(spawn)&&walk.restorePosition!=null
                        &&walk.restorePosition.equals(new Vec3(((Number)published.get(0)).doubleValue(),((Number)published.get(1)).doubleValue(),((Number)published.get(2)).doubleValue())),
                        "Cold original worker was not published at its exact primary saved observed cell");
                if(phase.equals("fresh"))require(home.footprint().contains(body.getBlockX(),body.getBlockZ())||body.distanceToSqr(Vec3.atBottomCenterOf(home.door()))<=16,"Original resident first appeared away from its home");
                else require(walk.restorePosition!=null&&body.position().distanceTo(walk.restorePosition)<1.5,"Cold original person appeared away from the exact saved actual position");
                require(!body.getPersistentData().hasUUID(WITNESS),"Unexpected previous diagnostic body witness");walk.marker=UUID.randomUUID();body.getPersistentData().putUUID(WITNESS,walk.marker);
                walk.first=body.position();walk.firstTick=level.getGameTime();
            }else require(walk.publicationCount==1&&body.getPersistentData().hasUUID(WITNESS)&&walk.marker.equals(body.getPersistentData().getUUID(WITNESS)),"Original worker body was silently replaced or republished");
            if(walk.last!=null){double moved=body.position().distanceTo(walk.last);require(moved<3,"Original local worker jumped instead of navigating: "+moved);walk.distance+=moved;walk.maximumStep=Math.max(walk.maximumStep,moved);}
            walk.last=body.position();walk.workplace=person.workplace();walk.job=person.job().name();
            if(walk.previousPaid>=0)require(paid==walk.previousPaid,"Cold original employee replayed its already-paid cycle");
            if(!person.destination().isEmpty()){
                walk.pending=true;require(paid==-1&&person.location().equals(home.facilityId()),"Pending original commute received a wage or advanced its saved location");
            }
            if((walk.samples.isEmpty()||level.getGameTime()%20==0)&&walk.samples.size()<128){
                var sample=new LinkedHashMap<String,Object>();sample.put("tick",level.getGameTime());sample.put("position",point(body.position()));
                sample.put("location",person.location());sample.put("destination",person.destination());sample.put("routine",person.routine().name());sample.put("paid_cycle",paid);
                sample.put("walk_target",body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(target->
                        Map.of("position",point(target.getTarget().currentBlockPosition()),"speed",target.getSpeedModifier(),"close_enough",target.getCloseEnoughDist())).orElse(Map.of()));
                sample.put("potential_job_site",body.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).map(Object::toString).orElse(""));
                sample.put("job_site",body.getBrain().getMemory(MemoryModuleType.JOB_SITE).map(Object::toString).orElse(""));
                var path=body.getNavigation().getPath();sample.put("native_path_target",path==null?null:point(path.getTarget()));sample.put("navigation_done",body.getNavigation().isDone());
                sample.put("no_ai",body.isNoAi());sample.put("health",body.getHealth());walk.samples.add(sample);
            }
            if(paid>=0&&!walk.paid){
                var employer=InfrastructureServer.facility(level,person.workplace()).orElseThrow();
                require(walk.pending&&walk.distance>(phase.equals("fresh")?3:1)&&person.destination().isEmpty()&&person.location().equals(person.workplace())&&person.routine()==CityLifeState.Routine.WORKING
                        &&InfrastructureServer.isReady(level,employer.id())&&(body.distanceToSqr(Vec3.atBottomCenterOf(employer.entrance()))<=1.4*1.4
                        ||employer.footprint().contains(body.getBlockX(),body.getBlockZ())&&body.getY()>=employer.minimumY()&&body.getY()<=employer.maximumY())
                        &&city().business(person.workplace()).employees().contains(person.id())&&city().business(person.workplace()).totalWages()>0,"Original salary lacks the same body's observed local walk and workplace arrival");
                walk.paid=true;walk.paidTick=level.getGameTime();
                walk.arrival=Map.ofEntries(Map.entry("tick",walk.paidTick),Map.entry("entity",body.getUUID().toString()),Map.entry("position",point(body.position())),
                        Map.entry("workplace",person.workplace()),Map.entry("ready",InfrastructureServer.isReady(level,employer.id())),Map.entry("loaded_bodies",loaded),
                        Map.entry("location",person.location()),Map.entry("destination",person.destination()),Map.entry("routine",person.routine().name()),
                        Map.entry("paid_cycle",paid),Map.entry("employer_total_wages",city().business(person.workplace()).totalWages()));
            }
        }
        conserve();
    }
    /** Wait for an original observation, never capture or rewrite it here.
     * Ordinary owner observations can lag a moving body's current cell. Both
     * existing success conditions use this read-only cut under their original
     * tick/wall deadlines; a missing coherent cut is not a passing stop. */
    /** Actual native solar scheduling over additional normal processes.
     * Reads only original people, bodies, employers and clocks. It never
     * assigns jobs, moves residents, advances clocks or pays an employee. */
    private final class DailySchedule {
        private final class Person {
            final UUID id;final String workplace,job;final long firstPaid;
            long paid,wages;boolean moved,departed,arrived;Vec3 last;
            final List<Map<String,Object>> frames=new ArrayList<>(),payments=new ArrayList<>();
            Person(UUID id,JsonObject original){
                this.id=id;var person=city().civilian(id);workplace=person.workplace();job=person.job().name();
                paid=original.get("lastPaidCycle").getAsLong();firstPaid=paid;wages=city().business(workplace).totalWages();
            }
        }
        private final Map<UUID,Person> people=new LinkedHashMap<>();
        private final long startGame=level.getGameTime(),startDay=level.getDayTime();
        private final long referenceDay=Math.floorDiv(previous.getAsJsonObject("daily_schedule").get("day_time").getAsLong(),24000);
        private long priorGame=startGame,priorDay=startDay;
        DailySchedule(){
            require(naturalDaily&&level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),"A frozen solar scene cannot qualify an actual daily schedule");
            require(previous.has("daily_schedule")&&previous.getAsJsonObject("daily_schedule").get("daylight_cycle").getAsBoolean(),"Daily stages must originate in the same natural daylight fixture");
            var original=JsonParser.parseString(stopped.get("city_json").getAsString()).getAsJsonObject();
            for(var raw:original.getAsJsonArray("civilians")){
                var row=raw.getAsJsonObject();var id=UUID.fromString(row.get("id").getAsString());
                require(walks.containsKey(id)&&row.get("lastPaidCycle").getAsLong()>=0,"Daily fixture replaced or added an original paid employee");
                String at=row.get("location").getAsString(),routine=row.get("routine").getAsString();
                require(row.get("destination").getAsString().isEmpty()&&at.equals(phase.equals("home")?row.get("workplace").getAsString():home.facilityId())
                        &&routine.equals(phase.equals("home")?"WORKING":"HOME"),"Daily stage did not start from the actual previous workplace/home arrival");
                people.put(id,new Person(id,row));
            }
            require(people.size()==2,"Daily fixture must retain the original two-person household");
        }
        private boolean at(Villager body,String id){
            var f=InfrastructureServer.facility(level,id).orElseThrow();
            boolean positioned=body.distanceToSqr(Vec3.atBottomCenterOf(f.entrance()))<=1.4*1.4
                    ||f.footprint().contains(body.getBlockX(),body.getBlockZ())&&body.getY()>=f.minimumY()&&body.getY()<=f.maximumY();
            return positioned&&InfrastructureServer.isReady(level,id);
        }
        @SuppressWarnings("unchecked") boolean observe(){
            long now=level.getGameTime(),solar=level.getDayTime();
            require(now>priorGame&&solar>=priorDay&&level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),"Native daily clocks froze, reversed or changed daylight policy");
            priorGame=now;priorDay=solar;
            require(untrackedPublications==0&&city().civilians().size()==2&&city().households().size()==1,"Native daily lifecycle duplicated an original person or household");
            var rows=JsonParser.parseString(CityLifeCodec.encode(city())).getAsJsonObject().getAsJsonArray("civilians");
            boolean all=true;
            for(var raw:rows){
                var row=raw.getAsJsonObject();var id=UUID.fromString(row.get("id").getAsString());var record=people.get(id);var walk=walks.get(id);var person=city().civilian(id);
                require(record!=null&&walk!=null&&person.home().equals(home.facilityId())&&person.workplace().equals(record.workplace)
                        &&person.job().name().equals(record.job)&&person.trip()==null,"Daily original identity, employment or local transport changed");
                long paid=row.get("lastPaidCycle").getAsLong();var company=city().business(person.workplace());
                require(company!=null&&company.employees().contains(id),"Original daily employer lost its employee");
                var actual=level.getEntity(id);int loaded=loadedBodies(level,id);
                require(loaded==(actual==null?0:1),"Original daily worker body duplicated");
                if(actual==null){require(walk.marker==null&&paid==record.paid&&company.totalWages()==record.wages,"Missing native body received wages or vanished");all=false;continue;}
                require(actual instanceof Villager&&actual.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG),"Daily resident is not the original native publication");
                var body=(Villager)actual;
                if(walk.marker==null){
                    require(walk.publicationCount==1&&walk.publications.size()==1&&walk.restorePosition!=null
                            &&body.position().distanceTo(walk.restorePosition)<1.5,"Daily original body was not republished at its saved observed cell");
                    var publication=walk.publications.getFirst();
                    require(publication.get("saved_cell").equals(publication.get("spawn_cell"))
                            &&publication.get("person").equals(id.toString())&&publication.get("entity").equals(id.toString())
                            &&publication.get("loaded_bodies").equals(1),"Daily original publication substituted a resident or cell");
                    require(!body.getPersistentData().hasUUID(WITNESS),"Unexpected prior transient daily view witness");
                    walk.marker=UUID.randomUUID();body.getPersistentData().putUUID(WITNESS,walk.marker);walk.first=body.position();walk.firstTick=now;
                }else require(walk.publicationCount==1&&walk.marker.equals(body.getPersistentData().getUUID(WITNESS)),"Daily worker body was replaced");
                double movement=record.last==null?0:body.position().distanceTo(record.last);
                require(movement<3,"Daily original worker jumped instead of navigating");
                walk.distance+=movement;walk.maximumStep=Math.max(walk.maximumStep,movement);walk.last=body.position();record.last=body.position();
                walk.workplace=person.workplace();walk.job=person.job().name();
                if(!person.destination().isEmpty()){record.departed=true;walk.pending=true;}
                if(movement>0)record.moved=true;
                boolean atWork=at(body,person.workplace())&&person.location().equals(person.workplace())&&person.destination().isEmpty()
                        &&person.routine()==CityLifeState.Routine.WORKING;
                boolean payment=paid!=record.paid;
                if(payment){
                    long wage=CityLifeState.wage(person.job());
                    long sourceCycle=com.huntersandgates.integration.WorldClockDomains.serviceCycle(
                            SocietyServices.publishedNativeOwner(server).orElseThrow().getSimulationCycle());
                    require(paid>record.paid&&paid==sourceCycle&&atWork&&company.totalWages()-record.wages==wage&&wage>0,
                            "Daily wages were replayed, unfunded or paid without actual workplace attendance");
                    record.payments.add(Map.of("tick",now,"day_time",solar,"old_paid_cycle",record.paid,"paid_cycle",paid,
                            "wage",wage,"employer_total_wages",company.totalWages(),"employer_cash",company.cash(),"person_gold",person.gold(),
                            "position",point(body.position()),"source_cycle",sourceCycle));
                    record.paid=paid;record.wages=company.totalWages();
                }else require(company.totalWages()==record.wages,"Daily employer paid twice within the same original cycle");
                boolean goal=phase.equals("home")?at(body,home.facilityId())&&person.location().equals(home.facilityId())
                        &&person.destination().isEmpty()&&person.routine()==CityLifeState.Routine.HOME&&Math.floorMod(solar,24000)>=18000
                        :atWork&&Math.floorDiv(solar,24000)>referenceDay&&Math.floorMod(solar,24000)<12000&&paid>record.firstPaid;
                boolean newlyArrived=goal&&!record.arrived;
                if(goal)record.arrived=true;
                // Keep every actual move/payment and first arrival, plus the
                // existing stable100-tick clock samples. Waiting for another
                // person cannot consume the fixed cap with identical goals.
                if(record.frames.isEmpty()||movement>0||payment||now%100==0||newlyArrived){
                    require(record.frames.size()<12000,"Daily actual movement observations exceeded the original per-walk bound");
                    var frame=new LinkedHashMap<String,Object>();frame.put("tick",now);frame.put("day_time",solar);frame.put("position",point(body.position()));
                    frame.put("location",person.location());frame.put("destination",person.destination());frame.put("routine",person.routine().name());
                    frame.put("paid_cycle",paid);frame.put("employer_total_wages",company.totalWages());frame.put("loaded_bodies",loaded);frame.put("entity",id.toString());
                    record.frames.add(frame);
                }
                all&=goal&&record.moved&&record.departed&&walk.distance>3;
            }
            conserve();return all&&solar>startDay;
        }
        Map<String,Object> record(){
            var result=new LinkedHashMap<String,Object>();result.put("mode","native_natural_daylight");result.put("daylight_cycle",level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
            result.put("parent_report_sha256",parentReportHash);result.put("start_game_time",startGame);result.put("start_day_time",startDay);result.put("reference_day",referenceDay);
            result.put("game_time",level.getGameTime());result.put("day_time",level.getDayTime());
            result.put("people",people.values().stream().map(p->Map.of("person",p.id.toString(),"workplace",p.workplace,"job",p.job,
                    "initial_paid_cycle",p.firstPaid,"final_paid_cycle",p.paid,"departed",p.departed,"arrived",p.arrived,"frames",p.frames,"payments",p.payments)).toList());
            return result;
        }
    }
    private boolean coherentStopCut(){
        if(walks.size()!=2)return false;
        var cuts=new LinkedHashMap<UUID,Map<String,Object>>();
        for(var walk:walks.values()){
            var person=city().civilian(walk.person);var actual=level.getEntity(walk.person);
            if(person==null||person.position()==null||!(actual instanceof Villager body)||!body.isAlive()
                    ||body.isPassenger()||loadedBodies(level,walk.person)!=1||walk.last==null||!walk.last.equals(body.position()))return false;
            var position=person.position();var saved=new BlockPos(position.x(),position.y(),position.z());
            if(!saved.equals(body.blockPosition()))return false;
            cuts.put(walk.person,Map.of("tick",level.getGameTime(),"entity",body.getUUID().toString(),"saved_cell",point(saved),
                    "position",point(body.position()),"loaded_bodies",1));
        }
        for(var walk:walks.values())walk.checkpointCut=cuts.get(walk.person);
        return true;
    }
    private void reopened()throws Exception{
        require(rootHash.equals(hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat")))&&registryHash.equals(hash(world().resolve("data/"+NativeStorefrontSavedData.NAME+".dat"))),"Cold original physical receipts changed");
        require(List.of(home,police,workshop).stream().allMatch(e->NativeStorefrontObservation.matches(level,e)&&InfrastructureServer.isReady(level,e.facilityId())),"Cold generated premises/furniture did not regain exact loaded readiness");
        for(var walk:walks.values()){
            var person=city().civilian(walk.person);
            require(person!=null&&person.workplace().equals(walk.workplace)&&person.job().name().equals(walk.job),"Cold process changed original employment");
        }
        require(city().civilians().size()==2&&city().households().size()==1&&city().nativeHomeFounded(home.facilityId()),"Cold lifecycle refounded the original household");
        var old=CityLifeCodec.decode(stopped.get("city_json").getAsString());
        for(var business:city().businesses())require(business.totalWages()==old.business(business.facility()).totalWages(),"Cold same-cycle restore replayed already-paid wages");
        conserve();checks.addAll(List.of("cold_original_employment_and_household_membership_retained",
                "cold_same_cycle_replayed_no_wages","cold_exact_home_civic_and_workshop_readiness"));
    }
    private void conserve(){require(city().totalGold()+city().externalOutflow()-city().externalInflow()==city().initialCapital(),"Original city money conservation failed");}
    private CityLifeState city(){return SocietyServices.state(server).cityLife();}
    private Set<Long> forced(){var result=new HashSet<Long>();level.getForcedChunks().forEach((long value)->result.add(value));return result;}
    private CompoundTag registry(){return PrimarySavedDataCheckpoint.read(world().resolve("data/"+NativeStorefrontSavedData.NAME+".dat"),4*1024*1024).orElseThrow();}
    private List<Map<String,Object>> walkRows(){return walks.values().stream().map(w->{var row=new LinkedHashMap<String,Object>();row.put("person",w.person.toString());row.put("body_witness",w.marker==null?null:w.marker.toString());
        row.put("workplace",w.workplace);row.put("job",w.job);row.put("first_position",w.first==null?null:point(w.first));row.put("last_position",w.last==null?null:point(w.last));
        row.put("actual_distance",w.distance);row.put("pending_observed",w.pending);row.put("paid",w.paid);row.put("first_tick",w.firstTick);row.put("paid_tick",w.paidTick);row.put("samples",w.samples);
        row.put("publication_count",w.publicationCount);row.put("publications",w.publications);row.put("body_observations",w.bodyObservations);
        row.put("maximum_step",w.maximumStep);row.put("arrival",w.arrival);row.put("checkpoint_cut",w.checkpointCut);return (Map<String,Object>)row;}).toList();}
    private void progress(){
        lastProgress=System.nanoTime();
        try{Files.writeString(directory.resolve("population-progress.json"),JSON.toJson(Map.of("phase",phase,"source",source,"stage",stage,"chunks_loaded",cursor,"chunks_declared",chunks.size(),"metadata",inventory,"walks",walkRows(),"metadata_search",metadataSearch,"metadata_elapsed_ms",metadataMillis,"metadata_bounds",metadataBounds))+"\n");}
        catch(Exception failure){throw new IllegalStateException("Cannot preserve native population progress",failure);}
    }
    private final class Observer {
        final ServerPlayer player;final Connection connection;final EmbeddedChannel channel;final CommonListenerCookie cookie;
        Observer(int slot){
            var profile=new GameProfile(UUID.nameUUIDFromBytes(("native-population-observer/"+slot).getBytes(StandardCharsets.UTF_8)),"HG_Population"+slot);
            var initial=CommonListenerCookie.createInitial(profile,false);cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            player=new ServerPlayer(server,level,profile,cookie.clientInformation());connection=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(connection);
            NetworkRegistry.configureMockConnection(connection);player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
        }
        void login(BlockPos at){server.getPlayerList().placeNewPlayer(connection,player,cookie);player.setGameMode(GameType.SURVIVAL);player.teleportTo(level,at.getX()+.5,at.getY(),at.getZ()+.5,0,0);acknowledge();
            require(!player.isCreative()&&!player.isSpectator()&&server.getPlayerList().getPlayer(player.getUUID())==player,"Native population observer did not use ordinary survival-player login");}
        void acknowledge(){channel.runPendingTasks();channel.checkException();Object packet;while((packet=channel.readOutbound())!=null){try{
            if(packet instanceof ClientboundPlayerPositionPacket move)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
            else if(packet instanceof ClientboundKeepAlivePacket keep)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
        }finally{ReferenceCountUtil.release(packet);}}}
    }
    private void finish(Throwable failure){
        if(finished)return;finished=true;passed=failure==null;
        try{
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",passed?"passed":"failed");report.put("phase",phase);report.put("source",source);report.put("session",session);report.put("process_id",ProcessHandle.current().pid());report.put("observed_utc",Instant.now().toString());
            report.put("fixture",dailyPhase()?"original_native_population_daily_schedule_no_fixture_time_writes":
                    "declared_beds_civic_stations_and_workstations_in_original_native_interiors; original_residents_and_normal_lifecycle; survival_observers; morning_solar_scene");
            if(naturalDaily)report.put("daily_schedule",daily==null?Map.of("mode","native_natural_daylight","game_time",level.getGameTime(),
                    "day_time",level.getDayTime(),"daylight_cycle",level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) : daily.record());
            report.put("infrastructure",infrastructure);report.put("infrastructure_primary_sha256",rootHash);report.put("registry_primary_sha256",registryHash);
            report.put("home_id",home==null?null:home.facilityId());report.put("police_id",police==null?null:police.facilityId());report.put("workshop_id",workshop==null?null:workshop.facilityId());
            report.put("chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());report.put("native_metadata",inventory);report.put("declared_furniture",fixtures);report.put("checks",checks);report.put("walks",walkRows());
            report.put("metadata_search",metadataSearch);report.put("metadata_elapsed_ms",metadataMillis);
            report.put("metadata_bounds",metadataBounds);
            if(!civicSelection.isEmpty())report.put("civic_selection",civicSelection);
            if(!workshopSelection.isEmpty())report.put("workshop_selection",workshopSelection);
            if(!plazaObstructionControl.isEmpty())report.put("plaza_obstruction_control",plazaObstructionControl);
            if(!premiseDiagnostics.isEmpty())report.put("premise_failure_diagnostics",premiseDiagnostics);
            var doors=new ArrayList<Map<String,Object>>();
            for(var endpoint:new NativeStorefrontEndpoint[]{home,police,workshop})if(endpoint!=null)
                doors.add(Map.of("kind",endpoint.facilityKind().name(),"position",point(endpoint.door()),"site",endpoint.site().toString(),
                        "actual_home_distance_squared",home==null?-1:home.door().distSqr(endpoint.door())));
            report.put("observed_native_doors",doors);
            if(workshop!=null&&workshop.plaza()!=null){
                var refs=new ArrayList<>(workshop.plaza().lots());refs.add(workshop.plaza().road());var observed=new ArrayList<Map<String,Object>>();
                for(var ref:refs){var lot=provider.peekLot(level,new ChunkPos(ref.x(),ref.z())).orElseThrow();
                    observed.add(Map.of("chunk",List.of(ref.x(),ref.z()),"id",lot.id(),"type",lot.nativeType(),"road",lot.road(),
                            "schematic",lot.schematic().orElse(""),"interior",lot.interior(),"retail",lot.retail().map(r->r.scale()+":"+r.trade()).orElse("")));
                }report.put("observed_plaza_access",observed);
            }
            if(server!=null){report.put("city_json",CityLifeCodec.encode(city()));report.put("initial_capital",city().initialCapital());report.put("total_gold",city().totalGold());}
            if(failure!=null)report.put("failure",failure.toString());Files.writeString(directory.resolve("population-"+phase+".json"),JSON.toJson(report)+"\n");
            if(passed)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_POPULATION_PASSED phase={} checks={}",phase,checks);
            else com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_POPULATION_FAILED",failure);
        }catch(Exception error){throw new IllegalStateException("Cannot preserve native population result",error);}finally{server.halt(false);}
    }
    /** Only the successful native stopServer RETURN hook may attest this.
     * The generic stopped event can run from an unsuccessful finally. */
    public static synchronized void completedNormalStop(MinecraftServer server){
        var proof=active;
        if(proof==null||proof.server!=server||!proof.finished||!proof.passed||!proof.naturalDaily)return;
        try{
            var path=proof.directory.resolve("population-"+proof.phase+"-stopped.json");
            if(Files.exists(path)){
                var result=read(path);result.addProperty("normal_stop_completed",true);
                Files.writeString(path,JSON.toJson(result)+"\n");
            }
            proof.normalStopObserved=true;
        }catch(Exception failure){proof.normalStopObserved=false;throw new IllegalStateException("Cannot retain successful original daily stop",failure);}
    }
    private void stopped(ServerStoppedEvent event){
        synchronized(NativePopulationProof.class){
        if(event.getServer()!=server||!finished)return;
        try{
            var restored=SocietyServicesStorage.readPrimaryCity(world().resolve("data/hunter_society.dat")).orElseThrow();var owners=new TreeMap<String,String>();
            var original=directory.resolve("population-original-owners/"+phase);Files.createDirectories(original);
            for(String name:List.of(CityProviderServer.CHECKPOINT,InfrastructureSavedData.NAME,NativeStorefrontSavedData.NAME,"hunter_society")){
                var path=world().resolve("data/"+name+".dat");if(!Files.isRegularFile(path)){require(!passed,"Missing original population owner "+name);continue;}Files.copy(path,original.resolve(name+".dat"));owners.put(name,hash(path));
            }
            var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("status",passed?"passed":"failed");result.put("source",source);result.put("session",session);result.put("process_id",ProcessHandle.current().pid());result.put("city_json",CityLifeCodec.encode(restored));result.put("owners_sha256",owners);result.put("report_sha256",hash(directory.resolve("population-"+phase+".json")));
            if(naturalDaily){
                var clock=world().resolve("level.dat");Files.copy(clock,original.resolve("level.dat"));
                result.put("level_dat_sha256",hash(clock));result.put("normal_stop_completed",normalStopObserved);
            }
            Files.writeString(directory.resolve("population-"+phase+"-stopped.json"),JSON.toJson(result)+"\n");
        }catch(Exception error){throw new IllegalStateException("Cannot retain original stopped population owners",error);}
        }
    }
    private static List<Integer> point(BlockPos point){return List.of(point.getX(),point.getY(),point.getZ());}
    private static List<Double> point(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static JsonObject read(Path path)throws Exception{require(Files.isRegularFile(path)&&Files.size(path)<8*1024*1024,"Missing bounded population phase report");return JSON.fromJson(Files.readString(path),JsonObject.class);}
    private Path world(){return server.getWorldPath(LevelResource.ROOT);}
    private static String hash(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
}
