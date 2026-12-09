package com.huntersandgates.test.city;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.society.*;
import com.huntersandgates.worldgen.provider.*;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in normal dedicated-process proof. The declared fixture places exactly
 * three real stations into empty supported cells of an original generated
 * StoreBuildingLot. Production admission performs none of these block writes.
 * This profile neither replaces nor broadens the existing two-SHOP proof. */
final class NativeWorkshopProof {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static final List<Direction> HORIZONTAL=List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST);
    private record Equipped(NativeStorefrontEndpoint shop,NativeStorefrontEndpoint workshop,Map<BlockPos,BlockState> previous,Map<BlockPos,BlockState> placed){}
    private final String phase=System.getProperty("huntersgates.storefrontPhase","");
    private final String source=System.getProperty("huntersgates.storefrontSource","");
    private final String session=UUID.randomUUID().toString();
    private final Path directory=FMLPaths.GAMEDIR.get();
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final List<String> checks=new ArrayList<>();
    private final List<Map<String,Object>> candidates=new ArrayList<>();
    private final Map<String,Object> observations=new LinkedHashMap<>();
    private MinecraftServer server;private ServerLevel level;private CityGenerationProvider provider;
    private CompletableFuture<?> pending;private Equipped equipped,shopFixture;
    private NativeStorefrontEndpoint workshop,shop;
    private String infrastructure,rootHash,registryFingerprint;private int stage,cursor;private long started;private boolean finished,passed;
    NativeWorkshopProof(){
        require(Set.of("fresh","reopen").contains(phase),"Native workshop phase must be fresh/reopen");
        require(source.equals("local")||source.matches("[a-f0-9]{40}"),"Native workshop source is unavailable");
        NeoForge.EVENT_BUS.addListener(this::started);NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::stopped);
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    private void started(ServerStartedEvent event){
        server=event.getServer();level=server.overworld();started=System.nanoTime();
        try{
            require(server.isDedicatedServer()&&Files.isRegularFile(directory.resolve("workshop-fixture.marker")),"Missing disposable dedicated native workshop fixture");
            require(!Files.exists(directory.resolve("workshop-"+phase+".json")),"Preserve the previous workshop phase report");
            provider=CityProviderServer.publishedProvider(level).orElseThrow();
            require(CityProviderServer.bindingFor(level).isPresent()&&!ModernWorldServer.enabled(level),"Original CityWorld must own generation");
            if(phase.equals("fresh")){
                require(InfrastructureServer.planFor(level).isEmpty(),"Fresh workshop fixture already owns infrastructure");
                coldObservation();
                pending=CompletableFuture.supplyAsync(()->{
                    var center=CityWorldAPI.nearestCity(level,BlockPos.ZERO,4096,120_000L).orElseThrow();
                    return CityWorldAPI.findLots(level,center,lot->lot.lotClass().equals("StoreBuildingLot")&&lot.isShop(),512,16,60_000L);
                });
            }else{
                var previous=read(directory.resolve("workshop-fresh.json"));var stopped=read(directory.resolve("workshop-fresh-stopped.json"));
                require(previous.get("status").getAsString().equals("passed")&&stopped.get("status").getAsString().equals("passed")
                        &&source.equals(previous.get("source").getAsString())&&!session.equals(previous.get("session").getAsString())
                        &&ProcessHandle.current().pid()!=previous.get("process_id").getAsLong(),"Workshop reopen requires a distinct process after a completed passing stop");
                var plan=InfrastructureServer.planFor(level).orElseThrow();infrastructure=previous.get("infrastructure").getAsString();
                rootHash=previous.get("infrastructure_primary_sha256").getAsString();registryFingerprint=previous.get("registry_fingerprint").getAsString();
                require(plan.nativeRoot().nativeStorefrontBase()&&plan.fingerprint().equals(infrastructure),"Reopen changed the original native root");
                workshop=plan.facility(previous.get("workshop_id").getAsString()).orElseThrow().storefront();
                shop=plan.facility(previous.get("shop_id").getAsString()).orElseThrow().storefront();
                require(workshop.workshop()!=null&&shop.workshop()==null&&plan.facilities().size()==2,"Reopen changed the original mixed classifications");
                require(CityLifeCodec.encode(SocietyServices.state(server).cityLife()).equals(stopped.get("city_json").getAsString()),"Cold restore changed the original CityLife owner");
                require(rootHash.equals(hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat")))
                        &&registryFingerprint.equals(registry().getString("fingerprint")),"Cold restore changed original physical owners");
                for(var c:previous.getAsJsonArray("chunks")){var a=c.getAsJsonArray();chunks.add(new ChunkPos(a.get(0).getAsInt(),a.get(1).getAsInt()));}
                require(chunks.size()==49&&new HashSet<>(chunks).size()==49,"Reopen lost its declared original native scene");
                checks.addAll(List.of("distinct_normal_process","original_citylife_restored_before_fixture_loading","mixed_registry_restored_before_fixture_loading"));stage=1;
            }
        }catch(Throwable failure){finish(failure);}
    }
    @SuppressWarnings("unchecked") private void tick(ServerTickEvent.Post event){
        if(server!=event.getServer()||level==null||finished)return;
        try{
            require(System.nanoTime()-started<1_200_000_000_000L,"Native workshop proof exceeded 20 minutes at stage "+stage);
            if(stage==0){
                if(!pending.isDone())return;var lots=(List<LotInfo>)pending.join();pending=null;require(!lots.isEmpty(),"No original native StoreBuildingLot in the declared metadata search");
                var center=lots.getFirst().chunk();for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++)chunks.add(new ChunkPos(center.x+x,center.z+z));stage=1;
            }else if(stage==1){
                if(cursor==chunks.size()){
                    if(chunks.stream().anyMatch(c->level.getChunkSource().getChunkNow(c.x,c.z)==null||!level.areEntitiesLoaded(c.toLong())))return;
                    if(phase.equals("fresh")){equipOriginalLots();registered();}else reopened();finish(null);return;
                }
                var cp=chunks.get(cursor);
                if(pending==null){pending=provider.planLot(level,cp);return;}
                if(!pending.isDone())return;pending.join();pending=null;cursor++;
                level.setChunkForced(cp.x,cp.z,true);level.getChunk(cp.x,cp.z,ChunkStatus.FULL,true);
            }
        }catch(Throwable failure){finish(failure);}
    }
    private void coldObservation(){
        int count=level.getChunkSource().getLoadedChunksCount();var forced=new HashSet<Long>();level.getForcedChunks().forEach((long value)->forced.add(value));
        require(NativeStorefrontObservation.observeWorkshop(level,120_000,-120_000).isEmpty(),"Unloaded native blocks qualified as a workshop");
        var after=new HashSet<Long>();level.getForcedChunks().forEach((long value)->after.add(value));
        require(count==level.getChunkSource().getLoadedChunksCount()&&forced.equals(after),"Workshop observer requested chunks or tickets");checks.add("cold_observation_requested_no_chunks_or_tickets");
    }
    private void equipOriginalLots(){
        for(var cp:chunks){
            var lot=provider.peekLot(level,cp).orElse(null);if(lot==null||!provider.nativeStorefrontLot(lot))continue;
            var observed=NativeStorefrontObservation.observe(level,cp.x,cp.z).orElse(null);if(observed==null)continue;
            var candidate=equip(observed);candidates.add(Map.of("chunk",List.of(cp.x,cp.z),"lot",lot.id(),"type",lot.nativeType(),"equipped",candidate!=null));
            if(candidate==null)continue;
            if(equipped==null){equipped=candidate;workshop=candidate.workshop();}
            else{shopFixture=candidate;shop=candidate.shop();restore(candidate);break;}
        }
        require(equipped!=null&&shopFixture!=null,"Two original native storefronts with supported reachable empty station cells were not found: "+candidates);
        observations.put("declared_fixture_station_placements",equipped.placed().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e->Map.of("position",List.of(e.getKey().getX(),e.getKey().getY(),e.getKey().getZ()),
                "before",equipped.previous().get(e.getKey()).toString(),"after",e.getValue().toString())).toList());
        observations.put("frozen_observed_stations",workshop.workshop().stations().stream().map(s->Map.of("position",List.of(s.position().getX(),s.position().getY(),s.position().getZ()),
                "declared_fixture_placement",equipped.placed().containsKey(s.position()),"block",s.block(),"physical",s.physicalFingerprint())).toList());
        checks.add("three_declared_real_stations_in_original_generated_ground_floor");
    }
    private Equipped equip(NativeStorefrontEndpoint endpoint){
        var cells=new ArrayList<BlockPos>();var queue=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();
        var start=new BlockPos(endpoint.inside().x(),endpoint.door().getY(),endpoint.inside().z());queue.add(start);seen.add(start);
        while(!queue.isEmpty()){
            var at=queue.removeFirst();
            if(at.distManhattan(start)>=2&&!at.equals(endpoint.door())&&endpoint.connector().stream().noneMatch(c->c.x()==at.getX()&&c.z()==at.getZ())
                    &&cells.stream().allMatch(old->old.distManhattan(at)>=3))cells.add(at);
            for(var d:HORIZONTAL){var next=at.relative(d);if(endpoint.footprint().contains(next.getX(),next.getZ())&&seen.add(next)&&open(next))queue.addLast(next);}
        }
        int attempts=0;
        for(int a=0;a<cells.size();a++)for(int b=a+1;b<cells.size();b++)for(int c=b+1;c<cells.size();c++){
            if(++attempts>64)return null;
            var positions=List.of(cells.get(a),cells.get(b),cells.get(c));var blocks=List.of(Blocks.CRAFTING_TABLE,Blocks.FURNACE,Blocks.ANVIL);
            var previous=new LinkedHashMap<BlockPos,BlockState>();var placed=new LinkedHashMap<BlockPos,BlockState>();
            for(int i=0;i<3;i++){var at=positions.get(i);require(level.getBlockState(at).isAir()&&level.getBlockEntity(at)==null,"Declared station fixture may replace only empty native cells");
                previous.put(at,level.getBlockState(at));placed.put(at,blocks.get(i).defaultBlockState());level.setBlock(at,blocks.get(i).defaultBlockState(),2);}
            var qualified=NativeStorefrontObservation.observeWorkshop(level,endpoint.chunkX(),endpoint.chunkZ()).orElse(null);
            if(qualified!=null&&qualified.facilityId().equals(endpoint.facilityId())&&qualified.door().equals(endpoint.door()))
                return new Equipped(endpoint,qualified,Map.copyOf(previous),Map.copyOf(placed));
            previous.forEach((at,state)->level.setBlock(at,state,2));
        }
        return null;
    }
    private boolean open(BlockPos at){
        var floor=level.getBlockState(at.below());
        if(!level.getBlockState(at).isAir()||!level.getBlockState(at.above()).isAir()||floor.hasBlockEntity()
                ||!floor.getFluidState().isEmpty()||!floor.isCollisionShapeFullBlock(level,at.below()))return false;
        for(int dy=2;dy<=8;dy++){var roof=level.getBlockState(at.above(dy));if(!roof.hasBlockEntity()&&roof.getFluidState().isEmpty()&&roof.isCollisionShapeFullBlock(level,at.above(dy)))return true;}
        return false;
    }
    private void restore(Equipped fixture){fixture.previous().forEach((at,state)->level.setBlock(at,state,2));}
    private void install(Equipped fixture){fixture.placed().forEach((at,state)->level.setBlock(at,state,2));
        require(NativeStorefrontObservation.matches(level,fixture.workshop()),"Exact declared station fixture did not restore its observed physical identity");
    }
    private void registered()throws Exception{
        var owner=server.createCommandSourceStack().withPermission(4);var commands=server.getCommands().getDispatcher();var city=SocietyServices.state(server).cityLife();
        require(city.properties().isEmpty()&&city.totalGold()==0,"Fresh workshop fixture already seeded original properties or money");
        require(commands.execute("nativestorefront register "+shop.chunkX()+" "+shop.chunkZ(),owner)==1,"Original SHOP registration failed");
        var old=registry();require(old.getInt("schema")==1,"Original SHOP registry did not retain schema 1");var oldRow=old.getList("storefronts",Tag.TAG_COMPOUND).getCompound(0).copy();
        infrastructure=InfrastructureServer.planFor(level).orElseThrow().fingerprint();rootHash=hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat"));
        long capital=city.initialCapital(),money=city.totalGold();String before=CityLifeCodec.encode(city),scene=scene(workshop);String args=" "+workshop.chunkX()+" "+workshop.chunkZ();
        require(!NativeStorefrontRegistration.registerWorkshop(owner.withPermission(2),workshop.chunkX(),workshop.chunkZ()).ok(),"Permission two registered a workshop");
        require(commands.execute("nativestorefront inspect-workshop"+args,owner)==1&&before.equals(CityLifeCodec.encode(city))&&old.equals(registry())&&scene.equals(scene(workshop)),"Workshop inspection mutated original owners or native content");
        require(commands.execute("nativestorefront register-workshop"+args,owner)==1,"Actual qualified native workshop command failed");
        var plan=InfrastructureServer.planFor(level).orElseThrow();var f=plan.facility(workshop.facilityId()).orElseThrow();var saved=registry();registryFingerprint=saved.getString("fingerprint");
        require(saved.getInt("schema")==2&&saved.getList("storefronts",Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast).anyMatch(oldRow::equals),"Workshop append changed the old SHOP row or lost its versioned qualifier");
        require(f.kind()==FacilityKind.WORKSHOP&&f.storefront().equals(workshop)&&InfrastructureServer.isReady(level,f.id())
                &&city.business(f.id()).job()==CityLifeState.Job.ENGINEER&&city.civilians().isEmpty()&&city.households().isEmpty(),"Workshop registration did not use original property/business/engineer ownership without inventing a worker");
        require(city.initialCapital()==capital&&city.totalGold()==money&&city.properties().size()==2&&city.businesses().size()==2
                &&plan.fingerprint().equals(infrastructure)&&rootHash.equals(hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat")))&&scene.equals(scene(workshop)),"Workshop registration changed native blocks, original root, total capital or money");
        String registered=CityLifeCodec.encode(city);
        require(commands.execute("nativestorefront register-workshop"+args,owner)==1&&registered.equals(CityLifeCodec.encode(city)),"Workshop replay replenished original stock or cash");
        install(shopFixture);
        try{require(!NativeStorefrontRegistration.registerWorkshop(owner,shop.chunkX(),shop.chunkZ()).ok()&&registered.equals(CityLifeCodec.encode(city))
                &&saved.equals(registry()),"A qualified existing SHOP was reclassified or minted another business");}finally{restore(shopFixture);}
        require(NativeStorefrontObservation.matches(level,shop)&&InfrastructureServer.isReady(level,shop.facilityId()),"Exact SHOP restoration lost its original receipt");
        checks.addAll(List.of("actual_permission_four_workshop_commands","denied_permission_two","read_only_workshop_inspection","schema_one_shop_row_preserved_in_schema_two_registry",
                "original_workshop_engineer_business_without_new_worker","original_country_money_conserved","registration_replay_preserved_stock_and_cash","equipped_existing_shop_cannot_be_reclassified","original_infrastructure_primary_unchanged"));
        controls();observations.put("initial_capital",capital);observations.put("total_gold",money);observations.put("workshop_cash",city.business(workshop.facilityId()).cash());
        observations.put("workshop_stock",city.business(workshop.facilityId()).stock());
    }
    private void controls()throws Exception{
        var city=SocietyServices.state(server).cityLife();String before=CityLifeCodec.encode(city);var receipt=registry();
        var furnace=workshop.workshop().furnace().position();var furnaceState=level.getBlockState(furnace);
        try{level.setBlock(furnace,furnaceState.setValue(BlockStateProperties.LIT,!furnaceState.getValue(BlockStateProperties.LIT)),2);
            require(NativeStorefrontObservation.matches(level,workshop)&&InfrastructureServer.isReady(level,workshop.facilityId()),"Furnace activity changed the physical workshop receipt");
        }finally{level.setBlock(furnace,furnaceState,2);}
        var anvil=workshop.workshop().anvil().position();var anvilState=level.getBlockState(anvil);
        try{level.setBlock(anvil,Blocks.AIR.defaultBlockState(),2);
            require(!NativeStorefrontObservation.matches(level,workshop)&&!InfrastructureServer.isReady(level,workshop.facilityId())
                    &&InfrastructureServer.facility(level,workshop.facilityId()).isPresent(),"Missing station retained readiness or deleted original ownership");
        }finally{level.setBlock(anvil,anvilState,2);}
        var barriers=new LinkedHashMap<BlockPos,BlockState>();
        try{
            for(var d:HORIZONTAL){var at=anvil.relative(d);if(workshop.footprint().contains(at.getX(),at.getZ())&&level.getBlockState(at).isAir()){
                barriers.put(at,level.getBlockState(at));level.setBlock(at,Blocks.STONE.defaultBlockState(),2);}}
            require(!barriers.isEmpty()&&NativeStorefrontObservation.observe(level,workshop.chunkX(),workshop.chunkZ()).map(e->e.door().equals(workshop.door())).orElse(false),"Access blocker changed the ordinary doorway instead of the workstation approach");
            require(!NativeStorefrontObservation.matches(level,workshop)&&!InfrastructureServer.isReady(level,workshop.facilityId()),"An inaccessible original station retained operational readiness");
        }finally{barriers.forEach((at,state)->level.setBlock(at,state,2));}
        require(NativeStorefrontObservation.matches(level,workshop)&&InfrastructureServer.isReady(level,workshop.facilityId())
                &&before.equals(CityLifeCodec.encode(city))&&receipt.equals(registry()),"Exact station/access restoration altered the original property, accounts or physical receipt");
        checks.addAll(List.of("furnace_activity_preserved_physical_identity","missing_station_held_readiness_without_replacing_owners","blocked_station_access_held_readiness","exact_physical_restoration_reenabled_same_workshop"));
    }
    private void reopened()throws Exception{
        var city=SocietyServices.state(server).cityLife();String before=CityLifeCodec.encode(city);var receipt=registry();String scene=scene(workshop);
        require(NativeStorefrontObservation.matches(level,workshop)&&NativeStorefrontObservation.matches(level,shop)
                &&InfrastructureServer.isReady(level,workshop.facilityId())&&InfrastructureServer.isReady(level,shop.facilityId()),"Cold process did not recover exact original station and mixed-property readiness");
        require(server.getCommands().getDispatcher().execute("nativestorefront register-workshop "+workshop.chunkX()+" "+workshop.chunkZ(),server.createCommandSourceStack().withPermission(4))==1
                &&before.equals(CityLifeCodec.encode(city))&&receipt.equals(registry())&&scene.equals(scene(workshop)),"Cold workshop replay changed original blocks, receipts, stock or money");
        require(rootHash.equals(hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat"))),"Cold workshop replay changed the original native root");
        checks.addAll(List.of("original_workstations_observed_after_process_reopen","mixed_shop_and_workshop_ready_after_loaded_observation","cold_replay_preserved_original_stock_cash_blocks_and_receipts"));
    }
    private CompoundTag registry(){return PrimarySavedDataCheckpoint.read(world().resolve("data/"+NativeStorefrontSavedData.NAME+".dat"),4*1024*1024).orElseThrow();}
    private String scene(NativeStorefrontEndpoint endpoint)throws Exception{
        var value=new StringBuilder();for(int y=endpoint.door().getY()-1;y<=endpoint.door().getY()+7;y++)for(int z=endpoint.chunkZ()*16;z<endpoint.chunkZ()*16+16;z++)for(int x=endpoint.chunkX()*16;x<endpoint.chunkX()*16+16;x++){
            var at=new BlockPos(x,y,z);value.append(level.getBlockState(at)).append('\n');var blockEntity=level.getBlockEntity(at);if(blockEntity!=null)value.append(blockEntity.saveWithFullMetadata(level.registryAccess())).append('\n');
        }return digest(value.toString().getBytes(StandardCharsets.UTF_8));
    }
    private void finish(Throwable failure){
        if(finished)return;finished=true;passed=failure==null;
        try{var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",passed?"passed":"failed");report.put("phase",phase);report.put("source",source);
            report.put("session",session);report.put("process_id",ProcessHandle.current().pid());report.put("observed_utc",Instant.now().toString());report.put("fixture","three_declared_real_workstations_in_original_native_store_lot");
            report.put("infrastructure",infrastructure);report.put("infrastructure_primary_sha256",rootHash);report.put("registry_fingerprint",registryFingerprint);
            report.put("workshop_id",workshop==null?null:workshop.facilityId());report.put("shop_id",shop==null?null:shop.facilityId());report.put("chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());
            report.put("checks",checks);report.put("observations",observations);report.put("candidates",candidates);if(failure!=null)report.put("failure",failure.toString());
            Files.writeString(directory.resolve("workshop-"+phase+".json"),JSON.toJson(report)+"\n");
            if(passed)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_WORKSHOP_PASSED phase={} checks={}",phase,checks);
            else com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_WORKSHOP_FAILED",failure);
        }catch(Exception error){throw new IllegalStateException("Cannot preserve native workshop result",error);}finally{server.halt(false);}
    }
    private void stopped(ServerStoppedEvent event){
        if(event.getServer()!=server||!finished)return;
        try{var city=SocietyServicesStorage.readPrimaryCity(world().resolve("data/hunter_society.dat")).orElseThrow();var owners=new TreeMap<String,String>();
            var original=directory.resolve("workshop-original-owners/"+phase);Files.createDirectories(original);
            for(String name:List.of(CityProviderServer.CHECKPOINT,InfrastructureSavedData.NAME,NativeStorefrontSavedData.NAME,"hunter_society")){
                var path=world().resolve("data/"+name+".dat");require(Files.isRegularFile(path),"Missing original stopped workshop owner "+name);Files.copy(path,original.resolve(name+".dat"));owners.put(name,hash(path));}
            var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("status",passed?"passed":"failed");result.put("source",source);result.put("session",session);
            result.put("process_id",ProcessHandle.current().pid());result.put("city_json",CityLifeCodec.encode(city));result.put("owners_sha256",owners);result.put("report_sha256",hash(directory.resolve("workshop-"+phase+".json")));
            Files.writeString(directory.resolve("workshop-"+phase+"-stopped.json"),JSON.toJson(result)+"\n");
        }catch(Exception failure){throw new IllegalStateException("Cannot retain original stopped workshop owners",failure);}
    }
    private static JsonObject read(Path path)throws Exception{require(Files.isRegularFile(path)&&Files.size(path)<4*1024*1024,"Missing bounded workshop phase report");return JSON.fromJson(Files.readString(path),JsonObject.class);}
    private Path world(){return server.getWorldPath(LevelResource.ROOT);}
    private static String digest(byte[] value)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));}
    private static String hash(Path path)throws Exception{return digest(Files.readAllBytes(path));}
}
