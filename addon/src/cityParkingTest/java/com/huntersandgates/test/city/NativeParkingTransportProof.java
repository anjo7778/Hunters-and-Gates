package com.huntersandgates.test.city;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.evolution.time.*;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.worldgen.provider.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.network.SololevelingModVariables;

/** Separate real-world acceptance: original ParkingLot blocks, explicit owner
 * commissioning, native paid PLAYER taxi/parcel owners, original Automobility
 * bodies and a real cold process reopen. No synthetic facilities, pavement,
 * road completion attachments, ticket arrivals or vehicle movement are used. */
@Mod(value="huntersgates_city_parking_test",dist=Dist.DEDICATED_SERVER)
public final class NativeParkingTransportProof {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    private static final int MAX_CHUNKS=49,MAX_ATTEMPTS=64,MAX_DRIVE_TICKS=4000,HOLD_TICKS=40;
    private final String phase=System.getProperty("huntersgates.cityParkingNativePhase","");
    private final String source=System.getProperty("huntersgates.cityParkingNativeSource","");
    private final String session=UUID.randomUUID().toString(),startedUtc=Instant.now().toString();
    private final Path directory=FMLPaths.GAMEDIR.get();
    private final List<String> checks=new ArrayList<>();
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final List<List<NativeStreetStrip.Point>> candidates=new ArrayList<>();
    private final List<NativeParkingEndpoint> endpoints=new ArrayList<>();
    private final List<List<NativeParkingEndpoint>> pairs=new ArrayList<>();
    private final List<Object> journeys=new ArrayList<>();
    private final Map<String,Object> custody=new LinkedHashMap<>(),offscreen=new LinkedHashMap<>(),livingTime=new LinkedHashMap<>();
    private final Map<String,String> loadedOwners=new LinkedHashMap<>();
    private MinecraftServer server;private ServerLevel level;
    private CityGenerationProvider provider;private CityProviderBinding binding;
    private InfrastructurePlan plan;private InfrastructurePlan.Facility origin,destination;
    private CompletableFuture<?> pending;private JsonObject prior,priorStop;
    private ProofPlayer observer;private UUID actor,tripId,parcelId,freightVehicle,freightEntity;
    private String runId,parcelItem;private long started,chargedFares,freightFare,savedBalance;
    private int stage,cursor,attempts,holdTicks,settleTicks,walkIndex,journeyLeg;
    private boolean finished,passed,recoveredFresh;private Movement moving;
    private Object commissioningRecovery=Map.of();
    private JsonObject startup;

    public NativeParkingTransportProof(){
        require(Set.of("fresh","reopen").contains(phase)&&source.matches("[a-f0-9]{40}"),"Native parking proof requires phase and exact source commit");
        NeoForge.EVENT_BUS.addListener(this::aboutToStart);NeoForge.EVENT_BUS.addListener(this::loaded);
        NeoForge.EVENT_BUS.addListener(this::started);NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::stopped);
    }
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
    private static JsonObject read(Path file)throws Exception{
        require(Files.isRegularFile(file)&&!Files.isSymbolicLink(file)&&Files.size(file)<4*1024*1024,"Missing or unbounded proof record: "+file);
        return JSON.fromJson(Files.readString(file),JsonObject.class);
    }
    private void aboutToStart(ServerAboutToStartEvent event){
        server=event.getServer();started=System.nanoTime();
        try{
            runId=Files.readString(directory.resolve("city-parking-native.marker")).trim();UUID.fromString(runId);
            var manifest=read(directory.resolve("city-parking-source.json"));
            require(source.equals(manifest.get("source_commit").getAsString())&&runId.equals(manifest.get("run_id").getAsString()),"Wrong exact compiled source/run manifest");
            NativeParkingPackagedRuntime.start(directory,source,runId);
            if(phase.equals("reopen")){
                prior=read(directory.resolve("city-parking-fresh.json"));priorStop=read(directory.resolve("city-parking-fresh-stopped.json"));
                require(prior.get("status").getAsString().equals("passed")&&priorStop.get("status").getAsString().equals("passed"),"The original paid native process did not complete and stop");
                require(source.equals(prior.get("source").getAsString())&&runId.equals(prior.get("run_id").getAsString())
                        &&!session.equals(prior.get("session").getAsString())&&ProcessHandle.current().pid()!=prior.get("process_id").getAsLong(),"Reopen is not a distinct process on the same source/save");
                var saved=prior.getAsJsonObject("custody").getAsJsonObject("saved");actor=UUID.fromString(saved.get("actor").getAsString());
                for(String relative:ownerFiles())loadedOwners.put(relative,hash(world().resolve(relative)));
                require(JSON.toJsonTree(loadedOwners).equals(priorStop.get("owners_sha256")),"An original owner file changed before cold reopen");
                startup=observeReopenStartup(directory,world(),source,runId,actor,prior,priorStop,loadedOwners);
                // Preserve the original numeric/string types and exact saved
                // receipt across the process boundary; raw Map decoding turns
                // integral ticket amounts into floating-point JSON values.
                custody.put("saved",saved.deepCopy());
                for(var journey:prior.getAsJsonArray("journeys"))journeys.add(journey.deepCopy());
                if(prior.has("commissioning_recovery"))commissioningRecovery=prior.get("commissioning_recovery").deepCopy();
                chargedFares=saved.get("charged_fares").getAsLong();freightFare=saved.get("freight_fare").getAsLong();
                parcelId=UUID.fromString(saved.get("parcel").getAsString());tripId=UUID.fromString(saved.get("freight_ticket").getAsString());
                freightVehicle=UUID.fromString(saved.get("vehicle").getAsString());freightEntity=UUID.fromString(saved.get("entity").getAsString());parcelItem=saved.get("parcel_item").getAsString();
                checks.add("distinct_process_reopened");
            }
        }catch(Exception failure){throw new IllegalStateException("Cannot start exact native parking proof",failure);}
    }
    /** Main has already saved native level.dat before ServerAboutToStart. Its
     * exact original input is level.dat_old; only the ordinary LastPlayed write
     * may differ in the primary. All evidence copies remain outside the world. */
    static JsonObject observeReopenStartup(Path directory,Path world,String source,String runId,UUID actor,
                                          JsonObject prior,JsonObject priorStop,Map<String,String> loadedOwners)throws Exception{
        Path launchPath=directory.resolve("city-parking-reopen-launch.json");
        String launchHash=hash(launchPath);var launch=read(launchPath);
        require(launch.keySet().equals(Set.of("schema","status","phase","source","run_id","world_relative",
                        "manifest","actor","predecessor_sha256","captured_utc","host_process_id","level_sha256","owners_sha256"))
                &&launch.get("schema").toString().equals("1")&&launch.get("status").getAsString().equals("verified")
                &&launch.get("phase").getAsString().equals("reopen")&&source.equals(launch.get("source").getAsString())
                &&runId.equals(launch.get("run_id").getAsString())&&launch.get("world_relative").getAsString().equals("world")
                &&source.equals(prior.get("source").getAsString())&&source.equals(priorStop.get("source").getAsString())
                &&runId.equals(prior.get("run_id").getAsString())&&runId.equals(priorStop.get("run_id").getAsString())
                &&prior.get("session").equals(priorStop.get("session"))&&prior.get("process_id").equals(priorStop.get("process_id"))
                &&directory.resolve("world").toAbsolutePath().normalize().equals(world.toAbsolutePath().normalize())
                &&prior.getAsJsonObject("infrastructure").get("fingerprint").equals(launch.get("manifest"))
                &&actor.toString().equals(launch.get("actor").getAsString())
                &&launch.getAsJsonPrimitive("host_process_id").isNumber()
                &&launch.get("host_process_id").getAsString().matches("[1-9][0-9]{0,18}")
                &&Long.parseLong(launch.get("host_process_id").getAsString())>0
                &&hash(directory.resolve("city-parking-fresh-stopped.json")).equals(launch.get("predecessor_sha256").getAsString())
                &&hash(directory.resolve("city-parking-fresh.json")).equals(priorStop.get("report_sha256").getAsString())
                &&loadedOwners.keySet().equals(new HashSet<>(ownerFiles(actor)))
                &&JSON.toJsonTree(loadedOwners).equals(launch.get("owners_sha256"))
                &&JSON.toJsonTree(loadedOwners).equals(priorStop.get("owners_sha256")),
                "Missing exact stopped-world pre-launch observation");
        String inputHash=hash(world.resolve("level.dat_old")),primaryHash=hash(world.resolve("level.dat"));
        require(inputHash.equals(launch.get("level_sha256").getAsString())
                &&inputHash.equals(priorStop.get("level_file_sha256").getAsString())
                &&inputHash.equals(hash(directory.resolve("original-native-owners/level.dat"))),
                "Native reopen did not preserve the exact original pre-launch level bytes");
        Instant observed=Instant.now();
        NativeParkingCommissionCutProbe.verifyStartupLevel(world.resolve("level.dat_old"),world.resolve("level.dat"),
                Instant.parse(launch.get("captured_utc").getAsString()),observed);
        for(var entry:loadedOwners.entrySet())require(hash(world.resolve(entry.getKey())).equals(entry.getValue()),
                "An original native owner changed during the startup observation: "+entry.getKey());
        Path retained=directory.resolve("original-native-startup");
        require(!Files.exists(retained,LinkOption.NOFOLLOW_LINKS),"Actual ordinary startup evidence already exists");
        Files.createDirectory(retained);
        for(var entry:Map.of("level.dat",primaryHash,"level.dat_old",inputHash).entrySet()){
            Path original=world.resolve(entry.getKey()),copy=retained.resolve(entry.getKey());
            Files.copy(original,copy,LinkOption.NOFOLLOW_LINKS);
            try(var channel=FileChannel.open(copy,StandardOpenOption.WRITE)){channel.force(true);}
            require(hash(original).equals(entry.getValue())&&hash(copy).equals(entry.getValue()),
                    "Actual ordinary startup bytes changed while being retained");
        }
        require(hash(launchPath).equals(launchHash),"The immutable ordinary launch observation changed");
        var result=new JsonObject();result.addProperty("launch_sha256",launchHash);result.addProperty("input_level_sha256",inputHash);
        result.addProperty("startup_level_sha256",primaryHash);result.addProperty("captured_utc",observed.toString());return result;
    }
    private void loaded(LevelEvent.Load event){
        if(!phase.equals("reopen")||!(event.getLevel() instanceof ServerLevel actual)||!actual.dimension().equals(Level.OVERWORLD))return;
        try{
            var clock=LivingTimeSavedData.load(NbtIo.readCompressed(world().resolve("data/"+LivingTimeSavedData.NAME+".dat"),NbtAccounter.create(1_048_576)).getCompound("data"),actual.registryAccess());
            require(clock.healthy(actual.getSeed()),"Cold original Living Time checkpoint is unavailable");
            var cold=clockData(actual,clock.state());
            require(JSON.toJsonTree(cold).equals(priorStop.get("living_time")),"Cold native elapsed/solar/rate/fraction/calendar/ecology state did not resume exactly");
            // This first native level-load comparison precedes lifecycle
            // reconciliation. ServerStarted separately observes the actual
            // published owner before any ordinary gameplay tick.
        }catch(Exception failure){throw new IllegalStateException("Actual cold clock continuity failed",failure);}
    }
    private void started(ServerStartedEvent event){
        level=event.getServer().overworld();
        try{
            NativeParkingPackagedRuntime.level(level);
            require(server==event.getServer()&&server.isDedicatedServer()&&CityWorldAPI.isCityWorld(level),"Actual dedicated CityWorld Overworld required");
            var recovered=phase.equals("fresh")?NativeParkingCommissionCutProbe.recover(server):Optional.<NativeParkingCommissionCutProbe.Recovery>empty();
            binding=CityProviderServer.bindingFor(level).orElseThrow();provider=CityProviderServer.publishedProvider(level).orElseThrow();
            require(binding.provider().equals("huntersgates:cityworld")&&binding.seed()==9&&binding.configurationHash().equals(provider.configurationHash(level)),"Actual bound provider/settings unavailable");
            coldQuery();
            if(phase.equals("reopen")){
                LivingTimeServer.status(server);
                var cold=liveClock();
                require(JSON.toJsonTree(cold).equals(priorStop.get("living_time")),"Original clock owner changed during cold lifecycle publication");
                livingTime.put("cold_start",cold);checks.add("living_time_cold_continuity");
                require(JSON.toJsonTree(bindingData()).equals(prior.get("binding")),"Exact native provider changed across processes");
                plan=InfrastructureServer.planFor(level).orElseThrow();
                require(plan.nativePlan()&&plan.fingerprint().equals(prior.getAsJsonObject("infrastructure").get("fingerprint").getAsString()),"Frozen native infrastructure did not restore");
                require(JSON.toJsonTree(infrastructureData()).equals(prior.get("infrastructure")),"Original endpoint manifest or public bootstrap changed");
                origin=plan.facility(prior.getAsJsonArray("journeys").get(0).getAsJsonObject().get("origin").getAsString()).orElseThrow();
                destination=plan.facility(prior.getAsJsonArray("journeys").get(0).getAsJsonObject().get("destination").getAsString()).orElseThrow();
                for(var v:prior.getAsJsonArray("chunks")){var pair=v.getAsJsonArray();chunks.add(new ChunkPos(pair.get(0).getAsInt(),pair.get(1).getAsInt()));}
                require(chunks.size()==MAX_CHUNKS,"The actual native chunk bound changed");checks.add("same_endpoint_manifest");checks.add("same_public_bootstrap");stage=2;
            }else if(recovered.isPresent()){
                var original=recovered.orElseThrow();recoveredFresh=true;
                plan=InfrastructureServer.planFor(level).orElseThrow();
                require(plan.nativePlan()&&plan.fingerprint().equals(original.manifest()),"Recovered fresh proof has a different native manifest");
                actor=original.actor();origin=plan.facility(original.origin()).orElseThrow();destination=plan.facility(original.destination()).orElseThrow();
                chunks.addAll(original.chunks());require(chunks.size()==MAX_CHUNKS&&new HashSet<>(chunks).size()==MAX_CHUNKS,"Original cut changed the49-chunk bound");
                commissioningRecovery=original.receipt();stage=2;
            }else{
                require(InfrastructureServer.planFor(level).isEmpty(),"Fresh native world unexpectedly contains commissioned facilities");
                pending=CompletableFuture.supplyAsync(()->{
                    var center=CityWorldAPI.nearestCity(level,BlockPos.ZERO,4096,120_000L).orElseThrow();
                    return CityWorldAPI.findLots(level,center,lot->lot.isRoad()&&lot.naturePercent()<.6,512,1,60_000L).stream().findFirst().orElseThrow();
                });stage=1;
            }report("running",null);
        }catch(Throwable failure){finish(failure);}
    }
    private void tick(ServerTickEvent.Post event){
        if(level==null||event.getServer()!=server||finished)return;
        try{
            require(System.nanoTime()-started<1_200_000_000_000L,"Paid native parking proof exceeded its20-minute wall bound at stage "+stage);
            if(observer!=null)observer.acknowledge();
            if(stage==1){
                if(!pending.isDone())return;var road=(LotInfo)pending.join();pending=null;
                for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++)chunks.add(new ChunkPos(road.chunk().x+x,road.chunk().z+z));stage=2;
            }else if(stage==2){
                if(cursor==chunks.size()){
                    if(chunks.stream().anyMatch(c->!level.areEntitiesLoaded(c.toLong())||!level.isPositionEntityTicking(c.getMiddleBlockPosition(80))))return;
                    cursor=0;if(recoveredFresh){commission();bookTaxi(origin,destination);stage=5;}
                    else if(phase.equals("fresh")){candidates();stage=3;}else{verifyRestoredCustody();stage=11;}return;
                }
                if(pending==null){pending=provider.planLot(level,chunks.get(cursor));return;}
                if(!pending.isDone())return;pending.join();pending=null;var cp=chunks.get(cursor++);
                // Explicitly bounded disposable fixture setup only. Production
                // observation/commissioning/transport never request these chunks.
                level.setChunkForced(cp.x,cp.z,true);level.getChunk(cp.x,cp.z,ChunkStatus.FULL,true);
            }else if(stage==3){
                if(cursor==candidates.size()||attempts>=MAX_ATTEMPTS){routePairs();stage=4;cursor=0;return;}
                var candidate=candidates.get(cursor++);attempts++;
                NativeParkingObservation.observe(level,candidate.getFirst(),candidate.getLast()).ifPresent(e->{if(!endpoints.contains(e)&&endpoints.size()<16)endpoints.add(e);});
            }else if(stage==4){
                require(cursor<pairs.size()&&cursor<MAX_ATTEMPTS,"No two genuine ParkingLot endpoints connected by an original native road in the49-chunk district");
                var pair=pairs.get(cursor++);var a=pair.getFirst().berth();var b=pair.getLast().berth();
                var path=NativeRoadNavigation.discover(level,new Point(a.x(),a.z()),new Point(b.x(),b.z()),3).orElse(null);
                if(path==null||path.distance()<16||path.distance()>128||NativeRoadNavigation.discover(level,new Point(b.x(),b.z()),new Point(a.x(),a.z()),3).isEmpty())return;
                plan=NativeParkingCommissioning.draft(level,pair);origin=plan.facility(pair.getFirst().facilityId()).orElseThrow();destination=plan.facility(pair.getLast().facilityId()).orElseThrow();
                commission();bookTaxi(origin,destination);stage=5;
            }else if(stage==5)walkToBoard();
            else if(stage==6)observeTaxi();
            else if(stage==7)sendFreight();
            else if(stage==8)observeFreightBeforeStop();
            else if(stage==9)settleAndSave();
            else if(stage==11)offscreenHold();
            else if(stage==12)resumeFreight();
        }catch(Throwable failure){finish(failure);}
    }
    private void candidates(){
        for(var cp:chunks){
            var lot=provider.peekLot(level,cp).orElse(null);if(lot==null||!provider.nativeParkingLot(lot))continue;
            for(int[] d:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}){
                var road=new ChunkPos(cp.x+d[0],cp.z+d[1]);if(!chunks.contains(road)||!provider.peekLot(level,road).map(CityGenerationProvider.Lot::road).orElse(false))continue;
                for(int offset:new int[]{7,8,4,11}){
                    int x=d[0]<0?cp.getMinBlockX()+1:d[0]>0?cp.getMaxBlockX()-1:cp.getMinBlockX()+offset;
                    int z=d[1]<0?cp.getMinBlockZ()+1:d[1]>0?cp.getMaxBlockZ()-1:cp.getMinBlockZ()+offset;
                    int bx=d[0]==0?x:road.getMinBlockX()+(d[0]<0?8:7),bz=d[1]==0?z:road.getMinBlockZ()+(d[1]<0?8:7);
                    if(candidates.size()<MAX_ATTEMPTS)candidates.add(List.of(new NativeStreetStrip.Point(x,z),new NativeStreetStrip.Point(bx,bz)));
                }
            }
        }require(!candidates.isEmpty(),"The original district has no native ParkingLot adjacent to a road");
    }
    private void routePairs(){
        for(var a:endpoints)for(var b:endpoints){
            int distance=Math.abs(a.berth().x()-b.berth().x())+Math.abs(a.berth().z()-b.berth().z());
            if(!a.lotId().equals(b.lotId())&&distance>=16&&distance<=128)pairs.add(List.of(a,b));
        }
        pairs.sort(Comparator.<List<NativeParkingEndpoint>>comparingInt(p->
                p.getFirst().berth().x()==p.getLast().berth().x()||p.getFirst().berth().z()==p.getLast().berth().z()?0:1)
                .thenComparing(Comparator.comparingInt((List<NativeParkingEndpoint> p)->Math.abs(p.getFirst().berth().x()-p.getLast().berth().x())+Math.abs(p.getFirst().berth().z()-p.getLast().berth().z())).reversed()));
        require(!pairs.isEmpty(),"Original parking evidence provides no bounded pair");
    }
    private void commission()throws Exception{
        if(actor==null)actor=UUID.randomUUID();observer=new ProofPlayer(actor);observer.login();observer.setup(origin.servicePosition());
        var publishedBefore=InfrastructureServer.planFor(level).map(InfrastructurePlan::fingerprint).orElse("");
        require(!NativeParkingCommissioning.commission(observer.player.createCommandSourceStack(),plan,plan.fingerprint()).ok()
                &&InfrastructureServer.planFor(level).map(InfrastructurePlan::fingerprint).orElse("").equals(publishedBefore),"A normal player commissioned or changed public property");checks.add("owner_permission_denied");
        var command=server.getCommands().getDispatcher();var owner=observer.player.createCommandSourceStack().withPermission(4);
        if(!recoveredFresh){
            require(command.execute("nativeparking clear",owner)==1,"Owner draft reset unavailable");
            for(var f:List.of(origin,destination)){var e=f.nativeEndpoint();require(command.execute("nativeparking add "+e.service().x()+" "+e.service().z()+" "+e.berth().x()+" "+e.berth().z(),owner)==1,"Actual selected ParkingLot rejected");}
            require(command.execute("nativeparking review",owner)==1,"Explicit complete native manifest review failed");
            NativeParkingCommissionCutProbe.arm(level,plan,actor,origin.id(),destination.id(),chunks);
        }
        require(command.execute("nativeparking commission "+plan.fingerprint(),owner)==1,"Explicit exact native manifest commission failed");
        require(InfrastructureServer.planFor(level).orElseThrow().fingerprint().equals(plan.fingerprint())&&InfrastructureServer.isReady(level,origin.id())&&InfrastructureServer.isReady(level,destination.id()),"Original endpoint owners were not published ready");
        long capital=CityLifeService.state(server).initialCapital();String economy=CityLifeCodec.encode(CityLifeService.state(server));
        require(command.execute("nativeparking commission "+plan.fingerprint(),owner)==1&&economy.equals(CityLifeCodec.encode(CityLifeService.state(server))),"Repeat commissioning issued public money or changed property");
        require(capital==plan.facilities().stream().map(InfrastructurePlan.Facility::countryId).distinct().count()*1_000_000L,"Original public bootstrap policy changed");
        checks.add("original_parking_commissioned");checks.add("idempotent_public_bootstrap");checks.add("source_binding_and_manifest");
        require(PlayerGuildFunds.balance(observer.player)==0,"The original pre-funded player account changed before paid proof");
        observer.variables().golds=1000;observer.player.getInventory().clearContent();
        require(PlayerGuildFunds.balance(observer.player)==1000,"Original native funding fixture is not1000 gold");
        var cell=origin.nativeEndpoint().service();var at=new BlockPos(cell.x(),Math.floorDiv(cell.surface16()-1,16)+1,cell.z());var original=level.getBlockState(at);
        require(original.isAir(),"Actual public pedestrian headroom is not original air");
        try{
            level.setBlock(at,Blocks.CHEST.defaultBlockState(),2);
            require(!InfrastructureServer.isReady(level,origin.id())&&!TransportService.quote(server,origin.id(),destination.id(),1000,Set.of(Mode.TAXI)).available()
                    &&PlayerGuildFunds.balance(observer.player)==1000&&level.getBlockState(at).is(Blocks.CHEST),"Damaged native access admitted a paid route or was silently repaired");
        }finally{level.setBlock(at,original,2);}
        require(InfrastructureServer.isReady(level,origin.id())&&!CityLifeService.canUseGarage(observer.player,origin.id())
                &&!TransportService.quote(server,origin.id(),destination.id(),1000,Set.of(Mode.BUS,Mode.REGIONAL_RAIL,Mode.CAR)).available(),"Restored parking or unsupported capability boundary changed");
        checks.add("native_endpoint_damage_denied");
        require(level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),"Original native daylight progression is disabled");
        int durationResult=command.execute("hunterclock durations 60 35 5 5",owner.withPermission(4));
        int enableResult=command.execute("hunterclock enable",owner.withPermission(4));
        require(durationResult==1&&enableResult==1,"Real owner Living Time activation failed");
        livingTime.put("command_permission_level",4);livingTime.put("duration_command_result",durationResult);livingTime.put("enable_command_result",enableResult);
        livingTime.put("settings",Map.of("daylight_minutes",60,"night_minutes",35,"sunrise_minutes",5,"sunset_minutes",5));
        var beforeDenial=liveClock();boolean rejected=false;
        try{command.execute("hunterclock enable",owner.withPermission(2));}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){rejected=true;}
        var afterDenial=liveClock();require(rejected&&beforeDenial.equals(afterDenial),"Level-two operator changed the original Living Time owner");
        livingTime.put("permission_denial",Map.of("permission_level",2,"command","hunterclock enable","rejected",true,"before",beforeDenial,"after",afterDenial));
        checks.add("living_time_owner_enabled");
    }
    private void bookTaxi(InfrastructurePlan.Facility from,InfrastructurePlan.Facility to){
        observer.setup(from.servicePosition());
        var quote=TransportService.quote(server,from.id(),to.id(),PlayerGuildFunds.balance(observer.player),Set.of(Mode.TAXI));
        require(quote.available()&&quote.legs().size()==1,"Original funded taxi quote unavailable: "+quote.message());
        long before=PlayerGuildFunds.balance(observer.player);
        require(!TransportService.requestRegisteredPassengerTrip(observer.player,quote.legs(),quote.fare()+1).ok()&&PlayerGuildFunds.balance(observer.player)==before,"Stale fare charged native wallet");
        var result=TransportService.requestRegisteredPassengerTrip(observer.player,quote.legs(),quote.fare());
        require(result.ok()&&PlayerGuildFunds.balance(observer.player)==before-quote.fare(),"Exact original paid passenger ticket unavailable: "+result.message());
        chargedFares+=quote.fare();tripId=result.tripId();moving=new Movement(quote.legs().getFirst(),tripId,before,before-quote.fare());
        walkIndex=0;require(!TransportService.board(observer.player,tripId).ok(),"Remote service counter must not remotely mount the native taxi");
    }
    private void walkToBoard(){
        var route=TransportService.state(server).route(TransportService.trip(server,tripId).currentRoute());
        var from=plan.facility(route.origin()).orElseThrow();var connector=from.nativeEndpoint().connector();
        if(walkIndex<connector.size()){
            var cell=connector.get(walkIndex);var goal=new Vec3(cell.x()+.5,cell.y(),cell.z()+.5);var delta=goal.subtract(observer.player.position());
            if(delta.length()<.08){walkIndex++;return;}
            // Actual native entity collision/step movement on the measured
            // original connector; never set a moving vehicle's position.
            observer.player.move(MoverType.SELF,delta.scale(Math.min(1,.2/delta.length())));return;
        }
        var board=TransportService.board(observer.player,tripId);
        require(board.ok(),"Actual local taxi boarding failed: "+board.message());
        var trip=TransportService.trip(server,tripId);var vehicle=TransportService.state(server).vehicle(trip.vehicle());
        require(vehicle!=null&&level.getEntity(vehicle.entityId()) instanceof AutomobileEntity,"Original ticket has no actual native body");
        moving.attach(vehicle,(AutomobileEntity)level.getEntity(vehicle.entityId()));
        if(journeyLeg==0)livingTime.put("start",moving.clockStart);
        stage=6;
    }
    private void observeTaxi(){
        moving.motionTicks++;
        var trip=TransportService.trip(server,tripId);require(trip!=null,"Original paid taxi ticket disappeared");
        if(trip.status()==Status.ARRIVED){
            var destination=plan.facility(moving.route.destination()).orElseThrow();
            require(!observer.player.isPassenger()&&NativeParkingAccess.atConnector(observer.player,destination)
                    &&observer.player.position().distanceToSqr(moving.previous)<=64,"Native arrival did not dismount at its actual local measured connector");
            journeys.add(moving.complete());checks.add(journeyLeg==0?"paid_taxi_outbound":"paid_taxi_return");
            if(journeyLeg++==0){bookTaxi(this.destination,origin);stage=5;}else stage=7;
            return;
        }
        require(!trip.terminal(),"Paid taxi ended without physical arrival: "+trip.status());
        var auto=moving.body();require(observer.player.getVehicle()==auto,"Original rider lost their actual native taxi during movement");moving.observe(auto);
    }
    private void sendFreight(){
        observer.setup(origin.servicePosition());
        var held=new ItemStack(Items.DIAMOND,13);held.set(DataComponents.CUSTOM_NAME,Component.literal("Native parking parcel "+runId));
        parcelItem=held.save(level.registryAccess()).toString();observer.player.setItemInHand(InteractionHand.MAIN_HAND,held);
        var quote=TransportService.quote(server,origin.id(),destination.id(),1000,Set.of(Mode.FREIGHT_ROAD));require(quote.available()&&quote.legs().size()==1,"Original road freight quote unavailable");
        freightFare=quote.fare();long before=PlayerGuildFunds.balance(observer.player);
        var sent=CityFreightService.send(observer.player,origin.id(),destination.id(),actor,freightFare);
        require(sent.ok()&&observer.player.getMainHandItem().isEmpty()&&PlayerGuildFunds.balance(observer.player)==before-freightFare,"Original parcel escrow/payment failed: "+sent.message());
        chargedFares+=freightFare;parcelId=UUID.fromString(sent.id());var parcel=CityLifeService.state(server).parcel(parcelId);tripId=parcel.trip();
        require(parcelItem.equals(parcelItem())&&parcel.status()==CityLifeState.ParcelStatus.IN_TRANSIT,"Exact original item components did not enter the original single escrow");
        require(!TransportService.board(observer.player,tripId).ok(),"Native parcel carrier incorrectly became a passenger service");
        moving=new Movement(quote.legs().getFirst(),tripId,before,before-freightFare);checks.add("original_parcel_escrow");stage=8;
    }
    private void observeFreightBeforeStop(){
        var trip=TransportService.trip(server,tripId);require(trip!=null&&!trip.terminal(),"Original freight completed before its process continuity checkpoint");
        if(!trip.materialized()){require(++settleTicks<MAX_DRIVE_TICKS,"Original parcel vehicle never dispatched");return;}
        var vehicle=TransportService.state(server).vehicle(trip.vehicle());require(vehicle!=null,"Original freight registration unavailable");
        if(moving.entity==null){moving.attach(vehicle,(AutomobileEntity)level.getEntity(vehicle.entityId()));freightVehicle=vehicle.id();freightEntity=vehicle.entityId();}
        var auto=moving.body();moving.observe(auto);
        if(auto.getPersistentData().getDouble("huntersgates_progress")<moving.route.distance()/3.0)return;
        savedBalance=PlayerGuildFunds.balance(observer.player);require(savedBalance==1000-chargedFares,"Original native wallet does not match its original paid tickets");
        observer.close();observer=null;settleTicks=0;stage=9;
    }
    private void settleAndSave(){
        var auto=moving.body();var trip=TransportService.trip(server,tripId);require(trip!=null&&trip.materialized()&&!trip.terminal(),"Offscreen native freight lost its original body/funds");
        require(server.getPlayerList().getPlayerCount()==0,"Offscreen hold has a logged-in player");
        if(Math.abs(auto.getHSpeed())>=.02||auto.getDeltaMovement().horizontalDistanceSqr()>=1e-10){settleTicks=0;return;}
        if(++settleTicks<HOLD_TICKS)return;
        var saved=new LinkedHashMap<String,Object>();saved.put("actor",actor.toString());saved.put("parcel",parcelId.toString());saved.put("freight_ticket",tripId.toString());
        saved.put("route",moving.route.id());saved.put("route_distance",moving.route.distance());saved.put("route_fingerprint",moving.route.verification());saved.put("route_references",moving.route.roadEdges());
        saved.put("vehicle",freightVehicle.toString());saved.put("entity",freightEntity.toString());saved.put("generation",auto.getPersistentData().getLong("huntersgates_generation"));
        saved.put("position",coordinates(auto.position()));saved.put("progress",auto.getPersistentData().getDouble("huntersgates_progress"));saved.put("elapsed",trip.elapsed());
        saved.put("parcel_item",parcelItem());saved.put("parcel_stack",stackSummary());saved.put("parcel_status",CityLifeService.state(server).parcel(parcelId).status().name());saved.put("trip_status",trip.status().name());
        saved.put("balance",savedBalance);saved.put("initial_wallet",1000);saved.put("charged_fares",chargedFares);saved.put("freight_fare",freightFare);saved.put("escrow",trip.refundable());saved.put("manifest",plan.fingerprint());
        require(trip.status()==Status.TRAVELLING&&trip.refundable()==freightFare&&trip.paid()==freightFare
                &&auto.getPersistentData().getDouble("huntersgates_progress")>0&&auto.getPersistentData().getDouble("huntersgates_progress")<moving.route.distance(),"Original native midjourney custody is not valid");
        custody.put("saved",saved);custody.put("final",null);checks.add("native_freight_midjourney_saved");finish(null);
    }
    private void verifyRestoredCustody(){
        var saved=prior.getAsJsonObject("custody").getAsJsonObject("saved");var state=TransportService.state(server);var trip=state.trip(tripId);var vehicle=state.vehicle(freightVehicle);
        require(trip!=null&&trip.materialized()&&trip.status()==Status.TRAVELLING&&trip.vehicle().equals(freightVehicle)&&trip.elapsed()==saved.get("elapsed").getAsLong()
                &&trip.refundable()==freightFare&&trip.paid()==freightFare&&trip.cargo().equals(parcelId.toString()),"Original paid freight ticket/escrow did not resume");
        require(vehicle!=null&&vehicle.entityId().equals(freightEntity)&&level.getEntity(freightEntity) instanceof AutomobileEntity,"Original saved native freight body did not rejoin");
        var auto=(AutomobileEntity)level.getEntity(freightEntity);var route=state.route(trip.currentRoute());
        require(auto.getPersistentData().getLong("huntersgates_generation")==saved.get("generation").getAsLong()
                &&route.verification().equals(saved.get("route_fingerprint").getAsString())&&JSON.toJsonTree(route.roadEdges()).equals(saved.get("route_references"))
                &&auto.position().distanceTo(vector(saved.getAsJsonArray("position")))<1e-7&&auto.getPersistentData().getDouble("huntersgates_progress")==saved.get("progress").getAsDouble(),"Original vehicle, generation, position or exact route changed");
        require(parcelItem.equals(parcelItem())&&CityLifeService.state(server).parcel(parcelId).status()==CityLifeState.ParcelStatus.IN_TRANSIT,"Original exact parcel escrow changed");
        // Actual native login/load observes the original saved account, then
        // logs out before the40 real no-player server ticks below.
        observer=new ProofPlayer(actor);observer.login();require(PlayerGuildFunds.balance(observer.player)==saved.get("balance").getAsLong(),"Original native wallet changed across process restart");
        observer.close();observer=null;
        offscreen.put("ticks",HOLD_TICKS);offscreen.put("players",0);offscreen.put("before_progress",auto.getPersistentData().getDouble("huntersgates_progress"));
        offscreen.put("before_elapsed",trip.elapsed());offscreen.put("before_escrow",trip.refundable());offscreen.put("before_balance",saved.get("balance").getAsLong());offscreen.put("before_position",coordinates(auto.position()));
        offscreen.put("entity",freightEntity.toString());offscreen.put("vehicle",freightVehicle.toString());
        moving=new Movement(route,tripId,saved.get("balance").getAsLong()+freightFare,saved.get("balance").getAsLong());moving.attach(vehicle,auto);
        checks.add("same_native_funds_parcel_ticket_vehicle");
    }
    private void offscreenHold(){
        require(server.getPlayerList().getPlayerCount()==0,"Native offscreen control acquired a player");
        var auto=moving.body();var trip=TransportService.trip(server,tripId);
        require(trip!=null&&trip.materialized()&&trip.status()==Status.TRAVELLING&&trip.refundable()==freightFare
                &&trip.elapsed()==((Number)offscreen.get("before_elapsed")).longValue()
                &&auto.getPersistentData().getDouble("huntersgates_progress")==((Number)offscreen.get("before_progress")).doubleValue()
                &&auto.position().distanceTo(vector(JSON.toJsonTree(offscreen.get("before_position")).getAsJsonArray()))<1e-7,"Offscreen native ticket/body/cargo advanced without its physical observer");
        if(++holdTicks<HOLD_TICKS)return;
        observer=new ProofPlayer(actor);observer.login();observer.setup(origin.servicePosition());long balance=PlayerGuildFunds.balance(observer.player);
        require(balance==((Number)offscreen.get("before_balance")).longValue(),"Original wallet changed during no-player hold");
        offscreen.put("after_progress",auto.getPersistentData().getDouble("huntersgates_progress"));offscreen.put("after_elapsed",trip.elapsed());offscreen.put("after_escrow",trip.refundable());offscreen.put("after_balance",balance);
        offscreen.put("after_position",coordinates(auto.position()));offscreen.put("final_speed",auto.getHSpeed());require(Math.abs(auto.getHSpeed())<.02,"Offscreen native body was not halted");
        checks.add("offscreen_native_freight_held");stage=12;
    }
    private void resumeFreight()throws Exception{
        var state=TransportService.state(server);var trip=state.trip(tripId);require(trip!=null,"Original freight ticket disappeared before arrival");
        if(trip.status()!=Status.ARRIVED){require(!trip.terminal(),"Native freight ended without physical arrival");moving.observe(moving.body());return;}
        require(trip.refundable()==0&&!trip.materialized()&&moving.travelled>0&&moving.maximumStep<2,"Original freight did not physically arrive and settle");
        checks.add("original_freight_physically_arrived");
        require(!CityFreightService.claim(observer.player,parcelId).ok(),"Sender could collect at the remote departure service point");
        observer.setup(destination.servicePosition());
        var stranger=new ProofPlayer(UUID.randomUUID());stranger.login();stranger.setup(destination.servicePosition());
        require(!CityFreightService.claim(stranger.player,parcelId).ok(),"A different actual player could claim the original parcel");stranger.close();
        checks.add("recipient_service_access_enforced");
        require(CityFreightService.claim(observer.player,parcelId).ok(),"The original recipient could not claim at the measured public service point");
        var stack=exactClaimed();require(stack.getCount()==13&&stack.is(Items.DIAMOND)&&stack.save(level.registryAccess()).toString().equals(parcelItem),"Actual original item/components changed during escrow or restart");
        require(!CityFreightService.claim(observer.player,parcelId).ok()&&exactClaimed().getCount()==13&&state.trip(tripId)==null,"Original parcel was claimable twice or its terminal ticket was not retired");
        var end=new LinkedHashMap<String,Object>();end.put("balance",PlayerGuildFunds.balance(observer.player));end.put("parcel_status",CityLifeService.state(server).parcel(parcelId).status().name());
        end.put("parcel_item",parcelItem());end.put("claimed_stack",stack.save(level.registryAccess()).toString());end.put("claimed_stack_summary",stackSummary());end.put("duplicate_claim_denied",true);end.put("trip_retired",true);end.put("trip_status",trip.status().name());end.put("escrow",trip.refundable());
        end.put("travelled",moving.travelled);end.put("maximum_step",moving.maximumStep);end.put("ticks",moving.ticks);end.put("entity",freightEntity.toString());end.put("vehicle",freightVehicle.toString());
        require(PlayerGuildFunds.balance(observer.player)==1000-chargedFares,"Original native journey charged a duplicate fare");
        custody.put("final",end);checks.add("original_parcel_claimed_once");finish(null);
    }
    private ItemStack exactClaimed(){
        var matches=observer.player.getInventory().items.stream().filter(s->s.is(Items.DIAMOND)&&s.has(DataComponents.CUSTOM_NAME)
                &&s.get(DataComponents.CUSTOM_NAME).getString().equals("Native parking parcel "+runId)).toList();
        require(matches.size()==1,"Original escrow stack was missing or duplicated in the real inventory");return matches.getFirst();
    }
    private String parcelItem(){
        var json=JsonParser.parseString(CityLifeCodec.encode(CityLifeService.state(server))).getAsJsonObject();
        for(var entry:json.getAsJsonArray("parcels")){var p=entry.getAsJsonObject();if(p.get("id").getAsString().equals(parcelId.toString()))return p.get("item").getAsString();}
        throw new IllegalStateException("Original CityLife parcel record absent");
    }
    private Map<String,Object> stackSummary(){return Map.of("item","minecraft:diamond","count",13,"name","Native parking parcel "+runId);}
    private final class Movement {
        final Route route;final UUID ticket;final long before,after;Map<String,Object> clockStart;
        UUID vehicle,entity;Vec3 previous,start;double travelled,maximumStep;int ticks,motionTicks;
        Movement(Route route,UUID ticket,long before,long after){this.route=route;this.ticket=ticket;this.before=before;this.after=after;}
        void attach(Vehicle registration,AutomobileEntity auto){require(auto!=null&&!auto.isNoGravity(),"Original native body/gravity absent");vehicle=registration.id();entity=registration.entityId();previous=start=auto.position();clockStart=liveClock();}
        AutomobileEntity body(){require(entity!=null&&level.getEntity(entity) instanceof AutomobileEntity,"Original native body identity disappeared");return (AutomobileEntity)level.getEntity(entity);}
        void observe(AutomobileEntity auto){
            require(++ticks<=MAX_DRIVE_TICKS,"Original paid native vehicle exceeded its bounded driving ticks; "+RoadTrafficServer.diagnostics(level,vehicle));
            require(auto.getUUID().equals(entity)&&!auto.isNoGravity(),"Original native vehicle was replaced or lost gravity");
            double step=auto.position().distanceTo(previous);require(step<2,"Paid native vehicle motion was discontinuous");maximumStep=Math.max(maximumStep,step);travelled+=step;previous=auto.position();
        }
        Map<String,Object> complete(){
            require(ticks>0&&travelled>0&&travelled>=route.distance()-12&&maximumStep<2,"Paid native taxi did not physically traverse its original route");
            var clockEnd=liveClock();long gameDelta=((Number)clockEnd.get("game_time")).longValue()-((Number)clockStart.get("game_time")).longValue();
            long dayDelta=((Number)clockEnd.get("day_time")).longValue()-((Number)clockStart.get("day_time")).longValue();
            require(gameDelta>0&&gameDelta==motionTicks&&dayDelta>=0&&dayDelta<gameDelta&&((Number)clockEnd.get("transport_seconds")).longValue()==Math.floorDiv(level.getGameTime(),20),"Paid movement/payment elapsed clock was rescaled with slowed solar time");
            if(journeyLeg==0){livingTime.put("after_motion",clockEnd);livingTime.put("movement_ticks",motionTicks);}
            if(!checks.contains("living_time_transport_clock_independent"))checks.add("living_time_transport_clock_independent");
            var result=new LinkedHashMap<String,Object>();result.put("ticket",ticket.toString());result.put("route",route.id());result.put("origin",route.origin());result.put("destination",route.destination());
            result.put("path_fingerprint",route.verification());result.put("route_distance",route.distance());result.put("fare",route.fare());result.put("balance_before",before);result.put("balance_after",after);
            result.put("vehicle",vehicle.toString());result.put("entity",entity.toString());result.put("ticks",ticks);result.put("travelled",travelled);result.put("maximum_step",maximumStep);result.put("start_position",coordinates(start));result.put("end_position",coordinates(previous));
            result.put("arrival_status","ARRIVED");result.put("rider_continuous",true);result.put("clock_start",clockStart);result.put("clock_end",clockEnd);return result;
        }
    }
    /** Real Survival ServerPlayer + original public login/playerdata lifecycle;
     * NeoForge's supported mock transport only replaces the network socket. */
    private final class ProofPlayer implements AutoCloseable {
        final ServerPlayer player;final Connection connection;final EmbeddedChannel channel;final CommonListenerCookie cookie;boolean online;
        ProofPlayer(UUID id){
            var profile=new GameProfile(id,"HG_"+id.toString().replace("-","").substring(0,12));var initial=CommonListenerCookie.createInitial(profile,false);
            cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            player=new ServerPlayer(server,level,profile,cookie.clientInformation());connection=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(connection);
            NetworkRegistry.configureMockConnection(connection);player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
        }
        void login(){server.getPlayerList().placeNewPlayer(connection,player,cookie);online=true;player.setGameMode(GameType.SURVIVAL);player.getAbilities().instabuild=false;acknowledge();
            require(server.getPlayerList().getPlayer(player.getUUID())==player&&!player.isCreative()&&!player.isSpectator(),"Actual survival player was not authenticated by the original player owner");}
        SololevelingModVariables.PlayerVariables variables(){return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
        void setup(Vec3 position){require(!player.isPassenger(),"Fixture cannot relocate an actual vehicle passenger");player.teleportTo(level,position.x,position.y,position.z,0,0);acknowledge();}
        void acknowledge(){channel.runPendingTasks();channel.checkException();Object packet;
            while((packet=channel.readOutbound())!=null){
                if(packet instanceof ClientboundPlayerPositionPacket move)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(move.getId()));
                else if(packet instanceof ClientboundKeepAlivePacket keep)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
            }
        }
        @Override public void close(){if(online){server.getPlayerList().remove(player);online=false;}player.discard();channel.finishAndReleaseAll();}
    }
    private void coldQuery(){
        int before=level.getChunkSource().getLoadedChunksCount();var forced=new HashSet<Long>();level.getForcedChunks().forEach((long key)->forced.add(key));
        require(NativeParkingObservation.observe(level,new NativeStreetStrip.Point(999_999,-999_999),new NativeStreetStrip.Point(999_983,-999_999)).isEmpty(),"Cold native parking query admitted absent physical evidence");
        var after=new HashSet<Long>();level.getForcedChunks().forEach((long key)->after.add(key));
        require(before==level.getChunkSource().getLoadedChunksCount()&&forced.equals(after),"Native endpoint observation requested a chunk or ticket");checks.add("cold_observation_no_load");
    }
    private Map<String,Object> liveClock(){
        var published=LivingTimeServer.publishedObservation(server).orElseThrow(()->new IllegalStateException("Actual Living Time owner has not published a clock sample"));
        require(published.status().healthy()&&published.status().enabled()&&!published.status().paused()
                &&published.status().settings().equals(LivingTimeSettings.defaults().withEnabled(true)),"Original enabled Living Time owner is not active at selected defaults");
        var saved=LivingTimeSavedData.readExisting(level.getDataStorage(),world().resolve("data"));require(saved!=null&&saved.healthy(level.getSeed()),"Original clock owner unavailable");
        var state=saved.state();
        require(published.clocks().calendar().map(c->c.epoch().equals(state.epoch())&&c.settingsRevision()==state.settingsRevision()&&c.position().equals(state.position())).orElse(false)
                &&published.clocks().ecology().isPresent(),"Actual owner clock projections are not available");
        return clockData(level,state);
    }
    private static Map<String,Object> clockData(ServerLevel level,LivingTimeState state){
        var clocks=WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(level.getGameTime()),new WorldClockDomains.Solar(level.getDayTime()),Optional.of(state));
        var result=new LinkedHashMap<String,Object>();result.put("epoch",state.epoch().toString());result.put("settings_revision",state.settingsRevision());
        result.put("healthy",state.worldSeed()==level.getSeed());result.put("enabled",state.settings().enabled());result.put("paused",state.pauseReason()!=LivingTimeState.PauseReason.NONE);
        result.put("position",Map.of("solar_day",state.position().solarDay(),"phase",state.position().phase().name(),"numerator",state.position().numerator().toString(),"denominator",state.position().denominator().toString()));
        result.put("ecology_day",clocks.ecology().orElseThrow().day());result.put("calendar_published",clocks.calendar().isPresent());result.put("daylight_cycle",level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
        result.put("game_time",level.getGameTime());result.put("day_time",level.getDayTime());result.put("native_rate_bits",Float.floatToIntBits(level.getDayTimePerTick()));result.put("native_fraction_bits",Float.floatToIntBits(level.getDayTimeFraction()));result.put("transport_seconds",clocks.routines().elapsed().transportSeconds());return result;
    }
    private Map<String,Object> bindingData(){return Map.of("provider",binding.provider(),"version",binding.version(),"seed",binding.seed(),"dimension",binding.dimension(),"configuration",binding.configurationHash());}
    private Map<String,Object> infrastructureData(){
        var data=InfrastructureServer.checkpointFor(level).orElseThrow();var result=new LinkedHashMap<String,Object>();result.put("fingerprint",plan.fingerprint());result.put("source",NativeParkingEndpoint.POLICY);result.put("schema",3);
        result.put("commissioner",data.nativeCommissioner().orElseThrow().toString());result.put("initial_capital",CityLifeService.state(server).initialCapital());
        result.put("endpoints",plan.facilities().stream().map(f->{var e=f.nativeEndpoint();return Map.of("id",f.id(),"lot_id",e.lotId(),"native_type","ParkingLot","country",f.countryId(),"city",f.cityId(),"chunk",List.of(e.chunkX(),e.chunkZ()),
                "service",List.of(e.service().x()+.5,e.service().y(),e.service().z()+.5),"berth",List.of(e.berth().x()+.5,e.berth().y(),e.berth().z()+.5),"evidence",e.fingerprint());}).toList());return result;
    }
    private List<String> ownerFiles(){return ownerFiles(actor);}
    private static List<String> ownerFiles(UUID actor){return List.of("data/"+CityProviderServer.CHECKPOINT+".dat","data/"+InfrastructureSavedData.NAME+".dat","data/hunter_society.dat","playerdata/"+actor+".dat","data/"+LivingTimeSavedData.NAME+".dat");}
    private Path world(){return server.getWorldPath(LevelResource.ROOT);}
    private static String hash(Path path)throws Exception{require(Files.isRegularFile(path)&&!Files.isSymbolicLink(path),"Actual owner file absent: "+path);try(var stream=Files.newInputStream(path)){var md=MessageDigest.getInstance("SHA-256");var bytes=new byte[65536];int n;while((n=stream.read(bytes))>=0)if(n>0)md.update(bytes,0,n);return HexFormat.of().formatHex(md.digest());}}
    private static List<Double> coordinates(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static Vec3 vector(JsonArray v){return new Vec3(v.get(0).getAsDouble(),v.get(1).getAsDouble(),v.get(2).getAsDouble());}
    private void finish(Throwable failure){
        if(finished)return;finished=true;Throwable observed=failure;
        try{
            try{if(observer!=null){observer.close();observer=null;}}
            catch(Throwable closeFailure){if(observed==null)observed=closeFailure;else observed.addSuppressed(closeFailure);}
            // The original paid freight body and fixture chunk tickets remain
            // in this disposable world for the real save/reopen. Never discard
            // a ticketed native body or synthesize a replacement for acceptance.
            if(observed==null){
                try{livingTime.put(phase.equals("fresh")?"before_stop":"after_reopen_ticks",liveClock());}
                catch(Throwable clockFailure){observed=clockFailure;}
            }
            passed=observed==null;report(passed?"passed":"failed",observed);
            if(passed)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_PARKING_TRANSPORT_PASSED phase={} checks={}",phase,checks);
            else com.mojang.logging.LogUtils.getLogger().error("HG_NATIVE_PARKING_TRANSPORT_FAILED",observed);
        }finally{if(server!=null)server.halt(false);}
    }
    private void report(String status,Throwable failure){
        try{
            var record=new LinkedHashMap<String,Object>();record.put("schema",1);record.put("status",status);record.put("phase",phase);record.put("source",source);record.put("run_id",runId);record.put("session",session);record.put("process_id",ProcessHandle.current().pid());record.put("started_utc",startedUtc);
            record.put("checks",List.copyOf(checks));record.put("chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());record.put("binding",binding==null?null:bindingData());
            record.put("infrastructure",plan!=null&&InfrastructureServer.planFor(level).isPresent()?infrastructureData():null);record.put("journeys",journeys);record.put("custody",custody);record.put("living_time",livingTime);
            record.put("commissioning_recovery",commissioningRecovery);
            if(phase.equals("reopen"))record.put("startup",startup);
            record.put("stage",stage);record.put("candidate_count",candidates.size());record.put("endpoint_count",endpoints.size());record.put("observation_attempts",attempts);record.put("cursor",cursor);
            record.put("loaded_owner_sha256",loadedOwners);record.put("offscreen_hold",offscreen);record.put("failure",failure==null?null:failure.toString());
            if(status.equals("passed"))NativeParkingPackagedRuntime.attach(record);
            Files.writeString(directory.resolve("city-parking-"+phase+".json"),JSON.toJson(record));
        }catch(Exception error){throw new IllegalStateException("Cannot preserve actual native parking evidence",error);}
    }
    private void stopped(ServerStoppedEvent event){
        if(event.getServer()!=server||!finished)return;
        try{
            var hashes=new LinkedHashMap<String,String>();if(actor!=null)for(var file:ownerFiles())hashes.put(file,hash(world().resolve(file)));
            var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("status",passed?"passed":"failed");result.put("phase",phase);result.put("source",source);result.put("run_id",runId);result.put("session",session);result.put("process_id",ProcessHandle.current().pid());
            result.put("owners_sha256",hashes);result.put("level_file_sha256",hash(world().resolve("level.dat")));result.put("report_sha256",hash(directory.resolve("city-parking-"+phase+".json")));
            var clock=LivingTimeSavedData.load(NbtIo.readCompressed(world().resolve("data/"+LivingTimeSavedData.NAME+".dat"),NbtAccounter.create(1_048_576)).getCompound("data"),level.registryAccess());
            require(clock.healthy(level.getSeed()),"Actual stopped Living Time save unavailable");result.put("living_time",clockData(level,clock.state()));
            if(passed)NativeParkingPackagedRuntime.attach(result);
            Files.writeString(directory.resolve("city-parking-"+phase+"-stopped.json"),JSON.toJson(result));
        }catch(Exception failure){throw new IllegalStateException("Cannot prove actual paid-native process stop",failure);}
    }
}
