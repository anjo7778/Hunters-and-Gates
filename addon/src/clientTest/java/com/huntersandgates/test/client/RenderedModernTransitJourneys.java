package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.test.NativeTimetableBound;
import com.huntersandgates.test.NativeAirArrivalPreview;
import com.huntersandgates.test.BoardingApproachPath;
import com.huntersandgates.test.NativePassengerObservation;
import com.huntersandgates.test.NativeAirCarPose;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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
    private static final TicketType<UUID> ENDPOINT_TICKET=TicketType.create(
            "huntersgates_client_endpoint",Comparator.<UUID>naturalOrder());
    private static final Set<Mode> RAIL=EnumSet.of(Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,Mode.INTERNATIONAL_RAIL);
    private final RenderedModernRoadJourneys.Harness h;
    private final RenderedModernRoadJourneys ui;
    private final Minecraft mc;
    private final JourneyCharterAvailabilityObservation charterObservation;
    private RailBoardingControllerObservation railControllerObservation;
    private final Queue<ChunkPos> exploration=new ArrayDeque<>();
    private EndpointRequest pendingEndpoint;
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
        JourneyCharterAvailabilityObservation.Call charterOfferObservation;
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
        JourneyCharterAvailabilityObservation.Call nativeCallObservation;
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
        String railForcedReason,railPendingReason;
        Map<String,Object> railForcedClient=Map.of();
        final Map<String,Map<String,Object>> railWaitingEvidence=new LinkedHashMap<>();
        boolean railWaitPostureRecorded,railWaitDriftRecorded,railWaitHeightLost;
        CompletableFuture<NativeAirArrivalPreview.Reading> approachPending;
        NativeAirArrivalPreview.Reading approachReading;
        long approachRequestedAt, approachPlannedAt;
        long railApproachPlannedAt;
        Door railApproachDoor,railReleasedDoor;
        net.minecraft.client.player.LocalPlayer railApproachPlayer,railReleasedPlayer;
        Vec3 railApproachFrom;
        RailSupport railRecovery;
        List<Vec3> railApproachPath=List.of();
        int railApproachPoint;
        boolean railEnteringDoor;
        Door railRiderInputDoor;
        net.minecraft.client.player.LocalPlayer railRiderInputPlayer;
        Vec3 railRiderInputStart;
        int railRiderInputRequests;
        boolean railRiderInputDone;
        final Map<String,Map<String,Object>> railRiderInputEvents=new LinkedHashMap<>();
        final Map<String,Map<String,Object>> railApproachEvidence=new LinkedHashMap<>();
        boolean railHeightChangingApproach;
        int railPreparationSequence;
        long railPreparationEvents;
        RailPreparedWindow railPreparedWindow;
        RailClosedApproach railClosedApproach;
        RailClosedVisitScan railClosedVisitScan;
        volatile RailVisitTrace railVisitTrace;
        boolean railVisitClosed;long railVisitSequence;
        Map<String,Object> railVisitFirstGuide=Map.of(),railVisitLastGuide=Map.of(),railVisitLastReset=Map.of();
        final ArrayDeque<Map<String,Object>> railPreparationHistory=new ArrayDeque<>();
        FerryPreparation ferryPreparation;
        FerryVisitScan ferryVisitScan;
        int ferryPreparationSequence;
        long ferryPreparationEvents;
        final ArrayDeque<Map<String,Object>> ferryPreparationHistory=new ArrayDeque<>();
        Vec3 approachDoor;
        List<Vec3> approachPath=List.of();
        int approachPoint;
        long deferredRiderSamples;
        double maximumRiderPoseError;
        double maximumRawHeadDistance;
        int nativePoseComparisons;
        double maximumComparedPitch;
        Leg(Route route,RailInfrastructurePlan.Stop origin,RailInfrastructurePlan.Stop destination,long from,long to){
            this.route=route;this.origin=origin;this.destination=destination;originPlatform=from;destinationPlatform=to;
            nativeRoute=MtrNativeAdapter.stableId("route/"+route.roadEdges().stream().filter(id->id.startsWith("mtr/")).findFirst().orElseThrow());
        }
    }
    private record Candidate(InfrastructurePlan.Facility from,InfrastructurePlan.Facility to,long distance){}
    private record Door(long vehicle,String model,int car,AABB box,Vec3 target,double distance){}
    private static final class RailPreparedWindow {
        final int sequence;
        final Door door;
        final net.minecraft.client.player.LocalPlayer player;
        final Vec3 goal;
        final RailSupport support;
        boolean held,heldRecorded,closed;
        RailPreparedWindow(int sequence,Door door,net.minecraft.client.player.LocalPlayer player,Vec3 goal,RailSupport support){
            this.sequence=sequence;this.door=door;this.player=player;this.goal=goal;this.support=support;
        }
    }
    /** A closed/stopped approach owns one actual visit, never a boarding permission. */
    private static final class RailClosedApproach {
        final net.minecraft.client.player.LocalPlayer player;
        final net.minecraft.client.multiplayer.ClientLevel level;
        final UUID ticket;
        final String journey;
        final int leg;
        final Door door;
        RailPreparedWindow prepared;
        RailClosedApproach(Ride ride,Leg leg,net.minecraft.client.player.LocalPlayer player,
                net.minecraft.client.multiplayer.ClientLevel level,Door door){
            this.player=player;this.level=level;this.ticket=ride.ticket;this.journey=ride.name;
            this.leg=ride.legs.indexOf(leg)+1;this.door=door;
        }
    }
    /** Only two scalar door candidates survive this synchronous resource scan. */
    private static final class RailClosedVisitScan {
        final net.minecraft.client.player.LocalPlayer player;
        final net.minecraft.client.multiplayer.ClientLevel level;
        final UUID ticket;
        final String journey;
        final int leg;
        final RailClosedApproach owner;
        final Thread thread=Thread.currentThread();
        boolean collecting=true;
        Door current,nearest;
        RailClosedVisitScan(Ride ride,Leg leg,net.minecraft.client.player.LocalPlayer player,
                net.minecraft.client.multiplayer.ClientLevel level){
            this.player=player;this.level=level;this.ticket=ride.ticket;this.journey=ride.name;
            this.leg=ride.legs.indexOf(leg)+1;this.owner=leg.railClosedApproach;
        }
        void accept(Door door,RailVisitTrace visit,Map<String,Object> visitDoor){
            if(!railVisitBoolean(visit,visitDoor,"accept_collecting",collecting)||railVisitBoolean(visit,visitDoor,"accept_wrong_thread",Thread.currentThread()!=thread))return;
            if(railVisitBoolean(visit,visitDoor,"accept_has_owner",owner!=null)&&railVisitBoolean(visit,visitDoor,"accept_same_door",sameRailDoor(owner.door,door)))current=railVisitAccepted(visit,visitDoor,"current_assigned",door);
            int distance=nearest==null?-1:Double.compare(door.distance,nearest.distance);
            if(nearest==null||distance<0||distance==0&&door.vehicle<nearest.vehicle)nearest=railVisitAccepted(visit,visitDoor,"nearest_assigned",door);
        }
    }
    /** Optional scalar evidence for the original height guard. No retained game objects. */
    private static final int RAIL_VISIT_ROWS=6,RAIL_VISIT_BYTES=16_384,RAIL_VISIT_LINE=512;
    private static final com.google.gson.Gson RAIL_VISIT_JSON=new com.google.gson.GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private static final com.google.gson.Gson RAIL_VISIT_COMPACT=new com.google.gson.GsonBuilder().serializeNulls().create();
    private static final class RailVisitTrace {
        final long sequence;final Thread thread=Thread.currentThread();
        final List<Map<String,Object>> fleet=new ArrayList<>(),resources=new ArrayList<>();
        final Map<String,Object> facts=new LinkedHashMap<>();
        boolean active=true,collecting=true,published,textTruncated,invalidText,counterSaturated;
        long fleetSeen,resourceSeen,callbackSeen,callbackExcluded,filterSeen,filterMatches,errors;
        RailVisitTrace(long sequence){this.sequence=sequence;}
    }
    private static long railVisitIncrement(RailVisitTrace trace,long value){
        if(value==Long.MAX_VALUE){trace.counterSaturated=true;return value;}return value+1;
    }
    private RailVisitTrace beginRailVisit(Leg leg){
        RailVisitTrace trace=null;
        try{
            if(!RailPassengerProtocolObservation.enabled())return null;
            synchronized(leg){
                if(leg.railVisitClosed||leg.railVisitTrace!=null)return null;
                if(leg.railVisitSequence<Long.MAX_VALUE)leg.railVisitSequence++;
                trace=new RailVisitTrace(leg.railVisitSequence);trace.counterSaturated=leg.railVisitSequence==Long.MAX_VALUE;
                leg.railVisitTrace=trace;
            }
            railVisitPut(trace,trace.facts,"entry",railVisitState(trace,leg,null));return trace;
        }catch(Throwable ignored){endRailVisit(leg,trace);return null;}
    }
    private static void endRailVisit(Leg leg,RailVisitTrace trace){
        if(trace==null)return;
        try{synchronized(trace){trace.active=false;trace.collecting=false;}synchronized(leg){if(leg.railVisitTrace==trace)leg.railVisitTrace=null;}}
        catch(Throwable ignored){}
    }
    private static void closeRailVisits(Leg leg){
        try{RailVisitTrace trace;synchronized(leg){leg.railVisitClosed=true;trace=leg.railVisitTrace;leg.railVisitTrace=null;}endRailVisit(leg,trace);}
        catch(Throwable ignored){}
    }
    private static void railVisitError(RailVisitTrace trace){
        if(trace==null)return;try{synchronized(trace){if(trace.active&&!trace.published)trace.errors=railVisitIncrement(trace,trace.errors);}}catch(Throwable ignored){}
    }
    private static void railVisitPut(RailVisitTrace trace,Map<String,Object> row,String key,Object value){
        if(trace==null||row==null)return;
        try{synchronized(trace){if(trace.active&&!trace.published&&trace.thread==Thread.currentThread())row.put(key,value);}}
        catch(Throwable ignored){railVisitError(trace);}
    }
    private static boolean railVisitBoolean(RailVisitTrace trace,Map<String,Object> row,String key,boolean value){
        railVisitPut(trace,row,key,value);return value;
    }
    private static boolean railVisitFact(RailVisitTrace trace,String key,boolean value){return railVisitBoolean(trace,trace==null?null:trace.facts,key,value);}
    private static boolean railVisitFilter(RailVisitTrace trace,boolean value){
        if(trace==null)return value;
        try{synchronized(trace){if(trace.active&&!trace.published&&trace.thread==Thread.currentThread()){
            trace.filterSeen=railVisitIncrement(trace,trace.filterSeen);if(value)trace.filterMatches=railVisitIncrement(trace,trace.filterMatches);
        }}}catch(Throwable ignored){railVisitError(trace);}return value;
    }
    private static long railVisitLong(RailVisitTrace trace,Map<String,Object> row,String key,long value){
        if(trace==null||row==null)return value;
        try{railVisitPut(trace,row,key,Long.toString(value));}catch(Throwable ignored){railVisitError(trace);}return value;
    }
    private static double railVisitNumber(RailVisitTrace trace,Map<String,Object> row,String key,double value){
        if(trace==null||row==null)return value;
        try{railVisitPut(trace,row,key,Double.toString(value));}catch(Throwable ignored){railVisitError(trace);}return value;
    }
    private static String railVisitText(RailVisitTrace trace,String value){
        if(value==null)return null;
        if(trace==null||!trace.active||trace.published||trace.thread!=Thread.currentThread())return "unobserved";
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(Character.isHighSurrogate(c)){if(i+1==value.length()||!Character.isLowSurrogate(value.charAt(++i))){trace.invalidText=true;return "invalid_utf16";}}
            else if(Character.isLowSurrogate(c)){trace.invalidText=true;return "invalid_utf16";}
        }
        int end=Math.min(64,value.length());if(end<value.length()){trace.textTruncated=true;if(end>0&&Character.isHighSurrogate(value.charAt(end-1)))end--;}
        return value.substring(0,end);
    }
    private static String railVisitString(RailVisitTrace trace,Map<String,Object> row,String key,String value){
        try{if(trace!=null&&row!=null)railVisitPut(trace,row,key,railVisitText(trace,value));}catch(Throwable ignored){railVisitError(trace);}return value;
    }
    private static Object railVisitPoint(Vec3 point){return point==null?null:List.of(Double.toString(point.x),Double.toString(point.y),Double.toString(point.z));}
    private static Object railVisitBox(AABB box){return box==null?null:List.of(Double.toString(box.minX),Double.toString(box.minY),Double.toString(box.minZ),Double.toString(box.maxX),Double.toString(box.maxY),Double.toString(box.maxZ));}
    private static Object railVisitDoorData(RailVisitTrace trace,Door door){
        return door==null?null:java.util.Arrays.asList(Long.toString(door.vehicle),railVisitText(trace,door.model),Integer.toString(door.car),railVisitBox(door.box),railVisitPoint(door.target),Double.toString(door.distance));
    }
    private static Object railVisitOwner(RailVisitTrace trace,RailClosedApproach owner){
        return owner==null?null:java.util.Arrays.asList(railVisitDoorData(trace,owner.door),owner.ticket==null?null:owner.ticket.toString(),railVisitText(trace,owner.journey),Integer.toString(owner.leg),owner.prepared!=null);
    }
    private static Map<String,Object> railVisitState(RailVisitTrace trace,Leg leg,RailClosedApproach priorOwner){
        var result=new LinkedHashMap<String,Object>();var path=leg.railApproachPath;int index=leg.railApproachPoint;
        result.put("owner",railVisitOwner(trace,priorOwner==null?leg.railClosedApproach:priorOwner));
        result.put("approach",railVisitDoorData(trace,leg.railApproachDoor));result.put("released",railVisitDoorData(trace,leg.railReleasedDoor));
        result.put("path",java.util.Arrays.asList(Integer.toString(path.size()),Integer.toString(index),railVisitPoint(leg.railApproachFrom),
                railVisitPoint(index>=0&&index<path.size()?path.get(index):null),railVisitPoint(path.isEmpty()?null:path.getLast()),leg.railHeightChangingApproach,leg.railEnteringDoor));
        var prepared=leg.railPreparedWindow;
        result.put("prepared",prepared==null?null:java.util.Arrays.asList(Integer.toString(prepared.sequence),prepared.held,prepared.closed,railVisitDoorData(trace,prepared.door),railVisitPoint(prepared.goal),railVisitBox(prepared.support.top)));
        return result;
    }
    private static Map<String,Object> railVisitRow(RailVisitTrace trace,boolean fleet,String kind,int ordinal,Map<String,Object> parent){
        if(trace==null)return null;
        try{synchronized(trace){
            if(!trace.active||trace.published||!trace.collecting||trace.thread!=Thread.currentThread())return null;
            if(fleet)trace.fleetSeen=railVisitIncrement(trace,trace.fleetSeen);else trace.resourceSeen=railVisitIncrement(trace,trace.resourceSeen);
            var rows=fleet?trace.fleet:trace.resources;if(rows.size()==RAIL_VISIT_ROWS)return null;
            var row=new LinkedHashMap<String,Object>();row.put("kind",kind);row.put("ordinal",Integer.toString(ordinal));
            if(parent!=null)row.put("fleet_ordinal",parent.get("ordinal"));rows.add(row);return row;
        }}catch(Throwable ignored){railVisitError(trace);return null;}
    }
    private static Map<String,Object> railVisitCallback(RailVisitTrace trace,Map<String,Object> row){
        if(trace==null)return null;
        try{synchronized(trace){
            if(!trace.active||trace.published)return null;
            trace.callbackSeen=railVisitIncrement(trace,trace.callbackSeen);
            if(!trace.collecting||trace.thread!=Thread.currentThread()){
                trace.callbackExcluded=railVisitIncrement(trace,trace.callbackExcluded);
                if(row!=null)row.put("callback_scope",trace.thread!=Thread.currentThread()?"wrong_thread":"scan_closed");return null;
            }
            if(row!=null)row.put("callback_scope","same_thread_collecting");return row;
        }}catch(Throwable ignored){railVisitError(trace);return null;}
    }
    private static void railVisitCallbackReturn(RailVisitTrace trace,Map<String,Object> row,String reason){railVisitPut(trace,row,"callback_return",reason);}
    private static void railVisitGeometry(RailVisitTrace trace,Map<String,Object> row,AABB box,Vec3 target,double distance){
        if(trace==null||row==null)return;
        try{railVisitPut(trace,row,"box",railVisitBox(box));railVisitPut(trace,row,"target",railVisitPoint(target));railVisitPut(trace,row,"distance_squared",Double.toString(distance));}
        catch(Throwable ignored){railVisitError(trace);}
    }
    private static Door railVisitDoor(RailVisitTrace trace,Map<String,Object> fleet,Map<String,Object> row,String point,Door door){
        if(trace==null)return door;
        try{synchronized(trace){if(!trace.active||trace.published||!trace.collecting||trace.thread!=Thread.currentThread())return door;}
            railVisitPut(trace,fleet,"original_vehicle_id",Long.toString(door.vehicle));if(row!=null)railVisitPut(trace,row,point,railVisitDoorData(trace,door));}
        catch(Throwable ignored){railVisitError(trace);}return door;
    }
    private static Door railVisitAccepted(RailVisitTrace trace,Map<String,Object> row,String point,Door door){railVisitPut(trace,row,point,true);return door;}
    private static void railVisitScan(RailVisitTrace trace,RailClosedVisitScan scan,String point){
        try{if(trace!=null)railVisitPut(trace,trace.facts,point,scan==null?null:java.util.Arrays.asList(railVisitOwner(trace,scan.owner),railVisitDoorData(trace,scan.current),railVisitDoorData(trace,scan.nearest),scan.collecting));}
        catch(Throwable ignored){railVisitError(trace);}
    }
    private static void railVisitEndScan(RailVisitTrace trace,RailClosedVisitScan scan,int[] counts){
        if(trace==null)return;
        try{railVisitScan(trace,scan,"scan_before_original_close");railVisitPut(trace,trace.facts,"original_counts",List.of(Integer.toString(counts[0]),Integer.toString(counts[1]),Integer.toString(counts[2]),Integer.toString(counts[3]),Integer.toString(counts[4]),Integer.toString(counts[5])));}
        catch(Throwable ignored){railVisitError(trace);}
        finally{try{synchronized(trace){trace.collecting=false;}}catch(Throwable ignored){}}
    }
    private static void railVisitSnapshot(RailVisitTrace trace,Leg leg,String point){
        try{if(trace!=null)railVisitPut(trace,trace.facts,point,railVisitState(trace,leg,null));}catch(Throwable ignored){railVisitError(trace);}
    }
    private static void railVisitSelection(RailVisitTrace trace,List<Door> doors,Door selected,String point){
        try{if(trace!=null)railVisitPut(trace,trace.facts,point,java.util.Arrays.asList(Integer.toString(doors.size()),
                Long.toString(trace.filterSeen),Long.toString(trace.filterMatches),Boolean.TRUE.equals(trace.facts.get("owner_restriction_entered")),railVisitDoorData(trace,selected)));}
        catch(Throwable ignored){railVisitError(trace);}
    }
    private static void railVisitReset(Leg leg,RailClosedApproach owner,String reason,RailVisitTrace trace){
        if(trace==null)return;
        try{
            var row=new LinkedHashMap<String,Object>();row.put("sequence",Long.toString(trace.sequence));row.put("reason",reason);row.put("pre_path_clear",railVisitState(trace,leg,owner));
            var gates=new LinkedHashMap<String,Object>();
            for(String key:List.of("entry_context_matches","entry_screen_present","reconcile_owner_absent","reconcile_context","reconcile_scan_context","reconcile_owner_changed","reconcile_current_absent","reconcile_no_open_same_door","scan_before_original_close"))
                if(trace.facts.containsKey(key))gates.put(key,trace.facts.get(key));
            row.put("evaluated_reset_gates",Collections.unmodifiableMap(gates));
            row.put("capture_flags",List.of(Long.toString(trace.errors),trace.counterSaturated,trace.textTruncated,trace.invalidText));
            var frozen=Collections.unmodifiableMap(row);
            synchronized(leg){if(!leg.railVisitClosed&&leg.railVisitTrace==trace)leg.railVisitLastReset=frozen;}
            railVisitPut(trace,trace.facts,"actual_owner_reset",frozen);
        }catch(Throwable ignored){railVisitError(trace);}
    }
    private static Map<String,Object> railVisitGuideStart(Leg leg,Door door,boolean preparationOnly,RailVisitTrace trace){
        if(trace==null)return null;
        try{var row=new LinkedHashMap<String,Object>();row.put("sequence",Long.toString(trace.sequence));row.put("preparation_only",preparationOnly);row.put("door",railVisitDoorData(trace,door));row.put("entry",railVisitState(trace,leg,null));return row;}
        catch(Throwable ignored){railVisitError(trace);return null;}
    }
    private static boolean railVisitGuideReturn(RailVisitTrace trace,Map<String,Object> row,String reason,boolean result){railVisitPut(trace,row,"return_site",reason);railVisitPut(trace,row,"normal_return",result);return result;}
    private static void railVisitGuideEnd(Leg leg,Map<String,Object> row,RailVisitTrace trace){
        if(trace==null||row==null)return;
        try{railVisitPut(trace,row,"exit",railVisitState(trace,leg,null));
            railVisitPut(trace,row,"capture_flags",List.of(Long.toString(trace.errors),trace.counterSaturated,trace.textTruncated,trace.invalidText));var frozen=Collections.unmodifiableMap(row);
            synchronized(leg){if(!leg.railVisitClosed&&leg.railVisitTrace==trace){
                if(leg.railVisitFirstGuide.isEmpty()){
                    var first=new LinkedHashMap<String,Object>();for(String key:List.of("sequence","preparation_only","door","return_site","normal_return","capture_flags"))if(row.containsKey(key))first.put(key,row.get(key));
                    leg.railVisitFirstGuide=Collections.unmodifiableMap(first);
                }
                leg.railVisitLastGuide=frozen;}}
        }catch(Throwable ignored){railVisitError(trace);}
    }
    private static boolean railVisitClosedReturn(RailVisitTrace trace,String reason,boolean value){
        if(trace!=null){railVisitPut(trace,trace.facts,"closed_return",reason);railVisitPut(trace,trace.facts,"closed_handled",value);}return value;
    }
    private static Map<String,Object> railVisitEncoding(Map<String,Object> packet){
        String compact=RAIL_VISIT_COMPACT.toJson(packet);var ascii=new StringBuilder(compact.length());
        String hex="0123456789abcdef";
        for(int i=0;i<compact.length();i++){char c=compact.charAt(i);
            if(c>127){ascii.append('\\').append('u');for(int shift=12;shift>=0;shift-=4)ascii.append(hex.charAt((c>>shift)&15));}
            else ascii.append(c);
        }
        var fragments=new ArrayList<String>();for(int i=0;i<ascii.length();i+=128)fragments.add(ascii.substring(i,Math.min(i+128,ascii.length())));
        var encoded=new LinkedHashMap<String,Object>();encoded.put("schema",1);encoded.put("kind","original_height_guard_current_visit_v1");
        encoded.put("status","captured");encoded.put("sequence",packet.get("sequence"));
        encoded.put("encoding","Concatenate compact_json_fragments in order, then JSON.parse exactly once. ASCII JSON escapes preserve UTF-16 units and explicit nulls. Fragment boundaries carry no value meaning.");
        encoded.put("fragment_limit_utf16",128);encoded.put("compact_json_fragments",List.copyOf(fragments));return encoded;
    }
    private static boolean railVisitInvalidSummary(Map<String,Object> summary){
        var flags=summary.get("capture_flags");return flags instanceof List<?> values&&values.size()==4&&Boolean.TRUE.equals(values.get(3));
    }
    private void recordRailVisitFailure(Ride ride,Leg leg,RailVisitTrace trace,Map<String,Object> trigger){
        if(trace==null)return;
        try{
            Map<String,Object> first,last,reset;synchronized(leg){first=leg.railVisitFirstGuide;last=leg.railVisitLastGuide;reset=leg.railVisitLastReset;}
            var packet=new LinkedHashMap<String,Object>();
            synchronized(trace){
                if(!trace.active||trace.published||trace.thread!=Thread.currentThread())return;trace.published=true;
                packet.put("schema",1);packet.put("kind","original_height_guard_current_visit_v1");packet.put("sequence",Long.toString(trace.sequence));
                packet.put("trigger_client",trigger);packet.put("facts",trace.facts);packet.put("fleet",trace.fleet);packet.put("resources",trace.resources);
                packet.put("fleet_seen",Long.toString(trace.fleetSeen));packet.put("fleet_omitted",Long.toString(Math.max(0,trace.fleetSeen-trace.fleet.size())));
                packet.put("resources_seen",Long.toString(trace.resourceSeen));packet.put("resources_omitted",Long.toString(Math.max(0,trace.resourceSeen-trace.resources.size())));
                packet.put("callbacks_seen_in_scope",Long.toString(trace.callbackSeen));packet.put("callbacks_excluded_before_freeze",Long.toString(trace.callbackExcluded));
                packet.put("owner_filter_original_calls",Long.toString(trace.filterSeen));packet.put("owner_filter_true_returns",Long.toString(trace.filterMatches));
                packet.put("current_observer_errors",Long.toString(trace.errors));packet.put("current_counter_saturated",trace.counterSaturated);packet.put("current_text_truncated",trace.textTruncated);
                packet.put("first_guide",first);packet.put("latest_guide",last);packet.put("latest_owner_reset",reset);
                packet.put("scope","Only original returned operands and held scalar state. Missing keys are unobserved; null is observed absence. Row ceilings are first six. Prior guide/reset sequences are not current facts; their capture_flags are errors/saturated/text_truncated/invalid_utf16 at capture. Current counters exclude prior traces. Callbacks after freeze are outside scope. No new native query or entry permission.");
            }
            String key=ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_current_visit_failure";
            Map<String,Object> safe=railVisitEncoding(packet);
            String wrapped=RAIL_VISIT_JSON.toJson(Map.of("native_journey_observations",Map.of(key,safe)));
            int bytes=wrapped.getBytes(java.nio.charset.StandardCharsets.UTF_8).length,maxLine=0;
            for(String line:wrapped.split("\n",-1))maxLine=Math.max(maxLine,line.length());
            boolean invalidText=trace.invalidText||railVisitInvalidSummary(first)||railVisitInvalidSummary(last)||railVisitInvalidSummary(reset);
            if(invalidText||bytes>RAIL_VISIT_BYTES||maxLine>RAIL_VISIT_LINE)safe=Map.of("schema",1,"kind","original_height_guard_current_visit_v1","status","refused",
                    "reason",invalidText?"invalid_utf16":"whole_parent_size_or_line_limit","sequence",Long.toString(trace.sequence),"measured_parent_bytes",Integer.toString(bytes),"measured_parent_line_units",Integer.toString(maxLine));
            h.nativeJourneyEvidence(key,safe);
            LOG.info("HG_RAIL_CURRENT_VISIT_FAILURE {}",RAIL_VISIT_JSON.toJson(safe));
        }catch(Throwable ignored){}
    }

    /** One paid ferry leg, actual client body and exact rendered native door. */
    private static final class FerryPreparation {
        final int sequence,leg;
        final UUID ticket;
        final String journey;
        final net.minecraft.client.player.LocalPlayer player;
        final net.minecraft.client.multiplayer.ClientLevel level;
        final Door door;
        List<Vec3> path=List.of();
        int point;
        Vec3 from,goal;
        long plannedAt;
        RailSupport recovery,support;
        boolean pathReleased,held,heldRecorded,closed,openingObserved,released,entering,recentering;
        FerryPreparation(int sequence,Ride ride,int leg,net.minecraft.client.player.LocalPlayer player,net.minecraft.client.multiplayer.ClientLevel level,Door door){
            this.sequence=sequence;this.ticket=ride.ticket;this.journey=ride.name;this.leg=leg;this.player=player;this.level=level;this.door=door;
        }
    }
    /** A non-open native door observation is preparation evidence, never boarding permission. */
    private record FerryVisitCandidate(Door door,double multiplier) {}
    private static final class FerryVisitScan {
        final net.minecraft.client.player.LocalPlayer player;
        final net.minecraft.client.multiplayer.ClientLevel level;
        final UUID ticket;
        final String journey;
        final int leg,preparation;
        final Door expected;
        final Thread thread=Thread.currentThread();
        boolean collecting=true;
        FerryVisitCandidate current,nearestClosed;
        FerryVisitScan(Ride ride,Leg leg,net.minecraft.client.player.LocalPlayer player,
                net.minecraft.client.multiplayer.ClientLevel level,FerryPreparation prepared){
            this.player=player;this.level=level;this.ticket=ride.ticket;this.journey=ride.name;
            this.leg=ride.legs.indexOf(leg)+1;this.preparation=prepared==null?0:prepared.sequence;
            this.expected=prepared==null?null:prepared.door;
        }
        void accept(FerryVisitCandidate candidate){
            if(!collecting||Thread.currentThread()!=thread)return;
            if(sameRailDoor(expected,candidate.door))current=candidate;
            if(candidate.multiplier<=0){
                int distance=nearestClosed==null?-1:Double.compare(candidate.door.distance,nearestClosed.door.distance);
                if(nearestClosed==null||distance<0||distance==0&&candidate.door.vehicle<nearestClosed.door.vehicle)
                    nearestClosed=candidate;
            }
        }
    }
    private record RailBoardingObservation(NativeTimetableObservation.Reading reading,
            Map<String,Object> serverPlayer,String reason,Map<String,Object> triggerClient,
            long requestedVehicle,RailBoardingControllerObservation.Scope controllerScope){}
    private record EndpointRequest(ServerLevel level,ChunkPos position,UUID owner,
            CompletableFuture<ChunkResult<ChunkAccess>> future,long tick,long started){}

    public RenderedModernTransitJourneys(RenderedModernRoadJourneys.Harness harness,RenderedModernRoadJourneys terminal,
            boolean observeAirGeometry){
        this(harness,terminal,observeAirGeometry,null);
    }
    RenderedModernTransitJourneys(RenderedModernRoadJourneys.Harness harness,RenderedModernRoadJourneys terminal,
            boolean observeAirGeometry,JourneyCharterAvailabilityObservation charterObservation){
        h=harness;ui=terminal;mc=h.mc();this.charterObservation=charterObservation;
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event)->{
            if(event.getLevel() instanceof ServerLevel level&&pendingEndpoint!=null
                    &&pendingEndpoint.level()==level)releaseEndpoint();
        });
        if(observeAirGeometry)h.action("lighting-free A320 geometry matches the original native renderer",this::verifyAirPoseMath);
    }
    void railControllerObservation(RailBoardingControllerObservation observation){railControllerObservation=observation;}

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
        h.serverAwait("explore only "+ride.name+" endpoint footprints",
                p->ride.filter.equals("FERRY")?exploreFerry(p):explore(p));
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
        h.serverAction("approach the generated "+ride.name+" origin platform",p->{
            require(!inJourney,"Fixture cannot relocate a passenger during a journey");var stop=ride.legs.getFirst().origin;
            viewpoint=Vec3.atBottomCenterOf(stop.boarding());p.setGameMode(GameType.SURVIVAL);
            require(p.serverLevel().noCollision(new AABB(viewpoint.add(-.3,0,-.3),viewpoint.add(.3,1.8,.3))),"Actual origin platform is obstructed");
            p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,0,0);inJourney=true;
        });
        h.waitFor(ride.name+" actual platform synchronized",()->mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.player.position().distanceToSqr(viewpoint)<4);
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
        h.action("show actual native passenger view for "+name,()->{mc.options.hideGui=true;mc.options.setCameraType(ride.filter.equals("FERRY")?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_BACK);});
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
        require(pendingEndpoint==null&&exploration.isEmpty(),"A prior endpoint request remains active");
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
            var quoteServer=p.server;String quoteOrigin=pair.from.id(),quoteDestination=pair.to.id();
            var quoteObservation=JourneyCharterAvailabilityObservation.quote(ride==charter?charterObservation:null,quoteOrigin,quoteDestination);
            TransportService.Quote quote;
            try{quote=TransportService.quote(quoteServer,quoteOrigin,quoteDestination,TransportState.MAX_MONEY,ride.modes);}
            catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.serverAbrupt(charterObservation,quoteObservation,error);throw error;}
            JourneyCharterAvailabilityObservation.returnedQuote(charterObservation,quoteObservation,quote);
            if(quote.available()&&quote.legs().size()==ride.expectedLegs&&quote.legs().stream().allMatch(r->r.distance()<=MAX_CHECKPOINTS*CHECKPOINT_METRES)){
                ride.origin=pair.from;ride.destination=pair.to;ride.routes=quote.legs();
                JourneyCharterAvailabilityObservation.selected(charterObservation,quoteObservation,true);break;
            }
            JourneyCharterAvailabilityObservation.selected(charterObservation,quoteObservation,false);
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
        ride.legs=List.copyOf(legs);ride.requestsBefore=explicitRequests;exploration.addAll(chunks);
    }
    private boolean exploreFerry(ServerPlayer p){
        require(!inJourney,"Native route chunks cannot be explicitly preloaded during travel");
        require(pendingEndpoint==null,"A ferry endpoint cannot overlap an asynchronous endpoint request");
        ChunkPos next=exploration.peek();if(next==null)return true;
        require(++explicitRequests<=MAX_REQUESTS,"Native endpoint exploration exceeded its declared bound");
        var level=p.serverLevel();long tick=level.getGameTime(),started=System.nanoTime();
        // Restore the original ferry's one native FULL request per server poll.
        // Its native managed wait drains the existing generation dependency graph;
        // only the ordinary native request owns its temporary retention ticket.
        var chunk=level.getChunk(next.x,next.z);
        require(chunk!=null&&chunk.getPos().equals(next)
                        &&chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL),
                "The original native ferry endpoint request did not complete the exact FULL chunk: "+next);
        require(next.equals(exploration.remove()),"Native ferry endpoint exploration order changed");
        LOG.info("HG_NATIVE_ENDPOINT_FULL policy=native_sync_ferry chunk={} nativeTicks={} elapsedMillis={} explicitRequests={}",
                next,level.getGameTime()-tick,(System.nanoTime()-started)/1_000_000,explicitRequests);
        return exploration.isEmpty();
    }
    private boolean explore(ServerPlayer p){
        require(!inJourney,"Native route chunks cannot be explicitly preloaded during travel");
        var level=p.serverLevel();
        // Drain at most four already-completed original endpoint proofs per poll.
        // An incomplete native future yields immediately, retaining its one ticket;
        // the next ordered request may begin only after the prior ticket is released.
        for(int completed=0;completed<4;completed++){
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
                if(exploration.isEmpty())return true;
            }finally{releaseEndpoint();}
        }
        return false;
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
        JourneyCharterAvailabilityObservation.close(charterObservation);charter.charterOfferObservation=null;
        for(var ride:List.of(train,returnTrain,metro,flight,charter,ferry,returnFerry))
            for(var leg:ride.legs){closeRailVisits(leg);leg.nativeCallObservation=null;leg.railPreparedWindow=null;leg.ferryPreparation=null;
                leg.railClosedApproach=null;
                if(leg.railClosedVisitScan!=null)leg.railClosedVisitScan.collecting=false;leg.railClosedVisitScan=null;
                if(leg.ferryVisitScan!=null)leg.ferryVisitScan.collecting=false;leg.ferryVisitScan=null;}
        var server=mc.getSingleplayerServer();
        if(server!=null)server.execute(()->{releaseEndpoint();exploration.clear();});
    }

    /** Inspect immutable native resources to aim ordinary walking. This never
     * calls startRiding or constructs replacement boarding geometry. */
    private boolean walkIntoVehicle(Ride ride,Leg leg){
        boolean rail=ride.filter.equals("RAIL")||ride.filter.equals("METRO");
        boolean ferry=ride.filter.equals("FERRY");
        RailVisitTrace visit=rail?beginRailVisit(leg):null;
        try{
        if(RailPassengerProtocolObservation.enabled()){
            int selectedCar=leg.door.get("car") instanceof Number value?value.intValue():-1;
            RailPassengerProtocolObservation.select(rail||RailPassengerProtocolObservation.ferryEnabled()&&ride.filter.equals("FERRY"),
                    mc.player,ride.ticket,ride.name,ride.legs.indexOf(leg)+1,
                    leg.vehicle,selectedCar,leg.nativeModel);
        }
        if(rail){observeRailBoarding(ride,leg);if(leg.railWaitHeightLost)return false;}
        require(mc.player==null||mc.player.isAlive(),"The disposable native passenger died during boarding");
        boolean bounded=boundedNativeWait(ride);
        if(bounded&&!nativeWait(ride,leg))return false;
        long controllerRequested=0;
        boolean controllerEvaluated=leg.vehicle!=0;
        boolean controllerLocal=controllerEvaluated&&VehicleRidingMovement.isRiding(controllerRequested=leg.vehicle);
        RailBoardingControllerObservation.Frame controllerFrame=null;
        if(rail)controllerFrame=observeRailController(ride,leg,"local_check",controllerEvaluated,controllerRequested,controllerLocal);
        if(controllerLocal){
            if(ferry)resetFerryPreparation(ride,leg,"native_local_attachment_observed");
            if(rail&&bounded&&(leg.nativeReading==null||!leg.nativeReading.ridingVehicle().equals(Long.toString(leg.vehicle)))){
                continueRailRiderInput(ride,leg,controllerFrame);return false;
            }
            if(rail&&!leg.railRiderInputEvents.isEmpty())recordRailRiderInput(ride,leg,"server_riding_acknowledged",null,null);
            stopWalking();
            return !bounded||leg.nativeReading!=null&&leg.nativeReading.ridingVehicle().equals(Long.toString(leg.vehicle));
        }
        if(ferry&&leg.ferryPreparation!=null&&(!ferryContextMatches(ride,leg,leg.ferryPreparation)||mc.level==null||mc.screen!=null))
            resetFerryPreparation(ride,leg,"client_or_paid_context_invalidated");
        if(rail&&leg.railClosedApproach!=null
                &&(!railVisitFact(visit,"entry_context_matches",railClosedContextMatches(ride,leg,leg.railClosedApproach))||railVisitFact(visit,"entry_screen_present",mc.screen!=null)))resetClosedRailApproach(leg,"entry_context_or_screen",visit);
        if(mc.player==null||mc.level==null||mc.screen!=null){stopWalking();return false;}
        if(rail&&leg.railPreparedWindow!=null)holdRailPreparedWindow(ride,leg);
        boolean recenteringFerry=ferry&&holdFerryPreparation(ride,leg);
        long now=System.nanoTime();
        // Keep a bounded recent window throughout the existing finite wait.
        // A one-time first-four-minutes sample misses later native door stops.
        boolean diagnostic=leg.diagnosticAt==0||now-leg.diagnosticAt>=BOARDING_DECISION_NANOS;
        List<Map<String,Object>> fleetFacts=new ArrayList<>(),doorFacts=new ArrayList<>();
        int[] counts=new int[6];
        List<Door> doors=new ArrayList<>();
        FerryVisitScan ferryScan=ferry?new FerryVisitScan(ride,leg,mc.player,mc.level,leg.ferryPreparation):null;
        if(ferry)leg.ferryVisitScan=ferryScan;
        RailClosedVisitScan railScan=rail?new RailClosedVisitScan(ride,leg,mc.player,mc.level):null;
        if(rail)leg.railClosedVisitScan=railScan;
        try{
        for(VehicleExtension vehicle:MinecraftClientData.getInstance().vehicles){
            var extra=vehicle.vehicleExtraData;
            counts[0]++;
            var visitFleet=railVisitRow(visit,true,"fleet",counts[0],null);
            boolean origin=railVisitLong(visit,visitFleet,"origin_return",extra.getThisPlatformId())==leg.originPlatform;
            boolean destination=railVisitLong(visit,visitFleet,"destination_return",extra.getNextPlatformId())==leg.destinationPlatform;
            boolean route=railVisitLong(visit,visitFleet,"this_route_return",extra.getThisRouteId())==leg.nativeRoute||railVisitLong(visit,visitFleet,"next_route_return",extra.getNextRouteId())==leg.nativeRoute;
            boolean open=railVisitNumber(visit,visitFleet,"multiplier_return",extra.getDoorMultiplier())>0&&!railVisitBoolean(visit,visitFleet,"moving_return",vehicle.isMoving())&&railVisitBoolean(visit,visitFleet,"permission_return",vehicle.persistentVehicleData.checkCanOpenDoors());
            railVisitPut(visit,visitFleet,"origin",origin);railVisitPut(visit,visitFleet,"destination",destination);railVisitPut(visit,visitFleet,"route",route);railVisitPut(visit,visitFleet,"open",open);
            if(rail&&!open){
                observePreparedRailClosure(ride,leg,vehicle);
                observeClosedRailVisit(ride,leg,vehicle,visitFleet,visit);
            }
            if(ferry&&!open)observePreparedFerryClosure(ride,leg,vehicle);
            if(origin)counts[1]++;
            if(origin&&destination&&route)counts[2]++;
            if(diagnostic&&fleetFacts.size()<6&&(origin||route)){
                var head=vehicle.getHeadPositionAndTiltAngle().position();
                fleetFacts.add(Map.of("vehicle",Long.toString(railVisitLong(visit,visitFleet,"original_vehicle_id",vehicle.getId())),"origin",Long.toString(extra.getThisPlatformId()),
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
                var visitResource=railVisitRow(visit,false,"open_resource_request",car,visitFleet);
                CustomResourceLoader.getVehicleById(vehicle.getTransportMode(),railVisitString(visit,visitResource,"requested_model",pair.left().getVehicleId()),resource->{
                    var visitCallback=railVisitCallback(visit,visitResource);
                    var model=resource.left();if(!railVisitString(visit,visitCallback,"model_return",model.getId()).equals(railVisitString(visit,visitCallback,"compared_model",pair.left().getVehicleId()))){railVisitCallbackReturn(visit,visitCallback,"model_mismatch");return;}
                    var cache=model.getCachedVehicleResource(car,cars.size());if(railVisitBoolean(visit,visitCallback,"cache_absent",cache==null)){railVisitCallbackReturn(visit,visitCallback,"cache_absent");return;}
                    for(AABB box:cache.doorways){
                        counts[4]++;
                        var visitDoor=railVisitRow(visit,false,"open_door",car,visitFleet);
                        boolean platform=railVisitBoolean(visit,visitDoor,"platform_return",RenderVehicleHelper.canOpenDoors(box,pose,ignored->{}));
                        Vec3 local=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2);
                        Vec3 target=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                        double distance=mc.player.position().distanceToSqr(target);
                        railVisitGeometry(visit,visitDoor,box,target,distance);
                        if(diagnostic&&doorFacts.size()<6)doorFacts.add(Map.of("vehicle",Long.toString(vehicle.getId()),"model",model.getId(),
                                "native_bounds",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ),"target",point(target),
                                "platform_valid",platform,"distance_squared",distance,"vertical_difference",target.y-mc.player.getY(),
                                "below_target",mc.level.getBlockState(BlockPos.containing(target).below()).toString()));
                        if(!platform)continue;
                        counts[5]++;
                        if(railVisitBoolean(visit,visitDoor,"distance_ok",distance<=64*64)&&railVisitNumber(visit,visitDoor,"vertical_return",Math.abs(target.y-mc.player.getY()))<=2)doors.add(railVisitDoor(visit,visitFleet,visitDoor,"open_added",new Door(vehicle.getId(),model.getId(),car,box,target,distance)));
                    }
                    railVisitCallbackReturn(visit,visitCallback,"normal_end");
                });
                railVisitPut(visit,visitResource,"request_returned",true);
            }
        }
        }finally{
            railVisitEndScan(visit,railScan,counts);
            if(railScan!=null){
                railScan.collecting=false;
                if(leg.railClosedVisitScan==railScan)leg.railClosedVisitScan=null;
            }
        }
        if(ferry){
            ferryScan.collecting=false;leg.ferryVisitScan=null;
            reconcileFerryVisit(ride,leg,doors,ferryScan);
        }
        if(rail){
            railVisitSnapshot(visit,leg,"pre_reconcile");
            reconcileClosedRailVisit(ride,leg,doors,railScan,visit);
        }
        Door selected=doors.stream().min(Comparator.comparingDouble(Door::distance).thenComparingLong(Door::vehicle)).orElse(null);
        railVisitSelection(visit,doors,selected,"before_owner_restriction");
        if(rail&&leg.railClosedApproach!=null){
            var owner=leg.railClosedApproach;
            railVisitFact(visit,"owner_restriction_entered",true);
            selected=doors.stream().filter(door->railVisitFilter(visit,sameRailDoor(owner.door,door)))
                    .min(Comparator.comparingDouble(Door::distance).thenComparingLong(Door::vehicle)).orElse(null);
        }
        railVisitSelection(visit,doors,selected,"after_owner_restriction");
        if(ferry){
            var prepared=leg.ferryPreparation;
            if(ferryContextMatches(ride,leg,prepared)&&prepared.support!=null&&!prepared.released)
                selected=doors.stream().filter(door->sameRailDoor(prepared.door,door))
                        .min(Comparator.comparingDouble(Door::distance).thenComparingLong(Door::vehicle)).orElse(null);
        }
        if(diagnostic){
            leg.diagnosticAt=now;leg.diagnosticSamples++;
            Map<String,Object> facts=new LinkedHashMap<>();facts.put("journey",ride.name);facts.put("sample",leg.diagnosticSamples);
            facts.put("client_tick",mc.level.getGameTime());facts.put("player",point(mc.player.position()));
            facts.put("origin_platform",Long.toString(leg.originPlatform));facts.put("destination_platform",Long.toString(leg.destinationPlatform));
            facts.put("route",Long.toString(leg.nativeRoute));facts.put("counts",List.of(counts[0],counts[1],counts[2],counts[3],counts[4],counts[5]));
            facts.put("counts_order",List.of("visible_vehicles","at_origin","matching_itinerary","open_stopped_fleet","native_door_boxes","platform_valid_boxes"));
            facts.put("fleet",fleetFacts);facts.put("doors",doorFacts);facts.put("selected",selected==null?"none":Long.toString(selected.vehicle));
            facts.put("on_ground",mc.player.onGround());facts.put("horizontal_collision",mc.player.horizontalCollision);
            facts.put("below_player",mc.level.getBlockState(mc.player.blockPosition().below()).toString());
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
        if(recenteringFerry)return false;
        if(selected==null){
            // A revalidated closed visit may guide only loaded support. It is
            // distinct from waiting at the origin without any current visit.
            if(rail&&guideClosedRailApproach(ride,leg,railScan,visit))return false;
            if(rail){
                railVisitSnapshot(visit,leg,"height_branch_before_original_clear");
                observeRailGuide(ride,leg,null,"invalidate_no_current_eligible_door",null,null,null);
                observeRailController(ride,leg,"selected_null_before_clear",controllerEvaluated,controllerRequested,controllerLocal);
                invalidateRailPath(leg);leg.railApproachDoor=null;leg.railApproachPlayer=null;leg.railRecovery=null;
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
                Vec3 anchor=Vec3.atBottomCenterOf(leg.origin.boarding());
                boolean heightLost=mc.player.getY()<anchor.y-.65;
                if(heightLost||!leg.railWaitDriftRecorded&&mc.player.position().distanceToSqr(anchor)>.25*.25){
                    leg.railWaitDriftRecorded=true;leg.railWaitHeightLost=heightLost;
                    leg.railForcedReason=heightLost?"platform_height_lost":"first_wait_drift";
                    var trigger=new LinkedHashMap<>(railClientPosture());trigger.put("validated_platform",point(anchor));
                    leg.railForcedClient=Map.copyOf(trigger);
                    if(heightLost)recordRailVisitFailure(ride,leg,visit,leg.railForcedClient);
                }else if(leg.railForcedReason==null&&!leg.railWaitPostureRecorded&&mc.player.isShiftKeyDown()&&mc.player.isCrouching()){
                    leg.railWaitPostureRecorded=true;leg.railForcedReason="client_wait_crouch_observed";
                    leg.railForcedClient=railClientPosture();
                }
                return false;
            }
            if(ferry){
                var prepared=leg.ferryPreparation;
                FerryVisitCandidate approach=null;
                if(ferryVisitScanMatches(ride,leg,ferryScan))
                    approach=prepared==null?ferryScan.nearestClosed:
                            ferryScan.preparation==prepared.sequence?ferryScan.current:null;
                if(approach!=null){
                    guideFerryPreparation(ride,leg,approach.door,false,approach.multiplier<=0?approach.multiplier:null);
                    return false;
                }
                if(prepared!=null&&prepared.released)resetFerryPreparation(ride,leg,"eligible_open_door_lost");
                else if(prepared!=null&&prepared.support==null){resetFerryPath(prepared);prepared.recovery=null;}
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
                return false;
            }
            if(!airMode(ride)||!guideAirApproach(ride,leg,null))stopWalking();
            return false;
        }
        if(rail){
            var prepared=leg.railPreparedWindow;
            if(prepared!=null){
                // A changed or merely absent candidate cannot authorize this
                // held body to enter. The original selection above must freshly
                // revalidate the same native door after its observed closure.
                if(!prepared.held||!prepared.closed||!sameRailDoor(prepared.door,selected))return false;
                recordRailPreparation(ride,leg,prepared,"fresh_same_door_revalidated",null);
                leg.railPreparedWindow=null;leg.railHeightChangingApproach=false;
                leg.railClosedApproach=null;
            }
            // Preserve the actual selected identity before any ordinary rail
            // input can enter that body; native admission still decides boarding.
            leg.vehicle=selected.vehicle;leg.nativeModel=selected.model;
            leg.door=Map.of("native_model",selected.model,"car",selected.car,"native_door_box",List.of(selected.box.minX,selected.box.minY,selected.box.minZ,selected.box.maxX,selected.box.maxY,selected.box.maxZ),"world_target",point(selected.target),"native_platform_validation",true);
            if(RailPassengerProtocolObservation.enabled())RailPassengerProtocolObservation.select(true,mc.player,
                    ride.ticket,ride.name,ride.legs.indexOf(leg)+1,selected.vehicle,selected.car,selected.model);
            if(leg.railClosedApproach!=null){
                // An opening which arrives before the closed approach has
                // established its held goal cannot grant an early release.
                guideRailApproach(ride,leg,selected,true,visit);return false;
            }
            if(!guideRailApproach(ride,leg,selected,visit))return false;
            setRailWaitingCrouch(false);
            // Let the genuine input/posture update release crouch before the
            // ordinary forward key can intersect an actual native doorway.
            if(mc.player.isShiftKeyDown()||mc.player.isCrouching()){stopWalking();return false;}
        }
        leg.vehicle=selected.vehicle;leg.nativeModel=selected.model;
        leg.door=Map.of("native_model",selected.model,"car",selected.car,"native_door_box",List.of(selected.box.minX,selected.box.minY,selected.box.minZ,selected.box.maxX,selected.box.maxY,selected.box.maxZ),"world_target",point(selected.target),"native_platform_validation",true);
        if(RailPassengerProtocolObservation.ferryEnabled()&&ride.filter.equals("FERRY"))
            RailPassengerProtocolObservation.select(true,mc.player,ride.ticket,ride.name,ride.legs.indexOf(leg)+1,
                    selected.vehicle,selected.car,selected.model);
        if(ferry&&!guideFerryPreparation(ride,leg,selected))return false;
        if(airMode(ride)){
            if(atAirDoorPad(selected.target)){
                leg.approachPath=List.of();leg.approachPoint=0;
            }else{
                if(!guideAirApproach(ride,leg,selected.target))stopWalking();
                return false;
            }
        }
        Vec3 delta=selected.target.subtract(mc.player.position());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
        if(rail)recordRailApproach(ride,leg,selected,"standing_forward_requested",railSupports());
        return false;
            }finally{endRailVisit(leg,visit);}
    }
    private record RailSupport(BlockPos block,AABB top,Vec3 center) {}
    /** Ferry preparation stays on ordinary loaded support until a fresh opening.
     * It never changes a native rider, packet, door, timer, platform or ticket. */
    private boolean ferryContextMatches(Ride ride,Leg leg,FerryPreparation prepared){
        return prepared!=null&&prepared.player==mc.player&&prepared.level==mc.level&&prepared.ticket!=null&&prepared.ticket.equals(ride.ticket)
                &&prepared.journey.equals(ride.name)&&prepared.leg==ride.legs.indexOf(leg)+1;
    }
    private void resetFerryPreparation(Ride ride,Leg leg,String reason){
        var prepared=leg.ferryPreparation;leg.ferryPreparation=null;
        if(prepared!=null){
            mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
            recordFerryPreparation(ride,leg,prepared,reason,null);
        }
    }
    private static void resetFerryPath(FerryPreparation prepared){
        prepared.path=List.of();prepared.point=0;prepared.from=null;prepared.plannedAt=0;prepared.pathReleased=false;
    }
    private boolean ferrySupportMatches(FerryPreparation prepared){
        if(mc.player!=prepared.player||mc.level==null||mc.level!=prepared.level||prepared.support==null||prepared.goal==null||!mc.player.onGround())return false;
        var body=mc.player.getBoundingBox();
        return prepared.goal.subtract(mc.player.position()).horizontalDistanceSqr()<.01
                &&Math.abs(prepared.goal.y-mc.player.getY())<.02
                &&railSupports().stream().anyMatch(s->s.block.equals(prepared.support.block)&&s.top.equals(prepared.support.top)
                        &&body.minX>=s.top.minX+1e-5&&body.maxX<=s.top.maxX-1e-5
                        &&body.minZ>=s.top.minZ+1e-5&&body.maxZ<=s.top.maxZ-1e-5);
    }
    private boolean holdFerryPreparation(Ride ride,Leg leg){
        var prepared=leg.ferryPreparation;
        if(prepared==null||prepared.support==null||prepared.released)return false;
        if(!ferryContextMatches(ride,leg,prepared)||!ferrySupportMatches(prepared)){
            resetFerryPreparation(ride,leg,"held_support_or_context_invalidated");return false;
        }
        mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
        if(!atAirDoorPad(prepared.door.target)){
            prepared.held=false;
            if(!ferryRecenteringGoalValid(prepared)){
                resetFerryPreparation(ride,leg,"entry_pad_or_goal_invalidated");return false;
            }
            if(!prepared.recentering){
                prepared.recentering=true;recordFerryPreparation(ride,leg,prepared,"same_goal_entry_pad_recentering",null);
            }
            if(mc.player.isShiftKeyDown()&&mc.player.isCrouching()){
                var delta=prepared.goal.subtract(mc.player.position());
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
                mc.options.keyUp.setDown(true);
            }
            return true;
        }
        prepared.held=mc.player.isShiftKeyDown()&&mc.player.isCrouching()
                &&!mc.options.keyUp.isDown()&&!mc.options.keyJump.isDown();
        if(prepared.recentering){
            prepared.recentering=false;recordFerryPreparation(ride,leg,prepared,"actual_entry_pad_restored",null);
        }
        if(prepared.held&&!prepared.heldRecorded){
            prepared.heldRecorded=true;recordFerryPreparation(ride,leg,prepared,"actual_crouched_hold",null);
        }
        return false;
    }
    /** Recenter only horizontal drift on the same full support toward its original goal. */
    private boolean ferryRecenteringGoalValid(FerryPreparation prepared){
        var goal=prepared.goal;var door=prepared.door.target;var top=prepared.support.top;
        var delta=goal.subtract(mc.player.position());var body=mc.player.getBoundingBox();
        return mc.level.getBlockState(mc.player.blockPosition().below()).getBlock() instanceof org.mtr.block.PlatformHelper
                &&Math.abs(mc.player.getY()-door.y)<.65
                &&new Vec3(mc.player.getX(),door.y,mc.player.getZ()).distanceToSqr(door)>1.8*1.8
                &&Math.abs(goal.y-door.y)<.65&&Math.abs(goal.y-top.maxY)<.02
                &&new Vec3(goal.x,door.y,goal.z).distanceToSqr(door)<=1.8*1.8
                &&body.minX+delta.x>=top.minX+1e-5&&body.maxX+delta.x<=top.maxX-1e-5
                &&body.minZ+delta.z>=top.minZ+1e-5&&body.maxZ+delta.z<=top.maxZ-1e-5
                &&BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,goal,mc.player.getBbWidth(),mc.player.getBbHeight())
                &&mc.level.getBlockState(BlockPos.containing(goal.add(0,-1e-5,0))).getBlock() instanceof org.mtr.block.PlatformHelper;
    }
    /** Called by the unchanged non-open branch; no candidate is added to its eligible-door list. */
    private void observePreparedFerryClosure(Ride ride,Leg leg,VehicleExtension vehicle){
        var scan=leg.ferryVisitScan;
        if(!ferryVisitScanMatches(ride,leg,scan)||!scan.collecting||Thread.currentThread()!=scan.thread)return;
        var extra=vehicle.vehicleExtraData;
        if(extra.getThisPlatformId()!=leg.originPlatform||extra.getNextPlatformId()!=leg.destinationPlatform
                ||extra.getThisRouteId()!=leg.nativeRoute&&extra.getNextRouteId()!=leg.nativeRoute
                ||vehicle.isMoving()||ride.charter&&vehicle.getId()!=ride.charterAircraft)return;
        double multiplier=extra.getDoorMultiplier();
        var cars=vehicle.getVehicleCarsAndPositions();
        for(int index=0;index<cars.size();index++){
            var pair=cars.get(index);var poses=new ObjectArrayList<PositionAndRotation>();int sign=vehicle.getReversed()?-1:1;
            for(var bogie:pair.right()){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
            var pose=new PositionAndRotation(poses,pair.left(),vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending);
            final int car=index;
            CustomResourceLoader.getVehicleById(vehicle.getTransportMode(),pair.left().getVehicleId(),resource->{
                if(!scan.collecting||Thread.currentThread()!=scan.thread||!ferryVisitScanMatches(ride,leg,scan))return;
                var model=resource.left();if(!model.getId().equals(pair.left().getVehicleId()))return;
                var cache=model.getCachedVehicleResource(car,cars.size());if(cache==null)return;
                for(AABB box:cache.doorways){
                    Vec3 local=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2);
                    Vec3 target=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                    double distance=mc.player.position().distanceToSqr(target);
                    if(distance<=64*64&&Math.abs(target.y-mc.player.getY())<=2
                            &&RenderVehicleHelper.canOpenDoors(box,pose,ignored->{}))
                        scan.accept(new FerryVisitCandidate(new Door(vehicle.getId(),model.getId(),car,box,target,distance),multiplier));
                }
            });
        }
    }
    private boolean ferryVisitScanMatches(Ride ride,Leg leg,FerryVisitScan scan){
        return scan!=null&&scan.player==mc.player&&scan.level==mc.level&&scan.ticket!=null&&scan.ticket.equals(ride.ticket)
                &&scan.journey.equals(ride.name)&&scan.leg==ride.legs.indexOf(leg)+1;
    }
    private void recordFerryVisitClosure(Ride ride,Leg leg,FerryPreparation prepared,double multiplier){
        if(!ferryContextMatches(ride,leg,prepared)||prepared.closed||prepared.released||multiplier>0)return;
        prepared.closed=true;recordFerryPreparation(ride,leg,prepared,"positive_same_vehicle_closure",multiplier);
    }
    /** A preparation belongs to this stopped origin visit, not a later rotation of its native ID. */
    private void reconcileFerryVisit(Ride ride,Leg leg,List<Door> doors,FerryVisitScan scan){
        var prepared=leg.ferryPreparation;if(prepared==null)return;
        if(!ferryContextMatches(ride,leg,prepared)||!ferryVisitScanMatches(ride,leg,scan)||scan.preparation!=prepared.sequence){
            resetFerryPreparation(ride,leg,"current_visit_context_invalidated");return;
        }
        boolean eligible=doors.stream().anyMatch(door->sameRailDoor(prepared.door,door));
        if(!eligible&&scan.current==null){
            resetFerryPreparation(ride,leg,"current_origin_visit_not_revalidated");return;
        }
        if(prepared.openingObserved&&!eligible){
            resetFerryPreparation(ride,leg,"current_eligible_opening_ended");return;
        }
        if(scan.current!=null&&scan.current.multiplier<=0)
            recordFerryVisitClosure(ride,leg,prepared,scan.current.multiplier);
        if(eligible&&prepared.closed&&!prepared.openingObserved){
            prepared.openingObserved=true;
            recordFerryPreparation(ride,leg,prepared,"actual_current_visit_opening_observed",null);
        }
    }
    private boolean releaseFerryEntry(Ride ride,Leg leg,FerryPreparation prepared){
        mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(false);
        if(!prepared.entering){
            if(!ferrySupportMatches(prepared)){resetFerryPreparation(ride,leg,"support_lost_before_standing_release");return false;}
            if(mc.player.isShiftKeyDown()||mc.player.isCrouching()||mc.options.keyShift.isDown())return false;
            prepared.entering=true;recordFerryPreparation(ride,leg,prepared,"actual_standing_release",null);
        }
        boolean standing=!mc.player.isShiftKeyDown()&&!mc.player.isCrouching()&&!mc.options.keyShift.isDown();
        if(standing&&Math.abs(mc.player.getY()-prepared.door.target.y)<.65
                &&new Vec3(mc.player.getX(),prepared.door.target.y,mc.player.getZ()).distanceToSqr(prepared.door.target)<=1.8*1.8)return true;
        resetFerryPreparation(ride,leg,"entry_pad_or_posture_invalidated");return false;
    }
    private boolean guideFerryPreparation(Ride ride,Leg leg,Door door){
        return guideFerryPreparation(ride,leg,door,true,null);
    }
    private boolean guideFerryPreparation(Ride ride,Leg leg,Door door,boolean currentEligible,Double closedMultiplier){
        var prepared=leg.ferryPreparation;
        if(!ferryContextMatches(ride,leg,prepared)||!sameRailDoor(prepared.door,door)){
            resetFerryPreparation(ride,leg,"selected_door_or_context_changed");
            prepared=new FerryPreparation(++leg.ferryPreparationSequence,ride,ride.legs.indexOf(leg)+1,mc.player,mc.level,door);
            leg.ferryPreparation=prepared;
        }
        if(closedMultiplier!=null&&closedMultiplier<=0)recordFerryVisitClosure(ride,leg,prepared,closedMultiplier);
        // Only the original three-argument caller has passed the complete open-door selector.
        // The non-open visit branch may approach support, but cannot release or enter.
        if(prepared.released&&!currentEligible)return false;
        if(prepared.released)return releaseFerryEntry(ride,leg,prepared);
        if(prepared.support!=null){
            if(!currentEligible||!prepared.openingObserved)return false;
            if(!prepared.held||!prepared.closed)return false;
            prepared.released=true;recordFerryPreparation(ride,leg,prepared,"fresh_same_door_revalidated",null);
            return releaseFerryEntry(ride,leg,prepared);
        }
        var supports=railSupports();var body=mc.player.getBoundingBox();
        var centerFloor=BlockPos.containing(mc.player.position().add(0,-1e-5,0));
        boolean supported=supports.stream().anyMatch(s->s.block.equals(centerFloor)
                &&mc.player.getX()>=s.top.minX&&mc.player.getX()<=s.top.maxX
                &&mc.player.getZ()>=s.top.minZ&&mc.player.getZ()<=s.top.maxZ);
        boolean firm=supports.stream().anyMatch(s->body.minX>=s.top.minX+1e-5&&body.maxX<=s.top.maxX-1e-5
                &&body.minZ>=s.top.minZ+1e-5&&body.maxZ<=s.top.maxZ-1e-5);
        boolean standing=!mc.player.isShiftKeyDown()&&!mc.player.isCrouching()&&!mc.options.keyShift.isDown();
        mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
        if(!prepared.path.isEmpty()&&(prepared.point>=prepared.path.size()
                ||!onRailApproachSegment(mc.player.position(),prepared.from,prepared.path.get(prepared.point))))resetFerryPath(prepared);
        if((!prepared.pathReleased||!standing)&&(prepared.recovery!=null||!firm)){
            setRailWaitingCrouch(true);
            if(!mc.player.onGround()||!mc.player.isShiftKeyDown()||!mc.player.isCrouching())return false;
            resetFerryPath(prepared);
            if(prepared.recovery==null){if(supports.isEmpty())return false;prepared.recovery=supports.getFirst();}
            var expected=prepared.recovery;
            var original=supports.stream().filter(s->s.block.equals(expected.block)&&s.top.equals(expected.top)).findFirst().orElse(null);
            if(original==null){prepared.recovery=null;return false;}
            var delta=original.center.subtract(mc.player.position());
            boolean centered=delta.horizontalDistanceSqr()<.01&&Math.abs(delta.y)<.02
                    &&body.minX>=original.top.minX+1e-5&&body.maxX<=original.top.maxX-1e-5
                    &&body.minZ>=original.top.minZ+1e-5&&body.maxZ<=original.top.maxZ-1e-5;
            if(!centered){
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
                mc.options.keyUp.setDown(true);return false;
            }
            prepared.recovery=null;
        }
        long now=System.nanoTime();
        if(prepared.path.isEmpty()){
            if(!mc.player.onGround()||!firm){setRailWaitingCrouch(true);return false;}
            if(prepared.plannedAt==0||now-prepared.plannedAt>=1_000_000_000L){
                prepared.plannedAt=now;
                prepared.path=BoardingApproachPath.find(mc.level,mc.level::hasChunkAt,mc.player.position(),door.target,
                        mc.player.getBbWidth(),mc.player.getBbHeight(),s->s.getBlock() instanceof org.mtr.block.PlatformHelper).orElse(List.of());
                prepared.point=0;prepared.from=mc.player.position();
                if(!prepared.path.isEmpty())prepared.goal=prepared.path.getLast();
            }
            if(prepared.path.isEmpty()){setRailWaitingCrouch(true);return false;}
        }
        var point=prepared.path.get(prepared.point);var goal=prepared.path.getLast();
        if(!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,point,mc.player.getBbWidth(),mc.player.getBbHeight())
                ||!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,goal,mc.player.getBbWidth(),mc.player.getBbHeight())){
            resetFerryPath(prepared);setRailWaitingCrouch(true);return false;
        }
        if(!prepared.pathReleased||!standing){
            if(!firm||!mc.player.onGround()){resetFerryPath(prepared);setRailWaitingCrouch(true);return false;}
            prepared.pathReleased=true;setRailWaitingCrouch(false);
            if(mc.player.isShiftKeyDown()||mc.player.isCrouching()||mc.options.keyShift.isDown())return false;
        }
        if(supported&&atAirDoorPad(door.target)&&firm&&mc.player.onGround()
                &&goal.subtract(mc.player.position()).horizontalDistanceSqr()<.01&&Math.abs(goal.y-mc.player.getY())<.02){
            var support=supports.stream().filter(s->body.minX>=s.top.minX+1e-5&&body.maxX<=s.top.maxX-1e-5
                    &&body.minZ>=s.top.minZ+1e-5&&body.maxZ<=s.top.maxZ-1e-5).findFirst().orElse(null);
            if(support!=null){
                prepared.goal=goal;prepared.support=support;resetFerryPath(prepared);
                mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
                recordFerryPreparation(ride,leg,prepared,"supported_goal_prepared",null);return false;
            }
        }
        while(prepared.point<prepared.path.size()){
            point=prepared.path.get(prepared.point);var delta=point.subtract(mc.player.position());
            boolean last=prepared.point==prepared.path.size()-1;
            if(!last&&delta.horizontalDistanceSqr()<.01&&Math.abs(delta.y)<.02){
                prepared.from=point;prepared.point++;continue;
            }
            if(last&&delta.horizontalDistanceSqr()<1e-8&&Math.abs(delta.y)<.02
                    ||!onRailApproachSegment(mc.player.position(),prepared.from,point)
                    ||!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,point,mc.player.getBbWidth(),mc.player.getBbHeight())){
                resetFerryPath(prepared);setRailWaitingCrouch(true);return false;
            }
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
            mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
            return false;
        }
        return false;
    }
    private void recordFerryPreparation(Ride ride,Leg leg,FerryPreparation prepared,String phase,Double multiplier){
        var facts=new LinkedHashMap<String,Object>();
        facts.put("schema",1);facts.put("phase",phase);facts.put("preparation",prepared.sequence);
        facts.put("journey",prepared.journey);facts.put("leg",prepared.leg);facts.put("ticket",prepared.ticket.toString());
        facts.put("owner",prepared.player.getUUID().toString());facts.put("same_current_actor",prepared.player==mc.player);facts.put("same_current_world",prepared.level==mc.level);
        facts.put("observation_nanos",Long.toString(System.nanoTime()));
        if(mc.level!=null)facts.put("client_tick",mc.level.getGameTime());
        if(mc.player==prepared.player){
            facts.put("actual_position",point(mc.player.position()));
            facts.put("actual_crouching",mc.player.isCrouching());facts.put("actual_shift",mc.player.isShiftKeyDown());
        }
        facts.put("native_vehicle",Long.toString(prepared.door.vehicle));facts.put("native_model",prepared.door.model);facts.put("car",prepared.door.car);
        facts.put("native_route",Long.toString(leg.nativeRoute));facts.put("origin_platform",Long.toString(leg.originPlatform));
        facts.put("native_door_box",List.of(prepared.door.box.minX,prepared.door.box.minY,prepared.door.box.minZ,prepared.door.box.maxX,prepared.door.box.maxY,prepared.door.box.maxZ));
        facts.put("world_target",point(prepared.door.target));if(prepared.goal!=null)facts.put("platform_goal",point(prepared.goal));
        facts.put("crouched_hold_observed",prepared.held);facts.put("positive_closure_observed",prepared.closed);
        facts.put("current_visit_opening_observed",prepared.openingObserved);
        facts.put("retained_prepared_support",prepared.support!=null);
        facts.put("fresh_window_released",prepared.released);facts.put("actual_standing_release",prepared.entering);
        if(multiplier!=null)facts.put("observed_door_multiplier",multiplier);
        if(prepared.support!=null){
            facts.put("retained_support_block",List.of(prepared.support.block.getX(),prepared.support.block.getY(),prepared.support.block.getZ()));
            var top=prepared.support.top;facts.put("retained_collision_top",List.of(top.minX,top.minY,top.minZ,top.maxX,top.maxY,top.maxZ));
        }
        var safe=Map.copyOf(facts);leg.ferryPreparationEvents++;
        if(leg.ferryPreparationHistory.size()==8)leg.ferryPreparationHistory.removeFirst();
        leg.ferryPreparationHistory.addLast(safe);
        h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_fresh_ferry_window",Map.of(
                "schema",1,"history_limit",8,"events_total",leg.ferryPreparationEvents,"events_omitted",Math.max(0,leg.ferryPreparationEvents-8),
                "history",List.copyOf(leg.ferryPreparationHistory),
                "scope","Last eight FERRY-only preparation transitions; actual same-stop closed/open visit evidence is separate from full support and posture. Non-open candidates only guide supported approach; entry requires the unchanged current eligible-door list. Local attachment is not authority admission; native clocks, timers, guards and deadlines are unchanged."));
        if(leg.ferryPreparationEvents<=8)LOG.info("HG_FERRY_FRESH_OPENING {}",new com.google.gson.Gson().toJson(safe));
    }
    /** Native client entry can precede its ordinary position packet. Finish a
     * small real walking input inside that same car, then wait for the original
     * authoritative rider check. No packet, rider or timer state is assigned. */
    private void continueRailRiderInput(Ride ride,Leg leg,RailBoardingControllerObservation.Frame frame){
        var trace=RailBoardingControllerObservation.riderBegin(railControllerObservation,frame);
        boolean returned=false;
        try{
        stopWalking();
        var door=leg.railApproachDoor;
        if(mc.player==null||mc.level==null||mc.screen!=null||door==null||door.vehicle!=leg.vehicle
                ||leg.railApproachPlayer!=mc.player){returned=RailBoardingControllerObservation.riderReturn(trace,1);return;}
        if(leg.railRiderInputDoor==null){leg.railRiderInputDoor=door;leg.railRiderInputPlayer=mc.player;}
        if(leg.railRiderInputPlayer!=mc.player||!sameRailDoor(leg.railRiderInputDoor,door)){returned=RailBoardingControllerObservation.riderReturn(trace,2);return;}
        RailBoardingControllerObservation.riderAttempt(trace,0);
        var riding=VehicleRidingMovement.getRidingVehicleCarNumberAndOffset(RailBoardingControllerObservation.riderRequested(trace,leg.vehicle));
        RailBoardingControllerObservation.riderTest(trace,0,riding==null);
        if(riding==null||(RailBoardingControllerObservation.riderAttempt(trace,1)&&RailBoardingControllerObservation.riderTest(trace,1,RailBoardingControllerObservation.riderCar(trace,riding.leftInt())!=door.car))
                ||(RailBoardingControllerObservation.riderAttempt(trace,2)&&RailBoardingControllerObservation.riderTest(trace,2,riding.right()==null))
                ||(RailBoardingControllerObservation.riderAttempt(trace,3)&&RailBoardingControllerObservation.riderTest(trace,3,riding.right().left()==null))){returned=RailBoardingControllerObservation.riderReturn(trace,3);return;}
        RailBoardingControllerObservation.riderAttempt(trace,4);
        Vec3 local=riding.right().left();
        RailBoardingControllerObservation.riderTest(trace,4,local==null);
        if((RailBoardingControllerObservation.riderAttempt(trace,5)&&!RailBoardingControllerObservation.riderTest(trace,5,Double.isFinite(RailBoardingControllerObservation.riderNumber(trace,0,local.x))))
                ||(RailBoardingControllerObservation.riderAttempt(trace,6)&&!RailBoardingControllerObservation.riderTest(trace,6,Double.isFinite(RailBoardingControllerObservation.riderNumber(trace,1,local.y))))
                ||(RailBoardingControllerObservation.riderAttempt(trace,7)&&!RailBoardingControllerObservation.riderTest(trace,7,Double.isFinite(RailBoardingControllerObservation.riderNumber(trace,2,local.z))))){returned=RailBoardingControllerObservation.riderReturn(trace,4);return;}
        RailBoardingControllerObservation.riderFinite(trace);
        recordRailRiderInput(ride,leg,"client_riding_unacknowledged",local,null);
        if(leg.railRiderInputDone){returned=RailBoardingControllerObservation.riderReturn(trace,5);return;}
        if(leg.railRiderInputStart!=null&&Math.abs(mc.player.zza)>.5
                &&local.subtract(leg.railRiderInputStart).horizontalDistanceSqr()>1e-8){
            leg.railRiderInputDone=true;
            recordRailRiderInput(ride,leg,"native_relative_motion_observed",local,null);{returned=RailBoardingControllerObservation.riderReturn(trace,6);return;}
        }
        if(leg.railRiderInputRequests>=32){
            leg.railRiderInputDone=true;
            recordRailRiderInput(ride,leg,"ordinary_input_bound_reached",local,null);{returned=RailBoardingControllerObservation.riderReturn(trace,7);return;}
        }
        setRailWaitingCrouch(false);
        if(mc.player.isShiftKeyDown()||mc.player.isCrouching()||mc.options.keyShift.isDown()){returned=RailBoardingControllerObservation.riderReturn(trace,8);return;}
        var bodies=MinecraftClientData.getInstance().vehicles.stream().filter(v->v.getId()==leg.vehicle).limit(2).toList();
        if(bodies.size()!=1){returned=RailBoardingControllerObservation.riderReturn(trace,9);return;}
        var vehicle=bodies.getFirst();var cars=vehicle.getVehicleCarsAndPositions();
        if(door.car<0||door.car>=cars.size()||cars.size()>32){returned=RailBoardingControllerObservation.riderReturn(trace,10);return;}
        var pair=cars.get(door.car);
        if(!pair.left().getVehicleId().equals(door.model)){returned=RailBoardingControllerObservation.riderReturn(trace,11);return;}
        var poses=new ObjectArrayList<PositionAndRotation>();int sign=vehicle.getReversed()?-1:1;
        for(var bogie:pair.right()){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
            poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
        var pose=new PositionAndRotation(poses,pair.left(),vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending);
        List<Vec3> targets=new ArrayList<>();
        CustomResourceLoader.getVehicleById(vehicle.getTransportMode(),door.model,resource->{
            var model=resource.left();if(!model.getId().equals(door.model))return;
            var cache=model.getCachedVehicleResource(door.car,cars.size());
            if(cache==null||!cache.doorways.contains(door.box)||cache.floors.size()>32)return;
            double half=mc.player.getBbWidth()/2.0+1e-4;
            if(!Double.isFinite(half)||half<=0||half>1)return;
            for(var floor:cache.floors){
                double minX=floor.minX+half,maxX=floor.maxX-half,minZ=floor.minZ+half,maxZ=floor.maxZ-half;
                if(minX>=maxX||minZ>=maxZ)continue;
                var inside=new Vec3(Math.clamp(local.x,minX,maxX),local.y,Math.clamp(local.z,minZ,maxZ));
                if(inside.subtract(local).horizontalDistanceSqr()<1e-8){
                    for(var candidate:List.of(inside.add(.25,0,0),inside.add(-.25,0,0),inside.add(0,0,.25),inside.add(0,0,-.25)))
                        if(candidate.x>=minX&&candidate.x<=maxX&&candidate.z>=minZ&&candidate.z<=maxZ
                                &&railFloorSegment(cache.floors,floor,local,candidate))targets.add(candidate);
                }else if(inside.subtract(local).horizontalDistanceSqr()<=.5*.5
                        &&railFloorSegment(cache.floors,floor,local,inside))targets.add(inside);
            }
        });
        var target=targets.stream().min(Comparator.comparingDouble((Vec3 v)->v.distanceToSqr(local))
                .thenComparingDouble(Vec3::x).thenComparingDouble(Vec3::z)).orElse(null);
        if(target==null){returned=RailBoardingControllerObservation.riderReturn(trace,12);return;}
        var worldTarget=pose.transformForwards(target,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
        var worldLocal=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
        var delta=worldTarget.subtract(worldLocal);
        if(!Double.isFinite(delta.x)||!Double.isFinite(delta.z)||delta.horizontalDistanceSqr()<1e-8
                ||delta.horizontalDistanceSqr()>.5*.5+1e-8){returned=RailBoardingControllerObservation.riderReturn(trace,13);return;}
        if(leg.railRiderInputStart==null)leg.railRiderInputStart=local;
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(false);leg.railRiderInputRequests++;
        RailBoardingControllerObservation.riderForward(trace);
        recordRailRiderInput(ride,leg,"ordinary_native_rider_input_requested",local,target);
        returned=true;
        }finally{RailBoardingControllerObservation.riderEnd(trace,returned);}
    }
    /** Native entry may leave the center on a narrow doorway floor. The goal
     * keeps the original full-body inset, while the center must cross only the
     * exact union of this car's existing floors at the same native top. This
     * does not assert full-footprint support at the already-admitted start. */
    private static boolean railFloorSegment(Iterable<AABB> floors,AABB goalFloor,Vec3 from,Vec3 to){
        if(from.y!=to.y||!RenderVehicleHelper.boxContains(goalFloor,to.x,to.y,to.z))return false;
        var intervals=new ArrayList<double[]>();boolean startSupported=false;int scanned=0;
        double dx=to.x-from.x,dz=to.z-from.z;
        for(var floor:floors){
            if(++scanned>32)return false;
            if(floor.maxY!=goalFloor.maxY||!Double.isFinite(floor.minX)||!Double.isFinite(floor.maxX)
                    ||!Double.isFinite(floor.minZ)||!Double.isFinite(floor.maxZ)
                    ||floor.minX>=floor.maxX||floor.minZ>=floor.maxZ
                    ||!RenderVehicleHelper.boxContains(floor,(floor.minX+floor.maxX)/2,from.y,(floor.minZ+floor.maxZ)/2))continue;
            if(RenderVehicleHelper.boxContains(floor,from.x,from.y,from.z))startSupported=true;
            double enter=0,leave=1;
            for(int axis=0;axis<2;axis++){
                double start=axis==0?from.x:from.z,delta=axis==0?dx:dz;
                double min=axis==0?floor.minX:floor.minZ,max=axis==0?floor.maxX:floor.maxZ;
                if(delta==0){if(start<min||start>max){enter=1;leave=0;break;}}
                else{
                    double a=(min-start)/delta,b=(max-start)/delta;
                    enter=Math.max(enter,Math.min(a,b));leave=Math.min(leave,Math.max(a,b));
                }
            }
            if(enter<=leave)intervals.add(new double[]{enter,leave});
        }
        if(!startSupported)return false;
        intervals.sort(Comparator.comparingDouble(value->value[0]));double covered=0;
        for(var interval:intervals){
            if(interval[0]>covered)return false; // Never bridge a gap or take a bounding hull.
            covered=Math.max(covered,interval[1]);if(covered>=1)return true;
        }
        return false;
    }
    private void recordRailRiderInput(Ride ride,Leg leg,String phase,Vec3 local,Vec3 target){
        if(leg.railRiderInputEvents.containsKey(phase))return;
        var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("journey",ride.name);
        row.put("ticket",ride.ticket.toString());row.put("native_vehicle",Long.toString(leg.vehicle));
        row.put("car",leg.railRiderInputDoor==null?-1:leg.railRiderInputDoor.car);
        row.put("native_model",leg.nativeModel);row.put("selected_native_door",leg.door);
        row.put("client_posture",railClientPosture());row.put("ordinary_input_requests",leg.railRiderInputRequests);
        row.put("actual_forward_input",mc.player==null?0:mc.player.zza);
        row.put("native_relative_position",local==null?List.of():point(local));
        row.put("native_floor_target",target==null?List.of():point(target));
        row.put("last_authoritative_riding_vehicle",leg.nativeReading==null?"":leg.nativeReading.ridingVehicle());
        leg.railRiderInputEvents.put(phase,Map.copyOf(row));
        h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_rail_rider_input",Map.of(
                "schema",1,"input_request_limit",32,"event_limit",5,"events",Map.copyOf(leg.railRiderInputEvents),
                "scope","Ordinary keys after actual native client entry; original server admission and frozen timetable remain mandatory"));
        LOG.info("HG_NATIVE_RAIL_RIDER_INPUT {}",new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row));
    }
    private boolean railClosedContextMatches(Ride ride,Leg leg,RailClosedApproach owner){
        return owner!=null&&owner.player==mc.player&&owner.level==mc.level&&owner.ticket!=null&&owner.ticket.equals(ride.ticket)
                &&owner.journey.equals(ride.name)&&owner.leg==ride.legs.indexOf(leg)+1;
    }
    private boolean railClosedScanMatches(Ride ride,Leg leg,RailClosedVisitScan scan){
        return scan!=null&&scan.player==mc.player&&scan.level==mc.level&&scan.ticket!=null&&scan.ticket.equals(ride.ticket)
                &&scan.journey.equals(ride.name)&&scan.leg==ride.legs.indexOf(leg)+1;
    }
    /** No candidate from this branch is appended to the original eligible-open list. */
    private void observeClosedRailVisit(Ride ride,Leg leg,VehicleExtension vehicle,Map<String,Object> visitFleet,RailVisitTrace visit){
        var scan=leg.railClosedVisitScan;
        if(!railVisitBoolean(visit,visitFleet,"closed_scan_context",railClosedScanMatches(ride,leg,scan))||!railVisitBoolean(visit,visitFleet,"closed_collecting",scan.collecting)||railVisitBoolean(visit,visitFleet,"closed_wrong_thread",Thread.currentThread()!=scan.thread)){railVisitPut(visit,visitFleet,"closed_return","scan_gate");return;}
        var extra=vehicle.vehicleExtraData;
        if(railVisitLong(visit,visitFleet,"closed_origin_return",extra.getThisPlatformId())!=leg.originPlatform||railVisitLong(visit,visitFleet,"closed_destination_return",extra.getNextPlatformId())!=leg.destinationPlatform
                ||railVisitLong(visit,visitFleet,"closed_this_route_return",extra.getThisRouteId())!=leg.nativeRoute&&railVisitLong(visit,visitFleet,"closed_next_route_return",extra.getNextRouteId())!=leg.nativeRoute
                ||railVisitBoolean(visit,visitFleet,"closed_moving_return",vehicle.isMoving())||!(railVisitNumber(visit,visitFleet,"closed_multiplier_return",extra.getDoorMultiplier())<=0)){railVisitPut(visit,visitFleet,"closed_return","itinerary_motion_multiplier_gate");return;}
        var cars=vehicle.getVehicleCarsAndPositions();
        for(int index=0;index<cars.size();index++){
            var pair=cars.get(index);var poses=new ObjectArrayList<PositionAndRotation>();int sign=vehicle.getReversed()?-1:1;
            for(var bogie:pair.right()){var a=bogie.positionAndTiltAngle1();var b=bogie.positionAndTiltAngle2();
                poses.add(new PositionAndRotation(a.position(),b.position(),a.tiltAngle()*sign,b.tiltAngle()*sign,true));}
            var pose=new PositionAndRotation(poses,pair.left(),vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending);
            final int car=index;
            var visitResource=railVisitRow(visit,false,"closed_resource_request",car,visitFleet);
            CustomResourceLoader.getVehicleById(vehicle.getTransportMode(),railVisitString(visit,visitResource,"requested_model",pair.left().getVehicleId()),resource->{
                var visitCallback=railVisitCallback(visit,visitResource);
                if(!railVisitBoolean(visit,visitCallback,"collecting_return",scan.collecting)||railVisitBoolean(visit,visitCallback,"wrong_thread_return",Thread.currentThread()!=scan.thread)||!railVisitBoolean(visit,visitCallback,"context_return",railClosedScanMatches(ride,leg,scan))){railVisitCallbackReturn(visit,visitCallback,"scan_gate");return;}
                var model=resource.left();if(!railVisitString(visit,visitCallback,"model_return",model.getId()).equals(railVisitString(visit,visitCallback,"compared_model",pair.left().getVehicleId()))){railVisitCallbackReturn(visit,visitCallback,"model_mismatch");return;}
                var cache=model.getCachedVehicleResource(car,cars.size());if(railVisitBoolean(visit,visitCallback,"cache_absent",cache==null)){railVisitCallbackReturn(visit,visitCallback,"cache_absent");return;}
                for(AABB box:cache.doorways){
                    var visitDoor=railVisitRow(visit,false,"closed_door",car,visitFleet);
                    Vec3 local=new Vec3((box.minX+box.maxX)/2,box.minY+.05,(box.minZ+box.maxZ)/2);
                    Vec3 target=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);
                    double distance=mc.player.position().distanceToSqr(target);
                    railVisitGeometry(visit,visitDoor,box,target,distance);
                    if(railVisitBoolean(visit,visitDoor,"distance_ok",distance<=64*64)&&railVisitNumber(visit,visitDoor,"vertical_return",Math.abs(target.y-mc.player.getY()))<=2
                            &&railVisitBoolean(visit,visitDoor,"platform_return",RenderVehicleHelper.canOpenDoors(box,pose,ignored->{})))
                        scan.accept(railVisitDoor(visit,visitFleet,visitDoor,"closed_candidate",new Door(vehicle.getId(),model.getId(),car,box,target,distance)),visit,visitDoor);
                }
                railVisitCallbackReturn(visit,visitCallback,"normal_end");
            });
            railVisitPut(visit,visitResource,"request_returned",true);
        }
        railVisitPut(visit,visitFleet,"closed_return","scan_returned");
    }
    private void resetClosedRailApproach(Leg leg,String reason,RailVisitTrace visit){
        var owner=leg.railClosedApproach;leg.railClosedApproach=null;if(owner==null)return;
        railVisitReset(leg,owner,reason,visit);
        if(owner.prepared!=null&&leg.railPreparedWindow==owner.prepared)leg.railPreparedWindow=null;
        invalidateRailPath(leg);leg.railApproachDoor=null;leg.railApproachPlayer=null;leg.railRecovery=null;
        mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
    }
    private void reconcileClosedRailVisit(Ride ride,Leg leg,List<Door> doors,RailClosedVisitScan scan,RailVisitTrace visit){
        var owner=leg.railClosedApproach;if(railVisitFact(visit,"reconcile_owner_absent",owner==null))return;
        if(!railVisitFact(visit,"reconcile_context",railClosedContextMatches(ride,leg,owner))||!railVisitFact(visit,"reconcile_scan_context",railClosedScanMatches(ride,leg,scan))||railVisitFact(visit,"reconcile_owner_changed",scan.owner!=owner)
                ||railVisitFact(visit,"reconcile_current_absent",scan.current==null)&&railVisitFact(visit,"reconcile_no_open_same_door",doors.stream().noneMatch(door->sameRailDoor(owner.door,door)))){
            resetClosedRailApproach(leg,"reconcile_current_visit_gate",visit);return;
        }
        if(owner.prepared!=null&&leg.railPreparedWindow!=owner.prepared)owner.prepared=null;
    }
    /** Returns whether this callback has a current closed approach, never entry permission. */
    private boolean guideClosedRailApproach(Ride ride,Leg leg,RailClosedVisitScan scan,RailVisitTrace visit){
        if(!railVisitFact(visit,"closed_guide_scan_context",railClosedScanMatches(ride,leg,scan)))return railVisitClosedReturn(visit,"invalid_scan",false);
        var owner=leg.railClosedApproach;
        Door door=railVisitFact(visit,"closed_guide_owner_absent",owner==null)?scan.nearest:railVisitFact(visit,"closed_guide_same_scan_owner",scan.owner==owner)?scan.current:null;
        if(door==null)return railVisitClosedReturn(visit,"no_candidate",false);
        if(owner==null){
            // Do not replace a preparation obtained from the original open path.
            if(leg.railPreparedWindow!=null)return railVisitClosedReturn(visit,"legacy_prepared_window",false);
            owner=new RailClosedApproach(ride,leg,mc.player,mc.level,door);leg.railClosedApproach=owner;
        }
        if(!railVisitFact(visit,"closed_guide_owner_context",railClosedContextMatches(ride,leg,owner))||!railVisitFact(visit,"closed_guide_same_door",sameRailDoor(owner.door,door)))return railVisitClosedReturn(visit,"context_or_door_mismatch",false);
        if(leg.railPreparedWindow!=null){
            mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
        }else railVisitFact(visit,"closed_inner_guide_return",guideRailApproach(ride,leg,door,true,visit));
        return railVisitClosedReturn(visit,"handled",true);
    }
    /** Crouched recovery stays on the actual overlapping top. Ordinary path
     * input starts only from a firm footprint and a current bounded route to
     * the same revalidated native door. Native physics performs every step. */
    private boolean guideRailApproach(Ride ride,Leg leg,Door door,RailVisitTrace visit){
        return guideRailApproach(ride,leg,door,false,visit);
    }
    private boolean guideRailApproach(Ride ride,Leg leg,Door door,boolean preparationOnly,RailVisitTrace visit){
        var visitGuide=railVisitGuideStart(leg,door,preparationOnly,visit);
        try{
        var supports=railSupports();var body=mc.player.getBoundingBox();
        recordRailApproach(ride,leg,door,"selected_door_observed",supports);
        var centerFloor=BlockPos.containing(mc.player.position().add(0,-1e-5,0));
        // Shared platform seams use their actual loaded center-floor cell;
        // an outer overhang over air cannot borrow its neighbor's top.
        boolean supported=supports.stream().anyMatch(s->s.block.equals(centerFloor)
                &&mc.player.getX()>=s.top.minX&&mc.player.getX()<=s.top.maxX
                &&mc.player.getZ()>=s.top.minZ&&mc.player.getZ()<=s.top.maxZ);
        boolean firm=supports.stream().anyMatch(s->body.minX>=s.top.minX+1e-5&&body.maxX<=s.top.maxX-1e-5
                &&body.minZ>=s.top.minZ+1e-5&&body.maxZ<=s.top.maxZ-1e-5);
        if(leg.railApproachPlayer!=mc.player||!sameRailDoor(leg.railApproachDoor,door)){
            observeRailGuide(ride,leg,door,"invalidate_actor_or_door_changed",body,supported,firm);
            invalidateRailPath(leg);leg.railRecovery=null;leg.railApproachDoor=door;leg.railApproachPlayer=mc.player;
        }
        boolean standing=!mc.player.isShiftKeyDown()&&!mc.player.isCrouching()&&!mc.options.keyShift.isDown();
        if(leg.railEnteringDoor){
            if(!preparationOnly&&railReleaseMatches(leg,door)&&standing&&Math.abs(mc.player.getY()-door.target.y)<.65
                    &&new Vec3(mc.player.getX(),door.target.y,mc.player.getZ()).distanceToSqr(door.target)<=1.8*1.8)return railVisitGuideReturn(visit,visitGuide,"native_pad_release",true);
            observeRailGuide(ride,leg,door,"invalidate_native_pad_release_guard",body,supported,firm);
            invalidateRailPath(leg);
        }
        mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);
        if(!leg.railApproachPath.isEmpty()&&(leg.railApproachPoint>=leg.railApproachPath.size()
                ||!onRailApproachSegment(mc.player.position(),leg.railApproachFrom,leg.railApproachPath.get(leg.railApproachPoint)))){
            observeRailGuide(ride,leg,door,"invalidate_path_exhausted_or_segment_drift",body,supported,firm);
            invalidateRailPath(leg);
        }
        if((!railReleaseMatches(leg,door)||!standing)&&(leg.railRecovery!=null||!firm)){
            setRailWaitingCrouch(true);
            if(!mc.player.onGround()||!mc.player.isShiftKeyDown()||!mc.player.isCrouching())return railVisitGuideReturn(visit,visitGuide,"recovery_posture",false);
            observeRailGuide(ride,leg,door,"invalidate_support_recovery",body,supported,firm);
            invalidateRailPath(leg);
            if(leg.railRecovery==null){
                if(supports.isEmpty())return railVisitGuideReturn(visit,visitGuide,"no_support",false);
                leg.railRecovery=supports.getFirst();
            }
            var expected=leg.railRecovery;
            var original=supports.stream().filter(s->s.block.equals(expected.block)&&s.top.equals(expected.top)).findFirst().orElse(null);
            if(original==null){leg.railRecovery=null;return railVisitGuideReturn(visit,visitGuide,"recovery_support_missing",false);}
            var delta=original.center.subtract(mc.player.position());
            boolean centered=delta.horizontalDistanceSqr()<.01&&Math.abs(delta.y)<.02
                    &&body.minX>=original.top.minX+1e-5&&body.maxX<=original.top.maxX-1e-5
                    &&body.minZ>=original.top.minZ+1e-5&&body.maxZ<=original.top.maxZ-1e-5;
            if(!centered){
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
                mc.options.keyUp.setDown(true);
                recordRailApproach(ride,leg,door,"crouched_support_recovery_requested",supports);
                return railVisitGuideReturn(visit,visitGuide,"recovery_input",false);
            }
            leg.railRecovery=null;
        }
        long now=System.nanoTime();
        if(leg.railApproachPath.isEmpty()){
            if(!mc.player.onGround()||!firm){setRailWaitingCrouch(true);return railVisitGuideReturn(visit,visitGuide,"plan_support_or_ground",false);}
            if(leg.railApproachPlannedAt==0||now-leg.railApproachPlannedAt>=1_000_000_000L){
                leg.railApproachPlannedAt=now;
                leg.railApproachPath=BoardingApproachPath.find(mc.level,mc.level::hasChunkAt,mc.player.position(),door.target,
                        mc.player.getBbWidth(),mc.player.getBbHeight(),s->s.getBlock() instanceof org.mtr.block.PlatformHelper).orElse(List.of());
                leg.railApproachPoint=0;leg.railApproachFrom=mc.player.position();
                if(!leg.railApproachPath.isEmpty()){
                    double firstY=leg.railApproachPath.getFirst().y;
                    if(leg.railApproachPath.stream().anyMatch(p->Math.abs(p.y-firstY)>.02))leg.railHeightChangingApproach=true;
                }
                observeRailGuide(ride,leg,door,"plan_return",body,supported,firm);
            }
            if(leg.railApproachPath.isEmpty()){setRailWaitingCrouch(true);return railVisitGuideReturn(visit,visitGuide,"no_path",false);}
        }
        var point=leg.railApproachPath.get(leg.railApproachPoint);
        var goal=leg.railApproachPath.getLast();
        if(!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,point,mc.player.getBbWidth(),mc.player.getBbHeight())
                ||!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,goal,mc.player.getBbWidth(),mc.player.getBbHeight())){
            observeRailGuide(ride,leg,door,"invalidate_waypoint_or_goal_support",body,supported,firm);
            invalidateRailPath(leg);setRailWaitingCrouch(true);return railVisitGuideReturn(visit,visitGuide,"waypoint_or_goal_support",false);
        }
        if(!railReleaseMatches(leg,door)||!standing){
            if(!firm||!mc.player.onGround()){
                observeRailGuide(ride,leg,door,"invalidate_release_support_or_ground",body,supported,firm);
                invalidateRailPath(leg);setRailWaitingCrouch(true);return railVisitGuideReturn(visit,visitGuide,"release_support_or_ground",false);
            }
            leg.railReleasedDoor=door;leg.railReleasedPlayer=mc.player;
            recordRailApproach(ride,leg,door,"firm_support_before_path_release",supports);
            setRailWaitingCrouch(false);
            if(mc.player.isShiftKeyDown()||mc.player.isCrouching()||mc.options.keyShift.isDown())return railVisitGuideReturn(visit,visitGuide,"release_posture",false);
        }
        if(supported&&atAirDoorPad(door.target)){
            if(!preparationOnly&&!leg.railHeightChangingApproach){leg.railEnteringDoor=true;return railVisitGuideReturn(visit,visitGuide,"flat_native_pad",true);}
            // A cross-bed approach spends this opening reaching a real platform
            // goal. It must not start the native one-second position handshake
            // at the tail of that same window.
            if(firm&&mc.player.onGround()&&goal.subtract(mc.player.position()).horizontalDistanceSqr()<.01
                    &&Math.abs(goal.y-mc.player.getY())<.02){
                var support=supports.stream().filter(s->body.minX>=s.top.minX+1e-5&&body.maxX<=s.top.maxX-1e-5
                        &&body.minZ>=s.top.minZ+1e-5&&body.maxZ<=s.top.maxZ-1e-5).findFirst().orElse(null);
                if(support!=null){
                    var prepared=new RailPreparedWindow(++leg.railPreparationSequence,door,mc.player,goal,support);
                    leg.railPreparedWindow=prepared;
                    if(preparationOnly&&railClosedContextMatches(ride,leg,leg.railClosedApproach)
                            &&sameRailDoor(leg.railClosedApproach.door,door))leg.railClosedApproach.prepared=prepared;
                    mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
                    recordRailPreparation(ride,leg,prepared,"supported_goal_prepared",null);
                    return railVisitGuideReturn(visit,visitGuide,"supported_goal_prepared",false);
                }
            }
        }
        while(leg.railApproachPoint<leg.railApproachPath.size()){
            point=leg.railApproachPath.get(leg.railApproachPoint);var delta=point.subtract(mc.player.position());
            boolean last=leg.railApproachPoint==leg.railApproachPath.size()-1;
            if(!last&&delta.horizontalDistanceSqr()<.01&&Math.abs(delta.y)<.02){
                observeRailGuide(ride,leg,door,"waypoint_consumed",body,supported,firm);
                leg.railApproachFrom=point;leg.railApproachPoint++;continue;
            }
            // Do not consume the final point by a tolerance before the actual
            // native-pad predicate succeeds.
            if(last&&delta.horizontalDistanceSqr()<1e-8&&Math.abs(delta.y)<.02
                    ||!onRailApproachSegment(mc.player.position(),leg.railApproachFrom,point)
                    ||!BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,point,mc.player.getBbWidth(),mc.player.getBbHeight())){
                observeRailGuide(ride,leg,door,"invalidate_final_point_or_segment_or_support",body,supported,firm);
                invalidateRailPath(leg);setRailWaitingCrouch(true);return railVisitGuideReturn(visit,visitGuide,"final_point_segment_or_support",false);
            }
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));mc.player.setXRot(0);
            mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(delta.y>.45&&delta.horizontalDistanceSqr()<2.25);
            recordRailApproach(ride,leg,door,"ordinary_path_input_requested",supports);
            if(!mc.player.onGround())recordRailApproach(ride,leg,door,"airborne_path_input_requested",supports);
            observeRailGuide(ride,leg,door,"path_input",body,supported,firm);
            return railVisitGuideReturn(visit,visitGuide,"ordinary_path_input",false);
        }
        return railVisitGuideReturn(visit,visitGuide,"path_exhausted",false);
            }finally{railVisitGuideEnd(leg,visitGuide,visit);}
    }
    /** Only the actual current body on the retained collision top may wait for a
     * fresh opening. No native riding, timer, platform or ticket state is changed. */
    private void holdRailPreparedWindow(Ride ride,Leg leg){
        var prepared=leg.railPreparedWindow;
        var body=mc.player.getBoundingBox();
        boolean sameSupport=prepared.player==mc.player&&mc.player.onGround()
                &&prepared.goal.subtract(mc.player.position()).horizontalDistanceSqr()<.01
                &&Math.abs(prepared.goal.y-mc.player.getY())<.02
                &&railSupports().stream().anyMatch(s->s.block.equals(prepared.support.block)&&s.top.equals(prepared.support.top)
                        &&body.minX>=s.top.minX+1e-5&&body.maxX<=s.top.maxX-1e-5
                        &&body.minZ>=s.top.minZ+1e-5&&body.maxZ<=s.top.maxZ-1e-5);
        if(!sameSupport){
            recordRailPreparation(ride,leg,prepared,"held_support_or_actor_invalidated",null);
            leg.railPreparedWindow=null;
            return;
        }
        mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);setRailWaitingCrouch(true);
        prepared.held=mc.player.isShiftKeyDown()&&mc.player.isCrouching()
                &&!mc.options.keyUp.isDown()&&!mc.options.keyJump.isDown();
        if(prepared.held&&!prepared.heldRecorded){
            prepared.heldRecorded=true;recordRailPreparation(ride,leg,prepared,"actual_crouched_hold",null);
        }
    }
    private void observePreparedRailClosure(Ride ride,Leg leg,VehicleExtension vehicle){
        var prepared=leg.railPreparedWindow;
        if(prepared==null||!prepared.held||prepared.closed||vehicle.getId()!=prepared.door.vehicle)return;
        double multiplier=vehicle.vehicleExtraData.getDoorMultiplier();
        if(multiplier<=0){
            prepared.closed=true;
            recordRailPreparation(ride,leg,prepared,"positive_same_vehicle_closure",multiplier);
        }
    }
    /** Bounded controller receipts remain available with passive protocol hooks off. */
    private void recordRailPreparation(Ride ride,Leg leg,RailPreparedWindow prepared,String phase,Double multiplier){
        var body=mc.player.getBoundingBox();var facts=new LinkedHashMap<String,Object>();
        facts.put("schema",1);facts.put("phase",phase);facts.put("preparation",prepared.sequence);
        facts.put("journey",ride.name);facts.put("leg",ride.legs.indexOf(leg)+1);facts.put("ticket",ride.ticket.toString());
        facts.put("owner",prepared.player.getUUID().toString());facts.put("client_tick",mc.level.getGameTime());
        facts.put("native_vehicle",Long.toString(prepared.door.vehicle));facts.put("native_model",prepared.door.model);facts.put("car",prepared.door.car);
        facts.put("native_route",Long.toString(leg.nativeRoute));facts.put("origin_platform",Long.toString(leg.originPlatform));
        facts.put("native_door_box",List.of(prepared.door.box.minX,prepared.door.box.minY,prepared.door.box.minZ,prepared.door.box.maxX,prepared.door.box.maxY,prepared.door.box.maxZ));
        facts.put("world_target",point(prepared.door.target));facts.put("supported_goal",point(prepared.goal));
        facts.put("actual_body_box",List.of(body.minX,body.minY,body.minZ,body.maxX,body.maxY,body.maxZ));
        facts.put("client_posture",railClientPosture());facts.put("actual_crouched_hold",prepared.held);
        facts.put("positive_closure_observed",prepared.closed);if(multiplier!=null)facts.put("observed_door_multiplier",multiplier);
        facts.put("retained_support_block",List.of(prepared.support.block.getX(),prepared.support.block.getY(),prepared.support.block.getZ()));
        var top=prepared.support.top;facts.put("retained_collision_top",List.of(top.minX,top.minY,top.minZ,top.maxX,top.maxY,top.maxZ));
        var safe=Map.copyOf(facts);leg.railPreparationEvents++;
        if(leg.railPreparationHistory.size()==8)leg.railPreparationHistory.removeFirst();
        leg.railPreparationHistory.addLast(safe);
        h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_fresh_rail_window",Map.of(
                "schema",1,"history_limit",8,"events_total",leg.railPreparationEvents,"events_omitted",Math.max(0,leg.railPreparationEvents-8),
                "history",List.copyOf(leg.railPreparationHistory),
                "scope","Last eight controller phase transitions; actual prepared support, crouch and same-body closure. No native clock, boarding guard or deadline is changed."));
        if(leg.railPreparationEvents<=8)LOG.info("HG_RAIL_FRESH_OPENING {}",new com.google.gson.Gson().toJson(safe));
    }
    /** The observer consumes only this call's already-held path/body/support facts. */
    private void observeRailGuide(Ride ride,Leg leg,Door door,String phase,AABB body,Boolean supported,Boolean firm){
        if(!RailPassengerProtocolObservation.enabled())return;
        try{
            var path=leg.railApproachPath;int index=leg.railApproachPoint;
            Vec3 waypoint=index>=0&&index<path.size()?path.get(index):null;
            RailPassengerProtocolObservation.guide(mc.player,ride.ticket,leg.vehicle,phase,index,path,
                    leg.railApproachFrom,waypoint,door==null?null:door.target,body,supported,firm);
        }catch(Throwable ignored){RailPassengerProtocolObservation.unavailable();}
    }
    private boolean railReleaseMatches(Leg leg,Door door){
        return leg.railReleasedPlayer==mc.player&&sameRailDoor(leg.railReleasedDoor,door);
    }
    private static boolean sameRailDoor(Door a,Door b){
        return a!=null&&b!=null&&a.vehicle==b.vehicle&&a.car==b.car&&a.model.equals(b.model)
                &&a.box.equals(b.box)&&a.target.equals(b.target);
    }
    private static void invalidateRailPath(Leg leg){
        leg.railApproachPath=List.of();leg.railApproachPoint=0;leg.railApproachFrom=null;leg.railApproachPlannedAt=0;
        leg.railReleasedDoor=null;leg.railReleasedPlayer=null;leg.railEnteringDoor=false;
    }
    /** Drift invalidates the guide before another forward request. The vertical
     * allowance preserves the planner's ordinary one-block steps and jumps. */
    private static boolean onRailApproachSegment(Vec3 actual,Vec3 from,Vec3 to){
        if(from==null)return false;
        double dx=to.x-from.x,dz=to.z-from.z,length=dx*dx+dz*dz;
        double along=length<1e-8?0:Math.max(0,Math.min(1,((actual.x-from.x)*dx+(actual.z-from.z)*dz)/length));
        double x=from.x+along*dx,z=from.z+along*dz;
        return (actual.x-x)*(actual.x-x)+(actual.z-z)*(actual.z-z)<=.2*.2
                &&actual.y>=Math.min(from.y,to.y)-.02&&actual.y<=Math.max(from.y,to.y)+.65;
    }
    /** At most nine loaded cells under the current body and 32 actual shape
     * boxes. No adjacent unattached platform is a recovery destination. */
    private List<RailSupport> railSupports(){
        if(mc.player==null||mc.level==null||!mc.player.onGround())return List.of();
        var body=mc.player.getBoundingBox();double y=mc.player.getY();
        if(body.getXsize()<=0||body.getXsize()>2||body.getZsize()<=0||body.getZsize()>2)return List.of();
        int floor=(int)Math.floor(y-1e-5),shapes=0;var result=new ArrayList<RailSupport>();
        for(var pos:BlockPos.betweenClosed((int)Math.floor(body.minX),floor,(int)Math.floor(body.minZ),
                (int)Math.floor(body.maxX),floor,(int)Math.floor(body.maxZ))){
            if(!mc.level.hasChunkAt(pos))continue;
            var state=mc.level.getBlockState(pos);
            if(!state.getFluidState().isEmpty()||state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CACTUS)||state.is(Blocks.POWDER_SNOW))continue;
            for(var local:state.getCollisionShape(mc.level,pos).toAabbs()){
                if(++shapes>32)return List.of();
                var top=local.move(pos);
                if(Math.abs(top.maxY-y)>.02||top.maxX<=body.minX||top.minX>=body.maxX
                        ||top.maxZ<=body.minZ||top.minZ>=body.maxZ
                        ||top.getXsize()<body.getXsize()+2e-5||top.getZsize()<body.getZsize()+2e-5)continue;
                var center=new Vec3((top.minX+top.maxX)/2,top.maxY,(top.minZ+top.maxZ)/2);
                if(BoardingApproachPath.supported(mc.level,mc.level::hasChunkAt,center,mc.player.getBbWidth(),mc.player.getBbHeight()))
                    result.add(new RailSupport(pos.immutable(),top,center));
            }
        }
        result.sort(Comparator.comparingDouble((RailSupport s)->s.center.distanceToSqr(mc.player.position()))
                .thenComparingInt(s->s.block.getX()).thenComparingInt(s->s.block.getZ()));
        return List.copyOf(result);
    }
    private void recordRailApproach(Ride ride,Leg leg,Door door,String phase,List<RailSupport> supports){
        if(leg.railApproachEvidence.containsKey(phase))return;
        var body=mc.player.getBoundingBox();var facts=new LinkedHashMap<String,Object>();
        facts.put("schema",1);facts.put("phase",phase);facts.put("journey",ride.name);facts.put("leg",ride.legs.indexOf(leg)+1);
        facts.put("ticket",ride.ticket.toString());facts.put("owner",mc.player.getUUID().toString());
        facts.put("native_vehicle",Long.toString(door.vehicle));facts.put("native_model",door.model);facts.put("car",door.car);
        facts.put("native_route",Long.toString(leg.nativeRoute));facts.put("origin_platform",Long.toString(leg.originPlatform));
        facts.put("native_door_box",List.of(door.box.minX,door.box.minY,door.box.minZ,door.box.maxX,door.box.maxY,door.box.maxZ));
        facts.put("world_target",point(door.target));facts.put("client_posture",railClientPosture());
        facts.put("actual_body_box",List.of(body.minX,body.minY,body.minZ,body.maxX,body.maxY,body.maxZ));
        facts.put("overlapping_loaded_support",supports.stream().map(s->Map.of("block",List.of(s.block.getX(),s.block.getY(),s.block.getZ()),
                "actual_collision_box",List.of(s.top.minX,s.top.minY,s.top.minZ,s.top.maxX,s.top.maxY,s.top.maxZ),"center",point(s.center))).toList());
        var safe=Map.copyOf(facts);leg.railApproachEvidence.put(phase,safe);
        h.nativeJourneyEvidence(ride.name+"_leg"+(ride.legs.indexOf(leg)+1)+"_supported_rail_approach",Map.of(
                "schema",1,"kind","loaded_support_key_guidance_v1","event_limit",6,"events",Map.copyOf(leg.railApproachEvidence),
                "scope","Input guidance observations only; original paid-native door, boarding, movement and deadline assertions remain authoritative"));
        LOG.info("HG_RAIL_SUPPORTED_APPROACH {}",new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(safe));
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
        if(leg.approachDoor==null)return false;
        if(leg.approachPath.isEmpty()&&(leg.approachPlannedAt==0||now-leg.approachPlannedAt>=1_000_000_000L)){
            leg.approachPlannedAt=now;
            leg.approachPath=BoardingApproachPath.find(mc.level,mc.level::hasChunkAt,mc.player.position(),leg.approachDoor,
                    mc.player.getBbWidth(),mc.player.getBbHeight(),s->s.getBlock() instanceof org.mtr.block.PlatformHelper).orElse(List.of());
            leg.approachPoint=0;
            if(!leg.approachPath.isEmpty())LOG.info("Native air supported approach {} vehicle={} waypoints={} from={} door={}",ride.name,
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
    /** Contained scalar copies only; these values never feed controller decisions. */
    private RailBoardingControllerObservation.Frame observeRailController(Ride ride,Leg leg,String point,boolean evaluated,long requested,boolean result){
        if(railControllerObservation==null)return null;
        try{
            boolean hasApproach=!leg.railApproachPath.isEmpty()||leg.railApproachFrom!=null
                    ||leg.railApproachDoor!=null||leg.railReleasedDoor!=null||leg.railRecovery!=null||leg.railPreparedWindow!=null;
            var frame=RailBoardingControllerObservation.begin(railControllerObservation,ride.name,ride.ticket,
                    ride.legs.indexOf(leg)+1,point,evaluated,requested,result,hasApproach);
            if(frame==null)return null;
            var path=leg.railApproachPath;int index=leg.railApproachPoint,size=path.size();
            var player=mc.player;var prepared=leg.railPreparedWindow;var reading=leg.nativeReading;
            var state=java.util.Arrays.<Object>asList(
                    java.util.Arrays.asList(Integer.toString(size),Integer.toString(index),
                            controllerPoint(frame,leg.railApproachFrom),
                            controllerPoint(frame,index>=0&&index<size?path.get(index):null),
                            controllerPoint(frame,size==0?null:path.get(size-1)),Long.toString(leg.railApproachPlannedAt),
                            leg.railHeightChangingApproach,leg.railEnteringDoor),
                    controllerSupport(frame,leg.railRecovery),
                    java.util.Arrays.asList(Long.toString(leg.vehicle),RailBoardingControllerObservation.text(frame,leg.nativeModel,true)),
                    controllerDoor(frame,leg.railApproachDoor),controllerDoor(frame,leg.railReleasedDoor),
                    List.of(leg.railApproachPlayer!=null&&leg.railApproachPlayer==player,
                            leg.railReleasedPlayer!=null&&leg.railReleasedPlayer==player),
                    prepared==null?null:java.util.Arrays.asList(Integer.toString(prepared.sequence),prepared.held,
                            prepared.heldRecorded,prepared.closed,controllerPoint(frame,prepared.goal),
                            controllerSupport(frame,prepared.support),controllerDoor(frame,prepared.door),
                            prepared.player!=null&&prepared.player==player),
                    List.of(leg.railRiderInputDone,Integer.toString(leg.railRiderInputRequests)),
                    List.of(leg.railWaitHeightLost,leg.railWaitDriftRecorded,leg.railWaitPostureRecorded),
                    reading==null?null:java.util.Arrays.asList(Long.toString(reading.serverTick()),Long.toString(reading.nativeMillis()),
                            Long.toString(reading.observedAtNanos()),RailBoardingControllerObservation.text(frame,reading.ridingVehicle(),false)));
            RailBoardingControllerObservation.complete(railControllerObservation,frame,state);
            return frame;
        }catch(Throwable error){try{RailBoardingControllerObservation.failed(railControllerObservation,error);}catch(Throwable ignored){}}
        return null;
    }
    private static Object controllerPoint(RailBoardingControllerObservation.Frame frame,Vec3 point){
        return point==null?null:List.of(RailBoardingControllerObservation.number(frame,point.x),
                RailBoardingControllerObservation.number(frame,point.y),RailBoardingControllerObservation.number(frame,point.z));
    }
    private static Object controllerBox(RailBoardingControllerObservation.Frame frame,AABB box){
        return box==null?null:List.of(RailBoardingControllerObservation.number(frame,box.minX),
                RailBoardingControllerObservation.number(frame,box.minY),RailBoardingControllerObservation.number(frame,box.minZ),
                RailBoardingControllerObservation.number(frame,box.maxX),RailBoardingControllerObservation.number(frame,box.maxY),
                RailBoardingControllerObservation.number(frame,box.maxZ));
    }
    private static Object controllerSupport(RailBoardingControllerObservation.Frame frame,RailSupport support){
        return support==null?null:java.util.Arrays.asList(
                List.of(Integer.toString(support.block.getX()),Integer.toString(support.block.getY()),Integer.toString(support.block.getZ())),
                controllerBox(frame,support.top),controllerPoint(frame,support.center));
    }
    private static Object controllerDoor(RailBoardingControllerObservation.Frame frame,Door door){
        return door==null?null:java.util.Arrays.asList(Long.toString(door.vehicle),
                RailBoardingControllerObservation.text(frame,door.model,true),Integer.toString(door.car),
                controllerBox(frame,door.box),controllerPoint(frame,door.target));
    }
    private RailBoardingControllerObservation.Scope controllerPostureScope(Ride ride,Leg leg){
        if(railControllerObservation==null)return null;
        try{return RailBoardingControllerObservation.postureScope(railControllerObservation,ride.name,ride.ticket,ride.legs.indexOf(leg)+1);}
        catch(Throwable error){try{RailBoardingControllerObservation.failed(railControllerObservation,error);}catch(Throwable ignored){}return null;}
    }
    private void observeRailControllerReading(Ride ride,Leg leg,Map<String,Object> sample,RailBoardingObservation observed){
        if(railControllerObservation==null||observed.controllerScope()==null)return;
        try{
            var reading=observed.reading();
            var copied=RailBoardingControllerObservation.posture(railControllerObservation,observed.controllerScope(),
                    ride.name,ride.ticket,ride.legs.indexOf(leg)+1,observed.requestedVehicle(),reading.serverTick(),reading.nativeMillis(),reading.observedAtNanos(),reading.ridingVehicle());
            if(!copied.isEmpty())sample.put("rail_boarding_controller_reading",copied);
        }catch(Throwable error){try{RailBoardingControllerObservation.failed(railControllerObservation,error);}catch(Throwable ignored){}}
    }

    /** Diagnostic only: the separate native_wait receipt governs boarding.
     * Every original fare/door/boarding assertion remains. No clock, timetable, admission or vehicle
     * operation is invoked by this bounded server-thread observation. */
    private void observeRailBoarding(Ride ride,Leg leg){
        if(leg.railPending!=null&&leg.railPending.isDone()){
            var sample=new LinkedHashMap<String,Object>();
            sample.put("sample",++leg.railSamples);
            sample.put("observation_reason",leg.railPendingReason);
            RailBoardingObservation controllerObserved=null;
            try{
                var observed=leg.railPending.join();var reading=observed.reading();
                if(leg.railEntry.isEmpty())leg.railEntry=reading.entry();
                sample.put("server_tick",reading.serverTick());sample.put("native_millis",reading.nativeMillis());
                sample.put("fleet",reading.fleet());sample.put("native_client",reading.clientVisibility());
                sample.put("server_player",observed.serverPlayer());sample.put("observation_reason",observed.reason());
                if(!observed.triggerClient().isEmpty())sample.put("trigger_client",observed.triggerClient());
                controllerObserved=observed;
            }catch(java.util.concurrent.CompletionException failure){
                var cause=failure.getCause();sample.put("observation_error",String.valueOf(cause).substring(0,Math.min(1024,String.valueOf(cause).length())));
            }finally{leg.railPending=null;}
            sample.put("client_tick",mc.level==null?-1:mc.level.getGameTime());
            sample.put("client_player",mc.player==null?List.of():point(mc.player.position()));
            sample.put("client_posture",mc.player==null?Map.of():railClientPosture());
            sample.put("client_visible_vehicles",MinecraftClientData.getInstance().vehicles.size());
            sample.put("client_vehicle_ids",MinecraftClientData.getInstance().vehicles.stream().limit(64).map(v->Long.toString(v.getId())).toList());
            if(controllerObserved!=null)observeRailControllerReading(ride,leg,sample,controllerObserved);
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
        var controllerScope=controllerPostureScope(ride,leg);
        leg.railPending=server.submit(()->{
            var player=server.getPlayerList().getPlayer(playerId);require(player!=null,"Native rail observer left the server");
            if(leg.railObserver==null)leg.railObserver=new NativeTimetableObservation(player,leg.originPlatform,leg.destinationPlatform,leg.nativeRoute,org.mtr.core.data.TransportMode.TRAIN);
            long controllerRequested;
            return new RailBoardingObservation(leg.railObserver.read(player,controllerRequested=leg.vehicle),railServerPosture(player,!trigger.isEmpty()),reason,trigger,
                    controllerRequested,controllerScope);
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
            PrivateAirService.Offer offer;
            try{offer=ride.charterOfferPending.join();}
            catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.consumeAbrupt(charterObservation,ride.charterOfferObservation,error);throw error;}
            ride.charterOfferPending=null;
            JourneyCharterAvailabilityObservation.consumed(charterObservation,ride.charterOfferObservation);ride.charterOfferObservation=null;
            if(offer.available()){ride.charterAircraft=offer.aircraft();return true;}
        }
        if(ride.charterOfferPending==null) {
            var server=mc.getSingleplayerServer();require(server!=null&&mc.player!=null,"Charter availability lost its actual native player/server");
            UUID playerId=mc.player.getUUID();
            var availabilityObserver=ride==charter?charterObservation:null;
            var observation=JourneyCharterAvailabilityObservation.submit(availabilityObserver,"offer",playerId,0,0,0,0);
            ride.charterOfferObservation=observation;
            try{
                ride.charterOfferPending=server.submit(()->{
                    JourneyCharterAvailabilityObservation.serverBegin(availabilityObserver,observation);
                    try{
                        var player=server.getPlayerList().getPlayer(playerId);
                        JourneyCharterAvailabilityObservation.lookup(availabilityObserver,observation,player!=null,player!=null&&player.server==server);
                        require(player!=null,"Actual charter customer absent");
                        String origin=ride.origin.id(),destination=ride.destination.id();
                        JourneyCharterAvailabilityObservation.arguments(availabilityObserver,observation,origin,destination);
                        JourneyCharterAvailabilityObservation.operationBegin(availabilityObserver,observation);
                        var eligibility=JourneyCharterAvailabilityObservation.beginEligibility(availabilityObserver,observation);
                        PrivateAirService.Offer offer;
                        try{offer=PrivateAirService.offer(player,origin,destination);}
                        finally{JourneyCharterAvailabilityObservation.endEligibility(eligibility);}
                        JourneyCharterAvailabilityObservation.returnedOffer(availabilityObserver,observation,offer);
                        return offer;
                    }catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.serverAbrupt(availabilityObserver,observation,error);throw error;}
                });
                JourneyCharterAvailabilityObservation.submitted(availabilityObserver,observation);
            }catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.submitAbrupt(availabilityObserver,observation,error);throw error;}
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
            JourneyCharterAvailabilityObservation.detached(charterObservation,leg.nativeCallObservation);leg.nativeCallObservation=null;
        }
        if(airMode(ride)){
            long now=System.nanoTime();if(leg.nativeAirWaitStartedAt==0)leg.nativeAirWaitStartedAt=now;
            require(now-leg.nativeAirWaitStartedAt<2_700_000_000_000L,"Approved AIR boarding 45-minute wall limit exceeded");
        }
        if(leg.nativePending!=null&&leg.nativePending.isDone()){
            NativeTimetableObservation.Reading reading;
            try{reading=leg.nativePending.join();}
            catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.consumeAbrupt(charterObservation,leg.nativeCallObservation,error);throw error;}
            leg.nativePending=null;
            JourneyCharterAvailabilityObservation.consumed(charterObservation,leg.nativeCallObservation);leg.nativeCallObservation=null;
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
            var availabilityObserver=ride==charter?charterObservation:null;
            var observation=JourneyCharterAvailabilityObservation.submit(availabilityObserver,"reading",playerId,requested,
                    leg.originPlatform,leg.destinationPlatform,leg.nativeRoute);
            leg.nativeCallObservation=observation;
            try{
                leg.nativePending=server.submit(()->{
                    JourneyCharterAvailabilityObservation.serverBegin(availabilityObserver,observation);
                    try{
                        var player=server.getPlayerList().getPlayer(playerId);
                        JourneyCharterAvailabilityObservation.lookup(availabilityObserver,observation,player!=null,player!=null&&player.server==server);
                        require(player!=null,"Native surface passenger left during wait");
                        if(airMode(ride)){
                            if(leg.airWaitObserver==null)leg.airWaitObserver=new NativeAirTimetableObservation(player,leg.originPlatform,leg.destinationPlatform,leg.nativeRoute);
                            JourneyCharterAvailabilityObservation.operationBegin(availabilityObserver,observation);
                            var reading=leg.airWaitObserver.read(player,requested);
                            JourneyCharterAvailabilityObservation.returnedReading(availabilityObserver,observation,reading);
                            return reading;
                        }
                        if(leg.nativeObserver==null)leg.nativeObserver=new NativeTimetableObservation(player,leg.originPlatform,leg.destinationPlatform,leg.nativeRoute,
                                ride.filter.equals("FERRY")?org.mtr.core.data.TransportMode.BOAT:org.mtr.core.data.TransportMode.TRAIN);
                        return leg.nativeObserver.read(player,requested);
                    }catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.serverAbrupt(availabilityObserver,observation,error);throw error;}
                });
                JourneyCharterAvailabilityObservation.submitted(availabilityObserver,observation);
            }catch(RuntimeException|Error error){JourneyCharterAvailabilityObservation.submitAbrupt(availabilityObserver,observation,error);throw error;}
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
