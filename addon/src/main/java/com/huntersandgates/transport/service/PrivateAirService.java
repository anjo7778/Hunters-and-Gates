package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Vehicle;
import org.mtr.core.simulation.Simulator;

/** Exclusive paid use of an existing native aircraft for one direct flight.
 * MTR retains the aircraft, path, clock and depot. A charter never conveys
 * permanent title to a public siding's replaceable fleet ID. */
public final class PrivateAirService {
    private static final String PREFIX="charter/";
    public record Offer(boolean available,String message,long fare,long aircraft,String route) {}
    private PrivateAirService() {}

    /** Caller-owned diagnostic scope. It observes only the next original offer
     * on this thread; nested or unrelated UI offers do not inherit its claim. */
    private static volatile boolean offerObservationStarted;
    private static final class OfferObservationHolder {
        static final ThreadLocal<OfferObservation> CURRENT=new ThreadLocal<>();
    }
    public record OfferEligibility(String completion,int returnSite,String nativeRoute,
                                   String link,int omittedLinkUnits,List<Integer> counts,
                                   boolean saturated,boolean observerError) {}
    public static final class OfferObservation implements AutoCloseable {
        private final Thread thread=Thread.currentThread();
        private OfferObservation previous;
        private java.util.function.Consumer<OfferEligibility> sink;
        private final int[] counts=new int[10];
        private boolean entered,returned,finished,closed,saturated,error;
        private int returnSite,omittedLinkUnits;
        private String nativeRoute,link;
        private OfferObservation(OfferObservation previous,java.util.function.Consumer<OfferEligibility> sink){
            this.previous=previous;this.sink=sink;
        }
        @Override public void close(){
            try{
                if(thread!=Thread.currentThread()||closed)return;
                finishOfferObservation(this);
                try{
                    if(OfferObservationHolder.CURRENT.get()==this){
                        if(previous==null)OfferObservationHolder.CURRENT.remove();
                        else OfferObservationHolder.CURRENT.set(previous);
                    }
                }finally{closed=true;sink=null;previous=null;}
            }catch(Throwable ignored){closed=true;sink=null;previous=null;}
        }
    }
    public static OfferObservation beginOfferObservation(java.util.function.Consumer<OfferEligibility> sink){
        OfferObservation previous=null,next=null;
        try{
            if(sink==null||!Boolean.getBoolean("huntersgates.modernSmoke")
                    ||!Boolean.getBoolean("huntersgates.journeyCharterAvailabilityObservation"))return null;
            previous=OfferObservationHolder.CURRENT.get();next=new OfferObservation(previous,sink);
            OfferObservationHolder.CURRENT.set(next);offerObservationStarted=true;return next;
        }catch(Throwable ignored){
            try{if(next!=null&&OfferObservationHolder.CURRENT.get()==next){
                if(previous==null)OfferObservationHolder.CURRENT.remove();
                else OfferObservationHolder.CURRENT.set(previous);
            }}catch(Throwable unavailable){}
            return null;
        }
    }
    private static OfferObservation offerObservation(){
        if(!offerObservationStarted)return null;
        try{
            var observation=OfferObservationHolder.CURRENT.get();
            if(observation==null||observation.closed||observation.entered
                    ||observation.thread!=Thread.currentThread())return null;
            observation.entered=true;return observation;
        }catch(Throwable ignored){return null;}
    }
    private static void offerCount(OfferObservation observation,int index){
        if(observation==null)return;
        try{if(observation.counts[index]<65535)observation.counts[index]++;else observation.saturated=true;}
        catch(Throwable ignored){observation.error=true;}
    }
    private static boolean offerRejected(OfferObservation observation,int index,boolean rejected){
        if(rejected)offerCount(observation,index);return rejected;
    }
    private static void offerRoute(OfferObservation observation,String link,long nativeRoute){
        if(observation==null)return;
        try{
            observation.nativeRoute=Long.toString(nativeRoute);int end=Math.min(48,link.length());
            if(end>0&&end<link.length()&&Character.isHighSurrogate(link.charAt(end-1))&&Character.isLowSurrogate(link.charAt(end)))end--;
            observation.link=link.substring(0,end);observation.omittedLinkUnits=link.length()-end;
        }catch(Throwable ignored){observation.error=true;}
    }
    private static Offer offerResult(OfferObservation observation,Offer result,int site){
        if(observation!=null)try{
            observation.returned=true;observation.returnSite=site;
            if(site==7)offerCount(observation,9);
        }catch(Throwable ignored){observation.error=true;}
        return result;
    }
    private static void finishOfferObservation(OfferObservation observation){
        if(observation==null)return;
        try{
            if(observation.finished||observation.closed||observation.thread!=Thread.currentThread())return;
            observation.finished=true;var sink=observation.sink;if(sink==null)return;
            var counts=new ArrayList<Integer>(10);for(int value:observation.counts)counts.add(value);
            sink.accept(new OfferEligibility(observation.entered?(observation.returned?"normal":"abrupt"):"uninvoked",
                    observation.returnSite,observation.nativeRoute,observation.link,observation.omittedLinkUnits,
                    List.copyOf(counts),observation.saturated,observation.error));
        }catch(Throwable ignored){try{
            observation.error=true;var sink=observation.sink;if(sink!=null)sink.accept(null);
        }catch(Throwable unavailable){}}
    }

    public static Offer offer(ServerPlayer player,String origin,String destination){
        var observation=offerObservation();
        try{
        var level=player.serverLevel();var state=TransportService.state(player.server);
        var from=InfrastructureServer.facility(level,origin).orElse(null);
        var to=InfrastructureServer.facility(level,destination).orElse(null);
        if(state==null||from==null||to==null||from.kind()!=FacilityKind.AIRPORT||to.kind()!=FacilityKind.AIRPORT
                ||!RailInfrastructureServer.nativeReady(level)||!InfrastructureServer.isReady(level,origin))
            return offerResult(observation,unavailable("Private departures open at completed airports with operating flights."),1);
        // Inspect only real registered public flights. Do not generate taxi
        // routes or accidentally reuse a prior exclusive reservation as stock.
        var route=state.routes().stream().filter(TransportState::publicPassengerRoute)
                .filter(r->r.mode()==Mode.FLIGHT&&r.origin().equals(origin)&&r.destination().equals(destination)&&state.available(r))
                .sorted(Comparator.comparingLong(Route::fare).thenComparing(Route::id)).findFirst().orElse(null);
        if(route==null||!InfrastructureServer.isReady(level,destination)
                ||!state.options().internationalTravel()&&from.countryId()!=to.countryId())
            return offerResult(observation,unavailable("A charter requires a direct operating public flight to this airport."),2);
        if(route.fare()>TransportState.MAX_MONEY/8)return offerResult(observation,unavailable("This aircraft's charter fare exceeds the account limit."),3);
        var plan=RailInfrastructureServer.planFor(level).orElseThrow();
        var simulator=MtrNativeAdapter.simulator(level).orElse(null);
        if(simulator==null)return offerResult(observation,unavailable("The native aircraft fleet is starting."),4);
        var originStop=plan.stop(origin).orElse(null);var targetStop=plan.stop(destination).orElse(null);
        Platform platform=platform(simulator,originStop),target=platform(simulator,targetStop);
        String link=route.roadEdges().stream().filter(id->id.startsWith("mtr/")).findFirst().orElse("");
        if(platform==null||target==null||link.isEmpty())return offerResult(observation,unavailable("The aircraft's departure or arrival gate is unavailable."),5);
        long nativeRoute=MtrNativeAdapter.stableId("route/"+link);
        offerRoute(observation,link,nativeRoute);
        for(var entry:MtrJourneyServer.fleet(simulator,plan).entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()){
            offerCount(observation,0);
            Vehicle aircraft=entry.getValue();UUID record=recordId(level,aircraft.getId());
            if(offerRejected(observation,1,aircraft.vehicleExtraData.getThisPlatformId()!=platform.getId())
                    ||offerRejected(observation,2,aircraft.vehicleExtraData.getNextPlatformId()!=target.getId())
                    ||offerRejected(observation,3,aircraft.vehicleExtraData.getDoorMultiplier()<=0)
                    ||offerRejected(observation,4,aircraft.vehicleExtraData.getThisRouteId()!=nativeRoute&&aircraft.vehicleExtraData.getNextRouteId()!=nativeRoute)
                    ||offerRejected(observation,5,riders(aircraft)!=0)||offerRejected(observation,6,!state.passengers(record).isEmpty())
                    ||offerRejected(observation,7,reservation(state,aircraft.getId())!=null))continue;
            var old=state.vehicle(record);
            if(offerRejected(observation,8,old==null&&state.vehicles().size()>=TransportState.MAX_VEHICLES))continue;
            return offerResult(observation,new Offer(true,"Exclusive aircraft; invited guests may use matching flight tickets.",Math.max(500,route.fare()*8),aircraft.getId(),route.id()),7);
        }
        return offerResult(observation,unavailable("Wait for an empty aircraft at this airport with open doors for the selected destination."),6);
        }finally{finishOfferObservation(observation);}
    }

    public static TransportService.TripResult reserve(ServerPlayer player,String origin,String destination,long aircraftId,long maximumFare){
        var level=player.serverLevel();var from=InfrastructureServer.facility(level,origin).orElse(null);
        if(from==null||level!=player.server.overworld()||player.distanceToSqr(Vec3.atCenterOf(from.entrance()))>24*24)
            return fail("Reserve private air travel at the departure airport terminal.");
        Offer offer=offer(player,origin,destination);
        if(!offer.available())return fail(offer.message());
        if(offer.aircraft()!=aircraftId||offer.fare()>maximumFare)return fail("The available aircraft or fare changed. Refresh the departure list.");
        var state=TransportService.state(player.server);Actor actor=new Actor(ActorKind.PLAYER,player.getUUID());
        if(!TravelBorder.permits(player,state,state.route(offer.route())))return fail(TravelBorder.denial());
        if(state.routes().size()>=TransportState.MAX_ROUTES)return fail("The bounded departure registry is full.");
        UUID ticket=UUID.randomUUID();var source=state.route(offer.route());
        var route=new Route(PREFIX+aircraftId+"/"+ticket,origin,destination,Mode.FLIGHT,source.country(),source.distance(),
                offer.fare(),source.duration(),1,source.status(),source.verification(),source.roadEdges());
        state.register(route);long now=TransportService.clock(player.server);
        if(!state.canBook(actor,List.of(route),now)){state.routes.remove(route.id());state.changed();return fail("Finish or cancel your current journey before chartering an aircraft.");}
        var plan=RailInfrastructureServer.planFor(level).orElseThrow();var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
        Vehicle aircraft=MtrJourneyServer.fleet(simulator,plan).get(aircraftId);
        UUID id=recordId(level,aircraftId);var old=state.vehicle(id);
        String model=aircraft==null||aircraft.vehicleExtraData.immutableVehicleCars.isEmpty()?"":("mtr:"+aircraft.vehicleExtraData.immutableVehicleCars.getFirst().getVehicleId());
        // The entire check, native-wallet debit and ledger commit run on the
        // existing server thread. No asynchronous callback can claim this seat.
        if(aircraft==null||model.isBlank()||old!=null&&(!old.entityId().equals(id)||!old.model().equals(model))
                ||riders(aircraft)!=0||reservation(state,aircraftId)!=null||!PlayerGuildFunds.spend(player,offer.fare())){
            state.routes.remove(route.id());state.changed();return fail("The aircraft is no longer empty, or the native wallet cannot pay the quoted fare.");
        }
        state.registerVehicle(new TransportState.Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,source.country()+1)),model,origin,
                VehicleStatus.TRAVELLING,id,null,player.getUUID(),Long.MAX_VALUE,0,true,Set.of(),old==null?0:old.odometer(),100,
                "mtr/"+aircraft.vehicleExtraData.getSidingId()+"/"+aircraftId));
        state.book(ticket,actor,Purpose.PERSONAL,List.of(route),now,"");SocietyServices.changed(player.server);
        return new TransportService.TripResult(true,"Aircraft chartered for "+offer.fare()+" gold. Board its open doors; the reservation ends at arrival or cancellation.",ticket);
    }

    /** Both public passengers and charter tickets pass this check before the
     * ordinary native origin, route, open-door and destination checks. */
    public static boolean mayBoard(TransportState state,Trip trip,long aircraft,UUID passenger){
        if(state==null||trip==null||trip.terminal()||passenger==null||!passenger.equals(trip.actor().id()))return false;
        long booked=charteredAircraft(state.route(trip.currentRoute()));
        if(booked!=0&&booked!=aircraft)return false;
        Trip reserved=reservation(state,aircraft);
        if(reserved==null)return booked==0;
        var view=state.vehicles().stream().filter(v->nativeId(v)==aircraft&&v.model().startsWith("mtr:")).findFirst().orElse(null);
        if(view==null||!reserved.actor().id().equals(view.renter()))return false;
        if(!reserved.actor().id().equals(passenger)&&!view.keys().contains(passenger))return false;
        return trip.origin().equals(reserved.origin())&&trip.destination().equals(reserved.destination());
    }

    /** Exact named guest admission for a pending charter. A stale invite or
     * revoke never toggles a later reservation, and no change ejects an
     * existing in-flight passenger. */
    public static boolean guestChangeAllowed(TransportState state,UUID customer,UUID ticketId,UUID vehicleId,UUID guest,boolean invite){
        if(state==null||customer==null||ticketId==null||vehicleId==null||guest==null||customer.equals(guest))return false;
        var trip=state.trip(ticketId);var view=state.vehicle(vehicleId);
        if(trip==null||trip.terminal()||trip.materialized()||trip.actor().kind()!=ActorKind.PLAYER
                ||!customer.equals(trip.actor().id())||trip.purpose()!=Purpose.PERSONAL
                ||trip.routes().size()!=1||view==null||!customer.equals(view.renter())||!view.model().startsWith("mtr:")
                ||!trip.origin().equals(view.garage())||view.owner().kind()!=ActorKind.PUBLIC)return false;
        long aircraft=charteredAircraft(state.route(trip.currentRoute()));
        return aircraft!=0&&nativeId(view)==aircraft&&trip.equals(reservation(state,aircraft))
                &&(invite?!view.keys().contains(guest)&&view.keys().size()<16:view.keys().contains(guest));
    }
    public static TransportService.TripResult setGuest(ServerPlayer player,UUID ticketId,UUID vehicleId,UUID guest,boolean invite){
        com.huntersandgates.country.CountryServer.requireThread(player.server);
        var state=TransportService.state(player.server);
        if(player.server.getPlayerList().getPlayer(player.getUUID())!=player
                ||!player.isAlive()||player.isRemoved()||player.isSpectator()||player.isPassenger()
                ||player.serverLevel()!=player.server.overworld()
                ||!guestChangeAllowed(state,player.getUUID(),ticketId,vehicleId,guest,invite))
            return fail("The exact pending charter or named guest authorization changed.");
        var trip=state.trip(ticketId);var view=state.vehicle(vehicleId);
        var from=InfrastructureServer.facility(player.serverLevel(),trip.origin()).orElse(null);
        long aircraft=charteredAircraft(state.route(trip.currentRoute()));
        if(!vehicleId.equals(recordId(player.serverLevel(),aircraft))||from==null
                ||from.kind()!=FacilityKind.AIRPORT||!TransportService.publicPassengerStop(player,from)
                ||player.distanceToSqr(Vec3.atCenterOf(from.entrance()))>24*24
                ||player.distanceToSqr(Vec3.atCenterOf(from.terminal()))>24*24
                ||invite&&player.server.getPlayerList().getPlayer(guest)==null)
            return fail("Review the named guest at the real departure airport before boarding.");
        var keys=new HashSet<>(view.keys());if(invite)keys.add(guest);else keys.remove(guest);
        state.registerVehicle(new TransportState.Vehicle(view.id(),view.owner(),view.model(),view.garage(),view.status(),view.entityId(),view.trip(),
                view.renter(),view.rentalUntil(),view.purchasePrice(),true,keys,view.odometer(),view.condition(),view.nativeData()));
        SocietyServices.changed(player.server);
        return new TransportService.TripResult(true,invite?"Guest invited. They still need a matching flight ticket.":"Guest boarding access revoked.",vehicleId);
    }

    public static TransportService.TripResult guest(ServerPlayer player,UUID vehicleId,UUID guest){
        var state=TransportService.state(player.server);var view=state==null?null:state.vehicle(vehicleId);
        if(view==null||!player.getUUID().equals(view.renter())||reservation(state,nativeId(view))==null)
            return fail("Only the current charter customer may invite passengers.");
        if(player.getUUID().equals(guest))return fail("The charter customer already has boarding access.");
        var keys=new HashSet<>(view.keys());boolean adding=!keys.remove(guest);if(adding)keys.add(guest);
        if(keys.size()>16)return fail("A private charter supports up to sixteen named guests.");
        state.registerVehicle(new TransportState.Vehicle(view.id(),view.owner(),view.model(),view.garage(),view.status(),view.entityId(),view.trip(),
                view.renter(),view.rentalUntil(),view.purchasePrice(),true,keys,view.odometer(),view.condition(),view.nativeData()));
        SocietyServices.changed(player.server);return new TransportService.TripResult(true,adding?"Guest invited. They need a matching flight ticket.":"Guest boarding access revoked.",vehicleId);
    }

    /** Runs inside the existing MTR observation tick. Missing fleet IDs fail
     * with the ordinary unused-fare refund, never a replacement aircraft spawn. */
    public static void advance(ServerLevel level,TransportState state,Map<Long,Vehicle> fleet){
        long before=state.changes(),now=TransportService.clock(level.getServer());
        for(var trip:state.trips()){
            if(trip.terminal())continue;long aircraft=charteredAircraft(state.route(trip.currentRoute()));if(aircraft==0)continue;
            if(!fleet.containsKey(aircraft)||!trip.materialized()&&now-trip.createdCycle()>Math.max(120,state.route(trip.currentRoute()).duration()*4)){
                if(trip.materialized())state.dematerialize(trip.id(),trip.vehicle(),now);
                TransportService.cancelTrip(level.getServer(),trip.actor().id(),trip.id());
            }
        }
        for(var view:state.vehicles())if(view.model().startsWith("mtr:")&&view.renter()!=null&&reservation(state,nativeId(view))==null)
            state.registerVehicle(new TransportState.Vehicle(view.id(),view.owner(),view.model(),view.garage(),view.status(),view.entityId(),view.trip(),
                    null,-1,0,true,Set.of(),view.odometer(),view.condition(),view.nativeData()));
        if(level.getGameTime()%1200==0){
            Set<String> used=new HashSet<>();state.trips().forEach(t->used.addAll(t.routes()));int removed=0;
            var routes=state.routes.entrySet().iterator();while(routes.hasNext()&&removed<32){var entry=routes.next();
                if(entry.getKey().startsWith(PREFIX)&&!used.contains(entry.getKey())){routes.remove();removed++;}}
            if(removed>0)state.changed();
        }
        if(state.changes()!=before)SocietyServices.changed(level.getServer());
    }

    public static long charteredAircraft(Route route){
        if(route==null||route.mode()!=Mode.FLIGHT||!route.id().startsWith(PREFIX))return 0;
        try{String[] parts=route.id().split("/",-1);if(parts.length!=3)return 0;UUID.fromString(parts[2]);return Long.parseLong(parts[1]);}
        catch(IllegalArgumentException invalid){return 0;}
    }
    public static Trip reservation(TransportState state,long aircraft){
        if(aircraft==0)return null;
        return state.trips().stream().filter(t->!t.terminal()&&t.actor().kind()==ActorKind.PLAYER
                &&charteredAircraft(state.route(t.currentRoute()))==aircraft).findFirst().orElse(null);
    }
    public static UUID recordId(ServerLevel level,long nativeId){return UUID.nameUUIDFromBytes(("mtr:"+level.dimension().location()+":"+nativeId).getBytes(StandardCharsets.UTF_8));}
    private static long nativeId(TransportState.Vehicle vehicle){try{return Long.parseLong(vehicle.nativeData().substring(vehicle.nativeData().lastIndexOf('/')+1));}catch(RuntimeException invalid){return 0;}}
    private static int riders(Vehicle aircraft){int[] count={0};aircraft.vehicleExtraData.iterateRidingEntities(rider->{if(rider.isOnVehicle())count[0]++;});return count[0];}
    private static Platform platform(Simulator simulator,RailInfrastructurePlan.Stop stop){return stop==null?null:simulator.platforms.stream().filter(p->p.containsPos(stop.entrance())&&p.containsPos(stop.inside())).findFirst().orElse(null);}
    private static Offer unavailable(String message){return new Offer(false,message,0,0,"");}
    private static TransportService.TripResult fail(String message){return new TransportService.TripResult(false,message,null);}
}
