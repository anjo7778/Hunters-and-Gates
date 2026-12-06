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
    // Fare/flight estimates describe direct airport distance, not the native
    // circuit or queue before the booked body next opens its doors. Keep one
    // finite boarding window on the existing saved game-clock booking.
    public static final long BOARDING_WINDOW_SECONDS=45*60;
    public record Offer(boolean available,String message,long fare,long aircraft,String route) {}
    private PrivateAirService() {}

    public static Offer offer(ServerPlayer player,String origin,String destination){
        var level=player.serverLevel();var state=TransportService.state(player.server);
        var from=InfrastructureServer.facility(level,origin).orElse(null);
        var to=InfrastructureServer.facility(level,destination).orElse(null);
        if(state==null||from==null||to==null||from.kind()!=FacilityKind.AIRPORT||to.kind()!=FacilityKind.AIRPORT
                ||!RailInfrastructureServer.nativeReady(level)||!InfrastructureServer.isReady(level,origin))
            return unavailable("Private departures open at completed airports with operating flights.");
        // Inspect only real registered public flights. Do not generate taxi
        // routes or accidentally reuse a prior exclusive reservation as stock.
        var route=state.routes().stream().filter(TransportState::publicPassengerRoute)
                .filter(r->r.mode()==Mode.FLIGHT&&r.origin().equals(origin)&&r.destination().equals(destination)&&state.available(r))
                .sorted(Comparator.comparingLong(Route::fare).thenComparing(Route::id)).findFirst().orElse(null);
        if(route==null||!InfrastructureServer.isReady(level,destination)
                ||!state.options().internationalTravel()&&from.countryId()!=to.countryId())
            return unavailable("A charter requires a direct operating public flight to this airport.");
        if(route.fare()>TransportState.MAX_MONEY/8)return unavailable("This aircraft's charter fare exceeds the account limit.");
        var plan=RailInfrastructureServer.planFor(level).orElseThrow();
        var simulator=MtrNativeAdapter.simulator(level).orElse(null);
        if(simulator==null)return unavailable("The native aircraft fleet is starting.");
        var originStop=plan.stop(origin).orElse(null);var targetStop=plan.stop(destination).orElse(null);
        Platform platform=platform(simulator,originStop),target=platform(simulator,targetStop);
        String link=route.roadEdges().stream().filter(id->id.startsWith("mtr/")).findFirst().orElse("");
        if(platform==null||target==null||link.isEmpty())return unavailable("The aircraft's departure or arrival gate is unavailable.");
        long nativeRoute=MtrNativeAdapter.stableId("route/"+link);
        for(var entry:MtrJourneyServer.fleet(simulator,plan).entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()){
            Vehicle aircraft=entry.getValue();UUID record=recordId(level,aircraft.getId());
            if(aircraft.vehicleExtraData.getThisPlatformId()!=platform.getId()
                    ||aircraft.vehicleExtraData.getNextPlatformId()!=target.getId()
                    ||aircraft.vehicleExtraData.getDoorMultiplier()<=0
                    ||aircraft.vehicleExtraData.getThisRouteId()!=nativeRoute&&aircraft.vehicleExtraData.getNextRouteId()!=nativeRoute
                    ||riders(aircraft)!=0||!state.passengers(record).isEmpty()||reservation(state,aircraft.getId())!=null)continue;
            var old=state.vehicle(record);
            if(old==null&&state.vehicles().size()>=TransportState.MAX_VEHICLES)continue;
            return new Offer(true,"Exclusive aircraft; invited guests may use matching flight tickets.",Math.max(500,route.fare()*8),aircraft.getId(),route.id());
        }
        return unavailable("Wait for an empty aircraft at this airport with open doors for the selected destination.");
    }

    public static TransportService.TripResult reserve(ServerPlayer player,String origin,String destination,long aircraftId,long maximumFare){
        var level=player.serverLevel();var from=InfrastructureServer.facility(level,origin).orElse(null);
        if(from==null||level!=player.server.overworld()||player.distanceToSqr(Vec3.atCenterOf(from.entrance()))>24*24)
            return fail("Reserve private air travel at the departure airport terminal.");
        var state=TransportService.state(player.server);
        // The route, native aircraft registration and paid ticket each consume one persisted revision.
        // Reserve all three before any wallet debit; rejected preparation may also remove its temporary route.
        if(state==null||state.routes().size()>=TransportState.MAX_ROUTES||state.changes()>Long.MAX_VALUE-3)
            return fail("The bounded departure registry is full.");
        Offer offer=offer(player,origin,destination);
        if(!offer.available())return fail(offer.message());
        if(offer.aircraft()!=aircraftId||offer.fare()>maximumFare)return fail("The available aircraft or fare changed. Refresh the departure list.");
        Actor actor=new Actor(ActorKind.PLAYER,player.getUUID());
        if(!TravelBorder.permits(player,state,state.route(offer.route())))return fail(TravelBorder.denial());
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
        return new TransportService.TripResult(true,"Aircraft chartered for "+offer.fare()+money(player, " Credits. Board its open doors within 45 game minutes; the reservation ends at arrival or cancellation."),ticket);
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
            if(!fleet.containsKey(aircraft)||!trip.materialized()&&now-trip.createdCycle()>BOARDING_WINDOW_SECONDS){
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
    /** Currency-only literal fragments are formatted before names, addresses or item text are joined. */
    private static String money(ServerPlayer player, String template) {
        return com.huntersandgates.society.WorldCurrencyLabels.forCurrency(template,
                com.huntersandgates.currency.WorldCredits.displaysCredits(player));
    }

}
