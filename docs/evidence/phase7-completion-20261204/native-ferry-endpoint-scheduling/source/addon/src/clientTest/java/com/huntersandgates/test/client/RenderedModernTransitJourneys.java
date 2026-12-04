package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.test.NativePlatformWait;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.test.NativeTimetableBound;
import com.huntersandgates.test.NativeAirArrivalPreview;
import com.huntersandgates.test.BoardingApproachPath;
import com.huntersandgates.test.NativePassengerObservation;
import com.huntersandgates.test.NativeAirCarPose;
import com.huntersandgates.test.NativeBoardingInput;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.mtr.client.CustomResourceLoader;
import org.mtr.client.MinecraftClientData;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.core.data.Platform;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;
import org.mtr.render.RenderVehicleHelper;

/** Native passenger acceptance. The observer may approach an origin before a
 * journey, but boarding uses ordinary movement keys and the renderer's real
 * open doors. MTR alone moves the passenger, advances its fleet and alights it.
 * No invented door boxes, riding packets, route registrations or route-chunk
 * preloads are accepted as evidence. */
public final class RenderedModernTransitJourneys {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final int MAX_REQUESTS=1024,CHECKPOINT_METRES=256,MAX_CHECKPOINTS=32;
    private static final int MAX_MOVEMENT_OBSERVATIONS=32;
    private static final long MOVEMENT_OBSERVATION_NANOS=10_000_000_000L;
    private static final int MAX_BOARDING_DECISIONS=16;
    private static final long BOARDING_DECISION_NANOS=2_000_000_000L;
    private static final int MAX_FLIGHT_OBSERVATION_CHARS=65_536;
    private static final TicketType<UUID> ENDPOINT_TICKET=TicketType.create(
            "huntersgates_client_endpoint",Comparator.<UUID>naturalOrder());
    private static final Set<Mode> RAIL=EnumSet.of(Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,Mode.INTERNATIONAL_RAIL);
    private final RenderedModernRoadJourneys.Harness h;
    private final RenderedModernRoadJourneys ui;
    private final Minecraft mc;
    private final Queue<ChunkPos> exploration=new ArrayDeque<>();
    private EndpointRequest pendingEndpoint;
    private volatile FerryEndpoints ferryEndpoints;
    private volatile boolean ferryExplorationAbandoned;
    private final List<Ride> completed=new ArrayList<>();
    private final Ride train=new Ride("international_train","RAIL",RAIL,1,false);
    private final Ride returnTrain=new Ride("return_train","RAIL",RAIL,1,false);
    private final Ride metro=new Ride("metro_transfer","METRO",Set.of(Mode.METRO),2,false);
    private final Ride flight=new Ride("passenger_flight","FLIGHT",Set.of(Mode.FLIGHT),1,false);
    private final Ride charter=new Ride("private_charter","CHARTER",Set.of(Mode.FLIGHT),1,true);
    private final Ride ferry=new Ride("coastal_ferry","FERRY",Set.of(Mode.FERRY),1,false);
    private final Ride returnFerry=new Ride("return_ferry","FERRY",Set.of(Mode.FERRY),1,false);
    private int expectedJourneys;
    private int explicitRequests;
    private volatile Vec3 viewpoint;
    private volatile boolean inJourney;
    private volatile FerryPlatformApproach activeFerryPlatform;
    private boolean railWaitingCrouch;

    private static final class Ride {
        final String name,filter;
        final Set<Mode> modes;
        final int expectedLegs;
        final boolean charter;
        volatile InfrastructurePlan.Facility origin,destination;
        volatile UUID ticket;
        volatile CityTerminalNetwork.Snapshot ticketReply;
        volatile long charterAircraft;
        CompletableFuture<PrivateAirService.Offer> charterOfferPending;
        List<Route> routes=List.of();
        List<Leg> legs=List.of();
        Set<UUID> ticketsBefore=Set.of();
        Trip saved;
        long before,after,paid,startTick,endTick;
        int requestsBefore;
        Ride(String name,String filter,Set<Mode> modes,int expectedLegs,boolean charter){
            this.name=name;this.filter=filter;this.modes=Set.copyOf(modes);this.expectedLegs=expectedLegs;this.charter=charter;
        }
    }
    private static final class Leg {
        final Route route;
        final RailInfrastructurePlan.Stop origin,destination;
        final long originPlatform,destinationPlatform,nativeRoute;
        final Set<Integer> countries=new LinkedHashSet<>();
        final List<Map<String,Object>> samples=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> movementObservations=new ArrayDeque<>();
        long movementObservedAt,movementObservationCount;
        volatile long vehicle;
        volatile String nativeModel="";
        volatile Map<String,Object> door=Map.of();
        volatile Vec3 clientExitPosition;
        volatile long clientExitTick;
        Map<String,Object> alighting=Map.of();
        Map<String,Object> clockPause=Map.of();
        boolean arrived;
        Vec3 previous;
        long startTick,lastTick,endTick;
        double travelled,maxStep,maxAltitude;
        long diagnosticAt;
        int diagnosticSamples;
        final ArrayDeque<Map<String,Object>> boardingDecisions=new ArrayDeque<>();
        NativeTimetableObservation nativeObserver;
        NativeAirTimetableObservation airWaitObserver;
        CompletableFuture<NativeTimetableObservation.Reading> nativePending;
        NativeTimetableObservation.Reading nativeReading;
        final List<Map<String,Object>> nativeProgress=new ArrayList<>();
        Map<String,Object> nativeWait=Map.of();
        long nativeRequestedAt,nativeFirstObservedAt;
        long nativeAirWaitStartedAt,nativeAirEntryDelayMillis;
        String boardingStep,nativeObservationStep;
        NativeTimetableObservation railObserver;
        CompletableFuture<RailBoardingObservation> railPending;
        Map<String,Object> railEntry=Map.of();
        final ArrayDeque<Map<String,Object>> railHistory=new ArrayDeque<>();
        long railRequestedAt;
        int railSamples;
        CompletableFuture<Map<String,Object>> flightPending;
        Map<String,Object> flightRequestedClient=Map.of();
        final ArrayDeque<Map<String,Object>> flightHistory=new ArrayDeque<>();
        long flightRequestedAt;
        int flightSamples;
        String railForcedReason,railPendingReason;
        Map<String,Object> railForcedClient=Map.of();
        final Map<String,Map<String,Object>> railWaitingEvidence=new LinkedHashMap<>();
        boolean railWaitPostureRecorded,railWaitDriftRecorded,railWaitHeightLost;
        CompletableFuture<NativeAirArrivalPreview.Reading> approachPending;
        NativeAirArrivalPreview.Reading approachReading;
        long approachRequestedAt, approachPlannedAt;
        Vec3 approachDoor;
        List<Vec3> approachPath=List.of();
        int approachPoint;
        long deferredRiderSamples;
        double maximumRiderPoseError;
        double maximumRawHeadDistance;
        int nativePoseComparisons;
        Door selectedBoardingDoor;
        NativeBoardingInput.Pulse boardingPulse;
        String boardingPulsePhase="";
        int boardingPulseAttempts;
        final ArrayDeque<Map<String,Object>> boardingHandshake=new ArrayDeque<>();
        double maximumComparedPitch;
        Leg(Route route,RailInfrastructurePlan.Stop origin,RailInfrastructurePlan.Stop destination,long from,long to){
            this.route=route;this.origin=origin;this.destination=destination;originPlatform=from;destinationPlatform=to;
            nativeRoute=MtrNativeAdapter.stableId("route/"+route.roadEdges().stream().filter(id->id.startsWith("mtr/")).findFirst().orElseThrow());
        }
    }
    private record Candidate(InfrastructurePlan.Facility from,InfrastructurePlan.Facility to,long distance){}
    private record Door(long vehicle,String model,int car,AABB box,Vec3 target,double distance){}
    private record RailBoardingObservation(NativeTimetableObservation.Reading reading,
            Map<String,Object> serverPlayer,String reason,Map<String,Object> triggerClient){}
    private record EndpointRequest(ServerLevel level,ChunkPos position,UUID owner,
            CompletableFuture<ChunkResult<ChunkAccess>> future,long tick,long started){}

    public RenderedModernTransitJourneys(RenderedModernRoadJourneys.Harness harness,RenderedModernRoadJourneys terminal,
            boolean observeAirGeometry){
        h=harness;ui=terminal;mc=h.mc();
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event)->{
            if(event.getLevel() instanceof ServerLevel level&&pendingEndpoint!=null
                    &&pendingEndpoint.level()==level)releaseEndpoint();
            if(event.getLevel() instanceof ServerLevel level){
                var ferry=ferryEndpoints;
                if(ferry!=null&&ferry.level==level){
                    ferryExplorationAbandoned=true;ferry.work.requestAbandon();
                    try{ferry.work.close();}finally{ferryEndpoints=null;}
                }
            }
        });
        if(observeAirGeometry)h.action("lighting-free A320 geometry matches the original native renderer",this::verifyAirPoseMath);
    }
    private void verifyAirPoseMath(){
        require(mc.level==null,"Air geometry comparison must precede the fresh world");
        var car=MtrNativeAdapter.car(org.mtr.core.data.TransportMode.AIRPLANE);
        int cases=0;double maximumError=0;
        for(double yaw:new double[]{-Math.PI/2,0,Math.PI/2})for(double pitch:new double[]{-.5,0,.5})
            for(double roll:new double[]{-.2,0,.2})for(boolean reversed:new boolean[]{false,true}){
                var axis=new org.mtr.core.tool.Vector(0,0,1).rotateX(pitch).rotateY(yaw);
                var bogies=new ObjectArrayList<org.mtr.core.data.Vehicle.BogiePosition>();
                for(double at:new double[]{car.getBogie1Position(),car.getBogie2Position()}){
                    var a=axis.multiply(at+.1,at+.1,at+.1).add(new org.mtr.core.tool.Vector(100,72,-300));
                    var b=axis.multiply(at-.1,at-.1,at-.1).add(new org.mtr.core.tool.Vector(100,72,-300));
                    bogies.add(new org.mtr.core.data.Vehicle.BogiePosition(new org.mtr.core.data.Vehicle.PositionAndTiltAngle(a,roll),
                            new org.mtr.core.data.Vehicle.PositionAndTiltAngle(b,roll)));
                }
                var originalBogies=new ObjectArrayList<PositionAndRotation>();int sign=reversed?-1:1;
                for(var bogie:bogies){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                    originalBogies.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
                var original=new PositionAndRotation(originalBogies,car,true);
                var pure=NativeAirCarPose.read(car,bogies,reversed);
                for(var local:List.of(new Vec3(0,0,0),new Vec3(2,3,-14),new Vec3(-2,5,14))){
                    var expected=original.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                    double error=expected.distanceTo(pure.transform(local));maximumError=Math.max(maximumError,error);
                    require(error<1e-5,"Lighting-free A320 pose differs from original native geometry");
                }
                cases++;
            }
        require(cases==54,"All finite native A320 geometry comparison cases must run");
        h.receipt("air_pose_math",Map.of("cases",cases,"points_per_case",3,"maximum_error",maximumError,"tolerance",1e-5,
                "scope","Geometry equivalence only; no native journey or movement acceptance"));
    }

    public void appendJourneys(){
        append(train,null);append(returnTrain,train);append(metro,null);append(flight,null);append(charter,flight);
    }
    public void appendFerryJourneys(){append(ferry,null);append(returnFerry,ferry);}
    public void appendReloadVerification(){
        h.serverAction("verify native passenger tickets after the real world reopen",p->{
            require(expectedJourneys>0&&completed.size()==expectedJourneys,"Not every required native passenger journey completed");
            var state=TransportService.state(p.server);
            for(Ride ride:completed){var saved=state.trip(ride.ticket);
                require(saved!=null&&saved.status()==Status.ARRIVED&&saved.paid()==ride.paid&&saved.routes().equals(ride.saved.routes())
                        &&saved.origin().equals(ride.origin.id())&&saved.destination().equals(ride.destination.id()),"Reload changed native passenger receipt "+ride.name);
            }
            h.receipt("native_passenger_reload",Map.of("tickets",completed.stream().map(r->r.ticket.toString()).toList(),
                    "arrived_count",completed.size(),"duplicate_ticket_count",0,"route_preload_requests",0));
        });
    }

    private void append(Ride ride,Ride reverse){
        expectedJourneys++;
        h.serverAction("select normally generated "+ride.name+" stops",p->select(p,ride,reverse));
        // Ferry endpoints are independent native requests: one owned FULL
        // future per endpoint can progress while the other is still pending.
        // The exact footprint union and original 240-second step remain.
        h.serverAwait("explore only "+ride.name+" endpoint footprints",
                p->ride.filter.equals("FERRY")?exploreFerryEndpoints(p):explore(p));
        h.serverAwait("verify completed "+ride.name+" endpoints",p->ride.legs.stream().allMatch(l->ready(p,l.origin.facility())&&ready(p,l.destination.facility())));
        ui.openTerminal(()->ride.origin,CityTerminalNetwork.Section.TRAVEL,ride.name+" tickets");
        ui.uiAction("filter actual "+ride.name+" departures",a->a.verb().equals("travel_mode")&&a.value().equals(ride.filter));
        if(ride.charter){
            h.nativeWaitFor("wait for a real empty charter aircraft with open doors",()->charterOffer(ride));
            h.action("refresh actual private aircraft offer",()->h.click("Refresh"));
        }
        h.serverAction("record "+ride.name+" native wallet and existing tickets",p->{
            ride.before=PlayerGuildFunds.balance(p);ride.ticketsBefore=TransportService.state(p.server).trips().stream().map(Trip::id).collect(java.util.stream.Collectors.toSet());
        });
        ui.uiAction("buy actual "+ride.name+" ticket",a->a.verb().equals(ride.charter?"charter_buy":"ticket")&&a.target().equals(ride.destination.id())
                &&(ride.charter||a.value().startsWith(ride.filter+":")),reply->ride.ticketReply=reply);
        h.serverAction("verify one paid "+ride.name+" ticket",p->{
            var state=TransportService.state(p.server);var actor=new Actor(ActorKind.PLAYER,p.getUUID());
            var created=state.trips().stream().filter(t->!ride.ticketsBefore.contains(t.id())).toList();
            // The city keeps serving other travelers while this real client
            // pages and buys. The transaction belongs to this exact player.
            var bought=created.stream().filter(t->t.actor().equals(actor)).toList();
            var others=created.stream().filter(t->!t.actor().equals(actor)).toList();
            Map<String,Object> transaction=new LinkedHashMap<>();transaction.put("player",p.getUUID().toString());
            transaction.put("origin",ride.origin.id());transaction.put("destination",ride.destination.id());transaction.put("mode",ride.filter);
            transaction.put("server_message",ride.ticketReply.message());transaction.put("client_gold",ride.ticketReply.gold());
            transaction.put("gold_before",ride.before);transaction.put("gold_after",PlayerGuildFunds.balance(p));
            transaction.put("new_player_tickets",bought.stream().map(t->t.id().toString()).toList());
            transaction.put("other_actor_ticket_count",others.size());
            transaction.put("other_actor_tickets",others.stream().limit(16).map(t->Map.of("ticket",t.id().toString(),"actor_kind",t.actor().kind().name(),"actor",t.actor().id().toString())).toList());
            h.ticketTransaction(ride.name,Map.copyOf(transaction));LOG.info("Native ticket transaction {} {}",ride.name,new com.google.gson.Gson().toJson(transaction));
            require(ride.ticketReply.message().startsWith(ride.charter?"Aircraft chartered for ":"Ticket reserved for "),"Native terminal rejected the passenger purchase: "+ride.ticketReply.message());
            require(bought.size()==1,"Native terminal created "+bought.size()+" current-player passenger tickets; server message: "+ride.ticketReply.message());Trip trip=bought.getFirst();
            require(trip.actor().equals(new Actor(ActorKind.PLAYER,p.getUUID()))&&trip.origin().equals(ride.origin.id())
                    &&trip.destination().equals(ride.destination.id())&&trip.routes().size()==ride.expectedLegs,"Native ticket does not match the purchased itinerary");
            require(trip.routes().stream().allMatch(id->state.route(id)!=null&&ride.modes.contains(state.route(id).mode())),"The ticket contains an unselected transport mode");
            if(!ride.charter)require(trip.routes().equals(ride.routes.stream().map(Route::id).toList()),"The displayed native itinerary changed before purchase");
            ride.ticket=trip.id();ride.paid=trip.paid();ride.after=PlayerGuildFunds.balance(p);ride.startTick=p.serverLevel().getGameTime();
            require(ride.paid>0&&ride.before-ride.after==ride.paid,"Native ticket did not debit the exact shared-wallet fare");
            if(ride.charter){ride.charterAircraft=PrivateAirService.charteredAircraft(state.route(trip.currentRoute()));require(ride.charterAircraft!=0,"Purchased ticket has no exact charter aircraft");}
        });
        h.capture(ride.name+"_ticket",true,()->mc.screen instanceof com.huntersandgates.client.settings.CityTerminalScreen);
        h.action("close "+ride.name+" ticket menu",()->h.click("Close"));
        if(ride.filter.equals("FERRY")){
            var platform=new FerryPlatformApproach(ride);
            // These are the same two bounded steps. Wait beside the paid
            // counter for ordinary client terrain delivery before the one
            // original relocation; coordinates alone cannot prove footing.
            h.waitFor("approach the generated "+ride.name+" origin platform",platform::approach);
            h.waitFor(ride.name+" actual platform synchronized",platform::synchronizedPlatform);
        }else{
            h.serverAction("approach the generated "+ride.name+" origin platform",p->{
                require(!inJourney,"Fixture cannot relocate a passenger during a journey");var stop=ride.legs.getFirst().origin;
                viewpoint=Vec3.atBottomCenterOf(stop.boarding());p.setGameMode(GameType.SURVIVAL);
                require(p.serverLevel().noCollision(new AABB(viewpoint.add(-.3,0,-.3),viewpoint.add(.3,1.8,.3))),"Actual origin platform is obstructed");
                p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,0,0);inJourney=true;
            });
            h.waitFor(ride.name+" actual platform synchronized",()->mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.player.position().distanceToSqr(viewpoint)<4);
        }
        for(int index=0;index<ride.expectedLegs;index++)appendLeg(ride,index);
        h.serverAction("verify completed "+ride.name+" itinerary",p->{
            var trip=TransportService.trip(p.server,ride.ticket);require(trip!=null&&trip.status()==Status.ARRIVED,"Native passenger did not arrive");
            require(PlayerGuildFunds.balance(p)==ride.after,"A native trip charged the passenger more than once");
            require(ride.legs.stream().allMatch(l->l.arrived&&l.vehicle!=0&&l.travelled>=Math.max(8,Math.sqrt(l.origin.boarding().distSqr(l.destination.boarding()))*.65)),"Native movement did not cover every physical leg");
            if(ride.origin.countryId()!=ride.destination.countryId())require(ride.legs.stream().anyMatch(l->l.countries.contains(ride.origin.countryId()))
                    &&ride.legs.stream().anyMatch(l->l.countries.contains(ride.destination.countryId())),"Passenger did not physically enter both countries");
            if(ride.filter.equals("FLIGHT")||ride.charter)require(ride.legs.getFirst().maxAltitude>320,"Native aircraft never reached its clear cruise altitude");
            ride.saved=trip;ride.endTick=p.serverLevel().getGameTime();inJourney=false;completed.add(ride);h.receipt(ride.name+"_journey",receipt(ride));
            if(boundedNativeWait(ride))h.nativeWaitEvidence(ride.name,Map.of());
        });
        h.action("restore normal camera after "+ride.name,()->{stopWalking();mc.options.hideGui=false;mc.options.setCameraType(CameraType.FIRST_PERSON);});
    }

    private void appendLeg(Ride ride,int index){
        String name=ride.name+" leg "+(index+1);
        h.serverAwait("wait for the paid "+name+" departure",p->{var trip=TransportService.trip(p.server,ride.ticket);return trip!=null&&trip.leg()==index&&TransportService.clock(p.server)>=trip.departureCycle();});
        String boardingStep="walk through the actual native open doors for "+name;
        java.util.function.BooleanSupplier board=()->{var leg=ride.legs.get(index);leg.boardingStep=boardingStep;return walkIntoVehicle(ride,leg);};
        if(boundedNativeWait(ride))h.nativeWaitFor(boardingStep,board);
        else h.waitFor(boardingStep,board);
        h.serverAwait("verify authenticated native boarding for "+name,p->{
            var leg=ride.legs.get(index);var trip=TransportService.trip(p.server,ride.ticket);var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();
            if(trip==null||!trip.materialized()||!simulator.isRiding(p.getUUID(),leg.vehicle))return false;
            require(trip.vehicle().equals(PrivateAirService.recordId(p.serverLevel(),leg.vehicle)),"The actual native passenger identity differs from the paid ticket");
            leg.startTick=leg.lastTick=p.serverLevel().getGameTime();leg.previous=p.position();sample(p,leg);return true;
        });
        h.action("show actual native passenger view for "+name,()->{mc.options.hideGui=true;mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);});
        h.capture(ride.name+"_leg"+(index+1)+"_boarded",false,()->nativeScene(ride.legs.get(index)));
        h.serverAwait("observe continuous native movement for "+name,p->observe(p,ride,index,8));
        h.capture(ride.name+"_leg"+(index+1)+"_moving",false,()->nativeScene(ride.legs.get(index)));
        if(ride==returnFerry&&Boolean.getBoolean("huntersgates.nativeClockPauseProbe")){
            NativeClockPauseProbe[] probe={null};
            h.action("start the optional native ferry server pause",()->probe[0]=new NativeClockPauseProbe(mc,ride.ticket,ride.legs.get(index).vehicle));
            h.waitFor("native ferry prediction stays with the paused original vehicle",()->{
                if(!probe[0].complete())return false;
                ride.legs.get(index).clockPause=probe[0].receipt();return true;
            });
        }
        for(int i=1;i<=MAX_CHECKPOINTS;i++){
            final int distance=i*CHECKPOINT_METRES;
            h.serverAwait(name+" native movement checkpoint "+distance+"m",p->observe(p,ride,index,distance));
            if(airMode(ride))h.waitFor(name+" verify travelling native rider geometry after "+distance+"m checkpoint",()->ride.legs.get(index).arrived||nativeScene(ride.legs.get(index)));
        }
        h.serverAwait("native doors and destination alighting for "+name,p->{observe(p,ride,index,Double.POSITIVE_INFINITY);return ride.legs.get(index).arrived;});
        h.waitFor(name+" native client disembarked",()->{
            var leg=ride.legs.get(index);
            if(mc.player==null||mc.level==null||VehicleRidingMovement.isRiding(leg.vehicle))return false;
            leg.clientExitPosition=mc.player.position();leg.clientExitTick=mc.level.getGameTime();return true;
        });
        h.serverAction("verify actual transfer platform for "+name,p->{
            var leg=ride.legs.get(index);var target=Vec3.atBottomCenterOf(leg.destination.boarding());
            Map<String,Object> facts=new LinkedHashMap<>();facts.put("journey",ride.name);facts.put("leg",index+1);
            facts.put("native_vehicle",Long.toString(leg.vehicle));facts.put("destination_platform",Long.toString(leg.destinationPlatform));
            facts.put("expected_platform_position",point(target));facts.put("server_position",point(p.position()));
            facts.put("server_tick",p.serverLevel().getGameTime());facts.put("distance_squared",p.distanceToSqr(target));
            facts.put("client_position_after_exit",point(leg.clientExitPosition));facts.put("client_tick_after_exit",leg.clientExitTick);
            facts.put("server_on_ground",p.onGround());facts.put("server_vertical_velocity",p.getDeltaMovement().y);
            facts.put("below_player",p.serverLevel().hasChunkAt(p.blockPosition())?p.serverLevel().getBlockState(p.blockPosition().below()).toString():"unloaded");
            facts.put("below_destination",p.serverLevel().hasChunkAt(leg.destination.boarding())?p.serverLevel().getBlockState(leg.destination.boarding().below()).toString():"unloaded");
            leg.alighting=Map.copyOf(facts);LOG.info("Native passenger alighting diagnostic {}",new com.google.gson.Gson().toJson(facts));
            if(p.distanceToSqr(target)>=9)h.receipt(ride.name+"_alighting_failure",leg.alighting);
            require(p.distanceToSqr(target)<9,"Native alighting did not use the generated destination platform");
        });
        h.capture(ride.name+"_leg"+(index+1)+"_arrival",false,()->mc.player!=null&&mc.level!=null&&mc.screen==null&&!VehicleRidingMovement.isRiding(ride.legs.get(index).vehicle));
    }

    private void select(ServerPlayer p,Ride ride,Ride reverse){
        require(!inJourney,"A prior native journey remains active");
        require(pendingEndpoint==null&&exploration.isEmpty()&&ferryEndpoints==null,"A prior endpoint request remains active");
        var facilities=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();
        List<Candidate> pairs=new ArrayList<>();
        if(reverse!=null)pairs.add(new Candidate(reverse.destination,reverse.origin,1));
        else{
            FacilityKind kind=ride.filter.equals("FERRY")?FacilityKind.PORT:ride.filter.equals("METRO")?FacilityKind.METRO_STATION:ride.filter.equals("FLIGHT")?FacilityKind.AIRPORT:FacilityKind.RAIL_STATION;
            var stops=facilities.facilities().stream().filter(f->kind==FacilityKind.PORT?com.huntersandgates.transport.service.WaterwayPlan.ferryFacility(f):f.kind()==kind).toList();
            for(var from:stops)for(var to:stops)if(from.id().compareTo(to.id())<0&&(kind==FacilityKind.PORT|| (kind==FacilityKind.METRO_STATION?from.site().equals(to.site()):from.countryId()!=to.countryId())))
                pairs.add(new Candidate(from,to,(long)from.entrance().distSqr(to.entrance())));
        }
        pairs.sort(Comparator.comparingLong(Candidate::distance).thenComparing(c->c.from.id()));
        for(var pair:pairs.stream().limit(128).toList()){
            var quote=TransportService.quote(p.server,pair.from.id(),pair.to.id(),TransportState.MAX_MONEY,ride.modes);
            if(quote.available()&&quote.legs().size()==ride.expectedLegs&&quote.legs().stream().allMatch(r->r.distance()<=MAX_CHECKPOINTS*CHECKPOINT_METRES)){
                ride.origin=pair.from;ride.destination=pair.to;ride.routes=quote.legs();break;
            }
        }
        require(ride.origin!=null,"No bounded native itinerary satisfies "+ride.name);
        var plan=RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow();var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();var legs=new ArrayList<Leg>();
        var chunks=new LinkedHashSet<ChunkPos>();
        for(var route:ride.routes){var from=plan.stop(route.origin()).orElseThrow();var to=plan.stop(route.destination()).orElseThrow();
            Platform origin=platform(simulator,from),destination=platform(simulator,to);require(origin!=null&&destination!=null,"A quoted itinerary has no native platforms");
            legs.add(new Leg(route,from,to,origin.getId(),destination.getId()));
            for(var f:List.of(from.facility(),to.facility())){var box=f.footprint();
                for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)chunks.add(new ChunkPos(x,z));
            }
        }
        ride.legs=List.copyOf(legs);ride.requestsBefore=explicitRequests;
        if(ride.filter.equals("FERRY")){
            require(!ferryExplorationAbandoned,"Ferry endpoint exploration was already abandoned");
            require(legs.size()==1,"The admitted ferry itinerary must retain its one original native leg");
            var endpoints=List.of(endpointFootprint(legs.getFirst().origin.facility()),endpointFootprint(legs.getFirst().destination.facility()));
            var union=new LinkedHashSet<ChunkPos>();endpoints.forEach(union::addAll);
            require(union.equals(chunks),"Ferry endpoint queues differ from the original admitted footprint union");
            ferryEndpoints=new FerryEndpoints(ride,p.serverLevel(),endpoints);
        }else exploration.addAll(chunks);
    }

    private static List<ChunkPos> endpointFootprint(InfrastructurePlan.Facility facility){
        var chunks=new ArrayList<ChunkPos>();var box=facility.footprint();
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
            for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)chunks.add(new ChunkPos(x,z));
        return List.copyOf(chunks);
    }

    /** One native ticket belongs to this returned payload until the pure
     * scheduler completes or abandons it. Shared native futures are never cancelled. */
    private static final class FerryEndpointRequest implements AutoCloseable {
        final EndpointRequest nativeRequest;
        final int lane,sequence;
        boolean released;
        FerryEndpointRequest(EndpointRequest nativeRequest,int lane,int sequence){
            this.nativeRequest=nativeRequest;this.lane=lane;this.sequence=sequence;
        }
        @Override public void close(){
            var request=nativeRequest;
            require(request.level().getServer().isSameThread(),"Endpoint ticket release belongs to its original server thread");
            if(released)return;
            var source=(CityGenerationCoordinator.ChunkSourceAccess)request.level().getChunkSource();
            source.huntersgates$distanceManager().removeTicket(ENDPOINT_TICKET,request.position(),
                    ChunkLevel.byStatus(ChunkStatus.FULL),request.owner());
            released=true;
        }
    }

    private final class FerryEndpoints {
        private static final long OBSERVE_NANOS=5_000_000_000L;
        private static final int MAX_OBSERVATIONS=16,MAX_COMPLETIONS=32;
        final Ride ride;
        final ServerLevel level;
        final EndpointChunkExploration<ChunkPos,FerryEndpointRequest> work;
        final List<Integer> footprintSizes;
        final ArrayDeque<Map<String,Object>> observations=new ArrayDeque<>(),completions=new ArrayDeque<>();
        final long started=System.nanoTime();
        Map<String,Object> lastCompletion=Map.of();
        long observedAt;
        int samples,nativeFutures,lastStarted=-1,lastCompleted=-1;

        FerryEndpoints(Ride ride,ServerLevel level,List<List<ChunkPos>> endpoints){
            this.ride=ride;this.level=level;footprintSizes=endpoints.stream().map(List::size).toList();
            work=new EndpointChunkExploration<>(endpoints,MAX_REQUESTS,new EndpointChunkExploration.Adapter<>(){
                public FerryEndpointRequest request(int lane,ChunkPos position){return requestNative(lane,position);}
                public boolean ready(FerryEndpointRequest request){return request.nativeRequest.future().isDone();}
                public void validate(ChunkPos position,FerryEndpointRequest request){validateNative(position,request);}
            });
        }

        private FerryEndpointRequest requestNative(int lane,ChunkPos position){
            require(level.getServer().isSameThread()&&!inJourney,"Native endpoint requests belong to preparation on the original server");
            require(!ferryExplorationAbandoned&&ferryEndpoints==this,"Ferry endpoint exploration cannot admit work after abandonment");
            require(++explicitRequests<=MAX_REQUESTS,"Native endpoint exploration exceeded its declared bound");
            int sequence=explicitRequests;UUID owner=UUID.randomUUID();
            var source=(CityGenerationCoordinator.ChunkSourceAccess)level.getChunkSource();
            int ticketLevel=ChunkLevel.byStatus(ChunkStatus.FULL);
            try{
                source.huntersgates$distanceManager().addTicket(ENDPOINT_TICKET,position,ticketLevel,owner);
                var request=new EndpointRequest(level,position,owner,
                        source.huntersgates$requestChunk(position.x,position.z,ChunkStatus.FULL,true),
                        level.getGameTime(),System.nanoTime());
                nativeFutures++;
                return new FerryEndpointRequest(request,lane,sequence);
            }catch(RuntimeException|Error failure){
                try{source.huntersgates$distanceManager().removeTicket(ENDPOINT_TICKET,position,ticketLevel,owner);}
                catch(Throwable cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }

        private void validateNative(ChunkPos position,FerryEndpointRequest owned){
            var request=owned.nativeRequest;
            var facts=new LinkedHashMap<>(requestFacts(owned));lastCompletion=Map.copyOf(facts);
            require(request.level()==level&&request.position().equals(position)&&!owned.released,
                    "A ferry endpoint request lost its original native world, chunk or ticket owner");
            var result=request.future().join();var chunk=result==null?null:result.orElse(null);
            facts.put("returned_chunk",chunk==null?List.of():List.of(chunk.getPos().x,chunk.getPos().z));
            facts.put("returned_status",chunk==null?"absent":chunk.getPersistedStatus().toString());
            lastCompletion=Map.copyOf(facts);
            require(chunk!=null&&chunk.getPos().equals(position)&&chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL),
                    "The original native endpoint request did not complete the exact FULL chunk: "+position);
            if(completions.size()==MAX_COMPLETIONS)completions.removeFirst();completions.addLast(lastCompletion);
            LOG.info("HG_NATIVE_ENDPOINT_FULL chunk={} nativeTicks={} elapsedMillis={} explicitRequests={} lane={} requestSequence={}",
                    position,level.getGameTime()-request.tick(),(System.nanoTime()-request.started())/1_000_000,
                    explicitRequests,owned.lane,owned.sequence);
        }

        private Map<String,Object> requestFacts(FerryEndpointRequest owned){
            var request=owned.nativeRequest;var facts=new LinkedHashMap<String,Object>();
            facts.put("lane",owned.lane);facts.put("chunk",List.of(request.position().x,request.position().z));
            facts.put("request_sequence",owned.sequence);facts.put("owner",request.owner().toString());
            facts.put("started_tick",request.tick());facts.put("native_elapsed_ticks",level.getGameTime()-request.tick());
            facts.put("elapsed_millis",(System.nanoTime()-request.started())/1_000_000);
            facts.put("future_done",request.future().isDone());facts.put("future_exceptional",request.future().isCompletedExceptionally());
            facts.put("future_cancelled",request.future().isCancelled());facts.put("ticket_released",owned.released);
            return Map.copyOf(facts);
        }

        /** The harness publishes its normal report every fifteen seconds while
         * serverAwait is pending. These bounded in-memory samples therefore reach
         * the watchdog without per-frame disk work or post-timeout world queries. */
        void observe(String phase,boolean force){
            long now=System.nanoTime();
            if(!force&&lastStarted==work.started()&&lastCompleted==work.completed()&&now-observedAt<OBSERVE_NANOS)return;
            observedAt=now;lastStarted=work.started();lastCompleted=work.completed();
            try{
                var row=new LinkedHashMap<String,Object>();row.put("observation",++samples);
                row.put("observed_at",java.time.Instant.now().toString());row.put("server_tick",level.getGameTime());row.put("phase",phase);
                row.put("elapsed_millis",(now-started)/1_000_000);row.put("request_attempts",work.started());row.put("returned_native_futures",nativeFutures);
                row.put("completed",work.completed());
                row.put("queued_per_endpoint",work.queuedCounts());
                row.put("pending",work.pending().stream().map(value->requestFacts(value.request())).toList());
                if(observations.size()==MAX_OBSERVATIONS)observations.removeFirst();observations.addLast(Map.copyOf(row));
                var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("status","diagnostic_only");
                facts.put("scope","Last actual server observations of the original ferry endpoint FULL futures; no watchdog extension or journey acceptance");
                facts.put("journey",ride.name);facts.put("dimension",level.dimension().location().toString());
                facts.put("endpoint_footprint_sizes",footprintSizes);facts.put("exact_unique_requests",work.total());
                facts.put("inflight_limit",2);facts.put("peak_inflight",work.peakInFlight());facts.put("global_request_limit",MAX_REQUESTS);
                facts.put("global_explicit_requests",explicitRequests);facts.put("abandoned",ferryExplorationAbandoned);
                facts.put("latest",Map.copyOf(row));facts.put("observations",List.copyOf(observations));
                facts.put("observation_count",samples);facts.put("omitted_observations",Math.max(0,samples-observations.size()));
                facts.put("native_full_completions",List.copyOf(completions));facts.put("last_completion_attempt",lastCompletion);
                facts.put("omitted_completions",Math.max(0,work.completed()-completions.size()));
                facts.put("city_generation",CityGenerationCoordinator.diagnostics(level));
                facts.put("modern_features",com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.diagnostics(level));
                h.nativeJourneyEvidence(ride.name+"_endpoint_exploration",Map.copyOf(facts));
            }catch(RuntimeException failure){LOG.warn("Native endpoint diagnostic unavailable: {}",failure.getClass().getName());}
        }
    }

    private boolean exploreFerryEndpoints(ServerPlayer player){
        var ferry=ferryEndpoints;
        require(ferry!=null,"Ferry endpoint exploration is absent");
        try{
            require(!inJourney&&!ferryExplorationAbandoned,"Ferry endpoint exploration is active in travel or abandoned");
            require(ferry.level==player.serverLevel(),"Endpoint exploration cannot change its native world");
            boolean complete=ferry.work.poll();
            ferry.observe(complete?"complete":"pending",complete);
            if(complete){
                require(ferry.work.completed()==ferry.work.total()&&ferry.work.pending().isEmpty(),
                        "All exact ferry endpoint futures must complete before travel preparation proceeds");
                ferry.work.close();ferryEndpoints=null;
            }
            return complete;
        }catch(RuntimeException|Error failure){
            ferry.observe("failed",true);
            try{ferry.work.close();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}
            finally{ferryEndpoints=null;}
            throw failure;
        }
    }

    private boolean explore(ServerPlayer p){
        require(!inJourney,"Native route chunks cannot be explicitly preloaded during travel");
        var level=p.serverLevel();
        if(pendingEndpoint==null){
            ChunkPos next=exploration.peek();if(next==null)return true;
            require(++explicitRequests<=MAX_REQUESTS,"Native endpoint exploration exceeded its declared bound");
            var source=(CityGenerationCoordinator.ChunkSourceAccess)level.getChunkSource();
            UUID owner=UUID.randomUUID();int ticketLevel=ChunkLevel.byStatus(ChunkStatus.FULL);
            source.huntersgates$distanceManager().addTicket(ENDPOINT_TICKET,next,ticketLevel,owner);
            try{
                // Both public getChunk and getChunkFuture managed-block the server
                // thread. Use the existing native invoker so ordinary world ticks
                // continue while the original city/FEATURES dependency graph runs.
                // Its temporary UNKNOWN ticket expires after one tick; this one
                // fixture-owned ticket retains only the admitted endpoint FULL.
                pendingEndpoint=new EndpointRequest(level,next,owner,
                        source.huntersgates$requestChunk(next.x,next.z,ChunkStatus.FULL,true),
                        level.getGameTime(),System.nanoTime());
            }catch(RuntimeException|Error failure){
                source.huntersgates$distanceManager().removeTicket(ENDPOINT_TICKET,next,ticketLevel,owner);
                throw failure;
            }
            return false;
        }
        var request=pendingEndpoint;
        require(request.level()==level,"Endpoint exploration cannot change its native world");
        if(!request.future().isDone())return false;
        try{
            var result=request.future().join();var chunk=result==null?null:result.orElse(null);
            require(chunk!=null&&chunk.getPos().equals(request.position())
                            &&chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL),
                    "The original native endpoint request did not complete the exact FULL chunk: "+request.position());
            require(request.position().equals(exploration.remove()),"Native endpoint exploration order changed");
            LOG.info("HG_NATIVE_ENDPOINT_FULL chunk={} nativeTicks={} elapsedMillis={} explicitRequests={}",
                    request.position(),level.getGameTime()-request.tick(),
                    (System.nanoTime()-request.started())/1_000_000,explicitRequests);
            return exploration.isEmpty();
        }finally{releaseEndpoint();}
    }

    private void releaseEndpoint(){
        var request=pendingEndpoint;if(request==null)return;pendingEndpoint=null;
        var source=(CityGenerationCoordinator.ChunkSourceAccess)request.level().getChunkSource();
        source.huntersgates$distanceManager().removeTicket(ENDPOINT_TICKET,request.position(),
                ChunkLevel.byStatus(ChunkStatus.FULL),request.owner());
    }

    /** Failure cleanup is queued on the actual server; no shared native future is cancelled. */
    void abandonEndpointExploration(){
        stopWalking();
        ferryExplorationAbandoned=true;
        var ferry=ferryEndpoints;if(ferry!=null)ferry.work.requestAbandon();
        var platform=activeFerryPlatform;if(platform!=null)platform.abandoned=true;
        var server=mc.getSingleplayerServer();
        if(server!=null)server.execute(()->{
            try{if(ferry!=null){ferry.observe("abandoned",true);ferry.work.close();}}
            finally{if(ferryEndpoints==ferry)ferryEndpoints=null;releaseEndpoint();exploration.clear();}
        });
    }

    private record PlatformReadiness(boolean ready,Map<String,Object> facts){}
    private record PlatformPoll(PlatformReadiness observed,boolean relocated){}

    /** The authored dock can extend beyond its facility footprint. Inspect
     * its already cached native chunks on each owning thread; never request
     * terrain, paste support, or relocate again after the journey starts. */
    private final class FerryPlatformApproach {
        final Ride ride;
        final ArrayDeque<Map<String,Object>> history=new ArrayDeque<>();
        CompletableFuture<PlatformPoll> pending;
        PlatformReadiness serverObserved;
        UUID customer;
        BlockPos standing;
        String dimension;
        boolean relocated;
        volatile boolean abandoned;
        long diagnosticAt;
        int observations;

        FerryPlatformApproach(Ride ride){this.ride=ride;}
        boolean approach(){return poll(false);}
        boolean synchronizedPlatform(){return poll(true);}

        private boolean poll(boolean settling){
            require(!abandoned,"The original ferry platform approach was abandoned");
            require(!settling||relocated,"Ferry platform synchronization preceded its original relocation");
            if(mc.player==null||mc.level==null||mc.screen!=null)return false;
            if(customer==null){
                customer=mc.player.getUUID();dimension=mc.level.dimension().location().toString();
                standing=ride.legs.getFirst().origin.boarding();
                require(standing.equals(WaterwayPlan.dock(ride.origin).boarding()),"Ferry approach differs from its authored native dock");
                require(activeFerryPlatform==null,"A previous ferry platform approach remains active");
                activeFerryPlatform=this;
            }
            require(customer.equals(mc.player.getUUID())&&dimension.equals(mc.level.dimension().location().toString()),
                    "Ferry platform approach lost its original customer or dimension");
            var client=ferryPlatformReadiness(mc.player,standing,settling);
            if(pending!=null&&pending.isDone()){
                var result=pending.join();pending=null;serverObserved=result.observed();
                if(result.relocated()){
                    require(!settling&&!relocated,"Ferry platform relocation was repeated");relocated=true;
                    diagnose("original_teleport_sent",client,true);return true;
                }
                if(settling&&serverObserved.ready()&&client.ready()){
                    diagnose("both_native_platforms_settled",client,true);activeFerryPlatform=null;return true;
                }
            }
            diagnose(settling?"native_platform_settling":"original_dock_delivery",client,false);
            if(pending==null){
                var server=mc.getSingleplayerServer();require(server!=null,"Original ferry server is absent");
                boolean mayRelocate=!settling&&!relocated&&client.ready();
                pending=server.submit(()->{
                    var player=server.getPlayerList().getPlayer(customer);
                    require(player!=null&&dimension.equals(player.serverLevel().dimension().location().toString()),
                            "Original ferry customer is absent from its native world");
                    var observed=ferryPlatformReadiness(player,standing,settling);
                    if(!abandoned&&mayRelocate&&observed.ready()){
                        require(!inJourney,"Fixture cannot relocate a passenger during a journey");
                        viewpoint=Vec3.atBottomCenterOf(standing);player.setGameMode(GameType.SURVIVAL);
                        require(player.serverLevel().noCollision(new AABB(viewpoint.add(-.3,0,-.3),viewpoint.add(.3,1.8,.3))),
                                "Actual origin platform is obstructed");
                        player.teleportTo(player.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,0,0);inJourney=true;
                        return new PlatformPoll(observed,true);
                    }
                    return new PlatformPoll(observed,false);
                });
            }
            return false;
        }

        private void diagnose(String phase,PlatformReadiness client,boolean force){
            long now=System.nanoTime();if(!force&&diagnosticAt!=0&&now-diagnosticAt<BOARDING_DECISION_NANOS)return;
            diagnosticAt=now;var sample=new LinkedHashMap<String,Object>();sample.put("sample",++observations);sample.put("phase",phase);
            sample.put("client",client.facts());sample.put("server",serverObserved==null?Map.of("observation_pending",true):serverObserved.facts());
            sample.put("original_teleports",relocated?1:0);sample.put("client_view_distance_chunks",mc.options.renderDistance().get());
            var safe=Map.copyOf(sample);if(history.size()==MAX_BOARDING_DECISIONS)history.removeFirst();history.addLast(safe);
            h.nativeJourneyEvidence(ride.name+"_origin_platform",Map.of("policy","cached_native_ferry_platform_v1",
                    "facility",ride.origin.id(),"ticket",ride.ticket.toString(),"native_platform",Long.toString(ride.legs.getFirst().originPlatform),
                    "authored_boarding",List.of(standing.getX(),standing.getY(),standing.getZ()),"history_limit",MAX_BOARDING_DECISIONS,
                    "observations_total",observations,"history",List.copyOf(history),"explicit_chunk_requests",0,
                    "scope","Original two bounded approach steps; actual loaded dock, collision, gravity and native teleport acknowledgement"));
            if(force||observations<=MAX_BOARDING_DECISIONS)LOG.info("HG_FERRY_PLATFORM_READINESS journey={} {}",ride.name,new com.google.gson.Gson().toJson(safe));
        }
    }

    private static PlatformReadiness ferryPlatformReadiness(Player player,BlockPos standing,boolean settling){
        var level=player.level();Vec3 target=Vec3.atBottomCenterOf(standing);
        var body=new AABB(target.add(-.3,0,-.3),target.add(.3,1.8,.3));
        // Native collision iteration also visits adjacent block cells. Check
        // those exact cached chunks first so noCollision cannot generate them.
        int minX=Math.floorDiv((int)Math.floor(body.minX)-1,16),maxX=Math.floorDiv((int)Math.floor(body.maxX)+1,16);
        int minZ=Math.floorDiv((int)Math.floor(body.minZ)-1,16),maxZ=Math.floorDiv((int)Math.floor(body.maxZ)+1,16);
        boolean cached=true;var chunks=new ArrayList<Map<String,Object>>();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            boolean present=cachedFerryChunk(level,x,z);cached&=present;
            chunks.add(Map.of("position",List.of(x,z),"cached_full",present));
        }
        var chunk=cachedFerryChunk(level,standing.getX()>>4,standing.getZ()>>4);
        var floor=chunk?level.getBlockState(standing.below()):null;
        boolean platform=floor!=null&&floor.getBlock() instanceof org.mtr.block.PlatformHelper;
        boolean supported=cached&&platform&&BoardingApproachPath.supported(level,
                pos->cachedFerryChunk(level,pos.getX()>>4,pos.getZ()>>4),target,.6,1.8);
        boolean clear=supported&&level.noCollision(player,body);
        boolean near=player.position().distanceToSqr(target)<.25*.25;
        boolean pendingAck=player instanceof ServerPlayer server&&awaitingFerryTeleport(server);
        boolean settled=near&&player.onGround()&&!pendingAck&&supported;
        boolean ready=clear&&(!settling||settled);
        var facts=new LinkedHashMap<String,Object>();facts.put("ready",ready);facts.put("settling_required",settling);
        facts.put("tick",level.getGameTime());facts.put("player",player.getUUID().toString());facts.put("position",point(player.position()));
        facts.put("velocity",point(player.getDeltaMovement()));facts.put("on_ground",player.onGround());facts.put("near_authored_boarding",near);
        facts.put("cached_chunks",chunks);facts.put("floor",floor==null?"unloaded":floor.toString());facts.put("native_platform",platform);
        facts.put("supported_dry_body",supported);facts.put("no_collision",clear);
        if(player instanceof ServerPlayer)facts.put("awaiting_native_teleport_ack",pendingAck);
        return new PlatformReadiness(ready,Map.copyOf(facts));
    }

    private static boolean cachedFerryChunk(Level level,int x,int z){
        // Server getChunk(..., false) may still managed-block a pending future.
        // getChunkNow is the nonblocking native cache observation instead.
        return level instanceof ServerLevel server?server.getChunkSource().getChunkNow(x,z)!=null
                :level.getChunkSource().getChunk(x,z,ChunkStatus.FULL,false)!=null;
    }

    private static boolean awaitingFerryTeleport(ServerPlayer player){
        try{var field=net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");field.setAccessible(true);return field.get(player.connection)!=null;}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot inspect the pinned native teleport acknowledgement",error);}
    }

    /** Inspect immutable native resources to aim ordinary walking. This never
     * calls startRiding or constructs replacement boarding geometry. */
    private boolean walkIntoVehicle(Ride ride,Leg leg){
        boolean rail=ride.filter.equals("RAIL")||ride.filter.equals("METRO");
        boolean ferry=ride.filter.equals("FERRY");
        if(rail){observeRailBoarding(ride,leg);if(leg.railWaitHeightLost)return false;}
        if(ride.filter.equals("FLIGHT")||ride.charter)observeFlightBoarding(ride,leg);
        require(mc.player==null||mc.player.isAlive(),"The disposable native passenger died during boarding");
        boolean bounded=boundedNativeWait(ride);
        if(bounded&&!nativeWait(ride,leg)){if(airMode(ride))stopWalking();return false;}
        if(leg.vehicle!=0&&VehicleRidingMovement.isRiding(leg.vehicle)){
            if((airMode(ride)||ferry)&&bounded&&(leg.nativeReading==null||!leg.nativeReading.ridingVehicle().equals(Long.toString(leg.vehicle))))
                continueNativeBoardingInput(ride,leg);
            else stopWalking();
            return !bounded||leg.nativeReading!=null&&leg.nativeReading.ridingVehicle().equals(Long.toString(leg.vehicle));
        }
        if(leg.boardingPulse!=null){stopWalking();leg.boardingPulse=null;leg.boardingPulsePhase="";}
        if(mc.player==null||mc.level==null||mc.screen!=null){stopWalking();return false;}
        long now=System.nanoTime();
        // Keep a bounded recent window throughout the existing finite wait.
        // A one-time first-four-minutes sample misses later native door stops.
        boolean diagnostic=leg.diagnosticAt==0||now-leg.diagnosticAt>=BOARDING_DECISION_NANOS;
        List<Map<String,Object>> fleetFacts=new ArrayList<>(),doorFacts=new ArrayList<>();
        int[] counts=new int[6];
        List<Door> doors=new ArrayList<>();
        for(VehicleExtension vehicle:MinecraftClientData.getInstance().vehicles){
            var extra=vehicle.vehicleExtraData;
            counts[0]++;
            boolean origin=extra.getThisPlatformId()==leg.originPlatform;
            boolean destination=extra.getNextPlatformId()==leg.destinationPlatform;
            boolean route=extra.getThisRouteId()==leg.nativeRoute||extra.getNextRouteId()==leg.nativeRoute;
            boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&vehicle.persistentVehicleData.checkCanOpenDoors();
            if(origin)counts[1]++;
            if(origin&&destination&&route)counts[2]++;
            if(diagnostic&&fleetFacts.size()<6&&(origin||route)){
                var head=vehicle.getHeadPositionAndTiltAngle().position();
                fleetFacts.add(Map.of("vehicle",Long.toString(vehicle.getId()),"origin",Long.toString(extra.getThisPlatformId()),
                        "destination",Long.toString(extra.getNextPlatformId()),"route",Long.toString(extra.getThisRouteId()),
                        "next_route",Long.toString(extra.getNextRouteId()),"door_multiplier",extra.getDoorMultiplier(),
                        "native_doors_open",vehicle.persistentVehicleData.checkCanOpenDoors(),"moving",vehicle.isMoving(),
                        "head",List.of(head.x(),head.y(),head.z())));
            }
            if(!origin||!destination||!route||!open||ride.charter&&vehicle.getId()!=ride.charterAircraft)continue;
            counts[3]++;
            var cars=vehicle.getVehicleCarsAndPositions();
            for(int index=0;index<cars.size();index++){
                var pair=cars.get(index);var poses=new ObjectArrayList<PositionAndRotation>();int sign=vehicle.getReversed()?-1:1;
                for(var bogie:pair.right()){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                    poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
                var pose=new PositionAndRotation(poses,pair.left(),vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending);
                final int car=index;
                CustomResourceLoader.getVehicleById(vehicle.getTransportMode(),pair.left().getVehicleId(),resource->{
                    var model=resource.left();if(!model.getId().equals(pair.left().getVehicleId()))return;
                    var cache=model.getCachedVehicleResource(car,cars.size());if(cache==null)return;
                    for(AABB box:cache.doorways){
                        counts[4]++;
                        boolean platform=RenderVehicleHelper.canOpenDoors(box,pose,ignored->{});
                        Vec3 local=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2);
                        Vec3 target=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                        double distance=mc.player.position().distanceToSqr(target);
                        if(diagnostic&&doorFacts.size()<6)doorFacts.add(Map.of("vehicle",Long.toString(vehicle.getId()),"model",model.getId(),
                                "native_bounds",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ),"target",point(target),
                                "platform_valid",platform,"distance_squared",distance,"vertical_difference",target.y-mc.player.getY(),
                                "below_target",mc.level.getBlockState(BlockPos.containing(target).below()).toString()));
                        if(!platform)continue;
                        counts[5]++;
                        if(distance<=64*64&&Math.abs(target.y-mc.player.getY())<=2)doors.add(new Door(vehicle.getId(),model.getId(),car,box,target,distance));
                    }
                });
            }
        }
        Door selected=doors.stream().min(Comparator.comparingDouble(Door::distance).thenComparingLong(Door::vehicle)).orElse(null);
        Vec3 waiting=Vec3.atBottomCenterOf(leg.origin.boarding());
        NativePlatformWait.Decision waitingInput=selected==null&&!mc.player.isPassenger()&&(ride.filter.equals("RAIL")||ride.filter.equals("METRO"))
                ?NativePlatformWait.decide(new NativePlatformWait.Point(mc.player.getX(),mc.player.getY(),mc.player.getZ()),
                        new NativePlatformWait.Point(waiting.x,waiting.y,waiting.z),mc.player.onGround(),(x,y,z)->{
                            var floor=new BlockPos(x,y,z);
                            return mc.level.hasChunkAt(floor)&&mc.level.getBlockState(floor).is(org.mtr.registry.Blocks.PLATFORM.get());
                        }):null;
        if(diagnostic){
            leg.diagnosticAt=now;leg.diagnosticSamples++;
            Map<String,Object> facts=new LinkedHashMap<>();facts.put("journey",ride.name);facts.put("sample",leg.diagnosticSamples);
            facts.put("client_tick",mc.level.getGameTime());facts.put("player",point(mc.player.position()));
            facts.put("origin_platform",Long.toString(leg.originPlatform));facts.put("destination_platform",Long.toString(leg.destinationPlatform));
            facts.put("route",Long.toString(leg.nativeRoute));facts.put("counts",List.of(counts[0],counts[1],counts[2],counts[3],counts[4],counts[5]));
            facts.put("counts_order",List.of("visible_vehicles","at_origin","matching_itinerary","open_stopped_fleet","native_door_boxes","platform_valid_boxes"));
            facts.put("fleet",fleetFacts);facts.put("doors",doorFacts);facts.put("selected",selected==null?"none":Long.toString(selected.vehicle));
            if(waitingInput!=null)facts.put("platform_waiting",Map.of("target",point(waiting),"decision",waitingInput.name(),
                    "suggested_forward",waitingInput.forward(),"forward",false,"jump",false,
                    "scope","Read-only native platform-footing assessment; rail waiting uses the accepted crouch posture"));
            facts.put("on_ground",mc.player.onGround());facts.put("horizontal_collision",mc.player.horizontalCollision);
            facts.put("below_player",mc.level.getBlockState(mc.player.blockPosition().below()).toString());
            facts.put("player_motion",point(mc.player.getDeltaMovement()));
            facts.put("player_input",Map.of("forward",mc.player.input.forwardImpulse,"strafe",mc.player.input.leftImpulse,
                    "jump",mc.player.input.jumping,"crouch",mc.player.input.shiftKeyDown,
                    "fixture_forward_key",mc.options.keyUp.isDown(),"fixture_jump_key",mc.options.keyJump.isDown()));
            facts.put("nearby_bodies",mc.level.getEntities(mc.player,mc.player.getBoundingBox().inflate(.25)).stream()
                    .sorted(Comparator.comparingDouble(entity->entity.distanceToSqr(mc.player))).limit(8)
                    .map(entity->Map.of("id",entity.getId(),"type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),
                            "position",point(entity.position()),"motion",point(entity.getDeltaMovement()),
                            "pushable",entity.isPushable(),"touching",entity.getBoundingBox().intersects(mc.player.getBoundingBox()))).toList());
            if(rail)facts.put("actual_waiting_input",railClientPosture());
            if(bounded&&leg.nativeReading!=null){
                facts.put("last_server_tick",leg.nativeReading.serverTick());facts.put("last_native_millis",leg.nativeReading.nativeMillis());
                facts.put("last_native_fleet",leg.nativeReading.fleet());
            }
            Map<String,Object> safe=Map.copyOf(facts);
            if(leg.boardingDecisions.size()==MAX_BOARDING_DECISIONS)leg.boardingDecisions.removeFirst();
            leg.boardingDecisions.addLast(safe);
            h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_boarding_decisions",Map.of(
                    "schema",1,"kind","read_only_native_boarding_decisions_v1","interval_millis",BOARDING_DECISION_NANOS/1_000_000L,
                    "history_limit",MAX_BOARDING_DECISIONS,"observations_total",leg.diagnosticSamples,"history",List.copyOf(leg.boardingDecisions),
                    "scope","Existing client-native itinerary, doors and platform predicates; no native state mutations or chunk requests"));
            LOG.info("Native passenger boarding diagnostic {}",new com.google.gson.Gson().toJson(facts));
            if(bounded&&leg.nativeReading!=null)LOG.info("Native passenger timetable diagnostic {}",new com.google.gson.Gson().toJson(Map.of(
                    "journey",ride.name,"server_tick",leg.nativeReading.serverTick(),"native_millis",leg.nativeReading.nativeMillis(),
                    "deadline_native_millis",leg.nativeReading.bound().deadlineMillis(),"fleet",leg.nativeReading.fleet())));
        }
        if(ferry&&mc.player.getY()<waiting.y-.65){
            stopWalking();
            LOG.error("HG_FERRY_BOARDING_HEIGHT_LOST journey={} position={} expected={} selected={} below={}",
                    ride.name,mc.player.position(),waiting,selected==null?"none":Long.toString(selected.vehicle),mc.level.getBlockState(mc.player.blockPosition().below()));
            throw new IllegalStateException("Disposable ferry passenger lost the departure platform before authoritative boarding");
        }
        if(selected==null){
            if(ferry){
                // No stale approach across an open-water gap after doors close.
                leg.approachPath=List.of();leg.approachPoint=0;leg.approachDoor=null;leg.approachPlannedAt=0;
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
                // Preserve the requested posture across frames (including
                // toggle-crouch settings); do not release and re-toggle it.
                setRailWaitingCrouch(mc.player.onGround()
                        &&mc.level.getBlockState(mc.player.blockPosition().below()).getBlock() instanceof org.mtr.block.PlatformHelper);
                return false;
            }
            if(rail){
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
                Vec3 anchor=Vec3.atBottomCenterOf(leg.origin.boarding());
                boolean heightLost=mc.player.getY()<anchor.y-.65;
                if(heightLost||!leg.railWaitDriftRecorded&&mc.player.position().distanceToSqr(anchor)>.25*.25){
                    leg.railWaitDriftRecorded=true;leg.railWaitHeightLost=heightLost;
                    leg.railForcedReason=heightLost?"platform_height_lost":"first_wait_drift";
                    var trigger=new LinkedHashMap<>(railClientPosture());trigger.put("validated_platform",point(anchor));
                    leg.railForcedClient=Map.copyOf(trigger);
                }else if(leg.railForcedReason==null&&!leg.railWaitPostureRecorded&&mc.player.isShiftKeyDown()&&mc.player.isCrouching()){
                    leg.railWaitPostureRecorded=true;leg.railForcedReason="client_wait_crouch_observed";
                    leg.railForcedClient=railClientPosture();
                }
                return false;
            }
            if(!airMode(ride)||!guideAirApproach(ride,leg,null))stopWalking();
            return false;
        }
        if(rail||ferry){
            setRailWaitingCrouch(false);
            // Let the genuine input/posture update release crouch before the
            // ordinary forward key can intersect an actual native doorway.
            if(mc.player.isShiftKeyDown()||mc.player.isCrouching()){stopWalking();return false;}
        }
        leg.vehicle=selected.vehicle;leg.nativeModel=selected.model;
        leg.selectedBoardingDoor=selected;
        leg.door=Map.of("native_model",selected.model,"car",selected.car,"native_door_box",List.of(selected.box.minX,selected.box.minY,selected.box.minZ,selected.box.maxX,selected.box.maxY,selected.box.maxZ),"world_target",point(selected.target),"native_platform_validation",true);
        if(airMode(ride)||ferry){
            if(atAirDoorPad(selected.target)){
                leg.approachPath=List.of();leg.approachPoint=0;
            }else{
                if(!(ferry?guideSupportedDoor(ride,leg,selected.target):guideAirApproach(ride,leg,selected.target)))stopWalking();
                return false;
            }
        }
        // A native doorway may have no block below its center. Ordinary
        // forward input is permitted from a real adjacent pad only; do not
        // keep driving a ferry passenger across the gap once at its center.
        if(ferry&&mc.player.position().subtract(selected.target).horizontalDistanceSqr()<.15*.15){stopWalking();return false;}
        walkToward(selected.target,true);
        return false;
    }
    private void walkToward(Vec3 target,boolean allowJump){
        Vec3 delta=target.subtract(mc.player.position());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(allowJump&&delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
    }
    /** Native startRiding can publish a client mount before its ordinary
     * movement schedules the riding packet. Keep one bounded inward input
     * pulse until that native scheduling is observed, then release input.
     * This cannot satisfy the authoritative server boarding predicate above. */
    private void continueNativeBoardingInput(Ride ride,Leg leg){
        stopWalking();
        if(mc.player==null||mc.level==null||mc.screen!=null)return;
        try{
            var nativeRider=NativeClientBoardingProbe.read();var door=leg.selectedBoardingDoor;
            require(door!=null&&nativeRider.vehicle()==leg.vehicle&&nativeRider.car()==door.car,
                    "Native boarding input lost its exact selected vehicle or car");
            if(leg.boardingPulse==null){leg.boardingPulse=new NativeBoardingInput.Pulse(nativeRider,System.nanoTime());leg.boardingPulseAttempts++;}
            var decision=leg.boardingPulse.observe(nativeRider,System.nanoTime());
            if(!decision.phase().equals(leg.boardingPulsePhase)){
                leg.boardingPulsePhase=decision.phase();
                var facts=new LinkedHashMap<String,Object>();facts.put("phase",decision.phase());facts.put("attempt",leg.boardingPulseAttempts);
                facts.put("client_tick",mc.level.getGameTime());facts.put("native_rider",NativeClientBoardingProbe.facts(nativeRider));
                facts.put("local_displacement",decision.localDisplacement());facts.put("forward_requested",decision.forward());
                if(leg.boardingHandshake.size()==MAX_BOARDING_DECISIONS)leg.boardingHandshake.removeFirst();leg.boardingHandshake.addLast(Map.copyOf(facts));
                h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_boarding_handshake",Map.of(
                        "policy","ordinary_native_boarding_input_v1","ticket",ride.ticket.toString(),"vehicle",Long.toString(leg.vehicle),
                        "history",List.copyOf(leg.boardingHandshake),"input_release_after_nanos",NativeBoardingInput.MAX_INPUT_NANOS,
                        "local_displacement_release_threshold",NativeBoardingInput.MAX_LOCAL_DISPLACEMENT,
                        "scope","Read-only native scheduling witness and ordinary inward key input only; server admission remains required"));
                LOG.info("Native boarding handshake {} {}",ride.name,new com.google.gson.Gson().toJson(facts));
            }
            require(!decision.failed(),"Bounded ordinary native boarding input failed: "+decision.phase());
            if(!decision.forward())return;
            var target=NativeClientBoardingProbe.inward(nativeRider,door.box).orElseThrow(()->
                    new IllegalStateException("Selected original native doorway has no safe adjacent cabin floor"));
            var inward=target.direction();
            require(Double.isFinite(inward.x)&&Double.isFinite(inward.z)&&inward.horizontalDistanceSqr()>1e-8,
                    "Native cabin input requires a finite inward direction from one exact car pose");
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-inward.x,inward.z)));mc.player.setXRot(0);
            mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(false);
        }catch(RuntimeException|Error failure){stopWalking();throw failure;}
    }
    /** Read-only diagnostics are separate from the approved native AIR wait.
     * They never feed nativeWaitProgress, choose a doorway or change movement input. */
    private void observeFlightBoarding(Ride ride,Leg leg){
        if(leg.flightPending!=null&&leg.flightPending.isDone()){
            var sample=new LinkedHashMap<String,Object>();sample.put("sample",++leg.flightSamples);
            sample.put("client_at_request",leg.flightRequestedClient);
            try{sample.put("server",leg.flightPending.join());}
            catch(RuntimeException|LinkageError failure){sample.put("observation_error",NativeFlightObservation.error(failure.getCause()==null?failure:failure.getCause()));}
            finally{leg.flightPending=null;}
            sample.put("client_at_completion",flightClientSnapshot());
            sample.put("queue_to_completion_millis",(System.nanoTime()-leg.flightRequestedAt)/1_000_000L);
            Map<String,Object> safe=Map.copyOf(sample);String encoded;
            try{
                encoded=new com.google.gson.Gson().toJson(safe);
                if(encoded.length()>MAX_FLIGHT_OBSERVATION_CHARS){
                    safe=Map.of("sample",leg.flightSamples,"observation_error","Flight observation exceeds its finite receipt limit",
                            "encoded_characters",encoded.length(),"character_limit",MAX_FLIGHT_OBSERVATION_CHARS);
                    encoded=new com.google.gson.Gson().toJson(safe);
                }
            }
            catch(RuntimeException failure){safe=Map.of("sample",leg.flightSamples,"observation_error",NativeFlightObservation.error(failure));encoded=new com.google.gson.Gson().toJson(safe);}
            if(leg.flightHistory.size()==MAX_BOARDING_DECISIONS)leg.flightHistory.removeFirst();leg.flightHistory.addLast(safe);
            h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_flight_boarding",Map.of(
                    "policy","read_only_native_flight_boarding_v1","watchdog_unchanged",true,"native_transport_mode","AIRPLANE",
                    "interval_millis",BOARDING_DECISION_NANOS/1_000_000L,"history_limit",MAX_BOARDING_DECISIONS,
                    "observations_total",leg.flightSamples,"observation_character_limit",MAX_FLIGHT_OBSERVATION_CHARS,"history",List.copyOf(leg.flightHistory),
                    "scope","Only existing server native state and corresponding client views; no timetable bound, simulation, admission, input or chunk operation"));
            LOG.info("Native flight boarding diagnostic {} {}",ride.name,encoded);
            // A cancelled exact paid reservation can never satisfy the
            // boarding predicate, even if the same aircraft returns later.
            if(ride.charter&&safe.get("server") instanceof Map<?,?> serverFacts
                    &&Boolean.TRUE.equals(serverFacts.get("ticket_binding_matches"))
                    &&serverFacts.get("ticket") instanceof Map<?,?> ticketFacts
                    &&ride.ticket.toString().equals(ticketFacts.get("ticket"))
                    &&"CANCELLED".equals(ticketFacts.get("status"))){
                stopWalking();
                throw new IllegalStateException("The exact private charter was cancelled before authoritative boarding; original server and client evidence retained");
            }
        }
        long now=System.nanoTime();
        if(leg.flightPending!=null||mc.player==null||mc.level==null||mc.getSingleplayerServer()==null
                ||leg.vehicle!=0&&VehicleRidingMovement.isRiding(leg.vehicle)&&leg.nativeReading!=null
                        &&leg.nativeReading.ridingVehicle().equals(Long.toString(leg.vehicle))
                ||leg.flightRequestedAt!=0&&now-leg.flightRequestedAt<BOARDING_DECISION_NANOS)return;
        var server=mc.getSingleplayerServer();
        leg.flightRequestedClient=flightClientSnapshot();leg.flightRequestedAt=now;
        try{
            var binding=new NativeFlightObservation.Binding(mc.player.getUUID(),ride.ticket,mc.level.dimension().location().toString(),
                    ride.origin.id(),ride.destination.id(),leg.route.id(),ride.legs.indexOf(leg),leg.originPlatform,leg.destinationPlatform,leg.nativeRoute,ride.charterAircraft);
            leg.flightPending=server.submit(()->NativeFlightObservation.read(server,binding));
        }catch(RuntimeException|LinkageError failure){leg.flightPending=CompletableFuture.completedFuture(Map.of("observation_error",NativeFlightObservation.error(failure)));}
    }
    private Map<String,Object> flightClientSnapshot(){
        try{
            var vehicles=MinecraftClientData.getInstance().vehicles;
            return Map.of("tick",mc.level==null?-1:mc.level.getGameTime(),"player",mc.player==null?"":mc.player.getUUID().toString(),
                    "position",mc.player==null?List.of():point(mc.player.position()),"visible_vehicle_count",vehicles.size(),
                    "vehicle_ids",vehicles.stream().limit(256).map(v->Long.toString(v.getId())).sorted().toList(),"vehicle_ids_truncated",vehicles.size()>256,
                    "native_rider",NativeClientBoardingProbe.facts(NativeClientBoardingProbe.read()),
                    "movement_input",mc.player==null?List.of():List.of(mc.player.xxa,mc.player.zza));
        }catch(RuntimeException|LinkageError failure){return Map.of("observation_error",NativeFlightObservation.error(failure));}
    }
    private static boolean airMode(Ride ride){return ride.filter.equals("FLIGHT")||ride.filter.equals("CHARTER");}
    private boolean atAirDoorPad(Vec3 door){
        if(mc.player==null||mc.level==null||!mc.player.onGround())return false;
        var below=mc.player.blockPosition().below();
        return mc.level.getBlockState(below).getBlock() instanceof org.mtr.block.PlatformHelper
                &&Math.abs(mc.player.getY()-door.y)<.65
                &&new Vec3(mc.player.getX(),door.y,mc.player.getZ()).distanceToSqr(door)<=1.8*1.8;
    }
    /** Approach the appropriate existing stairway before a real aircraft opens
     * its doors. Forecasts only guide ordinary input; they never grant boarding
     * or become a native journey receipt. No world/vehicle/clock is changed. */
    private boolean guideAirApproach(Ride ride,Leg leg,Vec3 actualOpenDoor){
        if(mc.player==null||mc.level==null||mc.screen!=null)return false;
        long now=System.nanoTime();
        if(leg.approachPending!=null&&leg.approachPending.isDone()){
            leg.approachReading=leg.approachPending.join();leg.approachPending=null;
        }
        if(leg.approachPending==null&&(leg.approachRequestedAt==0||now-leg.approachRequestedAt>=1_000_000_000L)){
            var server=mc.getSingleplayerServer();var identity=mc.player.getUUID();
            if(server!=null){
                leg.approachRequestedAt=now;
                leg.approachPending=server.submit(()->{
                    var player=server.getPlayerList().getPlayer(identity);require(player!=null,"Air approach lost its original passenger");
                    var simulator=MtrNativeAdapter.simulator(player.serverLevel()).orElseThrow();
                    var plan=RailInfrastructureServer.planFor(player.serverLevel()).orElseThrow();
                    return MtrJourneyServer.fleet(simulator,plan).values().stream()
                            .filter(v->v.getTransportMode()==org.mtr.core.data.TransportMode.AIRPLANE
                                    &&(!ride.charter||v.getId()==ride.charterAircraft)
                                    &&NativeAirArrivalPreview.servesNextStop(v,leg.originPlatform,simulator.routeIdMap.get(leg.nativeRoute),
                                            simulator.depotIdMap.get(v.vehicleExtraData.getDepotId())))
                            .map(v->NativeAirArrivalPreview.read(v,simulator.platformIdMap.get(leg.originPlatform))).filter(Objects::nonNull)
                            .min(Comparator.comparingDouble(NativeAirArrivalPreview.Reading::remaining)
                                    .thenComparingLong(NativeAirArrivalPreview.Reading::vehicle)).orElse(null);
                });
            }
        }
        if(actualOpenDoor!=null){
            if(leg.approachDoor==null||leg.approachDoor.distanceToSqr(actualOpenDoor)>.25){
                leg.approachPath=List.of();leg.approachPoint=0;leg.approachDoor=actualOpenDoor;leg.approachPlannedAt=0;
            }
        }else if(leg.approachReading!=null){
            var reading=leg.approachReading;var possible=new ArrayList<Vec3>();
            for(int carIndex=0;carIndex<reading.cars().size();carIndex++){
                var car=reading.cars().get(carIndex);var positions=new ObjectArrayList<PositionAndRotation>();int sign=reading.reversed()?-1:1;
                for(var bogie:car.bogies()){
                    var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                    positions.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));
                }
                var pose=new PositionAndRotation(positions,car.definition(),true);final int index=carIndex;
                CustomResourceLoader.getVehicleById(org.mtr.core.data.TransportMode.AIRPLANE,car.definition().getVehicleId(),resource->{
                    var model=resource.left();if(!model.getId().equals(car.definition().getVehicleId()))return;
                    var cache=model.getCachedVehicleResource(index,reading.cars().size());if(cache==null)return;
                    for(var box:cache.doorways)if(RenderVehicleHelper.canOpenDoors(box,pose,ignored->{})){
                        var local=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2);
                        var point=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                        if(point.distanceToSqr(Vec3.atBottomCenterOf(leg.origin.boarding()))<64*64)possible.add(point);
                    }
                });
            }
            var candidate=possible.stream().min(Comparator.comparingDouble(v->mc.player.position().distanceToSqr(v))).orElse(null);
            if(candidate!=null&&(leg.approachDoor==null||leg.approachDoor.distanceToSqr(candidate)>.25)){
                leg.approachDoor=candidate;leg.approachPath=List.of();leg.approachPoint=0;leg.approachPlannedAt=0;
            }
        }
        return guideSupportedDoor(ride,leg,leg.approachDoor);
    }
    /** Shared supported approach to an actual native doorway (or the AIR
     * forecast selected above). Ferry never supplies a forecast. */
    private boolean guideSupportedDoor(Ride ride,Leg leg,Vec3 target){
        if(mc.player==null||mc.level==null||mc.screen!=null||target==null)return false;
        long now=System.nanoTime();
        if(leg.approachDoor==null||leg.approachDoor.distanceToSqr(target)>.25){
            leg.approachDoor=target;leg.approachPath=List.of();leg.approachPoint=0;leg.approachPlannedAt=0;
        }
        if(leg.approachPath.isEmpty()&&(leg.approachPlannedAt==0||now-leg.approachPlannedAt>=1_000_000_000L)){
            leg.approachPlannedAt=now;
            leg.approachPath=BoardingApproachPath.find(mc.level,mc.level::hasChunkAt,mc.player.position(),leg.approachDoor,
                    mc.player.getBbWidth(),mc.player.getBbHeight(),s->s.getBlock() instanceof org.mtr.block.PlatformHelper).orElse(List.of());
            leg.approachPoint=0;
            if(!leg.approachPath.isEmpty())LOG.info("Native supported approach {} vehicle={} waypoints={} from={} door={}",ride.name,
                    leg.approachReading==null?0:leg.approachReading.vehicle(),leg.approachPath.size(),mc.player.position(),leg.approachDoor);
        }
        while(leg.approachPoint<leg.approachPath.size()){
            var point=leg.approachPath.get(leg.approachPoint);var delta=point.subtract(mc.player.position());
            if(delta.horizontalDistanceSqr()<.16&&Math.abs(delta.y)<.65){leg.approachPoint++;continue;}
            if(!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,point,mc.player.getBbWidth(),mc.player.getBbHeight())){
                leg.approachPath=List.of();leg.approachPoint=0;return false;
            }
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
            mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
            return true;
        }
        return false;
    }
    /** Diagnostic only: the separate native_wait receipt governs boarding.
     * Every original fare/door/boarding assertion remains. No clock, timetable, admission or vehicle
     * operation is invoked by this bounded server-thread observation. */
    private void observeRailBoarding(Ride ride,Leg leg){
        if(leg.railPending!=null&&leg.railPending.isDone()){
            var sample=new LinkedHashMap<String,Object>();
            sample.put("sample",++leg.railSamples);
            sample.put("observation_reason",leg.railPendingReason);
            try{
                var observed=leg.railPending.join();var reading=observed.reading();
                if(leg.railEntry.isEmpty())leg.railEntry=reading.entry();
                sample.put("server_tick",reading.serverTick());sample.put("native_millis",reading.nativeMillis());
                sample.put("fleet",reading.fleet());sample.put("native_client",reading.clientVisibility());
                sample.put("server_player",observed.serverPlayer());sample.put("observation_reason",observed.reason());
                if(!observed.triggerClient().isEmpty())sample.put("trigger_client",observed.triggerClient());
            }catch(java.util.concurrent.CompletionException failure){
                var cause=failure.getCause();sample.put("observation_error",String.valueOf(cause).substring(0,Math.min(1024,String.valueOf(cause).length())));
            }finally{leg.railPending=null;}
            sample.put("client_tick",mc.level==null?-1:mc.level.getGameTime());
            sample.put("client_player",mc.player==null?List.of():point(mc.player.position()));
            sample.put("client_posture",mc.player==null?Map.of():railClientPosture());
            sample.put("client_visible_vehicles",MinecraftClientData.getInstance().vehicles.size());
            sample.put("client_vehicle_ids",MinecraftClientData.getInstance().vehicles.stream().limit(64).map(v->Long.toString(v.getId())).toList());
            Map<String,Object> safe=Map.copyOf(sample);String serialized;
            try{serialized=new com.google.gson.Gson().toJson(safe);}
            catch(RuntimeException invalid){safe=Map.of("sample",leg.railSamples,"observation_error","Native rail diagnostic contains non-finite data","error_class",invalid.getClass().getName());serialized=new com.google.gson.Gson().toJson(safe);}
            if(leg.railHistory.size()==8)leg.railHistory.removeFirst();leg.railHistory.addLast(safe);
            if(!"periodic_wait_posture".equals(leg.railPendingReason))leg.railWaitingEvidence.putIfAbsent(leg.railPendingReason,safe);
            var receipt=Map.<String,Object>of("policy","read_only_native_rail_boarding_v2","watchdog_unchanged",false,
                    "native_transport_mode","TRAIN","computed_timetable_deadline_is_diagnostic_only",true,
                    "boarding_wait_policy",NativeTimetableBound.TRAIN_POLICY,
                    "interval_millis",10_000,"history_limit",8,"entry",leg.railEntry,"history",List.copyOf(leg.railHistory),
                    "waiting_posture_events",Map.copyOf(leg.railWaitingEvidence));
            h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_boarding",receipt);
            LOG.info("Native rail boarding diagnostic {} {}",ride.name,serialized);
            require(!"platform_height_lost".equals(sample.get("observation_reason")),
                    "Disposable rail observer lost its validated waiting platform height; original client/server posture and nearby bodies recorded");
        }
        long now=System.nanoTime();
        if(leg.railPending!=null||mc.player==null||mc.getSingleplayerServer()==null
                ||leg.railForcedReason==null&&leg.railRequestedAt!=0&&now-leg.railRequestedAt<10_000_000_000L)return;
        var server=mc.getSingleplayerServer();var playerId=mc.player.getUUID();leg.railRequestedAt=now;
        String reason=leg.railForcedReason==null?"periodic_wait_posture":leg.railForcedReason;
        leg.railPendingReason=reason;
        var trigger=leg.railForcedClient;leg.railForcedReason=null;leg.railForcedClient=Map.of();
        leg.railPending=server.submit(()->{
            var player=server.getPlayerList().getPlayer(playerId);require(player!=null,"Native rail observer left the server");
            if(leg.railObserver==null)leg.railObserver=new NativeTimetableObservation(player,leg.originPlatform,leg.destinationPlatform,leg.nativeRoute,org.mtr.core.data.TransportMode.TRAIN);
            return new RailBoardingObservation(leg.railObserver.read(player,leg.vehicle),railServerPosture(player,!trigger.isEmpty()),reason,trigger);
        });
    }
    /** Native key input only. The observer retains survival, gravity and every
     * original collision; neither player position nor velocity is assigned. */
    private void setRailWaitingCrouch(boolean down){
        if(mc.options.keyShift.isDown()!=down){
            if(mc.options.toggleCrouch().get()){
                mc.options.keyShift.setDown(true);mc.options.keyShift.setDown(false);
            }else mc.options.keyShift.setDown(down);
        }
        railWaitingCrouch=down;
    }
    private Map<String,Object> railClientPosture(){
        if(mc.player==null||mc.level==null)return Map.of();
        var facts=new LinkedHashMap<String,Object>();facts.put("client_tick",mc.level.getGameTime());
        facts.put("position",point(mc.player.position()));facts.put("velocity",point(mc.player.getDeltaMovement()));
        facts.put("on_ground",mc.player.onGround());facts.put("crouching",mc.player.isCrouching());
        facts.put("shift_down",mc.player.isShiftKeyDown());facts.put("crouch_key",mc.options.keyShift.isDown());
        facts.put("forward_key",mc.options.keyUp.isDown());facts.put("jump_key",mc.options.keyJump.isDown());
        return Map.copyOf(facts);
    }
    private static Map<String,Object> railServerPosture(ServerPlayer player,boolean nearby){
        var facts=new LinkedHashMap<String,Object>();facts.put("uuid",player.getUUID().toString());
        facts.put("server_tick",player.serverLevel().getGameTime());facts.put("position",point(player.position()));
        facts.put("velocity",point(player.getDeltaMovement()));facts.put("on_ground",player.onGround());
        facts.put("shift_down",player.isShiftKeyDown());facts.put("crouching",player.isCrouching());
        facts.put("pose",player.getPose().name());facts.put("game_mode",player.gameMode.getGameModeForPlayer().getName());
        facts.put("flying",player.getAbilities().flying);facts.put("no_gravity",player.isNoGravity());
        facts.put("no_physics",player.noPhysics);facts.put("entity_invulnerable",player.isInvulnerable());
        if(nearby)facts.put("nearby_original_bodies",player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                player.getBoundingBox().inflate(4),body->body!=player).stream()
                .sorted(Comparator.comparingDouble(body->body.distanceToSqr(player))).limit(8).map(body->{
                    var row=new LinkedHashMap<String,Object>();row.put("uuid",body.getUUID().toString());
                    row.put("type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
                    row.put("position",point(body.position()));row.put("velocity",point(body.getDeltaMovement()));
                    row.put("alive",body.isAlive());row.put("distance_squared",body.distanceToSqr(player));
                    row.put("targets_observer",body instanceof net.minecraft.world.entity.Mob mob&&mob.getTarget()==player);
                    return Map.copyOf(row);
                }).toList());
        return Map.copyOf(facts);
    }
    private boolean charterOffer(Ride ride) {
        Leg leg=ride.legs.getFirst();leg.boardingStep="wait for a real empty charter aircraft with open doors";
        // This is the same native open-door window needed to board. Begin the
        // approved immutable AIR observation before purchase, then retain its
        // exact entry/deadline/history through actual ticketing and boarding.
        nativeWait(ride,leg);
        if(leg.nativeReading==null)return false;
        if(ride.charterOfferPending!=null&&ride.charterOfferPending.isDone()) {
            var offer=ride.charterOfferPending.join();ride.charterOfferPending=null;
            if(offer.available()){ride.charterAircraft=offer.aircraft();return true;}
        }
        if(ride.charterOfferPending==null) {
            var server=mc.getSingleplayerServer();require(server!=null&&mc.player!=null,"Charter availability lost its actual native player/server");
            UUID playerId=mc.player.getUUID();
            ride.charterOfferPending=server.submit(()->{
                var player=server.getPlayerList().getPlayer(playerId);require(player!=null,"Actual charter customer absent");
                return PrivateAirService.offer(player,ride.origin.id(),ride.destination.id());
            });
        }
        return false;
    }
    private boolean nativeWait(Ride ride,Leg leg){
        if(!Objects.equals(leg.nativeObservationStep,leg.boardingStep)) {
            // An old read may finish after the intervening ordinary menu steps.
            // Drop only its future handle; the read has no mutations. Preserve
            // the original observer, entry, deadline, wall start and history,
            // then obtain a fresh timestamp for this new exact watchdog step.
            leg.nativeObservationStep=leg.boardingStep;leg.nativePending=null;leg.nativeRequestedAt=0;
        }
        if(airMode(ride)){
            long now=System.nanoTime();if(leg.nativeAirWaitStartedAt==0)leg.nativeAirWaitStartedAt=now;
            require(now-leg.nativeAirWaitStartedAt<2_700_000_000_000L,"Approved AIR boarding 45-minute wall limit exceeded");
        }
        if(leg.nativePending!=null&&leg.nativePending.isDone()){
            var reading=leg.nativePending.join();leg.nativePending=null;
            long entryTick=((Number)reading.entry().get("entry_server_tick")).longValue();
            long elapsed=reading.nativeMillis()-reading.bound().entryMillis();
            require(elapsed>=0&&elapsed%50==0&&Math.abs(elapsed-Math.multiplyExact(reading.serverTick()-entryTick,50))<=50,
                    "Native surface clock is not the actual 50ms server-tick simulation");
            if(leg.nativeReading!=null)require(reading.serverTick()>=leg.nativeReading.serverTick()&&reading.nativeMillis()>=leg.nativeReading.nativeMillis(),"Native surface observation moved backwards");
            require(leg.nativeProgress.size()<4096,"Native surface wait observation bound exceeded");
            if(leg.nativeFirstObservedAt==0)leg.nativeFirstObservedAt=reading.observedAtNanos();
            var progress=new LinkedHashMap<String,Object>();progress.put("server_tick",reading.serverTick());progress.put("native_millis",reading.nativeMillis());
            progress.put("wall_elapsed_millis",(reading.observedAtNanos()-leg.nativeFirstObservedAt)/1_000_000L);progress.put("riding_native_vehicle",reading.ridingVehicle());
            if(airMode(ride))progress.put("native_fleet",reading.fleet().stream().map(body->{
                var compact=new LinkedHashMap<String,Object>();for(String key:List.of("vehicle","siding","on_route","path_sections","models"))compact.put(key,body.get(key));return Map.copyOf(compact);
            }).toList());
            leg.nativeProgress.add(Map.copyOf(progress));
            leg.nativeReading=reading;var facts=new LinkedHashMap<>(reading.entry());facts.put("progress",List.copyOf(leg.nativeProgress));
            if(airMode(ride)){
                if(leg.nativeProgress.size()==1)leg.nativeAirEntryDelayMillis=(reading.observedAtNanos()-leg.nativeAirWaitStartedAt)/1_000_000L;
                facts.put("boarding_wall_limit_millis",2_700_000L);facts.put("entry_wall_delay_millis",leg.nativeAirEntryDelayMillis);
                facts.put("boarding_wall_elapsed_millis",(reading.observedAtNanos()-leg.nativeAirWaitStartedAt)/1_000_000L);
            }
            facts.put("schedule_revalidations",leg.nativeProgress.size());facts.put("final_schedules",reading.schedules());
            facts.put("final_fleet",reading.fleet());facts.put("final_client_visibility",reading.clientVisibility());
            if(!reading.ridingVehicle().isEmpty()){
                facts.put("boarded_native_vehicle",reading.ridingVehicle());facts.put("boarded_server_tick",reading.serverTick());facts.put("boarded_native_millis",reading.nativeMillis());
            }
            leg.nativeWait=Map.copyOf(facts);h.nativeWaitEvidence(ride.name,leg.nativeWait);
            if(leg.nativeProgress.size()==1)LOG.info("Native passenger frozen timetable {}",new com.google.gson.Gson().toJson(leg.nativeWait));
            if(!h.nativeWaitProgress(leg.boardingStep,reading.bound().entryMillis(),reading.bound().deadlineMillis(),reading.nativeMillis(),reading.observedAtNanos())){stopWalking();return false;}
        }
        // The first authoritative riding read closes the native wait. Keep the
        // existing client acknowledgement check, without leaving another
        // server read queued after this fixture step completes.
        if(leg.nativeReading!=null&&leg.nativeReading.ridingVehicle().equals(Long.toString(leg.vehicle)))return true;
        long now=System.nanoTime();
        if(leg.nativePending==null&&(leg.nativeReading==null||now-leg.nativeRequestedAt>=(airMode(ride)?5_000_000_000L:2_000_000_000L))){
            var server=mc.getSingleplayerServer();require(server!=null&&mc.player!=null,"Native surface wait lost its actual server/player");
            var playerId=mc.player.getUUID();long requested=leg.vehicle;leg.nativeRequestedAt=now;
            leg.nativePending=server.submit(()->{
                var player=server.getPlayerList().getPlayer(playerId);require(player!=null,"Native surface passenger left during wait");
                if(airMode(ride)){
                    if(leg.airWaitObserver==null)leg.airWaitObserver=new NativeAirTimetableObservation(player,leg.originPlatform,leg.destinationPlatform,leg.nativeRoute);
                    return leg.airWaitObserver.read(player,requested);
                }
                if(leg.nativeObserver==null)leg.nativeObserver=new NativeTimetableObservation(player,leg.originPlatform,leg.destinationPlatform,leg.nativeRoute,
                        ride.filter.equals("FERRY")?org.mtr.core.data.TransportMode.BOAT:org.mtr.core.data.TransportMode.TRAIN);
                return leg.nativeObserver.read(player,requested);
            });
        }
        return leg.nativeReading!=null;
    }
    /** Test-only observation: scheduled TRAIN/BOAT waits use the frozen native
     * deadline and the existing 240s guard without native-clock advance.
     * This permits a progressing scheduled wait to exceed 240s wall time. */
    private static boolean boundedNativeWait(Ride ride){return ride.filter.equals("FERRY")||ride.filter.equals("RAIL")||ride.filter.equals("METRO")||airMode(ride);}
    private void stopWalking(){mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);if(railWaitingCrouch)setRailWaitingCrouch(false);}
    private boolean nativeScene(Leg leg){
        if(mc.player==null||mc.level==null||mc.screen!=null||leg.vehicle==0||!VehicleRidingMovement.isRiding(leg.vehicle))return false;
        var vehicle=MinecraftClientData.getInstance().vehicles.stream().filter(v->v.getId()==leg.vehicle).findFirst().orElse(null);
        if(vehicle==null)return false;
        if(vehicle.getTransportMode()==org.mtr.core.data.TransportMode.AIRPLANE){
            for(var pair:vehicle.getVehicleCarsAndPositions()){
                var expected=new ObjectArrayList<PositionAndRotation>();int sign=vehicle.getReversed()?-1:1;
                for(var bogie:pair.right()){
                    var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                    expected.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));
                }
                // Original renderer constructor is used ONLY on this client
                // thread. Its lighting lookup is never called by the server.
                var original=new PositionAndRotation(expected,pair.left(),true);
                var pure=NativeAirCarPose.read(pair.left(),pair.right(),vehicle.getReversed());
                for(var local:List.of(new Vec3(0,0,0),new Vec3(2,3,-14),new Vec3(-2,5,14))){
                    var nativePoint=original.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                    require(pure.transform(local).distanceToSqr(nativePoint)<1e-10,"Lighting-free native rider pose differs from the actual renderer");
                }
                leg.nativePoseComparisons++;leg.maximumComparedPitch=Math.max(leg.maximumComparedPitch,Math.abs(pure.pitch()));
            }
        }
        return true;
    }
    private boolean observe(ServerPlayer p,Ride ride,int index,double checkpoint){
        if(ride.legs.get(index).arrived)return observePassenger(p,ride,index,checkpoint);
        try{
            observeMovement(p,ride,index,false);
            boolean done=observePassenger(p,ride,index,checkpoint);
            if(ride.legs.get(index).arrived)observeMovement(p,ride,index,true);
            return done;
        }catch(RuntimeException failure){observeMovement(p,ride,index,true);throw failure;}
    }
    private boolean observePassenger(ServerPlayer p,Ride ride,int index,double checkpoint){
        Leg leg=ride.legs.get(index);if(leg.arrived)return true;
        Trip trip=TransportService.trip(p.server,ride.ticket);require(trip!=null,"A native passenger ticket disappeared");long now=p.serverLevel().getGameTime();
        if(trip.status()==Status.ARRIVED||trip.leg()>index){
            leg.arrived=true;leg.endTick=now;sample(p,leg);return true;
        }
        require(!trip.terminal()&&trip.materialized()&&trip.leg()==index,"Physical native trip became a nonphysical or failed outcome");
        var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();
        var vehicle=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow()).get(leg.vehicle);
        require(vehicle!=null&&simulator.isRiding(p.getUUID(),leg.vehicle),"Passenger lost its original native fleet identity");
        var head=vehicle.getHeadPositionAndTiltAngle().position();
        double allowance=Math.max(48,vehicle.vehicleExtraData.getTotalVehicleLength()+32);
        double separation=p.position().distanceToSqr(new Vec3(head.x(),head.y(),head.z()));
        leg.maximumRawHeadDistance=Math.max(leg.maximumRawHeadDistance,Math.sqrt(separation));
        double distance=p.position().distanceTo(leg.previous);long elapsed=Math.max(0,now-leg.lastTick);
        if(airMode(ride)){
            Vec3 rider=nativeAirRiderPose(vehicle,p.getUUID());
            double error=p.position().distanceTo(rider);
            leg.maximumRiderPoseError=Math.max(leg.maximumRiderPoseError,error);
            // Native client movement arrives through ordinary player packets.
            // During cold generation a queued old position can lag the actual
            // native rider pose. It must not replace the last coherent sample's
            // position/time or count toward any movement checkpoint.
            var decision=NativePassengerObservation.assess(error,distance,elapsed,Math.sqrt(separation),allowance);
            if(decision==NativePassengerObservation.Decision.DEFER_DELAYED_POSITION||decision==NativePassengerObservation.Decision.DEFER_SAME_NATIVE_TICK){
                if(++leg.deferredRiderSamples==1||leg.deferredRiderSamples%40==0)
                    LOG.info("Native air passenger sample deferred journey={} tick={} reason={} rider_error={} passenger={} native_rider={}",ride.name,now,decision,error,p.position(),rider);
                return false;
            }
            require(decision!=NativePassengerObservation.Decision.INVALID,"Invalid native passenger observation");
        }
        if(separation>allowance*allowance||distance>8+12*elapsed){
            Map<String,Object> facts=new LinkedHashMap<>();facts.put("journey",ride.name);facts.put("leg",index+1);
            facts.put("native_vehicle",Long.toString(leg.vehicle));facts.put("server_tick",now);facts.put("native_millis",simulator.getCurrentMillis());
            facts.put("server_position",point(p.position()));facts.put("native_head",List.of(head.x(),head.y(),head.z()));
            facts.put("distance_squared",separation);facts.put("allowed_distance",allowance);facts.put("previous_position",point(leg.previous));
            facts.put("previous_tick",leg.lastTick);facts.put("elapsed_ticks",elapsed);facts.put("sample_distance",distance);facts.put("allowed_step",8+12*elapsed);
            facts.put("travelled_metres",leg.travelled);facts.put("samples",List.copyOf(leg.samples));
            facts.put("ticket",ride.ticket.toString());facts.put("ticket_vehicle",trip.vehicle().toString());
            h.receipt(ride.name+"_continuity_failure",Map.copyOf(facts));LOG.error("Native passenger continuity diagnostic {}",new com.google.gson.Gson().toJson(facts));
        }
        require(separation<=allowance*allowance,"Passenger position diverged from the actual native vehicle");
        require(distance<=8+12*elapsed,"Native journey contains an unexplained position jump");
        leg.travelled+=distance;leg.maxStep=Math.max(leg.maxStep,distance);leg.maxAltitude=Math.max(leg.maxAltitude,p.getY());
        leg.previous=p.position();leg.lastTick=now;
        if(leg.samples.size()<256&&(leg.samples.isEmpty()||now-((Number)leg.samples.getLast().get("tick")).longValue()>=40))sample(p,leg);
        return leg.travelled>=checkpoint;
    }

    /** Same original non-gangway local rider coordinates and native car pose
     * used by MTR's renderer. Read-only geometry; never moves or boards a body. */
    private static Vec3 nativeAirRiderPose(org.mtr.core.data.Vehicle vehicle,UUID identity){
        var riders=new ArrayList<org.mtr.core.data.VehicleRidingEntity>();
        vehicle.vehicleExtraData.iterateRidingEntities(r->{if(r.uuid.equals(identity))riders.add(r);});
        require(riders.size()==1,"Actual native air rider record is missing or duplicated");
        var rider=riders.getFirst();var cars=vehicle.getVehicleCarsAndPositions();
        require(rider.isOnVehicle()&&!rider.getIsOnGangway()&&cars.size()==1&&rider.getRidingCar()==0,
                "Air continuity requires the original single-car native rider");
        var pair=cars.getFirst();
        var pose=NativeAirCarPose.read(pair.left(),pair.right(),vehicle.getReversed());
        Vec3 point=pose.transform(new Vec3(rider.getX(),rider.getY(),rider.getZ()));
        require(Double.isFinite(point.x)&&Double.isFinite(point.y)&&Double.isFinite(point.z),"Non-finite actual native rider pose");
        return point;
    }

    /** Last completed, bounded server observations survive the watchdog report.
     * This never asks the native engine to move, board, open doors or exit, and
     * does not read client-owned state from the server thread. */
    private void observeMovement(ServerPlayer p,Ride ride,int index,boolean force){
        try{observeMovementState(p,ride,index,force);}
        catch(RuntimeException failure){LOG.warn("Native passenger diagnostic unavailable: {}",failure.getClass().getName());}
    }
    private void observeMovementState(ServerPlayer p,Ride ride,int index,boolean force){
        Leg leg=ride.legs.get(index);long now=System.nanoTime();
        if(!force&&leg.movementObservedAt!=0&&now-leg.movementObservedAt<MOVEMENT_OBSERVATION_NANOS)return;
        leg.movementObservedAt=now;
        Map<String,Object> facts=new LinkedHashMap<>();
        facts.put("observation",++leg.movementObservationCount);facts.put("recorded_at",java.time.Instant.now().toString());
        facts.put("journey",ride.name);facts.put("leg",index+1);facts.put("native_vehicle",Long.toString(leg.vehicle));
        facts.put("ticket",ride.ticket.toString());facts.put("server_tick",p.serverLevel().getGameTime());
        facts.put("server_position",point(p.position()));facts.put("player_uuid",p.getUUID().toString());
        facts.put("player_alive",p.isAlive());facts.put("player_health",p.getHealth());
        facts.put("travelled_metres",leg.travelled);facts.put("previous_tick",leg.lastTick);
        facts.put("previous_position",leg.previous==null?List.of():point(leg.previous));facts.put("arrived_observed",leg.arrived);
        long elapsed=Math.max(0,p.serverLevel().getGameTime()-leg.lastTick);
        facts.put("elapsed_ticks",elapsed);facts.put("allowed_step",8+12*elapsed);
        if(leg.previous!=null)facts.put("sample_distance",p.position().distanceTo(leg.previous));
        try{
            var level=p.serverLevel();var trip=TransportService.trip(p.server,ride.ticket);
            facts.put("ticket_present",trip!=null);facts.put("transport_cycle",TransportService.clock(p.server));
            if(trip!=null){
                facts.put("ticket_status",trip.status().name());facts.put("ticket_leg",trip.leg());facts.put("ticket_route",trip.currentRoute());
                facts.put("ticket_materialized",trip.materialized());facts.put("ticket_vehicle",trip.vehicle()==null?"":trip.vehicle().toString());
                facts.put("ticket_departure_cycle",trip.departureCycle());facts.put("ticket_last_cycle",trip.lastCycle());facts.put("ticket_completed_cycle",trip.completedCycle());
            }
            var plan=RailInfrastructureServer.planFor(level).orElse(null);var simulator=MtrNativeAdapter.simulator(level).orElse(null);
            facts.put("native_plan_present",plan!=null);facts.put("native_simulator_present",simulator!=null);
            facts.put("native_admission_ready",RailInfrastructureServer.nativeReady(level));
            if(plan!=null&&simulator!=null){
                facts.put("native_millis",simulator.getCurrentMillis());facts.put("native_riding",simulator.isRiding(p.getUUID(),leg.vehicle));
                var fleet=MtrJourneyServer.fleet(simulator,plan);var vehicle=fleet.get(leg.vehicle);
                facts.put("native_vehicle_present",vehicle!=null);facts.put("native_fleet_size",fleet.size());facts.put("fleet_snapshot_limit",32);
                facts.put("native_fleet",fleet.values().stream().sorted(Comparator.comparingLong(org.mtr.core.data.Vehicle::getId)).limit(32)
                        .map(v->nativeVehicleObservation(v,false)).toList());
                var platform=simulator.platformIdMap.get(leg.destinationPlatform);
                facts.put("destination_platform",Long.toString(leg.destinationPlatform));facts.put("destination_platform_present",platform!=null);
                facts.put("destination_platform_matches_stop",platform!=null&&platform.containsPos(leg.destination.inside())&&platform.containsPos(leg.destination.entrance()));
                if(vehicle!=null){
                    facts.put("selected_native_state",nativeVehicleObservation(vehicle,true));
                    var extra=vehicle.vehicleExtraData;
                    if(force&&leg.arrived&&airMode(ride)&&extra.getThisPlatformId()==0&&extra.getNextPlatformId()==0
                            &&extra.getThisRouteId()==0&&extra.getNextRouteId()==0)
                        facts.put("native_final_platform_witness",nativeFinalPlatformWitness(vehicle,platform,leg.destinationPlatform));
                    var head=vehicle.getHeadPositionAndTiltAngle().position();
                    facts.put("passenger_head_distance_squared",p.position().distanceToSqr(new Vec3(head.x(),head.y(),head.z())));
                    facts.put("allowed_distance",Math.max(48,vehicle.vehicleExtraData.getTotalVehicleLength()+32));
                    var riders=new ArrayList<Map<String,Object>>();
                    vehicle.vehicleExtraData.iterateRidingEntities(r->{if(r.uuid.equals(p.getUUID())&&riders.size()<8)
                        riders.add(Map.of("uuid",r.uuid.toString(),"on_vehicle",r.isOnVehicle(),"on_gangway",r.getIsOnGangway(),
                                "car",r.getRidingCar(),"relative_position",List.of(r.getX(),r.getY(),r.getZ())));});
                    facts.put("native_passenger_records",List.copyOf(riders));
                    // Exact native pose inputs, without invoking a client renderer
                    // or applying the AIR-only geometry contract to rail cars.
                    facts.put("native_car_pose_inputs",nativeCarPoseInputs(vehicle));
                }
            }
            var destination=leg.destination.boarding();var target=Vec3.atBottomCenterOf(destination);
            boolean loaded=level.hasChunkAt(destination),ready=InfrastructureServer.isReady(level,leg.destination.id());
            var exitBox=new AABB(target.add(-.3,0,-.3),target.add(.3,1.8,.3));
            Map<String,Object> exit=new LinkedHashMap<>();exit.put("position",point(target));exit.put("chunk_loaded",loaded);
            exit.put("arrival_facility_ready",ready);exit.put("exit_facility_ready",InfrastructureServer.isReady(level,leg.destination.facility().id()));
            exit.put("arrival_player_distance_squared",p.distanceToSqr(Vec3.atCenterOf(destination)));
            // Use the production collision query only when its small block
            // neighbourhood is already loaded; observation never requests it.
            if(loaded){
                boolean queryLoaded=level.hasChunksAt(destination.offset(-1,0,-1),destination.offset(1,2,1));
                exit.put("collision_query_chunks_loaded",queryLoaded);
                if(queryLoaded)exit.put("native_exit_no_collision",level.noCollision(exitBox));
                exit.put("below",level.getBlockState(destination.below()).toString());exit.put("feet",level.getBlockState(destination).toString());
                exit.put("head",level.getBlockState(destination.above()).toString());
                var nearby=level.getEntities((net.minecraft.world.entity.Entity)null,exitBox.inflate(1));
                exit.put("nearby_entity_count",nearby.size());exit.put("nearby_entity_limit",8);
                exit.put("nearby_entities",nearby.stream().sorted(Comparator.comparing(e->e.getUUID().toString())).limit(8).map(e->Map.of(
                        "id",e.getUUID().toString(),"type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(),
                        "position",point(e.position()),"alive",e.isAlive(),"bounds_intersect_exit",e.getBoundingBox().intersects(exitBox))).toList());
            }
            facts.put("destination_exit",Map.copyOf(exit));
        }catch(RuntimeException failure){
            // A diagnostic read cannot replace an original journey assertion.
            facts.put("observation_error",failure.getClass().getName());
        }
        Map<String,Object> observation=Map.copyOf(facts);String encoded;
        try{encoded=new com.google.gson.Gson().toJson(observation);}
        catch(RuntimeException invalidValue){
            // A non-finite native coordinate/speed must not poison the shared
            // watchdog JSON or replace the original movement failure.
            observation=Map.of("recorded_at",facts.get("recorded_at"),"observation",leg.movementObservationCount,
                    "native_vehicle",Long.toString(leg.vehicle),"ticket",ride.ticket.toString(),"server_tick",p.serverLevel().getGameTime(),
                    "observation_error","Native observation cannot be encoded: "+invalidValue.getClass().getName());
            encoded=new com.google.gson.Gson().toJson(observation);
        }
        leg.movementObservations.addLast(observation);
        if(leg.movementObservations.size()>MAX_MOVEMENT_OBSERVATIONS)leg.movementObservations.removeFirst();
        h.nativeJourneyEvidence(ride.name+"_leg"+(index+1),Map.of("schema",1,"kind","native_passenger_movement_observation_v1",
                "scope","Actual server ticket, original native fleet, passenger and loaded destination only; no native state mutations or chunk requests",
                "interval_millis",MOVEMENT_OBSERVATION_NANOS/1_000_000,"retained_limit",MAX_MOVEMENT_OBSERVATIONS,
                "observations_total",leg.movementObservationCount,"observations",List.copyOf(leg.movementObservations)));
        LOG.info("HG_NATIVE_PASSENGER_MOVEMENT {}",encoded);
    }
    /** Two existing immutable path entries only, on a forced AIR arrival whose
     * display metadata has advanced beyond the final platform. This mirrors
     * NativePlatformArrival's read-only predicate; it never advances a journey. */
    private static Map<String,Object> nativeFinalPlatformWitness(org.mtr.core.data.Vehicle vehicle,Platform platform,long destination){
        var extra=vehicle.vehicleExtraData;double stoppingPoint=extra.getStoppingPoint();
        int size=extra.immutablePath.size();
        int index=Double.isFinite(stoppingPoint)&&size>0
                ?org.mtr.core.tool.Utilities.getIndexFromConditionalList(extra.immutablePath,stoppingPoint):-1;
        Map<String,Object> facts=new LinkedHashMap<>();facts.put("schema",1);
        facts.put("native_vehicle",Long.toString(vehicle.getId()));facts.put("destination_platform",Long.toString(destination));
        facts.put("matches_native_arrival",NativePlatformArrival.matches(vehicle,platform));
        facts.put("previous_platform",Long.toString(extra.getPreviousPlatformId()));
        facts.put("path_size",size);facts.put("path_index",index);facts.put("stopping_point",stoppingPoint);facts.put("stop_index",extra.getStopIndex());
        if(index>=1&&index<size){
            var completed=extra.immutablePath.get(index-1);var outgoing=extra.immutablePath.get(index);
            facts.put("completed",Map.of("saved_rail",Long.toString(completed.getSavedRailBaseId()),
                    "dwell_millis",completed.getDwellTime(),"end_distance",completed.getEndDistance(),"stop_index",completed.getStopIndex(),
                    "first_endpoint_in_platform",platform!=null&&platform.containsPos(completed.getOrderedPosition1()),
                    "second_endpoint_in_platform",platform!=null&&platform.containsPos(completed.getOrderedPosition2())));
            facts.put("outgoing",Map.of("start_distance",outgoing.getStartDistance(),"stop_index",outgoing.getStopIndex()));
        }
        return Map.copyOf(facts);
    }
    private static List<Map<String,Object>> nativeCarPoseInputs(org.mtr.core.data.Vehicle vehicle){
        var cars=vehicle.getVehicleCarsAndPositions();var result=new ArrayList<Map<String,Object>>();
        for(int index=0;index<Math.min(cars.size(),32);index++){
            var pair=cars.get(index);var car=pair.left();var bogies=new ArrayList<Map<String,Object>>();
            for(var bogie:pair.right()){
                var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                bogies.add(Map.of("first_position",List.of(a.position().x(),a.position().y(),a.position().z()),
                        "second_position",List.of(b.position().x(),b.position().y(),b.position().z()),
                        "first_tilt",a.tiltAngle(),"second_tilt",b.tiltAngle()));
            }
            result.add(Map.of("car",index,"model",car.getVehicleId(),"length",car.getLength(),
                    "bogie1_position",car.getBogie1Position(),"bogie2_position",car.getBogie2Position(),
                    "reversed",vehicle.getReversed(),"bogies",List.copyOf(bogies)));
        }
        return List.copyOf(result);
    }
    private static Map<String,Object> nativeVehicleObservation(org.mtr.core.data.Vehicle vehicle,boolean detailed){
        var extra=vehicle.vehicleExtraData;var head=vehicle.getHeadPositionAndTiltAngle().position();
        Map<String,Object> facts=new LinkedHashMap<>();facts.put("vehicle",Long.toString(vehicle.getId()));facts.put("siding",Long.toString(extra.getSidingId()));
        facts.put("head",List.of(head.x(),head.y(),head.z()));facts.put("moving",vehicle.isMoving());facts.put("on_route",vehicle.getIsOnRoute());
        facts.put("current_platform",Long.toString(extra.getThisPlatformId()));facts.put("next_platform",Long.toString(extra.getNextPlatformId()));
        facts.put("current_route",Long.toString(extra.getThisRouteId()));facts.put("next_route",Long.toString(extra.getNextRouteId()));facts.put("door_multiplier",extra.getDoorMultiplier());
        if(detailed){
            facts.put("speed_target",extra.getSpeedTarget());facts.put("stopping_point",extra.getStoppingPoint());facts.put("stop_index",extra.getStopIndex());
            facts.put("departure_index",vehicle.getDepartureIndex());facts.put("manual",extra.getIsCurrentlyManual());facts.put("reversed",vehicle.getReversed());
            facts.put("path_sections",extra.immutablePath.size());
            var serialized=org.mtr.core.tool.Utilities.getJsonObjectFromData(vehicle);Map<String,Object> state=new LinkedHashMap<>();
            for(String key:List.of("speed","railProgress","elapsedDwellTime","nextStoppingIndexAto","nextStoppingIndexManual","sidingDepartureTime"))
                if(serialized.has(key)){if(key.equals("speed")||key.equals("railProgress"))state.put(key,serialized.get(key).getAsDouble());else state.put(key,serialized.get(key).getAsLong());}
            facts.put("native_serialized_state",Map.copyOf(state));
        }
        return Map.copyOf(facts);
    }
    private void sample(ServerPlayer p,Leg leg){
        leg.countries.add(CountryServer.data(p.server).state().countryAt(p.getX(),p.getZ()));
        leg.samples.add(Map.of("tick",p.serverLevel().getGameTime(),"position",point(p.position()),"native_vehicle",Long.toString(leg.vehicle),"travelled",leg.travelled,"arrived",leg.arrived));
    }
    private Map<String,Object> receipt(Ride ride){
        Map<String,Object> result=new LinkedHashMap<>();result.put("ticket",ride.ticket.toString());result.put("origin",ride.origin.id());result.put("destination",ride.destination.id());
        result.put("paid",ride.paid);result.put("gold_before",ride.before);result.put("gold_after",ride.after);result.put("start_tick",ride.startTick);result.put("arrival_tick",ride.endTick);
        result.put("legs",ride.legs.stream().map(l->{Map<String,Object> values=new LinkedHashMap<>();values.put("mode",l.route.mode().name());values.put("origin",l.origin.id());values.put("destination",l.destination.id());
            values.put("native_vehicle",Long.toString(l.vehicle));values.put("native_model",l.nativeModel);values.put("door",l.door);values.put("alighting",l.alighting);values.put("start_tick",l.startTick);values.put("arrival_tick",l.endTick);
            if(!l.nativeWait.isEmpty())values.put("native_wait",l.nativeWait);
            if(ride.filter.equals("RAIL")||ride.filter.equals("METRO")||airMode(ride)){
                values.put("origin_platform",Long.toString(l.originPlatform));values.put("destination_platform",Long.toString(l.destinationPlatform));
                values.put("native_route",Long.toString(l.nativeRoute));
            }
            if(!l.clockPause.isEmpty())values.put("native_clock_pause_probe",l.clockPause);
            if(airMode(ride))values.put("rider_observation",Map.of("deferred_samples",l.deferredRiderSamples,"maximum_pose_error",l.maximumRiderPoseError,
                    "coherent_pose_limit",NativePassengerObservation.MAX_RIDER_POSE_ERROR,"original_jump_base",8,"original_jump_per_tick",12,
                    "native_renderer_comparisons",l.nativePoseComparisons,"maximum_compared_pitch",l.maximumComparedPitch,
                    "maximum_raw_head_distance",l.maximumRawHeadDistance));
            values.put("travelled_metres",l.travelled);values.put("maximum_observed_step",l.maxStep);values.put("maximum_altitude",l.maxAltitude);values.put("countries",List.copyOf(l.countries));values.put("samples",List.copyOf(l.samples));return values;}).toList());
        result.put("endpoint_chunk_requests",explicitRequests-ride.requestsBefore);result.put("route_preload_requests",0);
        result.put("boarding","Ordinary player movement through real rendered native doors; native platform predicate required");
        result.put("movement","MTR native fleet and passenger movement; no fixture teleport after boarding");result.put("chartered_native_aircraft",Long.toString(ride.charterAircraft));return Map.copyOf(result);
    }
    private static boolean ready(ServerPlayer p,InfrastructurePlan.Facility f){return InfrastructureServer.isReady(p.serverLevel(),f.id());}
    private static Platform platform(org.mtr.core.simulation.Simulator simulator,RailInfrastructurePlan.Stop stop){return simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).findFirst().orElse(null);}
    private static List<Double> point(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
