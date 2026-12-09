package com.huntersandgates.test.city;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.integration.WorldInfrastructureRegistry;
import com.huntersandgates.society.*;
import com.huntersandgates.transport.roads.NativeStreetStrip.Point;
import com.huntersandgates.worldgen.provider.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Normal dedicated processes against original generated CityWorld blocks.
 * Only this disposable probe plans/loads a declared 49-chunk search. Production
 * storefront inspection never plans, loads, builds or replaces a native lot. */
@Mod(value="huntersgates_city_storefront_test",dist=Dist.DEDICATED_SERVER)
public final class NativeStorefrontProof {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private final String phase=System.getProperty("huntersgates.storefrontPhase","");
    private final String source=System.getProperty("huntersgates.storefrontSource","");
    private final boolean storefrontOnly=Boolean.getBoolean("huntersgates.storefrontOnly");
    private final String session=UUID.randomUUID().toString();
    private final Path directory=FMLPaths.GAMEDIR.get();
    private final List<String> checks=new ArrayList<>();
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final List<NativeStorefrontEndpoint> stores=new ArrayList<>();
    private final List<NativeParkingEndpoint> parking=new ArrayList<>();
    private final List<List<Point>> parkingCandidates=new ArrayList<>();
    private final List<Map<String,Object>> diagnostics=new ArrayList<>();
    private final Map<String,Object> observations=new LinkedHashMap<>();
    private MinecraftServer server;private ServerLevel level;private CityGenerationProvider provider;
    private CompletableFuture<?> pending;private JsonObject previous,stopped;
    private String infrastructureFingerprint,rootFileHash;private int stage,cursor,parkingCursor;
    private long started;private boolean finished,passed;
    public NativeStorefrontProof(){
        if(Boolean.getBoolean("huntersgates.populationProof")){new NativePopulationProof();return;}
        if(Boolean.getBoolean("huntersgates.workshopProof")){new NativeWorkshopProof();return;}
        require(Set.of("fresh","reopen").contains(phase),"Storefront native phase must be fresh/reopen");
        require(source.equals("local")||source.matches("[a-f0-9]{40}"),"Storefront proof source is unavailable");
        NeoForge.EVENT_BUS.addListener(this::started);NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::stopped);
    }
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    private static JsonObject read(Path path)throws Exception{
        require(Files.isRegularFile(path)&&Files.size(path)<4*1024*1024,"Missing bounded native storefront report "+path);
        return JSON.fromJson(Files.readString(path),JsonObject.class);
    }
    private void started(ServerStartedEvent event){
        server=event.getServer();level=server.overworld();started=System.nanoTime();
        try{
            require(server.isDedicatedServer(),"Storefront native qualification requires an actual dedicated server");
            require(Files.isRegularFile(directory.resolve("storefront-fixture.marker")),"Missing disposable storefront fixture marker");
            require(!Files.exists(directory.resolve("storefront-"+phase+".json")),"A previous phase report must be preserved");
            provider=CityProviderServer.publishedProvider(level).orElseThrow();
            require(CityProviderServer.bindingFor(level).isPresent()&&!ModernWorldServer.enabled(level),"The original native provider must own generation");
            if(phase.equals("fresh")){
                require(InfrastructureServer.planFor(level).isEmpty(),"Fresh storefront world already contains commissioned infrastructure");
                coldObservation();
                pending=CompletableFuture.supplyAsync(()->{
                    var center=CityWorldAPI.nearestCity(level,BlockPos.ZERO,4096,120_000L).orElseThrow();
                    return CityWorldAPI.findLots(level,center,lot->lot.lotClass().equals("StoreBuildingLot")&&lot.isShop(),512,16,60_000L);
                });
                stage=0;
            }else{
                previous=read(directory.resolve("storefront-fresh.json"));stopped=read(directory.resolve("storefront-fresh-stopped.json"));
                require(previous.get("status").getAsString().equals("passed")&&stopped.get("status").getAsString().equals("passed")
                        &&source.equals(previous.get("source").getAsString())&&!session.equals(previous.get("session").getAsString())
                        &&ProcessHandle.current().pid()!=previous.get("process_id").getAsLong(),"Reopen is not a distinct process after a passing native registration");
                var plan=InfrastructureServer.planFor(level).orElseThrow();infrastructureFingerprint=previous.get("infrastructure").getAsString();
                require(plan.fingerprint().equals(infrastructureFingerprint)&&plan.nativeRoot().nativeStorefrontBase()==storefrontOnly
                        &&previous.get("storefront_only").getAsBoolean()==storefrontOnly,"Original native infrastructure identity/profile changed during reopen");
                for(var c:previous.getAsJsonArray("chunks")){var v=c.getAsJsonArray();chunks.add(new ChunkPos(v.get(0).getAsInt(),v.get(1).getAsInt()));}
                require(chunks.size()==49&&new HashSet<>(chunks).size()==49,"Reopen lost the original bounded generated scene");
                require(CityLifeCodec.encode(SocietyServices.state(server).cityLife()).equals(stopped.get("city_json").getAsString()),"Original CityLife state changed during committed storefront restore");
                observations.put("startup_city_sha256",digest(CityLifeCodec.encode(SocietyServices.state(server).cityLife()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                for(var id:previous.getAsJsonArray("store_ids")){
                    var f=plan.facility(id.getAsString()).orElseThrow();require(f.nativeStorefront(),"Restored catalogue lost its typed storefront");stores.add(f.storefront());
                }
                require(stores.size()==2,"Reopen requires both original storefronts");
                observations.put("ready_before_test_planning",stores.stream().map(s->InfrastructureServer.isReady(level,s.facilityId())).toList());
                rootFileHash=hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat"));
                require(rootFileHash.equals(previous.get("infrastructure_primary_sha256").getAsString()),"Frozen original infrastructure primary changed across stop/reopen");
                checks.add("committed_original_city_restored_before_fixture_planning");
                checks.add("distinct_normal_process");
                stage=1;
            }
        }catch(Throwable failure){finish(failure);}
    }
    @SuppressWarnings("unchecked") private void tick(ServerTickEvent.Post event){
        if(server!=event.getServer()||level==null||finished)return;
        try{
            require(System.nanoTime()-started<1_200_000_000_000L,"Native storefront qualification exceeded its 20-minute bound at stage "+stage);
            if(stage==0){
                if(!pending.isDone())return;var candidates=(List<LotInfo>)pending.join();pending=null;
                require(!candidates.isEmpty(),"No native StoreBuildingLot in the declared nearest-city metadata search");
                var center=candidates.getFirst().chunk();for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++)chunks.add(new ChunkPos(center.x+x,center.z+z));stage=1;
            }else if(stage==1){
                if(cursor==chunks.size()){
                    if(chunks.stream().anyMatch(c->level.getChunkSource().getChunkNow(c.x,c.z)==null||!level.areEntitiesLoaded(c.toLong())))return;
                    cursor=0;if(phase.equals("reopen")){reopened();finish(null);}else{findCandidates();stage=2;}return;
                }
                var cp=chunks.get(cursor);
                if(pending==null){pending=provider.planLot(level,cp);return;}
                if(!pending.isDone())return;pending.join();pending=null;cursor++;
                // Declared setup only: original generator owns every block.
                level.setChunkForced(cp.x,cp.z,true);level.getChunk(cp.x,cp.z,ChunkStatus.FULL,true);
            }else if(stage==2){
                if(!storefrontOnly&&parkingCursor<parkingCandidates.size()&&parkingCursor<64&&parking.size()<2){
                    var c=parkingCandidates.get(parkingCursor++);NativeParkingObservation.observe(level,c.getFirst(),c.getLast())
                            .ifPresent(e->{if(parking.stream().noneMatch(p->p.lotId().equals(e.lotId())))parking.add(e);});return;
                }
                require(stores.size()==2,"No two observed native storefront doorways/road connectors in the unchanged 49-chunk scene: "+diagnostics);
                require(storefrontOnly||parking.size()==2,"No two original ParkingLot endpoints in the same declared native scene; coexistence is not qualified");
                registered();finish(null);
            }
        }catch(Throwable failure){finish(failure);}
    }
    private void coldObservation(){
        int before=level.getChunkSource().getLoadedChunksCount();var forced=new HashSet<Long>();level.getForcedChunks().forEach((long v)->forced.add(v));
        require(NativeStorefrontObservation.observe(level,120_000,-120_000).isEmpty(),"An unloaded native lot became a storefront");
        var after=new HashSet<Long>();level.getForcedChunks().forEach((long v)->after.add(v));
        require(before==level.getChunkSource().getLoadedChunksCount()&&forced.equals(after),"Storefront observation changed loaded chunks or tickets");
        checks.add("cold_observation_requested_no_chunks_or_tickets");
    }
    private void findCandidates(){
        for(var cp:chunks){
            var lot=provider.peekLot(level,cp).orElse(null);if(lot==null)continue;
            if(provider.nativeStorefrontLot(lot)){
                var observed=NativeStorefrontObservation.observe(level,cp.x,cp.z);
                diagnostics.add(Map.of("chunk",List.of(cp.x,cp.z),"type",lot.nativeType(),"retail",lot.retail().orElseThrow().toString(),"observed",observed.isPresent()));
                if(observed.isPresent()&&stores.size()<2)stores.add(observed.orElseThrow());
            }
            if(provider.nativeParkingLot(lot))for(var d:List.of(net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.WEST)){
                var road=new ChunkPos(cp.x+d.getStepX(),cp.z+d.getStepZ());
                if(!chunks.contains(road)||!provider.peekLot(level,road).map(CityGenerationProvider.Lot::road).orElse(false))continue;
                for(int offset:new int[]{7,8,4,11}){
                    int x=d.getStepX()<0?cp.getMinBlockX()+1:d.getStepX()>0?cp.getMaxBlockX()-1:cp.getMinBlockX()+offset;
                    int z=d.getStepZ()<0?cp.getMinBlockZ()+1:d.getStepZ()>0?cp.getMaxBlockZ()-1:cp.getMinBlockZ()+offset;
                    int bx=d.getStepX()==0?x:road.getMinBlockX()+(d.getStepX()<0?8:7),bz=d.getStepZ()==0?z:road.getMinBlockZ()+(d.getStepZ()<0?8:7);
                    if(parkingCandidates.size()<64)parkingCandidates.add(List.of(new Point(x,z),new Point(bx,bz)));
                }
            }
        }
    }
    private void registered()throws Exception{
        var owner=server.createCommandSourceStack().withPermission(4);var dispatcher=server.getCommands().getDispatcher();
        if(!storefrontOnly){
            var parkingPlan=NativeParkingCommissioning.draft(level,parking);var commissioned=NativeParkingCommissioning.commission(owner,parkingPlan,parkingPlan.fingerprint());
            require(commissioned.ok(),"Original parking commissioning failed: "+commissioned.message());infrastructureFingerprint=parkingPlan.fingerprint();
        }
        var city=SocietyServices.state(server).cityLife();long capital=city.initialCapital(),money=city.totalGold();var rootFile=world().resolve("data/"+InfrastructureSavedData.NAME+".dat");
        if(storefrontOnly)require(capital==0&&money==0&&city.properties().isEmpty()&&!Files.exists(rootFile),"Storefront-only fixture already seeded original economic ownership");
        else rootFileHash=hash(rootFile);
        for(var e:stores){
            String before=CityLifeCodec.encode(city),scene=scene(e);
            String args=" "+e.chunkX()+" "+e.chunkZ();
            require(!NativeStorefrontRegistration.register(owner.withPermission(2),e.chunkX(),e.chunkZ()).ok()
                    &&!dispatcher.getRoot().getChild("nativestorefront").canUse(owner.withPermission(2)),"A non-owner operator registered storefronts");
            require(dispatcher.execute("nativestorefront inspect"+args,owner)==1&&before.equals(CityLifeCodec.encode(city))
                            &&(rootFileHash==null?!Files.exists(rootFile):rootFileHash.equals(hash(rootFile))),
                    "Actual read-only storefront inspection changed owners or the parking root");
            require(dispatcher.execute("nativestorefront register"+args,owner)==1,"Actual native storefront owner command failed");
            var view=InfrastructureServer.planFor(level).orElseThrow();var f=view.facility(e.facilityId()).orElseThrow();
            if(rootFileHash==null){
                require(view.nativeRoot().nativeStorefrontBase()&&view.nativeRoot().facilities().isEmpty()
                        &&city.initialCapital()==1_000_000&&city.totalGold()==1_000_000,"First storefront did not use an empty native root and one original country bootstrap");
                infrastructureFingerprint=view.fingerprint();rootFileHash=hash(rootFile);capital=city.initialCapital();money=city.totalGold();
            }
            require(view.fingerprint().equals(infrastructureFingerprint)&&f.storefront().equals(e)&&InfrastructureServer.isReady(level,f.id())
                    &&WorldInfrastructureRegistry.facility(level,f.id()).orElseThrow().commissioned(),"Original infrastructure/CityLife lookup did not publish the typed ready storefront");
            require(city.property(f.id())!=null&&city.business(f.id())!=null&&city.business(f.id()).finiteFoodSupplier()==null,"Registration lost the original business or silently enrolled a supplier");
            String registered=CityLifeCodec.encode(city);
            require(dispatcher.execute("nativestorefront register"+args,owner)==1&&registered.equals(CityLifeCodec.encode(city)),"Repeated registration changed an existing business, stock or capital");
            require(scene.equals(scene(e))&&rootFileHash.equals(hash(rootFile)),"Registration changed original native blocks, containers or parking checkpoint");
        }
        require(city.initialCapital()==capital&&city.totalGold()==money&&city.properties().size()==(storefrontOnly?2:4)&&city.businesses().size()==2,
                "Storefronts did not retain the original one-time country bootstrap and shared CityLife ownership");
        for(var e:parking)require(InfrastructureServer.isReady(level,e.facilityId())
                &&InfrastructureServer.planFor(level).orElseThrow().facility(e.facilityId()).orElseThrow().nativeEndpoint().equals(e),"Storefront append changed original parking endpoint identity/readiness");
        checks.addAll(List.of("actual_dedicated_permission_four_commands","denied_permission_two","read_only_inspection","two_original_generated_storefronts_registered",
                "replay_did_not_reseed_stock_or_money","original_native_blocks_and_container_nbt_unchanged","frozen_infrastructure_primary_unchanged","original_citylife_bootstrap_conserved"));
        checks.add(storefrontOnly?"storefront_only_root_without_invented_parking":"original_parking_endpoints_and_readiness_unchanged");
        damage(stores.getFirst(),owner);
        purchase(stores.getFirst());
        observations.put("initial_capital",capital);observations.put("total_gold_before_purchase",money);
        observations.put("catalogue_facilities",InfrastructureServer.planFor(level).orElseThrow().facilities().size());
        observations.put("native_storefronts",diagnostics);
    }
    private void damage(NativeStorefrontEndpoint e,net.minecraft.commands.CommandSourceStack owner)throws Exception{
        var city=SocietyServices.state(server).cityLife();String before=CityLifeCodec.encode(city);
        var lower=level.getBlockState(e.door());var upper=level.getBlockState(e.door().above());
        try{
            level.setBlock(e.door(),lower.setValue(DoorBlock.OPEN,!lower.getValue(DoorBlock.OPEN)),2);
            level.setBlock(e.door().above(),upper.setValue(DoorBlock.OPEN,!upper.getValue(DoorBlock.OPEN)),2);
            require(InfrastructureServer.isReady(level,e.facilityId()),"Ordinary door opening changed storefront identity/readiness");
        }finally{level.setBlock(e.door(),lower,2);level.setBlock(e.door().above(),upper,2);}
        var header=e.door().above(2);var original=level.getBlockState(header);
        try{
            level.setBlock(header,Blocks.AIR.defaultBlockState(),2);
            require(!InfrastructureServer.isReady(level,e.facilityId())&&InfrastructureServer.facility(level,e.facilityId()).isPresent(),"Facade damage deleted ownership or retained operational readiness");
            require(!NativeStorefrontRegistration.register(owner,e.chunkX(),e.chunkZ()).ok()&&before.equals(CityLifeCodec.encode(city)),
                    "Damage permitted a new entrance, business or economic bootstrap");
        }finally{level.setBlock(header,original,2);}
        require(InfrastructureServer.isReady(level,e.facilityId())&&before.equals(CityLifeCodec.encode(city)),"Exact physical restoration did not retain the original storefront");
        checks.add("door_open_state_did_not_change_identity");checks.add("damage_held_readiness_without_reminting_or_moving");checks.add("exact_facade_restore_reenabled_original_storefront");
    }
    private void purchase(NativeStorefrontEndpoint e)throws Exception{
        try(var buyer=new Buyer()){
            buyer.login(e.entrance());
            require(PlayerGuildFunds.add(buyer.player,100),"The original native player wallet could not fund its declared fixture");
            var city=SocietyServices.state(server).cityLife();long balance=PlayerGuildFunds.balance(buyer.player),money=city.totalGold();
            int stock=city.business(e.facilityId()).stock().getOrDefault(CityLifeState.Good.BREAD,0),inventory=buyer.player.getInventory().countItem(Items.BREAD);
            var result=CityLifeService.buyGoods(buyer.player,e.facilityId(),"bread",1);
            require(result.ok()&&PlayerGuildFunds.balance(buyer.player)==balance-4&&city.totalGold()==money+4
                    &&city.business(e.facilityId()).stock().getOrDefault(CityLifeState.Good.BREAD,0)==stock-1
                    &&buyer.player.getInventory().countItem(Items.BREAD)==inventory+1,"Registered native storefront did not perform the original paid retail purchase: "+result.message());
            observations.put("purchase",Map.of("stock_before",stock,"stock_after",stock-1,"wallet_before",balance,"wallet_after",balance-4,
                    "city_gold_before",money,"city_gold_after",money+4,"item","minecraft:bread","quantity",1,"cost",4));
            checks.add("real_survival_player_bought_original_citylife_stock");checks.add("native_wallet_and_city_money_conserved");
        }
    }
    private void reopened()throws Exception{
        var city=SocietyServices.state(server).cityLife();var owner=server.createCommandSourceStack().withPermission(4);
        var view=InfrastructureServer.planFor(level).orElseThrow();
        require(view.fingerprint().equals(infrastructureFingerprint)&&view.facilities().size()==(storefrontOnly?2:4),"Cold restore changed the original catalogue/root");
        for(var e:stores){
            require(InfrastructureServer.isReady(level,e.facilityId())&&view.facility(e.facilityId()).orElseThrow().storefront().equals(e),"Original storefront did not regain readiness from exact native metadata/blocks");
            String before=CityLifeCodec.encode(city),scene=scene(e);
            require(server.getCommands().getDispatcher().execute("nativestorefront register "+e.chunkX()+" "+e.chunkZ(),owner)==1
                    &&before.equals(CityLifeCodec.encode(city))&&scene.equals(scene(e)),"Repeat registration after a real process reopen reseeded owners or native content");
        }
        require(rootFileHash.equals(hash(world().resolve("data/"+InfrastructureSavedData.NAME+".dat"))),"Storefront restoration rewrote the frozen parking primary");
        checks.addAll(List.of("both_exact_storefronts_ready_after_bounded_loaded_observation","cold_process_replay_preserved_citylife_state",
                "cold_process_replay_preserved_native_blocks_and_containers","cold_process_preserved_infrastructure_primary"));
        observations.put("initial_capital",city.initialCapital());observations.put("total_gold_after_reopen",city.totalGold());
    }
    private String scene(NativeStorefrontEndpoint e)throws Exception{
        var s=new StringBuilder();
        for(int y=e.door().getY()-1;y<=e.door().getY()+7;y++)for(int z=e.chunkZ()*16;z<e.chunkZ()*16+16;z++)for(int x=e.chunkX()*16;x<e.chunkX()*16+16;x++){
            var pos=new BlockPos(x,y,z);s.append(level.getBlockState(pos)).append('\n');var blockEntity=level.getBlockEntity(pos);
            if(blockEntity!=null)s.append(blockEntity.saveWithFullMetadata(level.registryAccess())).append('\n');
        }return digest(s.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private final class Buyer implements AutoCloseable{
        final ServerPlayer player;final Connection connection;final EmbeddedChannel channel;final CommonListenerCookie cookie;boolean online;
        Buyer(){
            var profile=new GameProfile(UUID.randomUUID(),"HG_Storefront");var initial=CommonListenerCookie.createInitial(profile,false);
            cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            player=new ServerPlayer(server,level,profile,cookie.clientInformation());connection=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(connection);
            NetworkRegistry.configureMockConnection(connection);player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
        }
        void login(BlockPos pos){
            server.getPlayerList().placeNewPlayer(connection,player,cookie);online=true;player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);channel.runPendingTasks();channel.checkException();Object packet;
            while((packet=channel.readOutbound())!=null){
                if(packet instanceof ClientboundPlayerPositionPacket move)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                else if(packet instanceof ClientboundKeepAlivePacket keep)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
            }require(!player.isCreative()&&!player.isSpectator()&&server.getPlayerList().getPlayer(player.getUUID())==player,"The storefront buyer must be a real native survival player");
        }
        @Override public void close(){if(online)server.getPlayerList().remove(player);player.discard();channel.finishAndReleaseAll();}
    }
    private void finish(Throwable failure){
        if(finished)return;finished=true;passed=failure==null;
        try{
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",passed?"passed":"failed");report.put("phase",phase);report.put("source",source);
            report.put("session",session);report.put("process_id",ProcessHandle.current().pid());report.put("observed_utc",Instant.now().toString());
            report.put("storefront_only",storefrontOnly);report.put("infrastructure",infrastructureFingerprint);report.put("infrastructure_primary_sha256",rootFileHash);
            report.put("chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());report.put("store_ids",stores.stream().map(NativeStorefrontEndpoint::facilityId).toList());
            report.put("checks",checks);report.put("observations",observations);report.put("candidates",diagnostics);
            if(failure!=null)report.put("failure",failure.toString());
            Files.writeString(directory.resolve("storefront-"+phase+".json"),JSON.toJson(report)+"\n");
            if(passed)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_STOREFRONT_PASSED phase={} checks={}",phase,checks);
            else com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_STOREFRONT_FAILED",failure);
        }catch(Exception error){throw new IllegalStateException("Cannot preserve native storefront result",error);}
        finally{server.halt(false);}
    }
    private void stopped(ServerStoppedEvent event){
        if(event.getServer()!=server||!finished)return;
        try{
            var city=SocietyServicesStorage.readPrimaryCity(world().resolve("data/hunter_society.dat")).orElseThrow();
            var owners=new TreeMap<String,String>();
            var original=directory.resolve("storefront-original-owners/"+phase);Files.createDirectories(original);
            for(String name:List.of(CityProviderServer.CHECKPOINT,InfrastructureSavedData.NAME,NativeStorefrontSavedData.NAME,"hunter_society")){
                var path=world().resolve("data/"+name+".dat");require(Files.isRegularFile(path),"Missing original stopped native owner "+name);
                Files.copy(path,original.resolve(name+".dat"));owners.put(name,hash(path));
            }
            var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("status",passed?"passed":"failed");result.put("source",source);
            result.put("session",session);result.put("process_id",ProcessHandle.current().pid());result.put("city_json",CityLifeCodec.encode(city));result.put("owners_sha256",owners);
            result.put("report_sha256",hash(directory.resolve("storefront-"+phase+".json")));
            Files.writeString(directory.resolve("storefront-"+phase+"-stopped.json"),JSON.toJson(result)+"\n");
        }catch(Exception failure){throw new IllegalStateException("Cannot retain the original stopped storefront owners",failure);}
    }
    private Path world(){return server.getWorldPath(LevelResource.ROOT);}
    private static String digest(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private static String hash(Path path)throws Exception{return digest(Files.readAllBytes(path));}
}
