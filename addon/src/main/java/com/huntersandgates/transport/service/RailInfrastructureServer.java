package com.huntersandgates.transport.service;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.mojang.serialization.Codec;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.mtr.MTR;
import org.mtr.core.data.*;
import org.mtr.core.operation.DepotOperationByIds;
import org.mtr.core.operation.UpdateDataRequest;
import org.mtr.core.operation.UpdateDataResponse;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.simulation.Simulator;
import org.mtr.core.servlet.OperationProcessor;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** Registers the immutable world network with MTR's existing persistent simulator through its public operations. */
public final class RailInfrastructureServer {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> CHUNK_PROOF=ATTACHMENTS.register("rail_construction_proof",()->AttachmentType.builder(()->"").serialize(Codec.STRING).build());
    private static final Map<ServerLevel,Active> ACTIVE=new ConcurrentHashMap<>();
    private static final class Active {
        final RailInfrastructurePlan plan; final List<RailInfrastructurePlan.Track> tracks; final Checkpoint checkpoint; final NativeTrainDispatch trainDispatch;
        final Map<String, NativePassengerLink> passengerLinks;
        final Map<String,List<RailInfrastructurePlan.Link>> dispatchServices;
        final Set<String> servedLinks;
        int cursor; boolean pending, configured, deployed, ready; String failure=""; long sentAt;
        Active(RailInfrastructurePlan plan,Checkpoint checkpoint){this.plan=plan;this.checkpoint=checkpoint;tracks=plan.tracks().stream().sorted(Comparator.comparing(t->t.rail().getHexId())).toList();trainDispatch=new NativeTrainDispatch(plan);
            Map<String,List<RailInfrastructurePlan.Link>> groups=new HashMap<>();
            for(var link:plan.links()){
                var from=plan.stop(link.from()).orElseThrow();var to=plan.stop(link.to()).orElseThrow();if(from.depot()||to.depot())continue;
                groups.computeIfAbsent(group(from),k->new ArrayList<>()).add(link);
                if(!group(from).equals(group(to)))groups.computeIfAbsent(group(to),k->new ArrayList<>()).add(link);
            }
            Map<String,List<RailInfrastructurePlan.Link>> assignments=new TreeMap<>();Set<String> operated=new HashSet<>();
            for(var stop:plan.stops())if(stop.depot()){
                var own=NativeServiceSequencer.reachableServices(plan,stop,groups.getOrDefault(group(stop),List.of()));
                if(!own.isEmpty()){assignments.put(stop.id(),own);own.forEach(link->operated.add(link.id()));}
            }
            dispatchServices=Map.copyOf(assignments);servedLinks=Set.copyOf(operated);

            var links=new HashMap<String,NativePassengerLink>();
            for(var link:plan.links()){
                var from=plan.stop(link.from()).orElseThrow();var to=plan.stop(link.to()).orElseThrow();
                if(from.depot()||to.depot())continue;
                var identity=new NativePassengerLink(link.id(),from.id(),to.id(),passengerMode(from,to),
                        from.facility().countryId(),to.facility().countryId(),link.distance());
                if(links.putIfAbsent(link.id(),identity)!=null)throw new IllegalStateException("Duplicate native public link");
            }
            passengerLinks=Map.copyOf(links);
        }
    }
    /** Parse an existing original owner's frozen receipt without initialization. */
    public static Optional<String> checkpointFingerprint(CompoundTag tag){
        if(!tag.contains("operational",Tag.TAG_BYTE)||tag.getByte("operational")!=0&&tag.getByte("operational")!=1)return Optional.empty();
        var saved=Checkpoint.load(tag,null);return saved.preserved==null?Optional.of(saved.fingerprint):Optional.empty();
    }
    private RailInfrastructureServer(){}
    public static void initialize(ServerLevel level,boolean freshAuthorized){
        CountryServer.requireThread(level.getServer());ACTIVE.remove(level);
        if(!level.dimension().equals(Level.OVERWORLD))throw new IllegalArgumentException("Modern transport is Overworld-only");
        var facilities=InfrastructureServer.planFor(level).orElseThrow();
        var waterways=WaterwayPlan.initialize(level,facilities,freshAuthorized);
        var plan=RailInfrastructurePlan.create(RoadConstructionServer.planFor(level).orElseThrow(),facilities,waterways);
        var factory=new SavedData.Factory<Checkpoint>(Checkpoint::unreadable,Checkpoint::load,null);
        Checkpoint checkpoint=level.getDataStorage().get(factory,Checkpoint.NAME);
        boolean file=SaveCheckpointGuard.mayHaveCheckpoint(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),Checkpoint.NAME);
        if(checkpoint==null){
            if(file||!freshAuthorized)throw new IllegalStateException("Existing rail checkpoint is absent or unreadable; preserve the world");
            checkpoint=new Checkpoint(plan.fingerprint(),false,null);checkpoint.setDirty();level.getDataStorage().set(Checkpoint.NAME,checkpoint);
        }else if(!checkpoint.matches(plan.fingerprint()))throw new IllegalStateException("Rail construction policy no longer matches its saved native geometry");
        ACTIVE.put(level,new Active(plan,checkpoint));
    }
    public static Optional<RailInfrastructurePlan> planFor(ServerLevel level){return Optional.ofNullable(ACTIVE.get(level)).map(a->a.plan);}
    public static boolean reserved(ServerLevel level,int x,int y,int z){return planFor(level).map(p->p.reserved(x,y,z)).orElse(false);}
    public static boolean reservesChunk(ServerLevel level,int x,int z){return planFor(level).map(p->p.reservesChunk(x,z)).orElse(false);}
    public static String status(ServerLevel level){
        Active a=ACTIVE.get(level);String result=a==null?"No modern rail network":!a.failure.isBlank()?a.failure:a.ready?"Native routes and depots generated":a.pending?"Native registration in progress":"Preparing automatic rail service";
        int unavailable=routesWithoutConnectedDepot(level);
        return unavailable==0?result:result+"; "+unavailable+" planned routes have no connected fleet depot and remain unavailable.";
    }
    public static int routesWithoutConnectedDepot(ServerLevel level){
        var active=ACTIVE.get(level);if(active==null)return 0;
        return (int)active.plan.links().stream().filter(link->!active.plan.stop(link.from()).orElseThrow().depot()&&!active.plan.stop(link.to()).orElseThrow().depot()&&!active.servedLinks.contains(link.id())).count();
    }
    public static boolean nativeReady(ServerLevel level){Active a=ACTIVE.get(level);return a!=null&&a.ready&&a.failure.isEmpty();}
    /** Structured observation from this owner, without string parsing or native registration. */
    public static com.huntersandgates.integration.IntegrationHealthReport.NativeNetwork networkState(ServerLevel level){
        CountryServer.requireThread(level.getServer());
        var a=ACTIVE.get(level);
        if(a==null)return com.huntersandgates.integration.IntegrationHealthReport.NativeNetwork.NOT_PUBLISHED;
        if(!a.failure.isEmpty())return com.huntersandgates.integration.IntegrationHealthReport.NativeNetwork.FAILED;
        return a.ready?com.huntersandgates.integration.IntegrationHealthReport.NativeNetwork.READY
                :com.huntersandgates.integration.IntegrationHealthReport.NativeNetwork.PREPARING;
    }
    public static boolean matchesPassengerRoute(ServerLevel level,TransportState.Route route){
        CountryServer.requireThread(level.getServer());
        var active=ACTIVE.get(level);
        if(active==null||route==null||route.roadEdges().size()!=1)return false;
        var link=active.passengerLinks.get(route.roadEdges().getFirst());
        return link!=null&&link.matches(route,active.plan.fingerprint());
    }
    public static void tick(ServerLevel level){
        Active active=ACTIVE.get(level);if(active==null||!active.failure.isEmpty())return;
        Simulator simulator=MtrNativeAdapter.simulator(level).orElse(null);if(simulator==null)return;
        if(active.pending){if(level.getGameTime()-active.sentAt>1200)active.failure="Native registration timed out; existing data is preserved.";return;}
        if(active.cursor<active.tracks.size()){
            ClientData data=new ClientData();UpdateDataRequest request=new UpdateDataRequest(data);
            int end=Math.min(active.tracks.size(),active.cursor+256);
            for(int i=active.cursor;i<end;i++){
                Rail rail=active.tracks.get(i).rail();Rail existing=simulator.railIdMap.get(rail.getHexId());
                if(existing!=null&&!same(existing,rail)){active.failure="A native rail was edited; automatic service is suspended without overwriting it.";return;}
                if(existing==null){if(active.checkpoint.operational){active.failure="A saved operational rail is missing; the existing native network is preserved.";return;}request.addRail(rail);}
            }
            active.pending=true;active.sentAt=level.getGameTime();
            MTR.sendMessageC2S(OperationProcessor.UPDATE_DATA,level.getServer(),level,request,response->{
                if(ACTIVE.get(level)!=active)return;active.cursor=end;active.pending=false;
            },UpdateDataResponse.class);return;
        }
        if(!active.configured){
            if(active.checkpoint.operational){active.configured=true;active.deployed=true;}
            else{configure(level,active,simulator);return;}
        }
        boolean all=true; int expectedRoutes=0, expectedDepots=0, vehicleCount=0;
        for(var link:active.plan.links()){
            var from=active.plan.stop(link.from()).orElseThrow();var to=active.plan.stop(link.to()).orElseThrow();
            if(from.depot()||to.depot()||!active.servedLinks.contains(link.id()))continue;expectedRoutes++;
            var nativeRoute=simulator.routeIdMap.get(MtrNativeAdapter.stableId("route/"+link.id()));
            if(nativeRoute==null||nativeRoute.getRoutePlatforms().size()!=3){all=false;continue;}
            for(var p:nativeRoute.getRoutePlatforms())if(p.getPlatform()==null||p.getPlatform().rail==null)all=false;
        }
        DepotOperationByIds deploy=new DepotOperationByIds();boolean instantDeploy=false;
        for(var stop:active.plan.stops())if(stop.depot()&&active.dispatchServices.containsKey(stop.id())){
            expectedDepots++;Depot depot=simulator.depotIdMap.get(MtrNativeAdapter.stableId("depot/"+stop.id()));
            if(depot==null||depot.getRouteIds().isEmpty()||depot.savedRails.isEmpty()){all=false;continue;}
            String generation=depot.getLastGeneratedStatus().toString();
            if(generation.contains("FAIL")||generation.contains("NOT_FOUND")){active.failure="Native depot could not connect every platform: "+stop.id()+" ("+generation+")";return;}
            if(!generation.equals("SUCCESSFUL"))all=false;
            if(depot.getPath().isEmpty())all=false;
            int depotVehicles=0;
            for(Siding siding:depot.savedRails){
                if(siding.getVehicleCars().isEmpty()||siding.getMaxVehicles()<1)all=false;
                int[] count={0};siding.iterateVehicles(v->{if(v.isValid())count[0]++;});vehicleCount+=count[0];depotVehicles+=count[0];
            }
            if(active.deployed&&depotVehicles==0)all=false;
            // Instant deployment simulates without native position reservations.
            // Generated surface fleets and aircraft use native departures.
            if(!NativeTrainDispatch.controlled(stop.track().getTransportMode())){deploy.addDepotId(depot.getId());instantDeploy=true;}
        }
        if(expectedRoutes==0||expectedDepots==0){active.failure="The planned railway has no connected passenger route and fleet depot.";return;}
        if(all&&!active.deployed){active.deployed=true;if(instantDeploy)MTR.sendMessageC2S(OperationProcessor.INSTANT_DEPLOY_BY_DEPOT_IDS,level.getServer(),level,deploy,null,null);return;}
        if(!all&&active.checkpoint.operational){active.failure="Saved native routes, platforms, fleet or depot paths changed; service is suspended without rebuilding them.";active.ready=false;return;}
        if(all&&active.deployed&&vehicleCount>0&&!active.ready){active.ready=true;active.checkpoint.operational=true;active.checkpoint.setDirty();registerServices(level,active,simulator);}
    }

    private static boolean same(Rail first,Rail second){return first.isPlatform()==second.isPlatform()&&first.isSiding()==second.isSiding()
            &&first.getTransportMode()==second.getTransportMode()&&Math.abs(first.railMath.getLength()-second.railMath.getLength())<.001
            &&first.railMath.getShape()==second.railMath.getShape();}
    public static boolean allowNativeDeparture(Vehicle vehicle,Siding siding){
        if(siding==null||!NativeTrainDispatch.controlled(vehicle.getTransportMode()))return true;
        for(var entry:ACTIVE.entrySet()){
            Simulator simulator=MtrNativeAdapter.simulator(entry.getKey()).orElse(null);
            if(simulator!=null&&simulator.sidingIdMap.get(siding.getId())==siding)
                return entry.getValue().trainDispatch.allow(simulator,siding,vehicle);
        }
        return true;
    }
    public static void nativeDepartureStarted(Vehicle vehicle,Siding siding){
        if(siding==null||!NativeTrainDispatch.controlled(vehicle.getTransportMode()))return;
        for(var entry:ACTIVE.entrySet()){
            Simulator simulator=MtrNativeAdapter.simulator(entry.getKey()).orElse(null);
            if(simulator!=null&&simulator.sidingIdMap.get(siding.getId())==siding){entry.getValue().trainDispatch.started(simulator,siding,vehicle);return;}
        }
    }
    private static void configure(ServerLevel level,Active active,Simulator simulator){
        ClientData data=new ClientData();UpdateDataRequest request=new UpdateDataRequest(data);
        Map<String,Platform> platforms=new HashMap<>();Map<String,Siding> sidings=new HashMap<>();
        for(var stop:active.plan.stops()){
            Position a=stop.inside(),b=stop.entrance();
            if(stop.depot()){
                Siding existing=simulator.sidings.stream().filter(s->s.containsPos(a)&&s.containsPos(b)).findFirst().orElse(null);
                if(existing==null){active.failure="Native siding was not created for "+stop.id();return;}
                Siding siding=new Siding(new JsonReader(Utilities.getJsonObjectFromData(existing)),data);siding.setName("City fleet "+stop.facility().countryId());
                siding.setVehicleCars(ObjectArrayList.of(MtrNativeAdapter.car(stop.track().getTransportMode())));siding.setIsManual(false);siding.setUnlimitedVehicles(false);
                // Another train in the same siding cannot increase throughput
                // on its single track; it would also replace a returning native
                // identity when MTR removes duplicate depot occupants.
                siding.setMaxVehicles(NativeTrainDispatch.surface(stop.track().getTransportMode())?1:2);
                request.addSiding(siding);sidings.put(stop.id(),siding);
            }else{
                Platform existing=simulator.platforms.stream().filter(p->p.containsPos(a)&&p.containsPos(b)).findFirst().orElse(null);
                if(existing==null){active.failure="Native platform was not created for "+stop.id();return;}
                Platform platform=new Platform(new JsonReader(Utilities.getJsonObjectFromData(existing)),data);platform.setName("1");platform.setDwellTime(10_000);request.addPlatform(platform);platforms.put(stop.id(),platform);
                Station station=new Station(MtrNativeAdapter.identity("station/"+stop.id(),stop.track().getTransportMode()),data);
                station.setName(stop.facility().kind().label()+" "+stop.facility().countryId()+"-"+stop.facility().cityId());station.setColor(0x2A9FCA);
                station.setCorners(Position.getMin(a,b).offset(-5,-3,-5),Position.getMax(a,b).offset(5,7,5));request.addStation(station);
            }
        }
        for(var link:active.plan.links()){
            Platform a=platforms.get(link.from()),b=platforms.get(link.to());if(a==null||b==null||!active.servedLinks.contains(link.id()))continue;
            var from=active.plan.stop(link.from()).orElseThrow();var to=active.plan.stop(link.to()).orElseThrow();
            Route route=new Route(MtrNativeAdapter.identity("route/"+link.id(),from.track().getTransportMode()),data);
            route.setName(from.facility().countryId()+"-"+from.facility().cityId()+" / "+to.facility().countryId()+"-"+to.facility().cityId());route.setColor(0x2A9FCA);route.setRouteNumber("H"+Math.floorMod(link.id().hashCode(),999));
            route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));route.getRoutePlatforms().add(new RoutePlatformData(b.getId()));route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));
            request.addRoute(route);
        }
        DepotOperationByIds generate=new DepotOperationByIds();
        for(var stop:active.plan.stops())if(stop.depot()){
            List<RailInfrastructurePlan.Link> own=active.dispatchServices.getOrDefault(stop.id(),List.of());if(own.isEmpty())continue;
            Depot depot=new Depot(MtrNativeAdapter.identity("depot/"+stop.id(),stop.track().getTransportMode()),data);depot.setName("City depot "+stop.facility().countryId()+"-"+stop.facility().cityId());
            depot.setCorners(Position.getMin(stop.inside(),stop.entrance()).offset(-3,-2,-3),Position.getMax(stop.inside(),stop.entrance()).offset(3,5,3));
            depot.getRouteIds().addAll(NativeServiceSequencer.order(active.plan,stop,own,platforms,data,request::addRoute));
            depot.setUseRealTime(false);depot.setRepeatInfinitely(false);depot.setCruisingAltitude(384);for(int h=0;h<24;h++)depot.setFrequency(h,12);
            request.addDepot(depot);generate.addDepotId(depot.getId());
        }
        active.pending=true;active.sentAt=level.getGameTime();
        MTR.sendMessageC2S(OperationProcessor.UPDATE_DATA,level.getServer(),level,request,response->{
            if(ACTIVE.get(level)!=active)return;active.pending=false;active.configured=true;
            MTR.sendMessageC2S(OperationProcessor.GENERATE_BY_DEPOT_IDS,level.getServer(),level,generate,null,null);
        },UpdateDataResponse.class);
    }
    private static String group(RailInfrastructurePlan.Stop stop){return (stop.track().getTransportMode()==TransportMode.BOAT?stop.facility().id():stop.facility().countryId())+"/"+stop.track().getTransportMode();}
    private static TransportState.Mode passengerMode(RailInfrastructurePlan.Stop a,RailInfrastructurePlan.Stop b){
        return a.track().getTransportMode()==TransportMode.AIRPLANE?TransportState.Mode.FLIGHT:a.track().getTransportMode()==TransportMode.BOAT?TransportState.Mode.FERRY:a.facility().countryId()!=b.facility().countryId()?TransportState.Mode.INTERNATIONAL_RAIL:
                a.facility().cityId()==b.facility().cityId()?TransportState.Mode.METRO:TransportState.Mode.REGIONAL_RAIL;
    }
    private static void registerServices(ServerLevel level,Active active,Simulator simulator){
        var state=TransportService.state(level.getServer());if(state==null)return;
        for(var link:active.plan.links()){
            var a=active.plan.stop(link.from()).orElseThrow();var b=active.plan.stop(link.to()).orElseThrow();if(a.depot()||b.depot()||!active.servedLinks.contains(link.id()))continue;
            TransportState.Mode mode=passengerMode(a,b);
            for(int direction=0;direction<2;direction++){
                var from=direction==0?a:b;var to=direction==0?b:a;String id=link.id()+"/"+direction;
                state.register(new TransportState.Route(id,from.id(),to.id(),mode,from.facility().countryId(),link.distance(),Math.max(2,link.distance()/(mode==TransportState.Mode.FLIGHT?512:2048)+2),
                        Math.max(1,link.distance()/(mode==TransportState.Mode.FLIGHT?60:mode==TransportState.Mode.FERRY?8:24)+20),1,TransportState.ServiceStatus.PROVISIONED,active.plan.fingerprint(),List.of(link.id())));
            }
        }
        com.huntersandgates.society.SocietyServices.changed(level.getServer());
    }
    public static void clear(ServerLevel level){ACTIVE.remove(level);}
    public static void stopped(net.minecraft.server.MinecraftServer server){ACTIVE.keySet().removeIf(l->l.getServer()==server);}
    private static final class Checkpoint extends SavedData {
        static final String NAME="huntersgates_rail_infrastructure";
        final String fingerprint;boolean operational;final CompoundTag preserved;
        Checkpoint(String fingerprint,boolean operational,CompoundTag preserved){this.fingerprint=fingerprint;this.operational=operational;this.preserved=preserved;}
        static Checkpoint unreadable(){return new Checkpoint("",false,new CompoundTag());}
        boolean matches(String fingerprint){return preserved==null&&this.fingerprint.equals(fingerprint);}
        static Checkpoint load(CompoundTag tag,HolderLookup.Provider provider){
            if(!tag.getAllKeys().equals(Set.of("schema","policy","fingerprint","operational"))||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=2
                    ||!tag.contains("policy",Tag.TAG_STRING)||!tag.getString("policy").equals(RailInfrastructurePlan.POLICY)
                    ||!tag.contains("operational",Tag.TAG_BYTE)||!tag.contains("fingerprint",Tag.TAG_STRING)||!tag.getString("fingerprint").matches("[0-9a-f]{64}"))return new Checkpoint("",false,tag.copy());
            return new Checkpoint(tag.getString("fingerprint"),tag.getBoolean("operational"),null);
        }
        public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){if(preserved!=null)return preserved.copy();tag.putInt("schema",2);tag.putBoolean("operational",operational);tag.putString("policy",RailInfrastructurePlan.POLICY);tag.putString("fingerprint",fingerprint);return tag;}
    }
}
