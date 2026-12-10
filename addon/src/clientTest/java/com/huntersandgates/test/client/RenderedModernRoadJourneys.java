package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityNavigationService;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.client.settings.CityTerminalScreen;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.automobile.render.AutomobileModels;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Actual player transactions and journeys in the normally generated modern world.
 * The fixture may move its observer before/after a journey and explore endpoint
 * footprints. It never creates road blocks, tickets, route registrations or vehicles.
 */
public final class RenderedModernRoadJourneys {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    public interface Harness {
        Minecraft mc();
        void action(String name,Runnable action);
        void waitFor(String name,BooleanSupplier condition);
        void nativeWaitFor(String name,BooleanSupplier condition);
        boolean nativeWaitProgress(String name,long entry,long limit,long current,long observedAt);
        void nativeWaitEvidence(String name,Map<String,Object> values);
        default void nativeJourneyEvidence(String name,Map<String,Object> values) {}
        void serverAction(String name,Consumer<ServerPlayer> action);
        void serverAwait(String name,Function<ServerPlayer,Boolean> condition);
        void waitTicks(String name,int ticks);
        void capture(String name,boolean gui,BooleanSupplier ready);
        void click(String label);
        void clickAction(String verb);
        void receipt(String name,Map<String,Object> value);
        void ticketTransaction(String name,Map<String,Object> value);
    }
    private static final int CHECKPOINT_METRES=256,MAX_CHECKPOINTS=64,MAX_REQUESTS=1024;
    private static final int MAX_FILTER_OBSERVATIONS=16,MAX_FILTER_EVENTS=32;
    private static final long UI_INTERVAL=300_000_000L;
    private final Harness h;
    private final Minecraft mc;
    private final Queue<ChunkPos> exploration=new ArrayDeque<>();
    private final Set<Long> requestedChunks=new LinkedHashSet<>();
    private final Map<String,TransportState.Vehicle> savedVehicles=new LinkedHashMap<>();
    private final Map<String,UUID> acquired=new LinkedHashMap<>();
    private final List<Map<String,Object>> modelEvidence=new ArrayList<>();
    private final List<FilterObservation> filterObservations=new ArrayList<>();
    private int observedFilters;
    private final Ride bus=new Ride("bus",TransportState.Mode.BUS),taxi=new Ride("border_taxi",TransportState.Mode.TAXI);
    private volatile InfrastructurePlan.Facility dealership,garage;
    private volatile Vec3 viewpoint;
    private volatile UUID displayedVehicle;
    private volatile int displayedEntity=-1;
    private volatile String displayedModel;
    private volatile long walletBefore;
    private Set<UUID> purchasesBefore=Set.of();
    private int explicitRequests,routeSelections;
    private long nextUiClick;
    private Ride riding;

    private static final class NavigationProof {
        ServerPlayer player;Object session;Vec3 position;long gold,started,observed;int playerTick,observedPlayerTick,requests;
        volatile CityTerminalNetwork.Snapshot startReply,stopReply;
        final Map<String,Object> evidence=new LinkedHashMap<>();
    }

    private static final class Ride {
        final String name;
        final TransportState.Mode mode;
        volatile InfrastructurePlan.Facility origin,destination;
        volatile UUID ticket,vehicle,entity;
        volatile boolean arrived;
        RoadVehicleRoute.Path path;
        Set<UUID> ticketsBefore=Set.of();
        final List<Map<String,Object>> samples=new ArrayList<>();
        final Set<Integer> countries=new LinkedHashSet<>();
        Vec3 previousPosition;
        long paid,goldBefore,goldAfter,startTick,lastTick,arrivalTick,lastDiagnostic;
        boolean firstRouteUnavailableRetained;
        int explorationBefore;
        double progress,travelled,maxObservedStep;
        Ride(String name,TransportState.Mode mode){this.name=name;this.mode=mode;}
    }
    private record Pair(InfrastructurePlan.Facility origin,InfrastructurePlan.Facility destination,double distance){}

    public RenderedModernRoadJourneys(Harness harness){h=harness;mc=h.mc();}

    /** Diagnostic only; reuses the unmodified real route, terminal, payment and
     * passenger journey. The root report cannot certify complete Phase4. */
    public void appendTaxiDiagnostic(){
        if(Boolean.getBoolean("huntersgates.modernTaxiBusPreparation"))appendJourney(bus,false);
        appendJourney(taxi,true);
    }

    /** Queue before the root harness's one common native save checkpoint. */
    public void appendJourneysAndGallery(){
        appendJourney(bus,false);
        appendJourney(taxi,true);
        h.serverAction("select an actual generated dealership and public parking",this::selectGarage);
        h.serverAwait("explore only the dealership and garage footprints",this::exploreNext);
        h.serverAwait("actual dealership and parking construction completed",p->ready(p,dealership)&&ready(p,garage));
        for(var offer:TransportService.OFFERS)appendPurchaseAndCapture(offer);
        h.serverAction("checkpoint all six original registered vehicles",p->{
            var state=TransportService.state(p.server);var owner=new TransportState.Actor(TransportState.ActorKind.PLAYER,p.getUUID());
            for(var offer:TransportService.OFFERS){var vehicle=state.vehicle(acquired.get(offer.model()));
                require(vehicle!=null&&vehicle.owner().equals(owner)&&vehicle.model().equals(offer.model())
                        &&vehicle.status()==TransportState.VehicleStatus.STORED&&!vehicle.nativeData().isBlank(),"Missing stored original vehicle "+offer.model());
                savedVehicles.put(offer.model(),vehicle);
            }
            h.receipt("original_vehicle_gallery",Map.of("models",List.copyOf(modelEvidence),"owned_count",savedVehicles.size(),
                    "exploration_requests_total",explicitRequests,"unique_requested_chunks",requestedChunks.size(),
                    "route_corridor_preload_requests",0,"route_candidates_inspected",routeSelections,
                    "acquisition","Actual terminal purchase, garage collection and storage buttons; no manually registered vehicles"));
        });
    }

    /** Queue after the root has reopened the same world and verified its common save. */
    public void appendReloadVerification(){
        h.serverAction("verify exact saved road tickets and owned vehicle identities",p->{
            require(savedVehicles.size()==TransportService.OFFERS.size(),"Original vehicle gallery never completed");
            var state=TransportService.state(p.server);
            for(var entry:savedVehicles.entrySet())require(entry.getValue().equals(state.vehicle(entry.getValue().id())),
                    "Reload changed ownership, native components, inventory, keys or entity identity: "+entry.getKey());
            for(Ride ride:List.of(bus,taxi)){
                var ticket=state.trip(ride.ticket);
                require(ticket!=null&&ticket.status()==TransportState.Status.ARRIVED&&ticket.paid()==ride.paid
                        &&ticket.origin().equals(ride.origin.id())&&ticket.destination().equals(ride.destination.id()),
                        "Reload lost the original arrived road ticket "+ride.name);
            }
            h.receipt("road_vehicle_reload",Map.of("exact_vehicle_records",savedVehicles.size(),"registrations",savedVehicles.values().stream().map(v->v.id().toString()).toList(),
                    "bus_ticket",bus.ticket.toString(),"border_taxi_ticket",taxi.ticket.toString(),
                    "native_components_and_inventory","Exact saved native SNBT retained before recollection"));
        });
        var offer=TransportService.OFFERS.stream().filter(o->o.model().equals("huntersgates:city_bus")).findFirst().orElseThrow();
        appendCollection(offer,"reopened_city_bus",true);
    }

    private void appendJourney(Ride ride,boolean crossBorder){
        h.serverAction("select "+ride.name+" from the actual frozen road graph",p->selectJourney(p,ride,crossBorder));
        h.serverAwait("explore only "+ride.name+" origin and destination footprints",this::exploreNext);
        h.serverAwait("wait for "+ride.name+" endpoint construction receipts",p->ready(p,ride.origin)&&ready(p,ride.destination));
        openTerminal(()->ride.origin,CityTerminalNetwork.Section.TRAVEL,ride.name+" departure");
        uiAction("choose the real "+ride.mode+" ticket filter",a->a.verb().equals("travel_mode")&&a.value().equals(ride.mode.name()));
        if(ride==bus)appendNavigation(ride);
        h.serverAction("record the actual "+ride.name+" fare and wallet",p->{
            var quote=TransportService.quote(p.server,ride.origin.id(),ride.destination.id(),PlayerGuildFunds.balance(p),Set.of(ride.mode));
            if(!quote.available()){
                var state=TransportService.state(p.server);var closed=state.closedRoadEdges();
                LOG.info("HG_ROAD_QUOTE_UNAVAILABLE name={} original_origin={} original_destination={} original_distance={} original_references={} closure_count={} original_matching_closures={} closure_sample={} registered_routes={} same_pair_routes={} message={}",
                    ride.name,ride.origin.id(),ride.destination.id(),ride.path.distance(),ride.path.references().size(),closed.size(),
                    ride.path.references().stream().filter(closed::contains).limit(8).toList(),closed.stream().sorted().limit(8).toList(),
                    state.routes().size(),state.routes().stream().filter(r->r.origin().equals(ride.origin.id())&&r.destination().equals(ride.destination.id()))
                        .limit(4).map(r->r.id()+"/"+r.mode()+"/"+r.status()+"/available="+state.available(r)).toList(),quote.message());
            }
            require(quote.available()&&quote.legs().size()==1&&quote.legs().getFirst().mode()==ride.mode,"Chosen road service is unavailable: "+quote.message());
            ride.path=TransportService.roadPath(p.serverLevel(),quote.legs().getFirst());
            require(ride.path!=null&&ride.path.distance()<=CHECKPOINT_METRES*MAX_CHECKPOINTS,"Road route exceeds the bounded rendered journey budget");
            ride.paid=quote.fare();ride.goldBefore=PlayerGuildFunds.balance(p);
            ride.ticketsBefore=TransportService.state(p.server).trips().stream().map(TransportState.Trip::id).collect(java.util.stream.Collectors.toSet());
        });
        uiAction("buy the exact "+ride.name+" destination using its visible native button",a->a.verb().equals("ticket")&&a.target().equals(ride.destination.id())&&a.value().startsWith(ride.mode.name()+":"));
        h.serverAction("verify one paid "+ride.name+" ticket and exact native gold debit",p->{
            var state=TransportService.state(p.server);var created=state.trips().stream().filter(t->!ride.ticketsBefore.contains(t.id())
                    &&t.actor().equals(new TransportState.Actor(TransportState.ActorKind.PLAYER,p.getUUID()))).toList();
            require(created.size()==1,"The native ticket button did not create exactly one player ticket");var ticket=created.getFirst();
            require(ticket.origin().equals(ride.origin.id())&&ticket.destination().equals(ride.destination.id())&&ticket.paid()==ride.paid
                    &&ticket.routes().size()==1&&state.route(ticket.currentRoute()).mode()==ride.mode,"Purchased ticket differs from the displayed destination or fare");
            ride.ticket=ticket.id();ride.goldAfter=PlayerGuildFunds.balance(p);
            require(ride.goldBefore-ride.goldAfter==ride.paid,"Ticket purchase did not debit the exact native fare once");
        });
        h.capture(ride.name+"_paid_ticket",true,this::terminalReady);
        h.serverAwait("wait for the actual "+ride.name+" departure time",p->TransportService.clock(p.server)>=TransportService.trip(p.server,ride.ticket).departureCycle());
        uiAction("board "+ride.name+" with the actual service button",a->a.verb().equals("board")&&a.target().equals(ride.ticket.toString()));
        h.action("close the "+ride.name+" departure menu",()->h.click("Close"));
        h.serverAction("verify the real "+ride.name+" vehicle and native passenger seat",p->{
            var ticket=TransportService.trip(p.server,ride.ticket);var state=TransportService.state(p.server);
            require(ticket!=null&&ticket.materialized()&&p.getVehicle() instanceof AutomobileEntity,"Native boarding did not create an actual passenger journey");
            var vehicle=state.vehicle(ticket.vehicle());var body=(AutomobileEntity)p.getVehicle();
            require(vehicle!=null&&vehicle.entityId().equals(body.getUUID())&&vehicle.id().equals(ticket.vehicle()),"Boarded vehicle is not the ticket's saved native identity");
            String expected=ride.mode==TransportState.Mode.BUS?"huntersgates:city_bus":"huntersgates:city_taxi";
            require(vehicle.model().equals(expected)&&body.getFrame().model().modelId().equals(modelId(expected)),"Passenger service used an unexpected original vehicle model");
            ride.vehicle=vehicle.id();ride.entity=body.getUUID();ride.startTick=ride.lastTick=p.serverLevel().getGameTime();
            ride.previousPosition=body.position();riding=ride;sample(p,ride);
        });
        h.action("show the actual "+ride.name+" passenger vehicle",()->{
            mc.options.hideGui=true;mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if(mc.player!=null&&mc.player.getVehicle() instanceof AutomobileEntity auto)passengerLook(auto);
        });
        h.waitFor(ride.name+" native client passenger synchronized",()->ridingScene(ride));
        h.capture(ride.name+"_boarded",false,()->ridingScene(ride));
        h.serverAwait("observe initial continuous "+ride.name+" road movement",p->observe(p,ride,Math.min(48,ride.path.distance()/4.0)));
        h.capture(ride.name+"_moving",false,()->ridingScene(ride));
        for(int i=1;i<=MAX_CHECKPOINTS;i++){
            final int checkpoint=i*CHECKPOINT_METRES;
            h.serverAwait(ride.name+" travelled checkpoint "+checkpoint+"m",p->observe(p,ride,Math.min(checkpoint,ride.path.distance())));
        }
        h.serverAwait("verify actual "+ride.name+" alighting at the generated destination",p->{
            if(!observe(p,ride,ride.path.distance()))return false;
            if(!ride.arrived)return false;
            require(!p.isPassenger()&&p.distanceToSqr(Vec3.atBottomCenterOf(ride.destination.entrance()))<9,"The completed ticket did not alight at its actual destination");
            require(ride.travelled>=Math.max(32,ride.path.distance()*.70),"The native vehicle did not visibly travel the surveyed route");
            require(!crossBorder||ride.countries.contains(ride.origin.countryId())&&ride.countries.contains(ride.destination.countryId()),"The taxi did not physically enter both countries");
            require(PlayerGuildFunds.balance(p)==ride.goldAfter,"A road journey charged native gold again after its ticket purchase");
            riding=null;h.receipt(ride.name+"_journey",journeyReceipt(ride));return true;
        });
        h.action("restore the normal camera after "+ride.name,()->mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void appendNavigation(Ride ride){
        var proof=new NavigationProof();
        h.serverAction("record the original native player before road directions",p->{
            require(!CityNavigationService.active(p)&&!p.isPassenger(),"Road direction proof requires the original idle native player");
            proof.player=p;proof.position=p.position();proof.gold=PlayerGuildFunds.balance(p);proof.requests=explicitRequests;
        });
        uiAction("start native road directions to the selected bus destination",
                a->a.verb().equals("navigate")&&a.target().equals(ride.destination.id()),reply->proof.startReply=reply);
        h.serverAction("verify the authenticated native road direction session",p->{
            require(proof.startReply!=null&&proof.startReply.message().startsWith("Directions started:"),"Native road direction request failed: "+proof.startReply);
            proof.session=navigationSession(p);require(proof.session!=null,"Native road direction session disappeared before observation");
            proof.started=p.serverLevel().getGameTime();proof.playerTick=p.tickCount;
            assertNavigationPlayer(p,ride,proof);var path=(RoadVehicleRoute.Path)navigationField(proof.session,"path");
            proof.evidence.put("player_uuid",p.getUUID().toString());proof.evidence.put("origin",ride.origin.id());proof.evidence.put("destination",ride.destination.id());
            proof.evidence.put("plan_fingerprint",navigationField(proof.session,"planFingerprint"));proof.evidence.put("route_fingerprint",path.fingerprint());
            proof.evidence.put("road_distance",path.distance());proof.evidence.put("start_reply",proof.startReply.message());
        });
        h.serverAwait("observe at least one real 20-tick road guidance cycle",p->{
            assertNavigationPlayer(p,ride,proof);
            if(p.serverLevel().getGameTime()<proof.started+20||p.tickCount<proof.playerTick+20)return false;
            proof.observed=p.serverLevel().getGameTime();proof.observedPlayerTick=p.tickCount;return true;
        });
        h.capture("road_directions_active",true,this::terminalReady);
        readSection(CityTerminalNetwork.Section.DIRECTORY,"open the actual directory to end road directions","native road direction stop page ready");
        uiAction("end directions using the real native terminal button",a->a.verb().equals("stop_navigation"),reply->proof.stopReply=reply);
        h.serverAction("verify native road directions ended without charge or movement",p->{
            require(p==proof.player&&p.position().distanceToSqr(proof.position)<1e-12&&PlayerGuildFunds.balance(p)==proof.gold,
                    "Road directions changed the original native player position or wallet");
            require(!CityNavigationService.active(p)&&proof.stopReply!=null&&proof.stopReply.message().equals("Road directions ended."),"Native stop button did not end the same road session");
            require(explicitRequests==proof.requests,"Road direction observation requested extra world chunks");
            proof.evidence.put("start_tick",proof.started);proof.evidence.put("observed_tick",proof.observed);proof.evidence.put("stopped_tick",p.serverLevel().getGameTime());
            proof.evidence.put("start_player_tick",proof.playerTick);proof.evidence.put("observed_player_tick",proof.observedPlayerTick);
            proof.evidence.put("position_before",point(proof.position));proof.evidence.put("position_after",point(p.position()));
            proof.evidence.put("gold_before",proof.gold);proof.evidence.put("gold_after",PlayerGuildFunds.balance(p));
            proof.evidence.put("same_native_player_and_session",true);proof.evidence.put("active_after_guidance_cycle",true);proof.evidence.put("inactive_after_stop",true);
            proof.evidence.put("explicit_chunk_requests",explicitRequests-proof.requests);proof.evidence.put("route_corridor_preload_requests",0);
            proof.evidence.put("stop_reply",proof.stopReply.message());h.receipt("road_navigation",proof.evidence);
        });
        readSection(CityTerminalNetwork.Section.TRAVEL,"return to the actual bus departure page","native bus departures restored after road directions");
    }
    private static void assertNavigationPlayer(ServerPlayer p,Ride ride,NavigationProof proof){
        require(p==proof.player&&p.position().distanceToSqr(proof.position)<1e-12&&PlayerGuildFunds.balance(p)==proof.gold,
                "Road directions moved or charged the original native player");
        require(CityNavigationService.active(p)&&navigationSession(p)==proof.session,"The original road direction session did not survive native ticks");
        require(navigationField(proof.session,"destination").equals(new RoadNetworkPlan.Point(ride.destination.entrance().getX(),ride.destination.entrance().getZ()))
                        &&navigationField(proof.session,"planFingerprint").equals(RoadConstructionServer.planFor(p.serverLevel()).orElseThrow().fingerprint()),
                "Road guidance changed the selected destination or physical plan");
    }
    private static Object navigationSession(ServerPlayer player){
        try{var field=CityNavigationService.class.getDeclaredField("ACTIVE");field.setAccessible(true);return ((Map<?,?>)field.get(null)).get(player);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Could not observe the native road direction owner",error);}
    }
    private static Object navigationField(Object session,String name){
        try{var field=session.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(session);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Could not observe native road direction "+name,error);}
    }

    private void selectJourney(ServerPlayer p,Ride ride,boolean crossBorder){
        require(riding==null&&!p.isPassenger(),"Fixture cannot relocate an active passenger");
        var plan=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();
        var router=new RoadVehicleRoute(RoadConstructionServer.planFor(p.serverLevel()).orElseThrow());
        List<InfrastructurePlan.Facility> stops=plan.facilities().stream().filter(f->crossBorder
                ?f.kind().transit()&&f.kind()!=FacilityKind.RAIL_DEPOT&&f.kind()!=FacilityKind.AIRPORT&&f.kind()!=FacilityKind.PORT
                :f.kind()==FacilityKind.BUS_STOP||f.kind()==FacilityKind.BUS_TERMINAL).toList();
        List<Pair> candidates=new ArrayList<>();
        for(var from:stops)for(var to:stops)if(!from.id().equals(to.id())&&(crossBorder?from.countryId()<to.countryId():from.site().equals(to.site()))){
            double d=from.entrance().distSqr(to.entrance());if(d>=64*64)candidates.add(new Pair(from,to,d));
        }
        candidates.sort(Comparator.comparingDouble(Pair::distance).thenComparing(v->v.origin.id()).thenComparing(v->v.destination.id()));
        Pair selected=null;RoadVehicleRoute.Path best=null;
        for(var candidate:candidates.stream().limit(128).toList()){
            routeSelections++;var from=candidate.origin.entrance();var to=candidate.destination.entrance();
            var path=router.route(new RoadNetworkPlan.Point(from.getX(),from.getZ()),new RoadNetworkPlan.Point(to.getX(),to.getZ())).orElse(null);
            if(path!=null&&path.distance()<=CHECKPOINT_METRES*MAX_CHECKPOINTS&&(best==null||path.distance()<best.distance())){selected=candidate;best=path;}
        }
        require(selected!=null,"No bounded naturally planned "+ride.name+" connects distinct required facilities");
        ride.origin=selected.origin;ride.destination=selected.destination;ride.path=best;ride.explorationBefore=explicitRequests;
        queueFootprints(List.of(ride.origin,ride.destination));
    }

    private boolean observe(ServerPlayer p,Ride ride,double checkpoint){
        if(ride.arrived)return true;
        var ticket=TransportService.trip(p.server,ride.ticket);require(ticket!=null,"A paid road ticket disappeared during travel");
        if(ticket.status()==TransportState.Status.ARRIVED){
            ride.arrived=true;ride.arrivalTick=p.serverLevel().getGameTime();
            ride.countries.add(CountryServer.data(p.server).state().countryAt(p.getX(),p.getZ()));
            ride.samples.add(Map.of("tick",ride.arrivalTick,"event","native destination alighting","position",point(p.position())));return true;
        }
        require(!ticket.terminal()&&ticket.materialized()&&p.getVehicle() instanceof AutomobileEntity,"Physical road travel was replaced by a nonphysical or failed outcome");
        AutomobileEntity auto=(AutomobileEntity)p.getVehicle();
        require(auto.getUUID().equals(ride.entity)&&ticket.vehicle().equals(ride.vehicle),"A native passenger vehicle was replaced in the middle of a journey");
        long now=p.serverLevel().getGameTime(),elapsed=Math.max(0,now-ride.lastTick);
        double movement=auto.position().distanceTo(ride.previousPosition);
        require(movement<=4+2*elapsed,"In-journey displacement exceeds the native physics continuity bound: "+movement+" blocks in "+elapsed+" ticks");
        ride.travelled+=movement;ride.maxObservedStep=Math.max(ride.maxObservedStep,movement);
        double projected=ride.path.project(auto.getX(),auto.getZ(),ride.progress);
        require(projected>=ride.progress-8,"Vehicle progress jumped backward outside its native steering allowance");
        ride.progress=Math.max(ride.progress,projected);ride.previousPosition=auto.position();ride.lastTick=now;
        if(now-ride.lastDiagnostic>=100){
            ride.lastDiagnostic=now;
            var diagnostics=com.huntersandgates.transport.vehicle.RoadTrafficServer.diagnostics(p.serverLevel(),ride.vehicle);
            LOG.info("Native road journey {}: tick={} travelled={} diagnostics={}",ride.name,now,ride.travelled,diagnostics);
            Map<String,Object> observation=new LinkedHashMap<>();
            observation.put("kind","native_road");observation.put("observed_tick",now);observation.put("mode",ride.mode.name());
            observation.put("player",p.getUUID().toString());observation.put("ticket",ride.ticket.toString());
            observation.put("native_vehicle",ride.vehicle.toString());observation.put("native_entity",auto.getUUID().toString());
            observation.put("ticket_status",ticket.status().name());observation.put("origin",ride.origin.id());observation.put("destination",ride.destination.id());
            observation.put("position",point(auto.position()));observation.put("passenger_position",point(p.position()));
            observation.put("projected_progress",ride.progress);observation.put("observed_distance",ride.travelled);observation.put("road_distance",ride.path.distance());
            observation.put("fare",ride.paid);observation.put("gold_after_purchase",ride.goldAfter);observation.put("current_gold",PlayerGuildFunds.balance(p));
            observation.put("diagnostics",diagnostics);var sampledObservation=Map.copyOf(observation);
            if(!ride.firstRouteUnavailableRetained&&"false".equals(diagnostics.get("routeAvailable"))){
                // First sampled unavailability at the original cadence, not the exact transition tick.
                h.nativeJourneyEvidence(ride.name+"_road_first_route_unavailable",sampledObservation);
                ride.firstRouteUnavailableRetained=true;
            }
            h.nativeJourneyEvidence(ride.name+"_road",sampledObservation);
            if(Boolean.getBoolean("huntersgates.modernTaxiDiagnostic")&&"false".equals(diagnostics.get("pavementAhead"))
                    &&Integer.parseInt(diagnostics.getOrDefault("stuckTicks","0"))>=200)
                throw new IllegalStateException("TAXI_DIAGNOSTIC actual loaded road support refused: "+diagnostics.get("pavementFailureSamples"));
        }
        ride.countries.add(CountryServer.data(p.server).state().countryAt(auto.getX(),auto.getZ()));
        if(ride.samples.isEmpty()||ride.samples.size()<256&&(now-((Number)ride.samples.getLast().get("tick")).longValue()>=100))sample(p,ride);
        return ride.progress>=checkpoint;
    }
    private void sample(ServerPlayer p,Ride ride){
        Entity body=p.getVehicle();if(body==null)return;
        ride.countries.add(CountryServer.data(p.server).state().countryAt(body.getX(),body.getZ()));
        ride.samples.add(Map.of("tick",p.serverLevel().getGameTime(),"progress",ride.progress,"position",point(body.position()),"entity",body.getUUID().toString()));
    }
    private Map<String,Object> journeyReceipt(Ride ride){
        Map<String,Object> value=new LinkedHashMap<>();value.put("mode",ride.mode.name());value.put("ticket",ride.ticket.toString());
        value.put("origin",ride.origin.id());value.put("destination",ride.destination.id());value.put("native_vehicle",ride.vehicle.toString());value.put("native_entity",ride.entity.toString());
        value.put("gold_before",ride.goldBefore);value.put("gold_after",ride.goldAfter);value.put("fare",ride.paid);
        value.put("road_distance",ride.path.distance());value.put("observed_distance",ride.travelled);value.put("native_ticks",ride.arrivalTick-ride.startTick);
        value.put("countries_observed",List.copyOf(ride.countries));value.put("samples",List.copyOf(ride.samples));value.put("maximum_observed_step",ride.maxObservedStep);
        value.put("explicit_endpoint_chunk_requests",explicitRequests-ride.explorationBefore);value.put("route_corridor_preload_requests",0);
        value.put("continuity","One saved vehicle UUID and an actual passenger throughout travel; bounded native arrival alighting only");return Map.copyOf(value);
    }

    private void selectGarage(ServerPlayer p){
        var plan=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();
        for(var candidate:plan.facilities().stream().filter(f->f.kind()==FacilityKind.DEALERSHIP).sorted(Comparator.comparingInt(InfrastructurePlan.Facility::countryId).thenComparingInt(InfrastructurePlan.Facility::cityId)).toList()){
            var parking=plan.bySite(candidate.site()).stream().filter(f->f.kind()==FacilityKind.PARKING).findFirst().orElse(null);
            if(parking!=null){dealership=candidate;garage=parking;break;}
        }
        require(dealership!=null&&garage!=null,"No real generated dealership shares a city with public parking");queueFootprints(List.of(dealership,garage));
    }
    private void appendPurchaseAndCapture(TransportService.Offer offer){
        String name=offer.model().substring(offer.model().indexOf(':')+1);
        openTerminal(()->dealership,CityTerminalNetwork.Section.GARAGE,name+" purchase");
        h.serverAction("record existing ownership before buying "+name,p->{
            walletBefore=PlayerGuildFunds.balance(p);purchasesBefore=TransportService.state(p.server).vehicles().stream().map(TransportState.Vehicle::id).collect(java.util.stream.Collectors.toSet());
        });
        uiAction("buy the original "+name+" through the actual dealership",a->a.verb().equals("vehicle_buy")&&a.target().equals(offer.model())&&a.value().equals(garage.id()));
        h.serverAction("verify exact "+name+" ownership and purchase price",p->{
            var created=TransportService.state(p.server).vehicles().stream().filter(v->!purchasesBefore.contains(v.id())&&v.owner().equals(new TransportState.Actor(TransportState.ActorKind.PLAYER,p.getUUID()))).toList();
            require(created.size()==1,"Dealership did not create exactly one owned vehicle");var vehicle=created.getFirst();
            require(vehicle.model().equals(offer.model())&&vehicle.garage().equals(garage.id())&&vehicle.purchasePrice()==offer.price()
                    &&vehicle.status()==TransportState.VehicleStatus.STORED&&walletBefore-PlayerGuildFunds.balance(p)==offer.price(),"Dealership model, storage or exact native gold debit differs from its offer");
            acquired.put(offer.model(),vehicle.id());
        });
        appendCollection(offer,name,false);
    }
    private void appendCollection(TransportService.Offer offer,String imageName,boolean reloaded){
        openTerminal(()->garage,CityTerminalNetwork.Section.GARAGE,imageName+" collection");
        uiAction("collect the exact owned "+imageName,a->a.verb().equals("vehicle_collect")&&a.target().equals(acquired.get(offer.model()).toString()));
        h.serverAction("verify the actual collected "+imageName+" native frame and seats",p->{
            var vehicle=TransportService.state(p.server).vehicle(acquired.get(offer.model()));var raw=p.serverLevel().getEntity(vehicle.entityId());
            require(vehicle.status()==TransportState.VehicleStatus.PARKED&&raw instanceof AutomobileEntity,"The garage did not publish the saved native vehicle");
            var auto=(AutomobileEntity)raw;require(auto.getFrame().model().modelId().equals(modelId(offer.model()))
                    &&auto.getFrame().model().passengerSeats().size()+1==offer.seats()&&auto.getUUID().equals(vehicle.entityId()),"Collected native model, seats or entity UUID differs from the purchased vehicle");
            displayedVehicle=auto.getUUID();displayedEntity=auto.getId();displayedModel=offer.model();
        });
        h.action("close the "+imageName+" garage menu",()->h.click("Close"));
        h.serverAction("position the observer outside the actual "+imageName+" vehicle",p->{
            require(riding==null&&!p.isPassenger(),"Gallery observer cannot relocate an active passenger");
            var auto=p.serverLevel().getEntity(displayedVehicle);require(auto!=null,"Collected native vehicle disappeared before rendering");
            var forward=garage.facing();var side=forward.getClockWise();Vec3 target=auto.position().add(0,1.2,0);
            viewpoint=auto.position().add(forward.getStepX()*8+side.getStepX()*7,4,forward.getStepZ()*8+side.getStepZ()*7);
            Vec3 look=target.subtract(viewpoint.add(0,p.getEyeHeight(),0));float yaw=(float)Math.toDegrees(Math.atan2(-look.x,look.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(look.y,Math.sqrt(look.x*look.x+look.z*look.z)));
            p.setGameMode(GameType.SPECTATOR);p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,yaw,pitch);
        });
        h.action("show the actual original "+imageName+" body",()->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;});
        h.waitFor(imageName+" original native client model synchronized",this::galleryReady);
        h.waitTicks(imageName+" actual model renders",30);
        h.capture("vehicle_"+imageName,false,this::galleryReady);
        h.action("record the loaded original "+imageName+" renderer",()->{
            var auto=(AutomobileEntity)mc.level.getEntity(displayedEntity);var model=auto.getFrame().model();
            h.receipt("renderer_"+imageName,Map.of("native_entity",auto.getUUID().toString(),"model",model.modelId().toString(),
                    "texture",model.texture().toString(),"native_model_class",AutomobileModels.getModelOrNull(model.modelId()).getClass().getName(),
                    "seats",model.passengerSeats().size()+1,"after_reload",reloaded));
        });
        openTerminal(()->garage,CityTerminalNetwork.Section.GARAGE,imageName+" storage");
        uiAction("store "+imageName+" through the actual garage",a->a.verb().equals("vehicle_store")&&a.target().equals(acquired.get(offer.model()).toString()));
        h.serverAction("verify exact "+imageName+" storage and preserved native components",p->{
            var vehicle=TransportService.state(p.server).vehicle(acquired.get(offer.model()));
            require(vehicle.status()==TransportState.VehicleStatus.STORED&&!vehicle.nativeData().isBlank()&&p.serverLevel().getEntity(vehicle.entityId())==null,"Native storage did not retire precisely the owned vehicle and preserve its components");
            Map<String,Object> value=Map.of("model",offer.model(),"registration",vehicle.id().toString(),"native_entity",vehicle.entityId().toString(),
                    "owner",vehicle.owner().id().toString(),"purchase_price",vehicle.purchasePrice(),"seats",offer.seats(),"garage",vehicle.garage(),
                    "native_saved_sha256",sha256(vehicle.nativeData()),"after_reload",reloaded);
            if(!reloaded)modelEvidence.add(value);else h.receipt("reopened_vehicle_recollection",value);
        });
        h.action("close "+imageName+" storage menu",()->h.click("Close"));
    }

    private void queueFootprints(List<InfrastructurePlan.Facility> facilities){
        require(exploration.isEmpty(),"An earlier footprint exploration was left unfinished");Set<Long> queued=new LinkedHashSet<>();
        for(var facility:facilities){var b=facility.footprint();
            for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++){
                ChunkPos chunk=new ChunkPos(x,z);if(queued.add(chunk.toLong()))exploration.add(chunk);
            }
        }
    }
    private boolean exploreNext(ServerPlayer p){
        require(riding==null,"A journey cannot explicitly preload its route");ChunkPos chunk=exploration.poll();if(chunk==null)return true;
        // Counter/garage scenes can share an endpoint. Do not issue another
        // explicit request for a footprint already explored by this fixture.
        if(!requestedChunks.add(chunk.toLong()))return exploration.isEmpty();
        require(++explicitRequests<=MAX_REQUESTS,"Endpoint exploration exceeded its declared chunk budget");
        p.serverLevel().getChunk(chunk.x,chunk.z);return exploration.isEmpty();
    }
    private static boolean ready(ServerPlayer p,InfrastructurePlan.Facility f){return f!=null&&InfrastructureServer.isReady(p.serverLevel(),f.id());}
    void openTerminal(Supplier<InfrastructurePlan.Facility> facility,CityTerminalNetwork.Section section,String name){
        openTerminal(facility,name);
        readSection(section,"open the native "+section+" section for "+name,name+" requested section ready");
    }
    private void readSection(CityTerminalNetwork.Section section,String clickDescription,String readyDescription){
        var attempt=new NativeSectionRead(readyDescription,section);
        h.action(clickDescription,attempt::click);
        h.waitFor(readyDescription,attempt);
    }
    void openTerminal(Supplier<InfrastructurePlan.Facility> facility,String name){
        var attempt=new TerminalAttempt(facility,name);
        h.action("close the previous native menu before "+name,()->{if(mc.screen instanceof CityTerminalScreen)h.click("Close");else require(mc.screen==null,"Unexpected native screen before "+name);});
        h.serverAction("approach the real "+name+" lectern",p->{
            require(riding==null&&!p.isPassenger(),"Fixture cannot relocate a road passenger");var f=facility.get();require(ready(p,f),"Facility is not actually completed: "+f.id());
            p.setGameMode(GameType.SURVIVAL);var standing=terminalApproach(p,f);viewpoint=Vec3.atBottomCenterOf(standing);
            Vec3 direction=Vec3.atCenterOf(f.terminal()).subtract(viewpoint.add(0,p.getEyeHeight(),0));
            float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance()));
            p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,yaw,pitch);
            LOG.info("HG_MODERN_TERMINAL_APPROACH name={} facility={} terminal={} facing={} standing={} floor={}",name,f.id(),f.terminal(),f.facing(),standing,p.serverLevel().getBlockState(standing.below()));
        });
        h.waitFor(name+" physical lectern synchronized",()->{
            boolean synchronizedView=mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.player.position().distanceToSqr(viewpoint)<.25
                    &&mc.level.hasChunkAt(facility.get().terminal())&&mc.level.getBlockState(facility.get().terminal()).is(Blocks.LECTERN);
            if(!synchronizedView)attempt.diagnose();return synchronizedView;
        });
        h.serverAwait(name+" native counter approach settled",p->{
            boolean accessible=counterReady(p,facility.get().terminal())&&p.position().distanceToSqr(viewpoint)<.25;
            if(accessible)LOG.info("HG_MODERN_TERMINAL_SERVER_READY name={} {}",name,terminalState(p,facility.get().terminal()));
            else attempt.diagnoseServer(p);
            return accessible;
        });
        h.waitFor(name+" actual client ray reaches its lectern",()->{
            boolean accessible=mc.player!=null&&mc.screen==null&&counterReady(mc.player,facility.get().terminal());
            if(!accessible)attempt.diagnose();return accessible;
        });
        h.action("use the actual "+name+" lectern",()->{
            mc.options.hideGui=false;var pos=facility.get().terminal();
            require(counterReady(mc.player,pos),"The actual client lost physical lectern reach before its ordinary click: "+terminalState(mc.player,pos));
            var hit=(BlockHitResult)mc.player.pick(mc.player.blockInteractionRange(),1,false);
            var result=mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);attempt.clickResult=result.toString();
            LOG.info("HG_MODERN_TERMINAL_CLICK name={} result={} {}",name,result,terminalState(mc.player,pos));
        });
        h.waitFor(name+" authenticated menu opened",attempt);
    }
    /** Stand beside the public counter on its constructed forecourt. The area
     * outside a raised reservation can be several blocks below the counter. */
    private static BlockPos terminalApproach(ServerPlayer p,InfrastructurePlan.Facility f){
        var across=f.facing().getClockWise();List<BlockPos> candidates=List.of(f.terminal().relative(across,2),f.terminal().relative(across,-2),
                f.terminal().relative(across,1),f.terminal().relative(across,-1),f.terminal().relative(f.facing().getOpposite()));
        List<String> rejected=new ArrayList<>();
        for(var standing:candidates){
            if(!f.footprint().contains(standing.getX(),standing.getZ())||f.kind()==FacilityKind.ISLAND_ESTATE&&!f.publicPassage(standing)){rejected.add(standing+"/outside_public_forecourt");continue;}
            if(!dryFloor(p,standing)){rejected.add(standing+"/not_dry_sturdy/floor="+p.level().getBlockState(standing.below()));continue;}
            Vec3 position=Vec3.atBottomCenterOf(standing),eye=position.add(0,p.getEyeHeight(),0);
            if(!p.level().noCollision(p,p.getBoundingBox().move(position.subtract(p.position())))){rejected.add(standing+"/occupied_body_space");continue;}
            var hit=p.level().clip(new ClipContext(eye,Vec3.atCenterOf(f.terminal()),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(f.terminal()))return standing;
            rejected.add(standing+"/hit="+hit.getType()+"@"+hit.getBlockPos());
        }
        throw new IllegalStateException("Completed facility has no dry clear public counter approach: "+f.id()+" terminal="+f.terminal()+" candidates="+rejected);
    }
    private static boolean dryFloor(Player p,BlockPos standing){
        var level=p.level();return level.hasChunkAt(standing)&&level.getBlockState(standing.below()).isFaceSturdy(level,standing.below(),Direction.UP)
                &&level.getFluidState(standing.below()).isEmpty()&&level.getFluidState(standing).isEmpty()&&level.getFluidState(standing.above()).isEmpty();
    }
    private static boolean counterReady(Player p,BlockPos terminal){
        if(p instanceof ServerPlayer server&&awaitingTeleport(server)||!p.onGround()||!dryFloor(p,p.blockPosition())||!p.level().noCollision(p)||!p.canInteractWithBlock(terminal,0))return false;
        var hit=p.pick(p.blockInteractionRange(),1,false);return hit instanceof BlockHitResult block&&hit.getType()==HitResult.Type.BLOCK&&block.getBlockPos().equals(terminal);
    }
    /** Read the same pending-ack guard used by the native use-item packet;
     * observer relocation must finish through its ordinary client reply. */
    private static boolean awaitingTeleport(ServerPlayer player){
        try{var field=net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");field.setAccessible(true);return field.get(player.connection)!=null;}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot inspect the pinned native teleport acknowledgement",error);}
    }
    private static String terminalState(Player p,BlockPos terminal){
        if(p==null)return "player=absent";var hit=p.pick(p.blockInteractionRange(),1,false);
        return "tick="+p.level().getGameTime()+"/player="+p.position()+"/eye="+p.getEyePosition()+"/on_ground="+p.onGround()+"/velocity="+p.getDeltaMovement()
                +"/reach="+p.canInteractWithBlock(terminal,0)+"/native_range="+p.blockInteractionRange()+"/hit="+hit.getType()+"@"+hit.getLocation()
                +(hit instanceof BlockHitResult block?"/hit_block="+block.getBlockPos()+"/hit_side="+block.getDirection():"")
                +"/floor="+(p.level().hasChunkAt(p.blockPosition())?p.level().getBlockState(p.blockPosition().below()):"unloaded")
                +"/dry="+dryFloor(p,p.blockPosition())+"/clear="+p.level().noCollision(p)+"/main_hand="+p.getMainHandItem()+"/sneaking="+p.isShiftKeyDown()
                +(p instanceof ServerPlayer server?"/awaiting_native_teleport_ack="+awaitingTeleport(server):"");
    }
    private final class TerminalAttempt implements BooleanSupplier{
        final Supplier<InfrastructurePlan.Facility> facility;final String name;
        CompletableFuture<String> pending;long nextDiagnostic,nextServerDiagnostic;int samples,serverSamples;String clickResult="not_clicked";
        TerminalAttempt(Supplier<InfrastructurePlan.Facility> facility,String name){this.facility=facility;this.name=name;}
        public boolean getAsBoolean(){
            boolean open=terminalReady()&&((CityTerminalScreen)mc.screen).snapshot().facility().equals(facility.get().id());
            if(!open)diagnose();return open;
        }
        void diagnose(){
            if(pending!=null&&pending.isDone()){LOG.info("HG_MODERN_TERMINAL_SERVER_OBSERVED name={} {}",name,pending.join());pending=null;}
            long now=System.nanoTime();if(samples>=25||now<nextDiagnostic)return;nextDiagnostic=now+10_000_000_000L;samples++;
            LOG.info("HG_MODERN_TERMINAL_WAIT name={} sample={} result={} screen={} {}",name,samples,clickResult,mc.screen==null?"none":mc.screen.getClass().getSimpleName(),terminalState(mc.player,facility.get().terminal()));
            var server=mc.getSingleplayerServer();if(pending==null&&server!=null&&mc.player!=null){var id=mc.player.getUUID();var terminal=facility.get().terminal();
                pending=server.submit(()->terminalState(server.getPlayerList().getPlayer(id),terminal));}
        }
        void diagnoseServer(ServerPlayer player){
            long now=System.nanoTime();if(serverSamples>=25||now<nextServerDiagnostic)return;nextServerDiagnostic=now+10_000_000_000L;serverSamples++;
            LOG.info("HG_MODERN_TERMINAL_SERVER_WAIT name={} sample={} {}",name,serverSamples,terminalState(player,facility.get().terminal()));
        }
    }
    void uiAction(String description,Predicate<CityTerminalNetwork.Action> wanted){uiAction(description,wanted,ignored->{});}
    void uiAction(String description,Predicate<CityTerminalNetwork.Action> wanted,Consumer<CityTerminalNetwork.Snapshot> received){
        h.waitFor(description,new NativeActionSearch(description,wanted,received));
    }
    private enum PendingClick { SECTION_READ, PREVIOUS_PAGE, NEXT_PAGE, READ_REFRESH, TRAVEL_SELECTION, WANTED_ACTION }
    private enum FilterEvent { WIDGET_CLICKED, ACCEPTED_RESPONSE, PROGRESS_QUEUED, PROGRESS_OBSERVED, SELECTION_CONFIRMED, SELECTION_RESELECTED }
    /** Immutable receipt snapshots retain an ordered prefix plus the latest event of each kind.
     * The counters describe omitted history explicitly; none of this state controls a native action. */
    private static final class FilterObservation {
        final Map<String,Object> identity;
        final List<Map<String,Object>> events=new ArrayList<>();
        final Map<String,Map<String,Object>> latest=new LinkedHashMap<>();
        final Map<String,Integer> counts=new LinkedHashMap<>();
        int observedEvents,clicks;
        FilterObservation(Map<String,Object> identity){this.identity=Map.copyOf(identity);}
        void add(String kind,Map<String,Object> values){
            var event=new LinkedHashMap<String,Object>(values);event.put("event_index",++observedEvents);
            var frozen=Map.copyOf(event);if(events.size()<MAX_FILTER_EVENTS)events.add(frozen);
            latest.put(kind,frozen);counts.merge(kind,1,Integer::sum);
        }
        Map<String,Object> snapshot(){
            var result=new LinkedHashMap<String,Object>(identity);
            result.put("events_observed",observedEvents);result.put("events_retained",events.size());
            result.put("events_omitted_from_prefix",observedEvents-events.size());result.put("history_truncated",observedEvents>events.size());
            result.put("events",List.copyOf(events));result.put("latest_events",Map.copyOf(latest));result.put("event_counts",Map.copyOf(counts));
            return Map.copyOf(result);
        }
    }
    private FilterObservation bindFilterObservation(String description,CityTerminalNetwork.Action selector,CityTerminalNetwork.Snapshot snapshot,int pages,int recoveries){
        observedFilters++;
        FilterObservation observation=null;
        if(filterObservations.size()<MAX_FILTER_OBSERVATIONS){
            observation=new FilterObservation(Map.of("filter_index",observedFilters,"step",description,"facility",snapshot.facility(),
                    "selector",Map.of("verb",selector.verb(),"target",selector.target(),"value",selector.value(),"initial_label",selector.label()),
                    "next_pages_before_binding",pages,"read_recoveries_before_binding",recoveries));
            filterObservations.add(observation);
        }
        publishFilterObservations();return observation;
    }
    private void publishFilterObservations(){
        h.nativeJourneyEvidence("terminal_filter_observations",Map.of("schema",1,"kind","bound_native_travel_filter_observations_v1",
                "filters_observed",observedFilters,"filters_omitted",observedFilters-filterObservations.size(),
                "filters_retained",filterObservations.size(),"filters_truncated",observedFilters>filterObservations.size(),
                "filter_limit",MAX_FILTER_OBSERVATIONS,"event_prefix_limit",MAX_FILTER_EVENTS,
                "retention","ordered_prefix_and_latest_per_event_kind",
                "filters",filterObservations.stream().map(FilterObservation::snapshot).toList()));
    }
    private static Map<String,Object> filterSnapshot(CityTerminalNetwork.Snapshot snapshot){
        return Map.of("facility",snapshot.facility(),"section",snapshot.section().name(),"offset",snapshot.offset(),
                "total",snapshot.total(),"snapshot_revision",snapshot.revision());
    }
    /** Owns only fixture observations and actual widget clicks. A server progress
     * observation consumes the enclosing step's original deadline; it never
     * substitutes for an accepted packet response or changes native time. */
    private final class NativePendingRequest {
        final String description;
        CityTerminalNetwork.Snapshot pending;
        CityTerminalScreen pendingScreen;
        CityTerminalNetwork.Action action;
        PendingClick kind;
        long started;
        int readRecoveries;
        FilterObservation observation;
        CompletableFuture<Integer> progress;
        net.minecraft.server.MinecraftServer progressServer;
        NativePendingRequest(String description){this.description=description;}
        boolean replyReady(CityTerminalScreen screen){
            if(pending==null)return true;
            require(screen==pendingScreen,"Native terminal screen changed during "+description);
            if(progress!=null)require(mc.getSingleplayerServer()==progressServer,"Native server changed during terminal read recovery: "+description);
            if(progress!=null&&progress.isCompletedExceptionally())progress.join();
            var snapshot=screen.snapshot();
            require(snapshot.facility().equals(pending.facility()),"Native terminal reply changed the pending facility during "+description);
            if(snapshot!=pending){
                LOG.info("HG_MODERN_TERMINAL_PENDING_REPLY name={} {} reply_section={} reply_offset={} reply={}",description,diagnostic(screen),snapshot.section(),snapshot.offset(),snapshot.message());
                observe(FilterEvent.ACCEPTED_RESPONSE,snapshot,"accepted_response",Map.of("previous_snapshot",filterSnapshot(pending)));
                pending=null;progress=null;progressServer=null;return true;
            }
            var refresh=button(screen,"Refresh");if(!refresh.active)return false;
            String diagnostic=diagnostic(screen);
            if(kind==PendingClick.WANTED_ACTION){
                LOG.warn("HG_MODERN_TERMINAL_AMBIGUOUS_ACTION name={} {}",description,diagnostic);
                throw new IllegalStateException("Native terminal action reply is ambiguous; the action was not resent: "+description+"; "+diagnostic);
            }
            if(readRecoveries>=2){
                LOG.warn("HG_MODERN_TERMINAL_READ_RECOVERY_EXHAUSTED name={} {}",description,diagnostic);
                throw new IllegalStateException("Native terminal read did not recover after two explicit Refresh clicks: "+description+"; "+diagnostic);
            }
            if(progress==null){
                progressServer=mc.getSingleplayerServer();require(progressServer!=null,"Native server absent during terminal read recovery: "+description);
                var observedServer=progressServer;progress=observedServer.submit(observedServer::getTickCount);
                LOG.info("HG_MODERN_TERMINAL_READ_PROGRESS_QUEUED name={} {}",description,diagnostic);
                observe(FilterEvent.PROGRESS_QUEUED,pending,"pending_snapshot",Map.of());return false;
            }
            if(!progress.isDone()||System.nanoTime()<nextUiClick)return false;
            int serverTick=progress.join();
            readRecoveries++;
            LOG.info("HG_MODERN_TERMINAL_READ_RECOVERY name={} recovery={} observed_server_tick={} expired={}",description,readRecoveries,serverTick,diagnostic);
            observe(FilterEvent.PROGRESS_OBSERVED,pending,"pending_snapshot",Map.of("observed_server_tick",serverTick));
            begin(screen,PendingClick.READ_REFRESH,refresh,null);return false;
        }
        void begin(CityTerminalScreen screen,PendingClick nextKind,Button widget,CityTerminalNetwork.Action nextAction){
            pending=screen.snapshot();pendingScreen=screen;kind=nextKind;action=nextAction;started=System.nanoTime();progress=null;progressServer=null;
            clickButton(widget);
            LOG.info("HG_MODERN_TERMINAL_PENDING_CLICK name={} {}",description,diagnostic(screen));
            if(observation!=null)observation.clicks++;
            observe(FilterEvent.WIDGET_CLICKED,pending,"before_click",Map.of());
            if(mc.screen==screen&&screen.snapshot()==pending)
                require(!button(screen,"Refresh").active,"Native click did not enter pending: "+description+"; "+diagnostic(screen));
        }
        void observe(FilterEvent event,CityTerminalNetwork.Snapshot snapshot,String role,Map<String,Object> details){
            if(observation==null)return;
            var values=new LinkedHashMap<String,Object>(details);
            values.put("event",event.name());values.put("pending_kind",kind.name());values.put("click_index",observation.clicks);
            values.put("read_recoveries",readRecoveries);values.put("snapshot_role",role);values.put("snapshot",filterSnapshot(snapshot));
            observation.add(event.name()+"/"+kind.name(),values);publishFilterObservations();
        }
        private String diagnostic(CityTerminalScreen screen){
            return "kind="+kind+"/verb="+(action==null?"read":action.verb())+"/target="+(action==null?"":action.target())+"/value="+(action==null?"":action.value())
                    +"/section_before="+pending.section()+"/offset_before="+pending.offset()+"/refresh_enabled="+button(screen,"Refresh").active
                    +"/elapsed_ms="+(System.nanoTime()-started)/1_000_000L+"/read_recoveries="+readRecoveries;
        }
    }
    /** Refresh acknowledges the old section; only then may the native target
     * tab be clicked again. Equality with an unresolved old snapshot is not a reply. */
    private final class NativeSectionRead implements BooleanSupplier {
        final String description;final CityTerminalNetwork.Section section;final NativePendingRequest pending;
        NativeSectionRead(String description,CityTerminalNetwork.Section section){this.description=description;this.section=section;pending=new NativePendingRequest(description);}
        void click(){
            require(mc.screen instanceof CityTerminalScreen,"Native terminal closed before "+description);
            var screen=(CityTerminalScreen)mc.screen;pending.begin(screen,PendingClick.SECTION_READ,button(screen,label(section.name())),null);
        }
        public boolean getAsBoolean(){
            require(mc.screen instanceof CityTerminalScreen,"Native terminal closed during "+description);var screen=(CityTerminalScreen)mc.screen;
            if(!pending.replyReady(screen))return false;
            if(!terminalReady())return false;
            if(screen.snapshot().section()==section)return true;
            require(pending.kind==PendingClick.READ_REFRESH,"Native section reply did not select "+section+" during "+description);
            if(System.nanoTime()<nextUiClick)return false;
            click();return false;
        }
    }
    private record BoundAction(CityTerminalNetwork.Action action,Button widget) {}
    /** Page the real unavailable destination before its short native offer opens. */
    void prepareRow(String description,Predicate<CityTerminalNetwork.Row> wanted){
        h.waitFor(description,new BooleanSupplier(){
            CityTerminalNetwork.Snapshot pending;boolean reset=true;int pages;
            public boolean getAsBoolean(){
                require(mc.screen instanceof CityTerminalScreen,"Native terminal closed during "+description);
                var screen=(CityTerminalScreen)mc.screen;var snapshot=screen.snapshot();
                if(pending!=null){if(snapshot==pending)return false;pending=null;}
                if(!terminalReady()||System.nanoTime()<nextUiClick)return false;
                if(reset&&snapshot.offset()>0){pending=snapshot;clickButton(button(screen,"Previous"));return false;}reset=false;
                // The original screen draws this many rows from its five-row reply.
                int visible=Math.max(1,(Math.min(600,screen.height-20)-144)/76);
                if(snapshot.rows().stream().limit(visible).anyMatch(wanted))return true;
                var next=button(screen,"Next");require(next.active,"No visible native destination for "+description);
                require(++pages<=256,"Native terminal row search exceeded its page budget");
                pending=snapshot;clickButton(next);return false;
            }
        });
    }
    void uiActionOnPreparedPage(String description,Predicate<CityTerminalNetwork.Action> wanted,Consumer<CityTerminalNetwork.Snapshot> received){
        var search=new NativeActionSearch(description,wanted,received);search.reset=false;
        h.waitFor(description,search);
    }
    boolean preparedActionReady(Predicate<CityTerminalNetwork.Action> wanted){
        if(!terminalReady())return false;
        var screen=(CityTerminalScreen)mc.screen;
        int actions=buttons(screen).size()-CityTerminalNetwork.Section.values().length-4;
        return screen.snapshot().rows().stream().flatMap(row->row.actions().stream()).limit(actions).anyMatch(wanted);
    }
    void refreshPreparedPage(){
        if(terminalReady()&&System.nanoTime()>=nextUiClick)clickButton(button((CityTerminalScreen)mc.screen,"Refresh"));
    }
    /** Pages the real widgets and clicks the exact bound action, including duplicate visible labels. */
    private final class NativeActionSearch implements BooleanSupplier {
        final String description;final Predicate<CityTerminalNetwork.Action> wanted;
        final Consumer<CityTerminalNetwork.Snapshot> received;
        final NativePendingRequest pending;
        CityTerminalNetwork.Action clickedAction;
        CityTerminalScreen selectionScreen;
        CityTerminalNetwork.Snapshot selectionBefore;
        String selectionLabel;
        boolean travelSelection,selectionRefreshAccepted,confirmFromStart;
        boolean reset=true,clicked;
        int pages,selectionRetries;
        NativeActionSearch(String description,Predicate<CityTerminalNetwork.Action> wanted,Consumer<CityTerminalNetwork.Snapshot> received){
            this.description=description;this.wanted=wanted;this.received=received;pending=new NativePendingRequest(description);
        }
        public boolean getAsBoolean(){
            require(mc.screen instanceof CityTerminalScreen,"Native terminal closed during "+description);var screen=(CityTerminalScreen)mc.screen;
            var snapshot=screen.snapshot();
            boolean hadPending=pending.pending!=null;var pendingKind=pending.kind;
            if(!pending.replyReady(screen))return false;
            if(travelSelection&&hadPending&&pendingKind==PendingClick.READ_REFRESH){selectionRefreshAccepted=true;confirmFromStart=true;}
            if(!terminalReady())return false;
            if(clicked){
                if(travelSelection&&!confirmSelection(screen,snapshot))return false;
                LOG.info("HG_MODERN_TERMINAL_ACTION name={} verb={} target={} value={} reply={} gold={}",description,clickedAction.verb(),clickedAction.target(),clickedAction.value(),snapshot.message(),snapshot.gold());
                received.accept(snapshot);return true;
            }
            if(System.nanoTime()<nextUiClick)return false;
            if(reset&&snapshot.offset()>0){pending.begin(screen,PendingClick.PREVIOUS_PAGE,button(screen,"Previous"),null);return false;}reset=false;
            var bound=visibleAction(screen,snapshot,wanted);
            if(bound!=null){
                clickedAction=bound.action();clicked=true;
                travelSelection=clickedAction.verb().equals("travel_mode")&&snapshot.section()==CityTerminalNetwork.Section.TRAVEL;
                if(travelSelection){
                    selectionScreen=screen;selectionLabel=clickedAction.label().startsWith("Selected: ")?clickedAction.label().substring("Selected: ".length()):clickedAction.label();
                    pending.observation=bindFilterObservation(description,clickedAction,snapshot,pages,pending.readRecoveries);
                    beginSelection(screen,snapshot,bound);
                }else pending.begin(screen,PendingClick.WANTED_ACTION,bound.widget(),clickedAction);
                return false;
            }
            nextPage(screen);return false;
        }
        /** Only the reviewed travel-mode assignment may be repeated, after an
         * accepted recovery read visibly proves that selection is still absent.
         * Its ordinary quote rendering can maintain shared service records. */
        private boolean confirmSelection(CityTerminalScreen screen,CityTerminalNetwork.Snapshot snapshot){
            require(screen==selectionScreen&&snapshot.facility().equals(selectionBefore.facility())
                    &&snapshot.section()==CityTerminalNetwork.Section.TRAVEL&&snapshot!=selectionBefore,
                    "Native travel filter requires a new accepted snapshot of the same terminal: "+description);
            var bound=visibleAction(screen,snapshot,a->a.verb().equals(clickedAction.verb())
                    &&a.target().equals(clickedAction.target())&&a.value().equals(clickedAction.value()));
            if(bound!=null){
                var widget=bound.widget();
                require(widget.active&&widget.visible&&widget.getX()>=0&&widget.getY()>=0
                        &&widget.getRight()<=screen.width&&widget.getBottom()<=screen.height,
                        "Native travel filter confirmation is not visibly available: "+description);
                if(bound.action().label().equals("Selected: "+selectionLabel)){
                    LOG.info("HG_MODERN_TERMINAL_FILTER_CONFIRMED name={} verb={} target={} value={} offset={} retries={} read_recoveries={}",description,clickedAction.verb(),clickedAction.target(),clickedAction.value(),snapshot.offset(),selectionRetries,pending.readRecoveries);
                    pending.observe(FilterEvent.SELECTION_CONFIRMED,snapshot,"visible_exact_selection",Map.of("selected_label",bound.action().label(),"selection_retries",selectionRetries,"next_pages",pages,"refresh_accepted_since_selection",selectionRefreshAccepted));
                    return true;
                }
                require(bound.action().label().equals(selectionLabel)&&selectionRefreshAccepted,
                        "Native travel filter reply did not confirm the requested selection: "+description);
                if(System.nanoTime()<nextUiClick)return false;
                selectionRetries++;
                boolean refreshAccepted=selectionRefreshAccepted;
                beginSelection(screen,snapshot,bound);
                LOG.info("HG_MODERN_TERMINAL_FILTER_RESELECT name={} verb={} target={} value={} offset={} retry={} read_recoveries={}",description,clickedAction.verb(),clickedAction.target(),clickedAction.value(),snapshot.offset(),selectionRetries,pending.readRecoveries);
                pending.observe(FilterEvent.SELECTION_RESELECTED,snapshot,"before_reselection_click",Map.of("selection_retries",selectionRetries,"next_pages",pages,"refresh_accepted_before_click",refreshAccepted));
                return false;
            }
            // An off-page filter is not evidence of a different selection.
            // Search the actual widgets with the original cumulative page budget.
            if(System.nanoTime()<nextUiClick)return false;
            if(confirmFromStart&&snapshot.offset()>0){pending.begin(screen,PendingClick.PREVIOUS_PAGE,button(screen,"Previous"),null);return false;}
            confirmFromStart=false;nextPage(screen);return false;
        }
        private void beginSelection(CityTerminalScreen screen,CityTerminalNetwork.Snapshot snapshot,BoundAction bound){
            selectionBefore=snapshot;selectionRefreshAccepted=false;confirmFromStart=true;
            pending.begin(screen,PendingClick.TRAVEL_SELECTION,bound.widget(),bound.action());
        }
        private BoundAction visibleAction(CityTerminalScreen screen,CityTerminalNetwork.Snapshot snapshot,Predicate<CityTerminalNetwork.Action> match){
            List<Button> all=buttons(screen);int actionCount=all.size()-CityTerminalNetwork.Section.values().length-4;
            require(actionCount>=0,"Native terminal widget structure changed");int index=0;
            for(var row:snapshot.rows())for(var action:row.actions()){
                if(index<actionCount&&match.test(action)){
                    var widget=all.get(CityTerminalNetwork.Section.values().length+index);require(widget.getMessage().getString().equals(action.label()),"Native action/widget ordering changed");
                    return new BoundAction(action,widget);
                }index++;
            }
            return null;
        }
        private void nextPage(CityTerminalScreen screen){
            var next=button(screen,"Next");require(next.active,"No visible native action for "+description+"; server message: "+screen.snapshot().message());
            require(++pages<=256,"Native terminal action search exceeded its page budget");pending.begin(screen,PendingClick.NEXT_PAGE,next,null);
        }
    }
    private void clickButton(Button button){
        var screen=mc.screen;require(button.active&&button.visible&&button.getX()>=0&&button.getY()>=0
                &&button.getRight()<=screen.width&&button.getBottom()<=screen.height,"Native button is not actively visible");
        double x=button.getX()+button.getWidth()/2.0,y=button.getY()+button.getHeight()/2.0;
        require(screen.mouseClicked(x,y,0),"Actual native widget rejected the click");screen.mouseReleased(x,y,0);nextUiClick=System.nanoTime()+UI_INTERVAL;
    }
    private boolean terminalReady(){return mc.screen instanceof CityTerminalScreen s&&button(s,"Refresh").active;}
    private static List<Button> buttons(CityTerminalScreen screen){return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();}
    private static Button button(CityTerminalScreen screen,String label){return buttons(screen).stream().filter(b->b.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new IllegalStateException("Missing native terminal widget "+label));}
    private boolean ridingScene(Ride ride){
        if(mc.level==null||mc.player==null||mc.screen!=null||!(mc.player.getVehicle() instanceof AutomobileEntity auto)||!auto.getUUID().equals(ride.entity))return false;
        if(!realModel(auto,ride.mode==TransportState.Mode.BUS?"huntersgates:city_bus":"huntersgates:city_taxi"))return false;
        passengerLook(auto);
        var camera=mc.gameRenderer.getMainCamera();var at=camera.getPosition();
        if(mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK||camera.getEntity()!=mc.player
                ||auto.getBoundingBox().inflate(.05).contains(at))return false;
        for(var body:auto.hitboxes)if(body.getBoundingBox().inflate(.05).contains(at))return false;
        return true;
    }
    private void passengerLook(AutomobileEntity auto){
        // A terminal-facing inherited view can put vanilla's four-metre
        // third-person camera inside the long bus. Ordinary sideways look
        // input gives its real native camera room to show that same body.
        mc.player.setYRot(auto.getYRot()+90);mc.player.setXRot(12);
    }
    private boolean galleryReady(){
        if(mc.level==null||mc.player==null||mc.screen!=null||mc.player.position().distanceToSqr(viewpoint)>4)return false;
        if(!(mc.level.getEntity(displayedEntity) instanceof AutomobileEntity auto)||!auto.getUUID().equals(displayedVehicle)||!realModel(auto,displayedModel))return false;
        return mc.level.clip(new ClipContext(mc.player.getEyePosition(),auto.position().add(0,1.2,0),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player)).getType()==HitResult.Type.MISS;
    }
    private boolean realModel(AutomobileEntity auto,String model){
        var frame=auto.getFrame().model();var rendered=AutomobileModels.getModelOrNull(frame.modelId());
        return frame.modelId().equals(modelId(model))&&rendered!=null&&rendered!=AutomobileModels.getEmpty()&&mc.getResourceManager().getResource(frame.texture()).isPresent();
    }
    private static ResourceLocation modelId(String model){var key=ResourceLocation.parse(model);return ResourceLocation.fromNamespaceAndPath(key.getNamespace(),"frame/"+key.getPath());}
    private static List<Double> point(Vec3 point){return List.of(point.x,point.y,point.z);}
    private static String label(String name){String value=name.toLowerCase(Locale.ROOT);return Character.toUpperCase(value.charAt(0))+value.substring(1);}
    private static String sha256(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException unavailable){throw new IllegalStateException(unavailable);}}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
