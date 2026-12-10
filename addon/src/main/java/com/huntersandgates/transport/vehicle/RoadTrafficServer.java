package com.huntersandgates.transport.vehicle;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.NativeParkingAccess;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityMedicalResponse;
import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.NpcVehicleTrips;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import io.github.foundationgames.automobility.entity.HitboxEntity;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

/** Loaded, bounded physical views of authoritative trips. Only the Automobility runtime calls this class. */
public final class RoadTrafficServer {
    private record Drive(UUID tripId, UUID vehicleId, RoadVehicleRoute.Path path, long retryAfter, NativeBody nativeBody) {
        Drive(UUID tripId, UUID vehicleId, RoadVehicleRoute.Path path, AutomobileEntity body) {
            this(tripId, vehicleId, path, 0, new NativeBody(body));
        }
        Drive withPath(RoadVehicleRoute.Path next, long retry) { return new Drive(tripId, vehicleId, next, retry, nativeBody); }
    }
    /** Retain the exact admitted object, including its removal reason, until the
     * next ordinary traffic tick. This is bounded by the existing vehicle owner
     * and drained by stopped(server); it never loads or ticks hidden entities. */
    private static final class NativeBody {
        final AutomobileEntity body;
        final UUID entityId;
        final long generation;
        boolean observedRegistered;
        String validatedNativeData;
        String trafficDecision="unobserved";
        long trafficDecisionTick=-1;
        NativeBody(AutomobileEntity body) {
            this.body=body;entityId=body.getUUID();generation=body.getPersistentData().getLong(GENERATION);
        }
        boolean matches(ServerLevel level, UUID vehicleId, Vehicle vehicle) {
            if(body.level()!=level||vehicle==null||!vehicleId.equals(vehicle.id())||!entityId.equals(vehicle.entityId())
                    ||!entityId.equals(body.getUUID())||!body.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                    ||!vehicleId.equals(body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    ||body.getPersistentData().getLong(GENERATION)!=generation)return false;
            if(!vehicle.nativeData().equals(validatedNativeData)){
                if(!savedGeneration(vehicle,generation))return false;
                validatedNativeData=vehicle.nativeData();
            }
            return true;
        }
        boolean observeRegistration(ServerLevel level) {
            boolean present=entityId.equals(body.getUUID())&&body.level()==level&&NativeEntityRegistration.contains(level,body);
            if(present)observedRegistered=true;
            return present;
        }
    }
    private static boolean savedGeneration(Vehicle vehicle,long generation) {
        try{return !vehicle.nativeData().isEmpty()
                &&TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData").getLong(GENERATION)==generation;}
        catch(Exception malformed){return false;}
    }
    private static final Map<ServerLevel, Map<UUID, Drive>> ACTIVE = new WeakHashMap<>();
    private static final double LOOK_AHEAD_DISTANCE = 10;
    // Bounded observations only in the existing disposable rendered fixture.
    // Values are captured at the original decisions, never by rerunning them.
    private static final boolean OBSERVE_ADMISSION=Boolean.getBoolean("huntersgates.modernSmoke");
    private static final Map<ServerLevel,Map<UUID,Map<String,Object>>> ADMISSION=new WeakHashMap<>();
    private static final Map<ServerLevel,Map<String,Object>> ADMISSION_WINDOW=new WeakHashMap<>();
    private static final String PROGRESS = "huntersgates_progress";
    private static final String STUCK = "huntersgates_stuck";
    private static final String GENERATION = "huntersgates_generation";
    private static final String BOARD_UNTIL = "huntersgates_board_until";
    private static final String PATIENT_MISSING = "huntersgates_patient_missing_since";
    private static final long PATIENT_REJOIN_GRACE=200;
    private static final String CANCEL_DISPATCH="huntersgates_cancel_medical_dispatch";
    private static final Set<UUID> REMOVING = new java.util.HashSet<>();
    private RoadTrafficServer() {}

    public static TransportService.TripResult board(ServerPlayer player, TransportState state, Trip trip) {
        if (trip.terminal()) return fail("This ticket has already completed or been cancelled.");
        if((!trip.materialized()||!player.isPassenger())&&!com.huntersandgates.transport.service.TravelBorder.permitsNewBoarding(player,state,trip))
            return fail(com.huntersandgates.transport.service.TravelBorder.denial());
        if(trip.dispatching())return fail("Wait at your pickup until the actual ambulance arrives.");
        Route route = state.route(trip.currentRoute());
        if (route == null || !roadMode(route.mode())) return fail("Board this service at its native platform or terminal.");
        var origin = InfrastructureServer.facility(player.serverLevel(), route.origin()).orElse(null);
        if(trip.medicalDispatch()&&com.huntersandgates.transport.service.MedicalPickup.privateRoute(route.id())){
            var pickup=TransportService.medicalPickupPosition(player.serverLevel(),route.origin());
            if(pickup==null||player.distanceToSqr(pickup)>36)return fail("Stand beside the agreed verified roadside pickup.");
        }else if(TransportService.nativeRoadService(route)){
            if(trip.purpose()!=Purpose.PERSONAL||!trip.actor().equals(new Actor(ActorKind.PLAYER,player.getUUID()))
                    ||!NativeParkingAccess.permission(player.serverLevel(),origin)
                    ||!trip.materialized()&&!NativeParkingAccess.atConnector(player,origin))
                return fail("Walk along the measured public connector to your native taxi berth.");
        }else if (origin == null || player.distanceToSqr(Vec3.atCenterOf(origin.entrance())) > 24 * 24) return fail("Go to the departure entrance to board.");
        long cycle = TransportService.clock(player.server);
        if (cycle < trip.departureCycle()) return fail("This service is ready to board in " + Math.max(0,trip.departureCycle()-cycle) + " game seconds.");
        if(trip.medicalDispatch()&&(player.isPassenger()||!player.isAlive()||player.isSpectator()))
            return fail("Leave other vehicles before boarding your ambulance.");
        if (trip.materialized()) {
            Vehicle registration = state.vehicle(trip.vehicle());
            Entity existing = registration == null ? null : player.serverLevel().getEntity(registration.entityId());
            if (existing instanceof AutomobileEntity automobile && player.distanceToSqr(automobile) < (TransportService.nativeRoadService(route)?16:trip.medicalDispatch()?36:12*12)
                    &&(!TransportService.nativeRoadService(route)||Math.abs(automobile.getHSpeed())<.08&&player.hasLineOfSight(automobile)&&nativeReboard(player,route,origin))
                    && (!trip.medicalDispatch()||player.hasLineOfSight(automobile))
                    && player.startRiding(automobile, true)) return ok("Boarded your reserved vehicle.", trip.id());
            return fail("Your vehicle is already on its route; use its current stop.");
        }
        if(trip.medicalDispatch()){
            var path=TransportService.roadPath(player.serverLevel(),route);
            if(path==null)return fail("The medical departure route is no longer verified.");
            var start=path.sample(Math.min(path.distance()-1,trip.elapsed()*(double)path.distance()/Math.max(1,route.duration())),2);
            if(player.distanceToSqr(new Vec3(start.x(),start.y(),start.z()))>36)
                return fail("Stand within six blocks of the ambulance departure lane beside the pickup entrance.");
        }
        if(TransportService.nativeRoadService(route)){
            var path=TransportService.roadPath(player.serverLevel(),route);if(path==null)return fail("The original native road is unavailable.");
            double progress=Math.clamp(trip.elapsed()*(double)path.distance()/Math.max(1,route.duration()),2,path.distance()-2);
            var start=path.sample(progress,2);
            if(player.distanceToSqr(new Vec3(start.x(),start.y(),start.z()))>16)return fail("Stand within four blocks of the native taxi lane on the measured public connector.");
        }
        AutomobileEntity auto = begin(player.serverLevel(), state, trip);
        if (auto == null) return fail("The departure lane is occupied or the next road sections are not loaded safely.");
        if ((trip.medicalDispatch()||TransportService.nativeRoadService(route))&&!player.hasLineOfSight(auto)
                ||TransportService.nativeRoadService(route)&&player.distanceToSqr(auto)>16||!player.startRiding(auto, true)) {
            Trip current=state.trip(trip.id());
            if(current!=null&&TransportState.sharedRoad(state.vehicle(current.vehicle()))) {state.dematerialize(current.id(),current.vehicle(),cycle);SocietyServices.changed(player.server);}
            else retire(player.serverLevel(), state, auto, state.trip(trip.id()), cycle);
            return fail("Boarding was refused by the native vehicle.");
        }
        return ok("Boarded. The native vehicle is following the surveyed road to your destination.", trip.id());
    }

    private static boolean nativeReboard(ServerPlayer player,Route route,com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility origin){
        if(NativeParkingAccess.atConnector(player,origin))return true;
        var path=TransportService.roadPath(player.serverLevel(),route);if(path==null)return false;
        int x=player.getBlockX(),z=player.getBlockZ();var surface=path.surface16(x,z);
        return surface.isPresent()&&Math.abs(player.getY()-surface.getAsInt()/16.0)<=.75
                &&com.huntersandgates.transport.service.NativeRoadNavigation.traversableLoaded(player.serverLevel(),path,
                        List.of(new com.huntersandgates.transport.roads.NativeStreetStrip.Point(x,z)));
    }

    public static void tick(ServerLevel level) {
        var state = TransportService.state(level.getServer()); if (state == null) return;
        long cycle = TransportService.clock(level.getServer());
        Map<UUID, Drive> active = ACTIVE.computeIfAbsent(level, ignored -> new HashMap<>());
        // Oldest due view first: failed early entries cannot starve later
        // loaded bodies merely because HashMap iteration is stable.
        UUID nativeRestoreCandidate = active.entrySet().stream()
                .filter(e -> e.getValue().path == null && e.getValue().retryAfter <= cycle
                        &&!e.getValue().nativeBody.body.isRemoved()
                        &&level.getEntity(e.getKey())==e.getValue().nativeBody.body)
                .min(java.util.Comparator.<Map.Entry<UUID, Drive>>comparingLong(e -> e.getValue().retryAfter)
                        .thenComparing(Map.Entry::getKey)).map(Map.Entry::getKey).orElse(null);
        var terminalDepartures = terminalDepartures(level,state,active);
        for (var entry : List.copyOf(active.entrySet())) {
            Drive drive = entry.getValue(); AutomobileEntity auto=drive.nativeBody.body;
            if(auto.isRemoved()){retireRemoved(level,state,drive);continue;}
            Entity raw=level.getEntity(entry.getKey());
            Trip trip = state.trip(drive.tripId); Vehicle registration = state.vehicle(drive.vehicleId);
            if (!drive.nativeBody.matches(level,drive.vehicleId,registration)
                    ||trip==null||!trip.materialized()||!drive.vehicleId.equals(trip.vehicle())) {
                if(raw==auto||drive.nativeBody.observeRegistration(level))observeHalt(level,drive,auto,"original_tick_hold_1");
                active.remove(entry.getKey(),drive);continue;
            }
            if(municipalCourier(level,auto,trip.id())&&drive.path!=null){
                double at=drive.path.project(auto.getX(),auto.getZ(),Math.max(0,auto.getPersistentData().getDouble(PROGRESS)));
                var target=lookAhead(drive.path,at,auto);
                com.huntersandgates.transport.roads.RoadFurnitureServer.demandMunicipalTransit(level,auto,trip.id(),new Vec3(target.x(),target.y(),target.z()));
            }
            boolean registered=drive.nativeBody.observeRegistration(level);
            if(raw!=auto||!registered){
                if(raw==auto||raw==null&&registered)observeHalt(level,drive,auto,"original_tick_hold_2");
                if(raw!=null||!registered)active.remove(entry.getKey(),drive);
                continue;
            }
            if (auto.getPersistentData().hasUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)) {
                observeHalt(level,drive,auto,"original_tick_hold_3");
                if (registration.owner().kind() == ActorKind.PUBLIC && registration.renter() == null)
                    preparePublicIncidentRecovery(level,registration.id(),auto.getPersistentData().getUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT));
                continue;
            }
            if (drive.path == null) {
                // A saved authoritative body may join before its remote road
                // chunks. Keep that same body halted in the existing view owner.
                // At most one bounded restore is attempted per tick, and a
                // failed view waits one game second so other views get a turn.
                observeHalt(level,drive,auto,"original_tick_hold_4");
                if (!entry.getKey().equals(nativeRestoreCandidate)) continue;
                var restored = TransportService.roadPath(level, state.route(trip.currentRoute()));
                if (restored == null) {
                    active.put(entry.getKey(), drive.withPath(null,cycle == Long.MAX_VALUE ? cycle : cycle + 1));
                    continue;
                }
                drive = drive.withPath(restored,0);
                active.put(entry.getKey(), drive);
            }
            boolean dispatching=trip.dispatching();
            if(dispatching){
                var patient=level.getServer().getPlayerList().getPlayer(trip.actor().id());
                var tags=auto.getPersistentData();
                if(level.getGameTime()%20==0&&!com.huntersandgates.citylife.CityMedicalResponse.awaitingDispatch(patient,trip))
                    tags.putBoolean(CANCEL_DISPATCH,true);
                if(tags.getBoolean(CANCEL_DISPATCH)||auto.getPassengers().stream().anyMatch(e->!CityMedicalResponse.assignedCrew(trip,e))){
                    observeHalt(level,drive,auto,"original_tick_hold_5");
                    if(tags.getBoolean(CANCEL_DISPATCH)&&Math.abs(auto.getHSpeed())<=.02
                            &&auto.getDeltaMovement().horizontalDistanceSqr()<=.0004
                            &&state.canReserveRefund(trip.actor(),trip.refundable())
                            &&releaseCrewOnly(level,auto,trip)){
                        retire(level,state,auto,trip,cycle);
                        TransportService.cancelTrip(level.getServer(),trip.actor().id(),trip.id());
                        if(patient!=null)patient.sendSystemMessage(Component.literal("Ambulance dispatch ended; unused fare follows the native refund ledger."));
                    }
                    continue;
                }
            }
            // Only the deliberately empty outbound dispatch may drive without the patient.
            if(!dispatching&&trip.actor().kind()==ActorKind.PLAYER&&trip.purpose()==Purpose.EMERGENCY){
                boolean patientPresent=auto.getPassengers().stream().anyMatch(e->e instanceof ServerPlayer p
                        &&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&trip.actor().id().equals(p.getUUID()));
                if(!patientPresent){
                    observeHalt(level,drive,auto,"original_tick_hold_6");
                    var tags=auto.getPersistentData();long now=level.getGameTime();
                    if(!tags.contains(PATIENT_MISSING)||tags.getLong(PATIENT_MISSING)>now)tags.putLong(PATIENT_MISSING,now);
                    if(now-tags.getLong(PATIENT_MISSING)>=PATIENT_REJOIN_GRACE
                            &&Math.abs(auto.getHSpeed())<=.02&&auto.getDeltaMovement().horizontalDistanceSqr()<=.0004
                            &&state.canReserveRefund(trip.actor(),trip.refundable())&&releaseCrewOnly(level,auto,trip)){
                        retire(level,state,auto,trip,cycle);
                        var current=state.trip(trip.id());
                        if(current!=null&&!current.materialized()&&!current.terminal()){
                            TransportService.cancelTrip(level.getServer(),trip.actor().id(),trip.id());
                            state.removeIdlePublicVehicle(registration.id());SocietyServices.changed(level.getServer());
                            var patient=level.getServer().getPlayerList().getPlayer(trip.actor().id());
                            if(patient!=null)patient.sendSystemMessage(Component.literal(
                                    "Medical transport ended before arrival. Unused fare follows the native refund ledger."));
                        }
                    }
                    continue;
                }
                auto.getPersistentData().remove(PATIENT_MISSING);
            }
            boolean boarded=CityMedicalResponse.boardDispatchCrew(level,trip,auto);
            for(Trip passenger:state.passengers(registration.id())){
                // An expired assignment cannot stall other passengers or return a privately owned car to its origin.
                if(passenger.actor().kind()==ActorKind.HUNTER&&!com.huntersandgates.citylife.TransportHunterBridge.assignmentActive(level.getServer(),passenger.id()))continue;
                if(passenger.actor().kind()==ActorKind.HUNTER&&!com.huntersandgates.citylife.TransportHunterBridge.materializePassenger(level,passenger.actor().id(),passenger.id(),auto))boarded=false;
                if(passenger.actor().kind()==ActorKind.CIVILIAN&&!materializeCivilian(level,passenger,auto))boarded=false;
            }
            if(!boarded||level.getGameTime()<auto.getPersistentData().getLong(BOARD_UNTIL)){observeHalt(level,drive,auto,"original_tick_hold_7");continue;}
            Route route = state.route(trip.currentRoute());
            if (!state.available(route)) { observeHalt(level,drive,auto,"original_tick_hold_8"); continue; }
            if(TransportService.nativeRoadService(route)){
                var origin=InfrastructureServer.facility(level,route.origin()).orElse(null);var destination=InfrastructureServer.facility(level,route.destination()).orElse(null);
                if(!NativeParkingAccess.permission(level,origin)||!NativeParkingAccess.permission(level,destination)
                        ||trip.purpose()==Purpose.PERSONAL&&auto.getPassengers().stream().noneMatch(e->e instanceof ServerPlayer p
                        &&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&trip.actor().id().equals(p.getUUID()))){
                    observeHalt(level,drive,auto,"original_tick_hold_9");state.holdObserved(trip.id(),cycle);continue;
                }
            }
            if (drive.path.nativeObserved() && (drive.path.nativeHalfWidth() < 3
                    || !com.huntersandgates.transport.service.NativeRoadNavigation.matchesProvider(level, drive.path))) {
                observeHalt(level,drive,auto,"original_tick_hold_10"); continue;
            }
            if(trip.actor().kind()==ActorKind.PLAYER&&trip.purpose()==Purpose.EMERGENCY
                    &&registration.model().equals("huntersgates:ambulance"))
                medicalWarning(level,auto);
            double previous = Math.max(0, auto.getPersistentData().getDouble(PROGRESS));
            double progress = drive.path.project(auto.getX(), auto.getZ(), previous);
            auto.getPersistentData().putDouble(PROGRESS, progress);
            int stuck = auto.getPersistentData().getInt(STUCK);
            auto.getPersistentData().putInt(STUCK, progress > previous + 0.01 ? 0 : Math.min(1200, stuck + 1));
            boolean player = dispatching||auto.getPassengers().stream().anyMatch(e -> e instanceof ServerPlayer);
            if (!player && (state.options().trafficDensity() == 0 || !nearPlayer(level, auto.position(), 96)&&!municipalCourier(level,auto,trip.id()))) {
                if(TransportService.nativeRoadService(route)){observeHalt(level,drive,auto,"original_tick_hold_11");state.holdObserved(trip.id(),cycle);continue;}
                for(Trip passenger:state.passengers(registration.id()))state.physicalProgress(passenger.id(), (long) (progress * route.duration() / Math.max(1, drive.path.distance())));
                retire(level, state, auto, trip, cycle); continue;
            }
            var destination = drive.path.sample(drive.path.distance(), 0);
            double remaining = drive.path.distance() - progress;
            if (remaining <= AutomobilityAdapter.parkingApproach(auto) && auto.position().distanceToSqr(new Vec3(destination.x(), destination.y(), destination.z())) < Math.pow(AutomobilityAdapter.parkingApproach(auto)+2,2)) {
                observeHalt(level,drive,auto,"original_tick_hold_12");
                if (drive.path.nativeObserved() && (!pavementAhead(level, drive.path, progress,
                        Math.max(1.25, auto.getBbWidth()/2.0)) || !nativeSupportAtVehicle(level, drive.path, auto))) continue;
                if (Math.abs(auto.getHSpeed()) < 0.08) arrive(level, state, auto, trip, cycle);
                continue;
            }
            // The endpoint taper is a shared throat. Let its actual outgoing
            // owner clear the original blend before another car enters it.
            if (terminalDepartureAhead(level,state,drive,route,remaining,terminalDepartures)) {
                observeHalt(level,drive,auto,"original_tick_hold_13"); continue;
            }
            var target = lookAhead(drive.path, progress, auto);
            BlockPos targetBlock = BlockPos.containing(target.x(), target.y(), target.z());
            if (!loadedAhead(level, auto.blockPosition(), targetBlock) || !pavementAhead(level, drive.path, progress, Math.max(1.25, auto.getBbWidth()/2.0)) || !clearPath(level, drive.path,
                    new Vec3(target.x(), target.y(), target.z()), Math.max(2.5,auto.getBbWidth()), Math.max(3.0,auto.getBbHeight()))) {
                observeHalt(level,drive,auto,"original_tick_hold_14");
                if (!player && stuck >= 200&&!TransportService.nativeRoadService(route)) retire(level, state, auto, trip, cycle);
                continue;
            }
            // Stoplights at junctions alternate north/south and east/west, with an all-red clearance phase.
            if (com.huntersandgates.transport.roads.RoadFurnitureServer.shouldStopActiveVehicle(level, auto, new Vec3(target.x(),target.y(),target.z()), auto.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList())) { observeHalt(level,drive,auto,"original_tick_hold_15"); continue; }
            observeTrafficDecision(level,drive,"original_steer");
            AutomobilityAdapter.steer(auto, new Vec3(target.x(), target.y() + 0.5, target.z()), false);
            if (stuck >= 1000 && !player&&!TransportService.nativeRoadService(route)) retire(level, state, auto, trip, cycle);
        }
        if (level.getGameTime() % 20 == 0 && state.options().trafficDensity() > 0) {
            int budget = Math.min(4, state.options().trafficDensity() - active.size());
            if(OBSERVE_ADMISSION)ADMISSION_WINDOW.put(level,Map.of("game_tick",level.getGameTime(),
                    "active_drives",active.size(),"traffic_density",state.options().trafficDensity(),"budget",budget));
            // Full native re-observation is bounded but more expensive than a
            // frozen legacy path lookup. Rotate at most two eligible native
            // attempts per second, including failures, so a blocked departure
            // cannot consume every route inspection or starve later tickets.
            var nativeCandidates = state.trips().stream().filter(t -> !t.terminal() && !t.materialized()
                    && t.departureCycle() <= cycle).filter(t -> {
                        var r = state.route(t.currentRoute());
                        return r != null && r.roadEdges().stream().anyMatch(ref -> ref.startsWith("native-road/"));
                    }).map(Trip::id).toList();
            Set<UUID> nativeAttempts = new java.util.HashSet<>();
            for (int i = 0; i < Math.min(2, nativeCandidates.size()); i++)
                nativeAttempts.add(nativeCandidates.get((int)((Math.floorMod(cycle, nativeCandidates.size()) + i)
                        % nativeCandidates.size())));
            for (Trip trip : state.trips()) {
                if (budget <= 0) break;
                Route route = state.route(trip.currentRoute());
                boolean freight=route!=null&&route.mode()==Mode.FREIGHT_ROAD&&com.huntersandgates.citylife.CityFreightService.carriesParcel(level.getServer(),trip);
                boolean dispatch=trip.dispatching();
                if (trip.terminal() || trip.materialized() || !dispatch&&!freight&&trip.actor().kind() != ActorKind.CIVILIAN && trip.actor().kind() != ActorKind.HUNTER
                        || cycle < trip.departureCycle() || route == null || !roadMode(route.mode())) continue;
                if (route.roadEdges().stream().anyMatch(ref -> ref.startsWith("native-road/"))
                        && !nativeAttempts.contains(trip.id())) continue;
                if(dispatch){
                    var patient=level.getServer().getPlayerList().getPlayer(trip.actor().id());
                    if(!com.huntersandgates.citylife.CityMedicalResponse.awaitingDispatch(patient,trip)){
                        TransportService.cancelTrip(level.getServer(),trip.actor().id(),trip.id());continue;
                    }
                    if(!TransportService.loadedMedicalDispatchPath(level,route))continue;
                    if(begin(level,state,trip)!=null)budget--;
                    continue;
                }
                var current=TransportService.currentRoadPosition(level.getServer(),trip.id());
                if(current.isEmpty()){admissionFailure(level,trip,"missing_current_road_position",null,"");continue;}
                if(!nearPlayer(level,current.get(),96)&&!CityLifeService.municipalTransitDemand(level,trip.actor().id(),trip.id())){admissionFailure(level,trip,"no_customer_in_original_96_block_range",current.get(),"");continue;}
                AutomobileEntity auto = begin(level, state, trip);
                if (auto != null) {
                    if(freight){budget--;continue;}
                    if(trip.actor().kind()==ActorKind.HUNTER){
                        if(!com.huntersandgates.citylife.TransportHunterBridge.materializePassenger(level,trip.actor().id(),trip.id(),auto))AutomobilityAdapter.halt(auto);
                        budget--;continue;
                    }
                    if(!materializeCivilian(level,trip,auto))AutomobilityAdapter.halt(auto);
                    budget--;
                }
            }
        }
    }

    /** Local evacuation is immediate once the real bus is stopped and exits
     * are safe. Its exact body remains here until a funded timed tow accepts it. */
    public static boolean preparePublicIncidentRecovery(ServerLevel level,UUID vehicleId,UUID incidentId) {
        com.huntersandgates.country.CountryServer.requireThread(level.getServer());
        if(incidentId==null)return false;
        var state=TransportService.state(level.getServer());var registration=state==null?null:state.vehicle(vehicleId);
        if(registration==null||registration.owner().kind()!=ActorKind.PUBLIC||registration.renter()!=null
                ||!(level.getEntity(registration.entityId()) instanceof AutomobileEntity auto)||auto.isRemoved()
                ||!auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                ||!vehicleId.equals(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                ||!auto.getPersistentData().hasUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)
                ||!incidentId.equals(auto.getPersistentData().getUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)))return false;
        var city = CityLifeService.state(level.getServer());
        var incident = city == null ? null : city.incident(incidentId);
        if (incident == null || incident.nativeResolved() || incident.status() == com.huntersandgates.citylife.CityLifeState.IncidentStatus.CLOSED) {
            auto.getPersistentData().remove(com.huntersandgates.citylife.CityDisasterService.ACCIDENT);
            auto.getPersistentData().remove(com.huntersandgates.citylife.CityDisasterService.ACCIDENT_TICK); return false;
        }
        if(incident.kind()!=com.huntersandgates.citylife.CityLifeState.IncidentKind.ROAD_ACCIDENT
                ||!incident.source().equals("native-vehicle:"+vehicleId))return false;
        AutomobilityAdapter.halt(auto);
        if(Math.abs(auto.getHSpeed())>.02||auto.getDeltaMovement().horizontalDistanceSqr()>.0004)return false;
        if(registration.status()==VehicleStatus.PARKED&&registration.trip()==null&&state.passengers(vehicleId).isEmpty())return auto.getPassengers().isEmpty();
        List<Trip> tickets = state.passengers(registration.id());
        List<Entity> occupants = List.copyOf(auto.getPassengers());
        Trip staffed=tickets.size()==1&&tickets.getFirst().clinician()!=null?tickets.getFirst():null;
        if (tickets.isEmpty() || occupants.stream().anyMatch(p -> ticketForPassenger(level, tickets, p) == null
                &&!CityMedicalResponse.assignedCrew(staffed,p))) return false;
        Map<UUID, Vec3> crewExits=new java.util.LinkedHashMap<>();
        Map<UUID, Vec3> exits = new java.util.LinkedHashMap<>();
        List<net.minecraft.world.phys.AABB> reserved = new java.util.ArrayList<>();
        for (Entity body : occupants) {
            Trip ticket=ticketForPassenger(level,tickets,body);
            Vec3 exit = incidentExit(level, auto, body, reserved);
            if (exit == null) return false; // No passenger is moved until every local exit and refund can commit.
            if(ticket!=null)exits.put(ticket.id(),exit);else crewExits.put(body.getUUID(),exit);
        }
        CompoundTag nativeCopy;
        try {
            long generation=auto.getPersistentData().getLong(GENERATION);
            if(generation<1||TagParser.parseTag(registration.nativeData()).getCompound("NeoForgeData").getLong(GENERATION)!=generation)return false;
            nativeCopy = AutomobilityAdapter.capture(auto);
        }catch(Exception preserved){return false;}
        CompoundTag extension = nativeCopy.getCompound("NeoForgeData");
        extension.remove(AutomobilityAdapter.TRIP_TAG);
        nativeCopy.put("NeoForgeData", extension);
        boolean freight=tickets.size()==1&&tickets.getFirst().purpose()==Purpose.FREIGHT;
        boolean interrupted=freight?com.huntersandgates.citylife.CityFreightService.interruptRoadFreight(level,registration.id(),incidentId,
                auto.getPersistentData().getLong(GENERATION),nativeCopy.toString())
                :state.interruptPhysicalPublicService(registration.id(),TransportService.clock(level.getServer()),nativeCopy.toString());
        if(!interrupted)return false;
        for (Entity body : occupants) {
            Trip ticket = ticketForPassenger(level, tickets, body);
            if(ticket==null&&body instanceof Villager medic&&CityMedicalResponse.assignedCrew(staffed,medic)){
                CityMedicalResponse.crewDismounted(level,staffed,medic,crewExits.get(body.getUUID()));continue;
            }
            Vec3 exit = exits.get(ticket.id());
            body.stopRiding();
            if (body instanceof ServerPlayer player) {
                player.teleportTo(level, exit.x, exit.y, exit.z, player.getYRot(), player.getXRot());
                player.sendSystemMessage(Component.literal("This service stopped after a road accident. You have been let out beside the vehicle; unfinished fares are refunded."
                        +(freight?" Your original parcel awaits the timed tow and collection at its recorded recovery terminal.":"")));
            } else body.moveTo(exit.x, exit.y, exit.z, body.getYRot(), body.getXRot());
        }
        for (Trip ticket : tickets) {
            // A reserved NPC may still be walking to boarding. Null preserves
            // that person's actual view/anchor instead of inventing an exit.
            Vec3 exit = exits.get(ticket.id());
            if (ticket.actor().kind() == ActorKind.CIVILIAN)
                CityLifeService.interruptedTransit(level, ticket.actor().id(), ticket.id(), exit);
            else if (ticket.actor().kind() == ActorKind.HUNTER)
                com.huntersandgates.citylife.TransportHunterBridge.interruptedTransit(level, ticket.actor().id(), ticket.id(), exit);
            CityMedicalResponse.releaseDispatchCrew(level.getServer(),ticket,false);
            TransportService.claimRefund(level.getServer(), ticket.actor());
        }
        auto.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);removeActive(level,auto.getUUID());
        SocietyServices.changed(level.getServer());return true;
    }

    /** Bounded loaded walking space beside a stopped car; never the remote ticket destination. */
    private static Vec3 incidentExit(ServerLevel level, AutomobileEntity auto, Entity passenger,
                                     List<net.minecraft.world.phys.AABB> reserved) {
        double half = passenger == null ? .35 : passenger.getBbWidth() / 2.0;
        double height = passenger == null ? 1.95 : passenger.getBbHeight();
        BlockPos center = auto.blockPosition();
        for (int radius = 4; radius <= 12; radius += 2) for (int side = 0; side < 8; side++) {
            double angle = Math.PI * side / 4;
            int x = center.getX() + (int)Math.round(Math.cos(angle) * radius);
            int z = center.getZ() + (int)Math.round(Math.sin(angle) * radius);
            for (int dy : new int[]{0, 1, -1, 2, -2}) {
                BlockPos feet = new BlockPos(x, center.getY() + dy, z);
                if (!level.hasChunkAt(feet) || !level.getWorldBorder().isWithinBounds(feet)
                        || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                        || !level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) continue;
                Vec3 position = Vec3.atBottomCenterOf(feet);
                var box = new net.minecraft.world.phys.AABB(position.x - half, position.y + .01, position.z - half,
                        position.x + half, position.y + height, position.z + half);
                if (reserved.stream().anyMatch(b -> b.intersects(box.inflate(.2)))
                        || !level.noCollision(passenger, box)
                        || !level.getEntitiesOfClass(HitboxEntity.class, box.inflate(.2)).isEmpty()) continue;
                reserved.add(box); return position;
            }
        }
        return null;
    }

    /** Bounded roof warning particles and the original synthesized siren.
     * Neither effect changes light blocks, collisions or traffic priority. */
    private static void medicalWarning(ServerLevel level,AutomobileEntity auto){
        long now=level.getGameTime();
        if(now%10!=0)return;
        boolean red=(now/10)%2==0;
        var tint=new net.minecraft.core.particles.DustParticleOptions(
                red?new org.joml.Vector3f(1f,.16f,.12f):new org.joml.Vector3f(.12f,.35f,1f),.8f);
        Vec3 forward=auto.getLookAngle();
        var side=forward.cross(new Vec3(0,1,0)).normalize().scale(red?.48:-.48);
        var light=auto.position().add(forward.scale(.75)).add(side).add(0,auto.getBbHeight()+.1,0);
        level.sendParticles(tint,light.x,light.y,light.z,2,.06,.025,.06,0);
        // 1.6-second mono clip; a 40-tick interval prevents deliberate
        // overlapping loops. It ends naturally if the ambulance stops.
        if(now%40==0)level.playSound(null,auto.blockPosition(),com.huntersandgates.entity.PowerSounds.AMBULANCE_SIREN.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL,.75f,1f);
    }

    /** A crew dismount never moves a body beyond a checked local exit or discards an occupant. */
    private static boolean releaseCrewOnly(ServerLevel level,AutomobileEntity auto,Trip trip){
        if(auto.getPassengers().isEmpty())return true;
        if(auto.getPassengers().size()!=1||!(auto.getPassengers().getFirst() instanceof Villager medic)
                ||!CityMedicalResponse.assignedCrew(trip,medic))return false;
        Vec3 exit=incidentExit(level,auto,medic,new java.util.ArrayList<>());
        if(exit==null)return false;
        CityMedicalResponse.crewDismounted(level,trip,medic,exit);
        return auto.getPassengers().isEmpty();
    }

    /** Reuses the authoritative visible civilian instead of creating a second passenger. */
    private static boolean materializeCivilian(ServerLevel level,Trip trip,AutomobileEntity auto){
        Entity existing=level.getEntity(trip.actor().id());
        if(existing==null&&CityLifeService.municipalTransitDemand(level,trip.actor().id(),trip.id())){
            // Original municipal custody keeps the person's actual saved
            // position. Walk from that stance; never replace it at the car.
            existing=CityLifeService.prepareTransitPassenger(level,trip.actor().id(),trip.id(),auto.blockPosition());
            if(existing==null)return false;
        }
        if(existing!=null){
            if(!(existing instanceof Villager civilian)||!civilian.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)||!civilian.isAlive())return false;
            if(civilian.getVehicle()==auto)return true;
            if(civilian.isPassenger())return false;
            civilian.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip.id());
            if(civilian.distanceToSqr(auto)>16){civilian.setNoAi(false);civilian.getNavigation().moveTo(auto,1.0);return false;}
            civilian.getNavigation().stop();civilian.setNoAi(true);return civilian.startRiding(auto,true);
        }
        if(!CityLifeService.mayPublishView(level,trip.actor().id(),auto.blockPosition()))return false;
        Villager passenger=EntityType.VILLAGER.create(level);if(passenger==null)return false;
        passenger.setUUID(trip.actor().id());passenger.setPos(auto.position());passenger.setNoAi(true);passenger.setPersistenceRequired();
        passenger.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);passenger.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip.id());
        return level.addFreshEntity(passenger)&&passenger.startRiding(auto,true);
    }

    /** Only the real empty outbound body can acknowledge cancellation; the native tick retires it at rest. */
    public static TransportService.TripResult cancelMedicalDispatch(ServerLevel level,TransportState state,Trip trip){
        com.huntersandgates.country.CountryServer.requireThread(level.getServer());
        if(trip==null||!trip.dispatching()||!trip.materialized())return fail("No active outbound dispatch.");
        var vehicle=state.vehicle(trip.vehicle());
        if(vehicle==null||!trip.id().equals(vehicle.trip())||!(level.getEntity(vehicle.entityId()) instanceof AutomobileEntity auto)
                ||!auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                ||!vehicle.id().equals(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG)))
            return fail("The ambulance body is not loaded; cancellation requires native recovery or reload.");
        auto.getPersistentData().putBoolean(CANCEL_DISPATCH,true);
        AutomobilityAdapter.halt(auto);
        return ok("Dispatch cancellation requested. The real ambulance must stop safely before refund.",trip.id());
    }

    private static AutomobileEntity admissionFailure(ServerLevel level,Trip trip,String reason,Vec3 position,String detail){
        if(!OBSERVE_ADMISSION)return null;
        var entries=ADMISSION.computeIfAbsent(level,ignored->new java.util.LinkedHashMap<>());
        if(!entries.containsKey(trip.id())&&entries.size()>=64)entries.remove(entries.keySet().iterator().next());
        var row=new java.util.LinkedHashMap<String,Object>();row.put("game_tick",level.getGameTime());row.put("trip",trip.id().toString());
        row.put("route",trip.currentRoute());row.put("reason",reason);row.put("elapsed",trip.elapsed());
        row.put("position",position==null?List.of():List.of(position.x,position.y,position.z));
        row.put("detail",detail.length()>2048?detail.substring(0,2048):detail);entries.put(trip.id(),Map.copyOf(row));return null;
    }
    /** Read-only last original admission decision; no route, collision or native constructor is rerun. */
    public static Map<String,Object> admissionDiagnostics(ServerLevel level,UUID trip){
        if(!OBSERVE_ADMISSION||trip==null)return Map.of();
        var entries=ADMISSION.get(level);var last=entries==null?Map.<String,Object>of():entries.getOrDefault(trip,Map.of());
        return Map.of("last_original_decision",last,"last_original_window",ADMISSION_WINDOW.getOrDefault(level,Map.of()));
    }

    /** Read only the original active body, saved generation and materialized
     * ticket. HIDDEN remains a real native owner; this never loads its chunk. */
    private static void observeTrafficDecision(ServerLevel level,Drive drive,String decision){
        if(OBSERVE_ADMISSION){drive.nativeBody.trafficDecision=decision;drive.nativeBody.trafficDecisionTick=level.getGameTime();}
    }
    /** Captures the original branch only; invokes the exact original halt once.
     * No safety query is rerun and no movement, clock or ledger is changed. */
    private static void observeHalt(ServerLevel level,Drive drive,AutomobileEntity auto,String decision){
        observeTrafficDecision(level,drive,decision);AutomobilityAdapter.halt(auto);
    }

    private static Route terminalRoute(ServerLevel level,TransportState state,Drive drive) {
        if(drive.path==null||drive.path.nativeObserved()||drive.nativeBody.body.isRemoved()
                ||!drive.nativeBody.body.isAlive())return null;
        Trip trip=state.trip(drive.tripId);Vehicle vehicle=state.vehicle(drive.vehicleId);
        if(trip==null||!trip.materialized()||!drive.vehicleId.equals(trip.vehicle())
                ||!drive.nativeBody.matches(level,drive.vehicleId,vehicle)
                ||!NativeEntityRegistration.contains(level,drive.nativeBody.body))return null;
        return state.route(trip.currentRoute());
    }

    private static double nativeProgress(Drive drive) {
        var body=drive.nativeBody.body;
        return drive.path.project(body.getX(),body.getZ(),Math.max(0,body.getPersistentData().getDouble(PROGRESS)));
    }

    private static double terminalClearance(Drive drive) {
        return com.huntersandgates.transport.service.RoadLaneGeometry.ENDPOINT_BLEND_DISTANCE
                +AutomobilityAdapter.parkingApproach(drive.nativeBody.body);
    }

    private static boolean committedTerminalApproach(ServerLevel level,TransportState state,String endpoint) {
        for(Drive drive:ACTIVE.getOrDefault(level,Map.of()).values()) {
            Route route=terminalRoute(level,state,drive);
            if(route==null||!endpoint.equals(route.destination()))continue;
            double zone=terminalClearance(drive)+LOOK_AHEAD_DISTANCE;
            double remaining=drive.path.distance()-nativeProgress(drive);
            var end=drive.path.sample(drive.path.distance(),0);
            if(remaining<=zone&&drive.nativeBody.body.position().distanceToSqr(new Vec3(end.x(),end.y(),end.z()))<=zone*zone)
                return true;
        }
        return false;
    }

    /** One index per traffic tick; incoming drivers inspect only their own
     * endpoint, rather than scanning the entire active fleet for every car. */
    private static Map<String,List<Drive>> terminalDepartures(ServerLevel level,TransportState state,Map<UUID,Drive> active) {
        Map<String,List<Drive>> result=new HashMap<>();
        for(Drive drive:active.values()) {
            Route route=terminalRoute(level,state,drive);
            if(route!=null&&nativeProgress(drive)<=terminalClearance(drive))
                result.computeIfAbsent(route.origin(),ignored->new java.util.ArrayList<>()).add(drive);
        }
        return result;
    }

    private static boolean terminalDepartureAhead(ServerLevel level,TransportState state,Drive incoming,Route route,
                                                   double remaining,Map<String,List<Drive>> departures) {
        if(incoming.path.nativeObserved()||remaining>terminalClearance(incoming)+LOOK_AHEAD_DISTANCE)return false;
        for(Drive outgoing:departures.getOrDefault(route.destination(),List.of())) {
            if(outgoing==incoming)continue;
            Route current=terminalRoute(level,state,outgoing);
            if(current!=null&&route.destination().equals(current.origin())&&nativeProgress(outgoing)<=terminalClearance(outgoing))
                return true;
        }
        return false;
    }

    private static AutomobileEntity begin(ServerLevel level, TransportState state, Trip trip) {
        Route route = state.route(trip.currentRoute());
        RoadVehicleRoute.Path path = route == null ? null : TransportService.roadPath(level, route);
        if(path==null)return admissionFailure(level,trip,"missing_original_road_path",null,"");
        if(!state.available(route))return admissionFailure(level,trip,"route_unavailable",null,"");
        if(path.nativeObserved()&&(path.nativeHalfWidth()<3||path.distance()<8))return admissionFailure(level,trip,"native_envelope_not_admitted",null,"");
        if(TransportService.nativeRoadService(route)&&(trip.actor().kind()!=ActorKind.PLAYER
                ||trip.purpose()!=Purpose.PERSONAL&&trip.purpose()!=Purpose.FREIGHT
                ||trip.purpose()==Purpose.FREIGHT&&!com.huntersandgates.citylife.CityFreightService.carriesParcel(level.getServer(),trip)))return null;
        double startProgress = Math.min(path.distance() - 1,
                trip.elapsed() * (double) path.distance() / Math.max(1, route.duration()));
        // A snapshot ends at the measured entrance cross-section. Keep the
        // unpublished body's entire initial footprint inside that evidence.
        if (path.nativeObserved()) startProgress = Math.clamp(startProgress, 2, path.distance() - 2);
        var start = path.sample(startProgress, 2);
        Vec3 position = new Vec3(start.x(), start.y(), start.z());
        String run=trip.medicalDispatch()?trip.id()+":medical":route.mode()==Mode.BUS?route.id()+":"+trip.departureCycle():trip.id()+":"+trip.leg();
        Vehicle reserved=route.mode()==Mode.CAR?NpcVehicleTrips.reservedVehicle(state,trip):null;
        if(route.mode()==Mode.CAR&&reserved==null)return admissionFailure(level,trip,"missing_owned_car_reservation",position,"");
        UUID vehicleId = reserved==null?UUID.nameUUIDFromBytes(("fleet:"+run).getBytes(StandardCharsets.UTF_8)):reserved.id();
        Vehicle registration = state.vehicle(vehicleId);
        if(trip.medicalDispatch()&&!trip.dispatching()&&(registration==null||registration.status()!=VehicleStatus.STORED
                ||!registration.garage().equals(route.origin())||registration.nativeData().isEmpty()))return null;
        if(registration!=null&&TransportState.sharedRoad(registration)&&level.getEntity(registration.entityId()) instanceof AutomobileEntity existing){
            if(existing.getPersistentData().getDouble(PROGRESS)>2||level.getGameTime()>=existing.getPersistentData().getLong(BOARD_UNTIL))return null;
            long cycle=TransportService.clock(level.getServer());
            if(!state.materialize(trip.id(),vehicleId,cycle))return null;SocietyServices.changed(level.getServer());return existing;
        }
        UUID nativeIdentity=registration==null?UUID.nameUUIDFromBytes(("native:"+vehicleId).getBytes(StandardCharsets.UTF_8)):registration.entityId();
        // A hidden original still owns its UUID. Refuse another publication
        // before changing any ticket or saved generation; this is not admission.
        if(!level.getServer().isSameThread()
                ||!(level instanceof com.huntersandgates.mixin.NativeEntitySectionsAccessor nativeEntities)
                ||nativeEntities.huntersgates$nativeEntitySections().isLoaded(nativeIdentity))return null;
        if(!level.hasChunkAt(BlockPos.containing(position)))return admissionFailure(level,trip,"departure_chunk_unavailable",position,"");
        if(!AutomobilityAdapter.clear(level,position,3,3)||path.nativeObserved()&&!clearPath(level,path,position,3,3))return admissionFailure(level,trip,"original_departure_clearance_rejected",position,"");
        var nearby=level.getEntitiesOfClass(AutomobileEntity.class,new net.minecraft.world.phys.AABB(position,position).inflate(5));
        if(!nearby.isEmpty())return admissionFailure(level,trip,"automobile_inside_original_departure_spacing",position,
                OBSERVE_ADMISSION?nearby.stream().limit(8).map(e->e.getUUID()+"@"+e.position()).toList().toString():"");
        // A new opposed body must not be published in front of an already
        // committed incoming car. This preflight precedes every ledger write.
        if (!path.nativeObserved() && startProgress <= com.huntersandgates.transport.service.RoadLaneGeometry.ENDPOINT_BLEND_DISTANCE
                && committedTerminalApproach(level,state,route.origin()))
            return admissionFailure(level,trip,"committed_native_terminal_approach",position,"");
        if (registration == null) {
            if (state.vehicles().size() >= TransportState.MAX_VEHICLES) return admissionFailure(level,trip,"original_vehicle_registry_full",position,"");
            registration = new Vehicle(vehicleId, new Actor(ActorKind.PUBLIC, new UUID(0, route.country() + 1)),
                    trip.purpose() == Purpose.EMERGENCY ? "huntersgates:ambulance" : route.mode() == Mode.BUS ? "huntersgates:city_bus" : route.mode() == Mode.FREIGHT_ROAD ? "huntersgates:delivery_van" : "huntersgates:city_taxi",
                    route.origin(), VehicleStatus.STORED, nativeIdentity, null, null, -1, 0, true, Set.of(), 0, 100, "");
            state.registerVehicle(registration);
        }
        if (level.getEntity(registration.entityId()) != null || registration.trip() != null && !NpcVehicleTrips.isReserved(state,trip,registration)
                || registration.status() == VehicleStatus.WRECKED || registration.status()==VehicleStatus.RECOVERING)return admissionFailure(level,trip,"existing_native_identity_or_vehicle_reservation",position,"");
        var next = path.sample(Math.min(path.distance(), start.distance() + 4), 2);
        float yaw = (float) Math.toDegrees(Math.atan2(-(next.x() - start.x()), next.z() - start.z()));
        AutomobileEntity auto;
        long generation = 1;
        try {
            if (registration.nativeData().isEmpty()) auto = AutomobilityAdapter.create(level, registration.entityId(), registration.model(), position, yaw, true);
            else {
                CompoundTag stored = TagParser.parseTag(registration.nativeData());
                generation = Math.addExact(stored.getCompound("NeoForgeData").getLong(GENERATION), 1);
                auto = AutomobilityAdapter.restoreAutonomous(level, registration.entityId(), stored, position); auto.setYRot(yaw);
            }
        } catch(Exception unavailable){return admissionFailure(level,trip,"original_native_create_or_restore_exception",position,OBSERVE_ADMISSION?unavailable.getClass().getName()+":"+unavailable.getMessage():"");}
        auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG, vehicleId);
        auto.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG, trip.id());
        auto.getPersistentData().putDouble(PROGRESS, start.distance()); auto.getPersistentData().putLong(GENERATION, generation);
        // A retired generation may have exhausted its driving observation window.
        // The new native body must get time to respond before it can retire again.
        auto.getPersistentData().putInt(STUCK, 0);
        auto.getPersistentData().putLong(BOARD_UNTIL,level.getGameTime()+(route.mode()==Mode.BUS?80:0));
        auto.setCustomName(Component.literal(trip.purpose()==Purpose.EMERGENCY&&route.mode()==Mode.TAXI?"Medical ambulance":route.mode() == Mode.BUS ? "City shuttle" : route.mode() == Mode.FREIGHT_ROAD ? "Delivery vehicle" : "City taxi"));
        long cycle = TransportService.clock(level.getServer());
        if(!state.materialize(trip.id(),vehicleId,cycle)){auto.hitboxes.forEach(Entity::discard);return admissionFailure(level,trip,"original_materialization_refused",position,"");}
        state.captureVehicle(vehicleId, AutomobilityAdapter.capture(auto).toString(), registration.odometer(), registration.condition(), VehicleStatus.TRAVELLING);
        if (!level.addFreshEntity(auto)) {
            state.dematerialize(trip.id(),vehicleId,cycle);auto.hitboxes.forEach(Entity::discard);return admissionFailure(level,trip,"original_native_entity_publication_refused",position,"");
        }
        Drive admitted=new Drive(trip.id(),vehicleId,path,auto);
        admitted.nativeBody.observeRegistration(level);
        ACTIVE.computeIfAbsent(level, ignored -> new HashMap<>()).put(auto.getUUID(),admitted);
        SocietyServices.changed(level.getServer());admissionFailure(level,trip,"native_published",position,"");return auto;
    }

    private static void arrive(ServerLevel level, TransportState state, AutomobileEntity auto, Trip trip, long cycle) {
        UUID vehicleId=trip.vehicle();var route=state.route(trip.currentRoute());
        if(route==null)return;
        var facility=InfrastructureServer.facility(level,route.destination()).orElse(null);
        boolean roadside=trip.dispatching()&&com.huntersandgates.transport.service.MedicalPickup.privateRoute(route.id());
        if(!roadside&&(facility==null||!InfrastructureServer.isReady(level,facility.id())))return;
        if(trip.dispatching()){
            Vec3 pickup=roadside?TransportService.medicalPickupPosition(level,route.destination()):Vec3.atBottomCenterOf(facility.entrance());
            if(pickup==null||!level.hasChunkAt(BlockPos.containing(pickup)))return;
            var patient=level.getServer().getPlayerList().getPlayer(trip.actor().id());
            var original=state.vehicle(vehicleId);
            if(original==null
                    ||!com.huntersandgates.citylife.CityMedicalResponse.awaitingDispatch(patient,trip)
                    ||original.odometer()>Long.MAX_VALUE-state.route(trip.currentRoute()).distance()
                    ||!state.canArriveTogether(vehicleId,cycle))return;
            if(trip.clinician()!=null&&auto.getPassengers().stream().noneMatch(e->CityMedicalResponse.assignedCrew(trip,e)))return;
            if(!releaseCrewOnly(level,auto,trip))return;
            // Native terminal handoff: preserve the same registration, UUID and
            // original components at the physically reached pickup. The return
            // leg restores this body at the local departure lane, not a remote copy.
            String saved=AutomobilityAdapter.captureParked(auto).toString();
            if(saved.length()>131072||!state.arrivePhysical(trip.id(),vehicleId,cycle))return;
            state.registerVehicle(new Vehicle(original.id(),original.owner(),original.model(),route.destination(),VehicleStatus.STORED,
                    original.entityId(),null,null,-1,original.purchasePrice(),original.locked(),original.keys(),
                    original.odometer()+state.route(trip.currentRoute()).distance(),original.condition(),saved));
            removeActive(level,auto.getUUID());destroyManaged(auto);SocietyServices.changed(level.getServer());
            patient.sendSystemMessage(Component.literal("Your ambulance reached the pickup. Reopen Travel to board within two active game minutes."));
            return;
        }
        if(trip.actor().kind()==ActorKind.PLAYER&&trip.purpose()==Purpose.EMERGENCY
                &&auto.getPassengers().stream().noneMatch(e->e instanceof ServerPlayer p&&p.isAlive()&&!p.isRemoved()
                &&!p.isSpectator()&&trip.actor().id().equals(p.getUUID())))return;
        boolean nativeService=TransportService.nativeRoadService(route);
        if(nativeService&&(!NativeParkingAccess.ready(level,facility)
                ||trip.purpose()==Purpose.PERSONAL&&auto.getPassengers().stream().noneMatch(e->e instanceof ServerPlayer p&&p.isAlive()&&!p.isRemoved()&&trip.actor().id().equals(p.getUUID()))))return;
        var actualPassenger=auto.getPassengers().stream().filter(e->e.getUUID().equals(trip.actor().id())).findFirst().orElse(null);
        Vec3 exit=nativeService?NativeParkingAccess.localExit(level,facility,auto,actualPassenger,new java.util.ArrayList<>()):Vec3.atBottomCenterOf(facility.entrance());
        if(exit==null||!level.hasChunkAt(BlockPos.containing(exit))||!nativeService&&!level.noCollision(new net.minecraft.world.phys.AABB(exit,exit.add(.6,1.8,.6)))||!state.canArriveTogether(vehicleId,cycle))return;
        Villager crew=null;Vec3 crewExit=null;
        if(trip.clinician()!=null){
            crew=CityMedicalResponse.crewBody(level,trip);
            if(crew==null||crew.getVehicle()!=auto||!CityMedicalResponse.assignedCrew(trip,crew))return;
            var reserved=new java.util.ArrayList<net.minecraft.world.phys.AABB>();
            reserved.add(new net.minecraft.world.phys.AABB(exit,exit.add(.6,1.8,.6)));
            crewExit=incidentExit(level,auto,crew,reserved);
            if(crewExit==null)return;
        }
        List<Trip> tickets=state.passengers(vehicleId);Vehicle arriving=state.vehicle(vehicleId);
        boolean owned=NpcVehicleTrips.isReserved(state,trip,arriving);
        if(owned)state.captureVehicle(vehicleId,AutomobilityAdapter.captureParked(auto).toString(),arriving.odometer(),arriving.condition(),arriving.status());
        for(Trip ticket:tickets)if(!state.arrivePhysical(ticket.id(),vehicleId,cycle))throw new IllegalStateException("Preflighted shared arrival changed on the server thread");
        if(crew!=null){
            CityMedicalResponse.crewDismounted(level,trip,crew,crewExit);
            CityMedicalResponse.releaseDispatchCrew(level.getServer(),trip,true);
        }
        for(Entity passenger:List.copyOf(auto.getPassengers())){
            Trip ticket=ticketForPassenger(level,tickets,passenger);
            passenger.stopRiding();
            if(ticket==null)continue;
            if(passenger instanceof ServerPlayer player){
                // Original native local dismount at the physically reached entrance.
                player.teleportTo(level,exit.x,exit.y,exit.z,player.getYRot(),player.getXRot());
                if(ticket.purpose()==Purpose.EMERGENCY)player.sendSystemMessage(Component.literal(
                        "Medical transport arrived. Visit the clinic terminal or request a local medic; treatment is separate."));
            }
            else if(ticket.actor().kind()==ActorKind.HUNTER&&passenger instanceof net.solocraft.entity.HunterEntity)com.huntersandgates.citylife.TransportHunterBridge.retirePassenger(level,passenger,ticket.id(),true);
            else if(passenger.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))passenger.discard();
        }
        removeActive(level,auto.getUUID());destroyManaged(auto);Vehicle vehicle=state.vehicle(vehicleId);
        if(vehicle!=null&&!owned)state.captureVehicle(vehicleId,"",vehicle.odometer()+Math.max(1,state.route(trip.currentRoute()).distance()),vehicle.condition(),VehicleStatus.STORED);
        state.removeIdlePublicVehicle(vehicleId);SocietyServices.changed(level.getServer());
    }
    private static void retire(ServerLevel level, TransportState state, AutomobileEntity auto, Trip trip, long cycle) {
        if(auto.getPassengers().stream().anyMatch(p->p instanceof ServerPlayer)){AutomobilityAdapter.halt(auto);return;}
        Vehicle vehicle=state.vehicle(trip.vehicle());if(vehicle==null)return;
        List<Trip> tickets=state.passengers(vehicle.id());
        boolean owned=NpcVehicleTrips.isReserved(state,trip,vehicle);
        String stored=(owned?AutomobilityAdapter.captureParked(auto):AutomobilityAdapter.capture(auto)).toString();
        state.captureVehicle(vehicle.id(),stored,vehicle.odometer(),vehicle.condition(),vehicle.status());
        for(Entity passenger:List.copyOf(auto.getPassengers())){
            Trip ticket=ticketForPassenger(level,tickets,passenger);passenger.stopRiding();if(ticket==null)continue;
            if(ticket.actor().kind()==ActorKind.HUNTER&&passenger instanceof net.solocraft.entity.HunterEntity)com.huntersandgates.citylife.TransportHunterBridge.retirePassenger(level,passenger,ticket.id(),false);
            else if(passenger.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))passenger.discard();
        }
        for(Trip ticket:tickets)state.dematerialize(ticket.id(),vehicle.id(),cycle);
        state.captureVehicle(vehicle.id(),stored,vehicle.odometer(),vehicle.condition(),VehicleStatus.STORED);
        removeActive(level,auto.getUUID());destroyManaged(auto);SocietyServices.changed(level.getServer());
    }

    public static TransportService.TripResult collect(ServerPlayer player, UUID id) {
        var state = TransportService.state(player.server); Vehicle v = state == null ? null : state.vehicle(id);
        if (v == null || !com.huntersandgates.transport.service.VehicleOwnershipService.mayUse(player, v)
                || v.owner().kind() == ActorKind.PUBLIC && !player.getUUID().equals(v.renter())) return fail("You do not have a current key or rental for that vehicle.");
        var garage = InfrastructureServer.facility(player.serverLevel(), v.garage()).orElse(null);
        if (garage == null || !CityLifeService.canUseGarage(player,garage.id()) || !InfrastructureServer.isReady(player.serverLevel(), garage.id()) || player.distanceToSqr(Vec3.atCenterOf(garage.entrance())) > 24 * 24
                || v.status() != VehicleStatus.STORED || v.trip() != null) return fail("Collect a stored vehicle at its garage.");
        Vec3 position = Vec3.atBottomCenterOf(garage.entrance()).add(garage.facing().getStepX() * 5, 0, garage.facing().getStepZ() * 5);
        if (!AutomobilityAdapter.clear(player.serverLevel(), position, 3, 3)) return fail("The garage exit is occupied or unloaded.");
        try {
            AutomobileEntity auto = v.nativeData().isEmpty() ? AutomobilityAdapter.create(player.serverLevel(), v.entityId(), v.model(), position,
                    garage.facing().toYRot(), false) : AutomobilityAdapter.restore(player.serverLevel(), v.entityId(), TagParser.parseTag(v.nativeData()), position);
            long generation = v.nativeData().isEmpty() ? 1 : Math.addExact(TagParser.parseTag(v.nativeData()).getCompound("NeoForgeData").getLong(GENERATION),1);
            auto.getPersistentData().putLong(GENERATION,generation);
            auto.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG, id);
            auto.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
            state.captureVehicle(id, AutomobilityAdapter.capture(auto).toString(), v.odometer(), v.condition(), VehicleStatus.PARKED);
            if (!player.serverLevel().addFreshEntity(auto)) { state.captureVehicle(id, v.nativeData(), v.odometer(), v.condition(), VehicleStatus.STORED); auto.hitboxes.forEach(Entity::discard); return fail("Native vehicle publication was refused."); }
            SocietyServices.changed(player.server); return ok("Your registered vehicle is ready outside the garage.", id);
        } catch (Exception unavailable) { return fail("The saved vehicle components are unavailable; its original record is preserved."); }
    }

    public static TransportService.TripResult store(ServerPlayer player, UUID id) {
        var state = TransportService.state(player.server); Vehicle v = state == null ? null : state.vehicle(id);
        if (v == null || !com.huntersandgates.transport.service.VehicleOwnershipService.mayManage(player, v) || v.trip() != null) return fail("Only an authorized owner or renter can store an idle vehicle.");
        Entity raw = player.serverLevel().getEntity(v.entityId()); var garage = InfrastructureServer.facility(player.serverLevel(), v.garage()).orElse(null);
        if (!(raw instanceof AutomobileEntity auto) || garage == null || !CityLifeService.canUseGarage(player,garage.id()) || player.distanceToSqr(auto) > 12 * 12
                || auto.position().distanceToSqr(Vec3.atCenterOf(garage.entrance())) > 32 * 32 || !auto.getPassengers().isEmpty())
            return fail("Park at your garage and leave the vehicle before storing it.");
        state.captureVehicle(id, AutomobilityAdapter.capture(auto).toString(), v.odometer(), v.condition(), VehicleStatus.STORED);
        destroyManaged(auto); SocietyServices.changed(player.server); return ok("Vehicle, installed parts and native inventory stored together.", id);
    }

    /** Native hostile pickup obeys the existing locked-vehicle owner/key ledger. */
    public static boolean mayMount(Entity passenger, Entity entity) {
        if (!(passenger instanceof net.minecraft.world.entity.monster.Enemy)) return true;
        AutomobileEntity auto = entity instanceof AutomobileEntity a ? a : entity instanceof HitboxEntity h ? h.automobile() : null;
        if (auto == null || !auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                || !(auto.level() instanceof ServerLevel level)) return true;
        var state = TransportService.state(level.getServer());
        Vehicle vehicle = state == null ? null : state.vehicle(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG));
        return vehicle != null && vehicle.entityId().equals(auto.getUUID())
                && (!vehicle.locked() || vehicle.canUse(passenger.getUUID(),
                        Math.max(0, SocietyServices.nativeData(level.getServer()).getSimulationCycle())));
    }

    public static boolean mayInteract(ServerPlayer player, Entity entity) {
        AutomobileEntity auto = entity instanceof AutomobileEntity a ? a : entity instanceof HitboxEntity h ? h.automobile() : null;
        if (auto == null || !auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)) return true;
        var state = TransportService.state(player.server); Vehicle v = state == null ? null : state.vehicle(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG));
        if (v == null || v.status() == VehicleStatus.RECOVERING) return false;
        if (v.owner().kind() == ActorKind.PUBLIC && v.renter() == null) {
            return state.passengers(v.id()).stream().anyMatch(t->{
                if(!t.actor().equals(new Actor(ActorKind.PLAYER,player.getUUID())))return false;
                var route=state.route(t.currentRoute());
                if(TransportService.nativeRoadService(route)){
                    var origin=InfrastructureServer.facility(player.serverLevel(),route.origin()).orElse(null);
                    return t.purpose()==Purpose.PERSONAL&&NativeParkingAccess.permission(player.serverLevel(),origin)
                            &&(player.getVehicle()==auto||player.distanceToSqr(auto)<=16&&player.hasLineOfSight(auto)
                            &&Math.abs(auto.getHSpeed())<.08&&nativeReboard(player,route,origin)
                            &&com.huntersandgates.transport.service.TravelBorder.permitsNewBoarding(player,state,t));
                }
                return player.getVehicle()==auto||com.huntersandgates.transport.service.TravelBorder.permitsNewBoarding(player,state,t);
            });
        }
        return com.huntersandgates.transport.service.VehicleOwnershipService.mayUse(player, v);
    }

    public static boolean joined(ServerLevel level, Entity entity) {
        if (!(entity instanceof AutomobileEntity auto) || !auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)) return true;
        var state = TransportService.state(level.getServer()); if (state == null) return false;
        UUID id = auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG);
        Entity visible=level.getEntity(auto.getUUID());
        if(visible!=null&&visible!=auto)return false;
        var owners=ACTIVE.get(level);Drive previous=owners==null?null:owners.get(auto.getUUID());
        if(previous!=null){
            if(previous.nativeBody.observeRegistration(level)){
                // A later same-UUID join runs before native duplicate rejection.
                // It cannot replace an already registered original, even HIDDEN.
                if(previous.nativeBody.body!=auto)return false;
                return previous.nativeBody.matches(level,previous.vehicleId,state.vehicle(previous.vehicleId));
            }
            if(previous.nativeBody.body.isRemoved())retireRemoved(level,state,previous);
            else owners.remove(auto.getUUID(),previous); // rejected provisional add, never an admitted owner
        }
        Vehicle v = state.vehicle(id); // removal classification may have marked the original wrecked
        if (v == null || !v.entityId().equals(auto.getUUID()) || v.status() == VehicleStatus.STORED
                || v.status() == VehicleStatus.WRECKED || v.status() == VehicleStatus.RECOVERING
                ||!savedGeneration(v,auto.getPersistentData().getLong(GENERATION))) return false;
        List<Trip> passengers=state.passengers(v.id());
        if (!passengers.isEmpty()) {
            Trip trip = v.trip()==null?passengers.getFirst():state.trip(v.trip()); Route route = trip == null ? null : state.route(trip.currentRoute());
            var path = route == null ? null : TransportService.roadPath(level, route);
            if (trip == null || !trip.materialized() || !id.equals(trip.vehicle())) return false;
            if (path == null) {
                var saved = route == null ? null : RoadVehicleRoute.nativeReference(route.roadEdges()).orElse(null);
                if (saved == null || !route.verification().equals(saved.fingerprint())) return false;
                // Exact ledger/body generation checks above remain mandatory.
                // Missing loaded evidence cannot destroy their original body.
                AutomobilityAdapter.halt(auto);
            }
            ACTIVE.computeIfAbsent(level, ignored -> new HashMap<>()).put(auto.getUUID(), new Drive(trip.id(), id, path, auto));
        }
        return true;
    }
    public static void left(ServerLevel level, Entity entity) {
        if (!(entity instanceof AutomobileEntity auto) || REMOVING.contains(auto.getUUID())
                || !auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)) return;
        var state = TransportService.state(level.getServer()); Vehicle v = state == null ? null : state.vehicle(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG));
        var owners=ACTIVE.get(level);Drive drive=owners==null?null:owners.get(auto.getUUID());
        if(drive!=null){
            if(drive.nativeBody.body!=auto)return;
            if(!drive.nativeBody.matches(level,drive.vehicleId,v)){owners.remove(auto.getUUID(),drive);return;}
            boolean registered=drive.nativeBody.observeRegistration(level);
            // A genuine onRemove callback has already removed section membership,
            // but its public lookup remains exact until onTrackingEnd returns.
            if(level.getEntity(auto.getUUID())==auto)drive.nativeBody.observedRegistered=true;
            Trip trip=state.trip(drive.tripId);
            if(auto.getRemovalReason()==null&&registered&&trip!=null&&trip.materialized()&&drive.vehicleId.equals(trip.vehicle())){
                AutomobilityAdapter.halt(auto);captureDeparture(level,state,v,auto);return;
            }
            if(drive.nativeBody.observedRegistered)captureDeparture(level,state,v,auto);
            owners.remove(auto.getUUID(),drive);return;
        }
        // Idle managed vehicles have no Drive. Preserve their genuine native
        // leave capture without accepting a stale or unpublished lookalike.
        if(v==null||!v.entityId().equals(auto.getUUID())||level.getEntity(auto.getUUID())!=auto
                ||!savedGeneration(v,auto.getPersistentData().getLong(GENERATION)))return;
        captureDeparture(level,state,v,auto);
    }
    private static void retireRemoved(ServerLevel level,TransportState state,Drive drive){
        var owners=ACTIVE.get(level);
        if(owners==null||owners.get(drive.nativeBody.entityId)!=drive)return;
        var body=drive.nativeBody.body;var vehicle=state.vehicle(drive.vehicleId);
        Entity visible=level.getEntity(drive.nativeBody.entityId);
        if(drive.nativeBody.observedRegistered&&body.getRemovalReason()!=null
                &&(visible==null||visible==body)&&drive.nativeBody.matches(level,drive.vehicleId,vehicle)
                &&vehicle.status()!=VehicleStatus.STORED&&vehicle.status()!=VehicleStatus.WRECKED&&vehicle.status()!=VehicleStatus.RECOVERING)
            captureDeparture(level,state,vehicle,body);
        // An unobserved provisional HIDDEN add cannot prove whether it was ever
        // accepted. Retire that view without inventing destruction settlement.
        owners.remove(drive.nativeBody.entityId,drive);
    }
    private static void captureDeparture(ServerLevel level,TransportState state,Vehicle v,AutomobileEntity auto){
        // Natural chunk unloading preserves native custody and unfinished fare.
        boolean destroyed = auto.getRemovalReason() != null && auto.getRemovalReason().shouldDestroy();
        if(destroyed)for(Trip trip:state.passengers(v.id())){
            if(!state.dematerialize(trip.id(),v.id(),TransportService.clock(level.getServer())))continue;
            // An actual destroyed staffed ambulance cannot retain a reusable
            // pickup or wait forever for a body that no longer exists.
            if(trip.medicalDispatch())TransportService.cancelTrip(level.getServer(),trip.actor().id(),trip.id());
        }
        state.captureVehicle(v.id(), destroyed ? "" : AutomobilityAdapter.capture(auto).toString(), v.odometer(),
                destroyed ? 0 : v.condition(),destroyed ? VehicleStatus.WRECKED : v.status());
        SocietyServices.changed(level.getServer());
    }
    private static Trip ticketForPassenger(ServerLevel level,List<Trip> tickets,Entity passenger){
        if(passenger instanceof net.solocraft.entity.HunterEntity hunter){
            var profile=com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()),hunter);
            if(profile==null||!passenger.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG))return null;
            UUID tagged=passenger.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG);
            return tickets.stream().filter(t->t.actor().kind()==ActorKind.HUNTER&&t.actor().id().equals(profile.hunterId)&&t.id().equals(tagged)).findFirst().orElse(null);
        }
        return tickets.stream().filter(t->t.actor().kind()!=ActorKind.HUNTER&&t.actor().id().equals(passenger.getUUID())).findFirst().orElse(null);
    }
    private static void removeActive(ServerLevel level, UUID entity) { var active = ACTIVE.get(level); if (active != null) active.remove(entity); }
    /** Stop the original NPC-owned car at its incident before a separately
     * quoted tow. A player's body or rental is never evacuated by this path. */
    public static boolean prepareNpcIncidentRecovery(ServerLevel level,UUID vehicleId,UUID incidentId){
        com.huntersandgates.country.CountryServer.requireThread(level.getServer());
        var state=TransportService.state(level.getServer());var vehicle=state==null?null:state.vehicle(vehicleId);
        var city=CityLifeService.state(level.getServer());var incident=city==null?null:city.incident(incidentId);
        if(vehicle==null||vehicle.renter()!=null||vehicle.owner().kind()!=ActorKind.CIVILIAN
                &&vehicle.owner().kind()!=ActorKind.HUNTER&&vehicle.owner().kind()!=ActorKind.GUILD
                ||incident==null||incident.kind()!=com.huntersandgates.citylife.CityLifeState.IncidentKind.ROAD_ACCIDENT
                ||incident.nativeResolved()||incident.status()==com.huntersandgates.citylife.CityLifeState.IncidentStatus.CLOSED
                ||!incident.source().equals("native-vehicle:"+vehicleId))return false;
        if(!(level.getEntity(vehicle.entityId()) instanceof AutomobileEntity auto)||auto.isRemoved()
                ||!auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                ||!vehicleId.equals(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                ||!auto.getPersistentData().hasUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)
                ||!incidentId.equals(auto.getPersistentData().getUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)))return false;
        if(auto.getPassengers().stream().anyMatch(p->p instanceof ServerPlayer))return false;
        AutomobilityAdapter.halt(auto);
        if(Math.abs(auto.getHSpeed())>.02||auto.getDeltaMovement().horizontalDistanceSqr()>.0004)return false;
        if(vehicle.status()==VehicleStatus.PARKED&&vehicle.trip()==null&&state.passengers(vehicleId).isEmpty())return auto.getPassengers().isEmpty();
        List<Trip> tickets=state.passengers(vehicleId);if(tickets.size()!=1)return false;
        var exits=new java.util.LinkedHashMap<Entity,Vec3>();
        for(Entity passenger:List.copyOf(auto.getPassengers())){
            Trip ticket=ticketForPassenger(level,tickets,passenger);
            if(ticket==null||ticket.actor().kind()!=ActorKind.CIVILIAN&&ticket.actor().kind()!=ActorKind.HUNTER)return false;
            Vec3 exit=npcIncidentExit(level,auto,passenger,List.copyOf(exits.values()));if(exit==null)return false;exits.put(passenger,exit);
        }
        CompoundTag captured;
        try{
            long generation=auto.getPersistentData().getLong(GENERATION);
            if(generation<1||TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData").getLong(GENERATION)!=generation)return false;
            captured=AutomobilityAdapter.captureParked(auto);captured.getCompound("NeoForgeData").remove(AutomobilityAdapter.TRIP_TAG);
        }catch(Exception preserved){return false;}
        if(!state.interruptPhysicalNpcVehicle(vehicleId,TransportService.clock(level.getServer()),captured.toString()))return false;
        removeActive(level,auto.getUUID());auto.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
        Set<UUID> synchronizedTickets=new java.util.HashSet<>();
        for(var entry:exits.entrySet()){
            Entity passenger=entry.getKey();Vec3 exit=entry.getValue();Trip ticket=ticketForPassenger(level,tickets,passenger);
            synchronizedTickets.add(ticket.id());
            passenger.stopRiding();passenger.moveTo(exit.x,exit.y,exit.z,passenger.getYRot(),passenger.getXRot());
            if(ticket.actor().kind()==ActorKind.CIVILIAN)CityLifeService.interruptedTransit(level,ticket.actor().id(),ticket.id(),exit);
            else com.huntersandgates.citylife.TransportHunterBridge.interruptedTransit(level,ticket.actor().id(),ticket.id(),exit);
        }
        for(Trip ticket:tickets){
            if(!synchronizedTickets.contains(ticket.id())){
                var body=ticket.actor().kind()==ActorKind.CIVILIAN?CityLifeService.transitBody(level,ticket.actor().id())
                        :com.huntersandgates.citylife.TransportHunterBridge.transitBody(level,ticket.actor().id());
                Vec3 current=body==null?null:body.position();
                if(ticket.actor().kind()==ActorKind.CIVILIAN)CityLifeService.interruptedTransit(level,ticket.actor().id(),ticket.id(),current);
                else com.huntersandgates.citylife.TransportHunterBridge.interruptedTransit(level,ticket.actor().id(),ticket.id(),current);
            }
            TransportService.claimRefund(level.getServer(),ticket.actor());
        }
        SocietyServices.changed(level.getServer());return true;
    }

    /** Loaded, collision-free local exits, also reusable by public recovery. */
    private static Vec3 npcIncidentExit(ServerLevel level,AutomobileEntity auto,Entity passenger,List<Vec3> occupied){
        int y=auto.getBlockY();double half=Math.max(.3,passenger.getBbWidth()/2.0),height=Math.max(1.8,passenger.getBbHeight());
        for(int radius=2;radius<=12;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(Math.abs(dx)!=radius&&Math.abs(dz)!=radius)continue;
            for(int dy=2;dy>=-3;dy--){
                BlockPos feet=new BlockPos(auto.getBlockX()+dx,y+dy,auto.getBlockZ()+dz);if(!level.hasChunkAt(feet))continue;
                Vec3 point=Vec3.atBottomCenterOf(feet);
                if(occupied.stream().anyMatch(p->p.distanceToSqr(point)<1.5*1.5)||!level.getFluidState(feet).isEmpty()
                        ||!level.getBlockState(feet.below()).isCollisionShapeFullBlock(level,feet.below()))continue;
                if(level.noCollision(passenger,new net.minecraft.world.phys.AABB(point.x-half,point.y,point.z-half,point.x+half,point.y+height,point.z+half)))return point;
            }
        }
        return null;
    }
    /** The recovery owner commits native NBT and payment before removing this exact loaded view. */
    public static boolean retireForRecovery(ServerLevel level, UUID vehicleId) {
        com.huntersandgates.country.CountryServer.requireThread(level.getServer());
        var state = TransportService.state(level.getServer());
        Vehicle vehicle = state == null ? null : state.vehicle(vehicleId);
        if (vehicle == null || vehicle.status() != VehicleStatus.RECOVERING || vehicle.trip() != null
                || !state.passengers(vehicleId).isEmpty()) return false;
        Entity entity = level.getEntity(vehicle.entityId());
        if (!(entity instanceof AutomobileEntity auto) || auto.isRemoved() || !auto.getPassengers().isEmpty()
                || Math.abs(auto.getHSpeed()) > 0.02 || auto.getDeltaMovement().horizontalDistanceSqr() > .0004
                || !auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                || !vehicleId.equals(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))) return false;
        try {
            long generation=auto.getPersistentData().getLong(GENERATION);
            if(generation<1||TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData").getLong(GENERATION)!=generation)return false;
        } catch(Exception preserved) { return false; }
        removeActive(level, auto.getUUID());
        destroyManaged(auto);
        return auto.isRemoved();
    }
    private static void destroyManaged(AutomobileEntity auto) {
        REMOVING.add(auto.getUUID());
        try {
            // Native destroyAutomobile removes the chest attachment and drops its contents even with drops=false.
            // These views were captured into the registry: discard only their bodies, preserving that one inventory.
            auto.hitboxes.forEach(Entity::discard);
            auto.discard();
        } finally { REMOVING.remove(auto.getUUID()); }
    }
    /** Loading permission is owned by this exact admitted drive, registration,
     * generation and living original passenger, including a native HIDDEN
     * section. It cannot restore a removed body or create a replacement. */
    public static boolean municipalCourier(ServerLevel level,Entity body,UUID tripId){
        var active=ACTIVE.get(level);var drive=active==null?null:active.get(body.getUUID());
        var state=TransportService.state(level.getServer());var trip=state==null?null:state.trip(tripId);
        if(drive==null||drive.nativeBody.body!=body||!drive.tripId.equals(tripId)||body.isRemoved()||!body.isAlive()
                ||trip==null||!trip.materialized()||!drive.vehicleId.equals(trip.vehicle())
                ||!drive.nativeBody.matches(level,drive.vehicleId,state.vehicle(drive.vehicleId))
                ||!NativeEntityRegistration.contains(level,body)
                ||!CityLifeService.municipalTransitDemand(level,trip.actor().id(),tripId))return false;
        return body.getPassengers().stream().anyMatch(passenger->passenger instanceof Villager&&passenger.isAlive()
                &&!passenger.isRemoved()&&passenger.getUUID().equals(trip.actor().id())
                &&passenger.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                &&NativeEntityRegistration.contains(level,passenger));
    }
    private static boolean nearPlayer(ServerLevel level, Vec3 position, int radius) { return level.players().stream().anyMatch(p -> !p.isSpectator() && p.position().distanceToSqr(position) < radius * radius); }
    /** Keep the entire checked footprint inside a terminal-only road's end.
     * Terminal pavement ends at the reserved entrance, while the native vehicle
     * brakes earlier using its existing physical parking approach. */
    public static RoadVehicleRoute.Sample lookAhead(RoadVehicleRoute.Path path, double progress, AutomobileEntity auto) {
        double halfWidth = Math.max(2.5, auto.getBbWidth()) / 2;
        double finalTarget = Math.max(0, path.distance() - halfWidth);
        return path.sample(Math.min(finalTarget, progress + LOOK_AHEAD_DISTANCE), 2);
    }
    private static boolean loadedAhead(ServerLevel level, BlockPos from, BlockPos to) {
        if (Math.abs((long)from.getX()) > 29_999_984 || Math.abs((long)from.getZ()) > 29_999_984
                || Math.abs((long)to.getX()) > 29_999_984 || Math.abs((long)to.getZ()) > 29_999_984
                || Math.abs((long)from.getX()-to.getX()) > 128 || Math.abs((long)from.getZ()-to.getZ()) > 128)
            return false;
        for (int x = Math.floorDiv(Math.min(from.getX(), to.getX()) - 4, 16); x <= Math.floorDiv(Math.max(from.getX(), to.getX()) + 4, 16); x++)
            for (int z = Math.floorDiv(Math.min(from.getZ(), to.getZ()) - 4, 16); z <= Math.floorDiv(Math.max(from.getZ(), to.getZ()) + 4, 16); z++) if (!level.hasChunk(x, z)) return false;
        return true;
    }
    /** Loaded construction receipts and actual supporting collision are both required ahead of a native car. */
    private static boolean pavementAhead(ServerLevel level, RoadVehicleRoute.Path path, double progress, double halfWidth) {
        if (path.nativeObserved()) {
            var columns = new java.util.ArrayList<com.huntersandgates.transport.roads.NativeStreetStrip.Point>();
            try {
                for (double ahead = progress; ahead <= Math.min(path.distance(), progress + 10); ahead += 1)
                    for (double lane : new double[]{2-halfWidth, 2, 2+halfWidth}) {
                        var point = path.sample(ahead, lane);
                        columns.add(new com.huntersandgates.transport.roads.NativeStreetStrip.Point(
                                (int)Math.floor(point.x()), (int)Math.floor(point.z())));
                    }
            } catch (IllegalArgumentException | IllegalStateException outsideMeasuredRoad) { return false; }
            return !columns.isEmpty() && com.huntersandgates.transport.service.NativeRoadNavigation
                    .traversableLoaded(level, path, columns);
        }
        for (double ahead = progress; ahead <= Math.min(path.distance(), progress + 10); ahead += 1) {
            for (double lane : new double[]{2-halfWidth, 2, 2+halfWidth}) {
                var point = path.sample(ahead, lane);
                if (!RoadConstructionServer.traversableLoaded(level, (int)Math.floor(point.x()), (int)Math.floor(point.z()))) return false;
            }
        }
        return true;
    }
    private static boolean clearPath(ServerLevel level, RoadVehicleRoute.Path path, Vec3 position,
                                     double width, double height) {
        return path.nativeObserved() ? AutomobilityAdapter.clearObservedRoad(level, path, position, width, height)
                : AutomobilityAdapter.clearRoad(level, RoadConstructionServer.planFor(level).orElse(null),
                        position, width, height);
    }
    private static boolean nativeSupportAtVehicle(ServerLevel level, RoadVehicleRoute.Path path, AutomobileEntity auto) {
        double half = Math.max(2.5, auto.getBbWidth()) / 2;
        if (!Double.isFinite(auto.getX() + auto.getZ() + half) || half > 6
                || Math.abs(auto.getX()) > 2_000_000 || Math.abs(auto.getZ()) > 2_000_000) return false;
        var columns = new java.util.ArrayList<com.huntersandgates.transport.roads.NativeStreetStrip.Point>();
        for (int x = (int)Math.floor(auto.getX()-half); x <= (int)Math.floor(auto.getX()+half-1e-7); x++)
            for (int z = (int)Math.floor(auto.getZ()-half); z <= (int)Math.floor(auto.getZ()+half-1e-7); z++)
                columns.add(new com.huntersandgates.transport.roads.NativeStreetStrip.Point(x,z));
        return com.huntersandgates.transport.service.NativeRoadNavigation.traversableLoaded(level,path,columns);
    }
    /** At most four failed loaded columns; observes the same native support and
     * headroom checks without loading chunks, repairing blocks or granting travel. */
    private static String pavementFailureSamples(ServerLevel level,RoadVehicleRoute.Path path,double progress,double halfWidth){
        if (path.nativeObserved()) return "native_provider_matches="
                + com.huntersandgates.transport.service.NativeRoadNavigation.matchesProvider(level, path)
                + ", source=" + path.sourceFingerprint() + ", width=" + path.nativeHalfWidth();
        var plan=RoadConstructionServer.planFor(level).orElse(null);
        if(plan==null)return "physical_plan_unavailable";
        var failures=new java.util.ArrayList<Map<String,Object>>();var seen=new java.util.HashSet<Long>();
        for(double ahead=progress;ahead<=Math.min(path.distance(),progress+10)&&failures.size()<4;ahead+=1)
            for(double lane:new double[]{2-halfWidth,2,2+halfWidth}){
                if(failures.size()>=4)break;
                var point=path.sample(ahead,lane);int x=(int)Math.floor(point.x()),z=(int)Math.floor(point.z());
                if(!seen.add(net.minecraft.world.level.ChunkPos.asLong(x,z))||RoadConstructionServer.traversableLoaded(level,x,z))continue;
                var facts=new java.util.LinkedHashMap<String,Object>();facts.put("x",x);facts.put("z",z);
                var column=plan.surface(x,z).orElse(null);facts.put("column",column==null?"absent":column.toString());
                var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);facts.put("loaded",chunk!=null);
                if(chunk!=null){
                    boolean proof=chunk.hasData(RoadConstructionServer.CHUNK_PROOF);facts.put("has_proof",proof);
                    facts.put("proof_matches",proof&&plan.fingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF)));
                    if(column!=null){
                        var at=new BlockPos(x,column.floorY(),z);var support=chunk.getBlockState(at);
                        facts.put("floor_y",column.floorY());facts.put("surface_y",column.surfaceY());facts.put("support",support.toString());
                        facts.put("support_fluid",support.getFluidState().toString());facts.put("support_shape",support.getCollisionShape(chunk,at).toString());
                        var headroom=new java.util.ArrayList<String>();
                        for(int y=column.floorY()+1;y<=column.floorY()+com.huntersandgates.transport.roads.RoadConstructionPlan.CLEARANCE;y++){
                            var pos=new BlockPos(x,y,z);var state=chunk.getBlockState(pos);
                            if(!state.isAir()||!state.getFluidState().isEmpty())headroom.add(y+"="+state+"/fluid="+state.getFluidState()+"/shape="+state.getCollisionShape(chunk,pos));
                        }
                        facts.put("non_air_headroom",headroom);
                    }
                }
                failures.add(Map.copyOf(facts));
            }
        return failures.toString();
    }
    /** Bounded read-only inspection of the same physical gates used by the chauffeur. */
    public static Map<String,String> diagnostics(ServerLevel level,UUID vehicleId){
        var published=com.huntersandgates.society.SocietyServices.publishedRoadRegistrationDiagnostics(level.getServer(),vehicleId).orElse(null);
        if(published==null)return Map.of("state","unobserved_owner","ownerObserved","false","observedTick",Long.toString(level.getGameTime()));
        var vehicle=published.registration();
        if(vehicle==null){
            var missing=new java.util.LinkedHashMap<>(published.facts());missing.put("state","unknown_registration");
            missing.put("ownerObserved","true");missing.put("observedTick",Long.toString(level.getGameTime()));return Map.copyOf(missing);
        }
        Entity raw=level.getEntity(vehicle.entityId());
        if(!(raw instanceof AutomobileEntity auto)){
            var absent=new java.util.LinkedHashMap<>(published.facts());absent.put("state","no_loaded_native_vehicle");
            absent.put("status",vehicle.status().name());absent.put("ownerObserved","true");
            absent.put("observedTick",Long.toString(level.getGameTime()));return Map.copyOf(absent);
        }
        Drive drive=ACTIVE.getOrDefault(level,Map.of()).get(auto.getUUID());
        var nativeData=auto.getPersistentData();
        UUID incident=nativeData.hasUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)
                ?nativeData.getUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT):null;
        var context=com.huntersandgates.society.SocietyServices.publishedRoadDiagnostics(level.getServer(),vehicleId,
                drive==null?null:drive.tripId(),incident,true).orElseThrow();
        Map<String,String> result=new java.util.LinkedHashMap<>(context.facts());
        result.put("ownerObserved","true");result.put("observedTick",Long.toString(level.getGameTime()));
        addNativeDriverFacts(result,"",auto,drive,context.registration());
        result.put("position",auto.position().toString());result.put("speed",Float.toString(auto.getHSpeed()));
        result.put("yaw",Float.toString(auto.getYRot()));result.put("nativeTicks",Integer.toString(auto.tickCount));
        result.put("nativeEntityTicking",Boolean.toString(level.isPositionEntityTicking(auto.blockPosition())));
        result.put("nativeDistanceTicking",Boolean.toString(level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(auto.chunkPosition().toLong())));
        result.put("nativeFrozen",Boolean.toString(level.tickRateManager().isEntityFrozen(auto)));
        result.put("nativeVelocity",auto.getDeltaMovement().toString());
        result.put("nativeChunk",auto.chunkPosition().toString());
        result.put("playerTracking",auto.getPassengers().stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast)
                .map(p->p.getUUID()+"/ticks="+p.tickCount+"/position="+p.position()+"/lastSection="+p.getLastSectionPos()
                        +"/camera="+p.getCamera().getUUID()+"/ticking="+level.isPositionEntityTicking(p.blockPosition()))
                .toList().toString());
        result.put("nativeHitboxes",auto.hitboxes.stream().filter(h->!h.isRemoved()).limit(8).map(h->h.getBoundingBox().toString()).toList().toString());
        result.put("input",auto.input.accelerating+"/"+auto.input.braking+"/"+auto.input.steering);
        result.put("front",auto.getFrontAttachment().getClass().getSimpleName());
        if(auto.getFrontAttachment() instanceof CityAutopilotAttachment driver){
            result.put("driverStop",driver.stopReason());result.put("driverCommand",driver.commandDescription());
            if(driver.blockingVehicle()!=null){
                result.put("blockingVehicle",driver.blockingVehicle().toString());
                Entity obstacle=level.getEntity(driver.blockingVehicle());
                result.put("blockingLoadedNativeVehicle",Boolean.toString(obstacle instanceof AutomobileEntity));
                if(obstacle instanceof AutomobileEntity other){
                    result.put("blockingPosition",other.position().toString());result.put("blockingYaw",Float.toString(other.getYRot()));
                    result.put("blockingSpeed",Float.toString(other.getHSpeed()));result.put("blockingNativeTicks",Integer.toString(other.tickCount));
                    result.put("blockingEntityTicking",Boolean.toString(level.isPositionEntityTicking(other.blockPosition())));
                    result.put("blockingHitboxes",other.hitboxes.stream().filter(h->!h.isRemoved()).limit(8).map(h->h.getBoundingBox().toString()).toList().toString());
                    result.put("blockingPassengers",other.getPassengers().stream().limit(8).map(p->p.getClass().getSimpleName()+"/"+p.getUUID()).toList().toString());
                    if(other.getFrontAttachment() instanceof CityAutopilotAttachment otherDriver){
                        result.put("blockingDriverStop",otherDriver.stopReason());result.put("blockingDriverCommand",otherDriver.commandDescription());
                    }
                    Drive otherDrive=ACTIVE.getOrDefault(level,Map.of()).get(other.getUUID());
                    var otherData=other.getPersistentData();
                    UUID otherRegistration=otherData.hasUUID(AutomobilityAdapter.VEHICLE_TAG)?otherData.getUUID(AutomobilityAdapter.VEHICLE_TAG):null;
                    UUID otherIncident=otherData.hasUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)
                            ?otherData.getUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT):null;
                    var otherContext=com.huntersandgates.society.SocietyServices.publishedRoadDiagnostics(level.getServer(),otherRegistration,
                            otherDrive==null?null:otherDrive.tripId(),otherIncident,false).orElseThrow();
                    addDiagnosticFacts(result,"blocking",otherContext.facts());
                    result.put("blockingOwnerObserved","true");
                    addNativeDriverFacts(result,"blocking",other,otherDrive,otherContext.registration());
                }
            }
        }
        result.put("controller",String.valueOf(auto.getControllingPassenger()==null?null:auto.getControllingPassenger().getUUID()));
        result.put("passengers",auto.getPassengers().stream().map(e->e.getUUID().toString()).toList().toString());
        result.put("boardingTicks",Long.toString(Math.max(0,auto.getPersistentData().getLong(BOARD_UNTIL)-level.getGameTime())));
        result.put("stuckTicks",Integer.toString(auto.getPersistentData().getInt(STUCK)));
        if(drive==null){result.put("state","not_in_active_driver_registry");return Map.copyOf(result);}
        if(drive.path==null){result.put("state","waiting_for_native_road_evidence");return Map.copyOf(result);}
        double progress=drive.path.project(auto.getX(),auto.getZ(),Math.max(0,auto.getPersistentData().getDouble(PROGRESS)));
        var target=lookAhead(drive.path,progress,auto);Vec3 targetPos=new Vec3(target.x(),target.y(),target.z());
        result.put("progress",progress+"/"+drive.path.distance());result.put("target",targetPos.toString());
        result.put("loadedAhead",Boolean.toString(loadedAhead(level,auto.blockPosition(),BlockPos.containing(targetPos))));
        result.put("pavementAhead",Boolean.toString(pavementAhead(level,drive.path,progress,Math.max(1.25,auto.getBbWidth()/2.0))));
        if("false".equals(result.get("pavementAhead")))result.put("pavementFailureSamples",pavementFailureSamples(level,drive.path,progress,Math.max(1.25,auto.getBbWidth()/2.0)));
        result.put("clear",Boolean.toString(clearPath(level,drive.path,targetPos,Math.max(2.5,auto.getBbWidth()),Math.max(3,auto.getBbHeight()))));
        result.put("clearancePolicy","completed_per_column_grade");
        double width=Math.max(2.5,auto.getBbWidth()),height=Math.max(3,auto.getBbHeight());
        var clearance=new net.minecraft.world.phys.AABB(targetPos.x-width/2,targetPos.y+.1,targetPos.z-width/2,targetPos.x+width/2,targetPos.y+height,targetPos.z+width/2);
        result.putAll(blockDiagnostics(level,clearance));
        result.put("clearanceEntities",level.getEntities((Entity)null,clearance).stream().limit(12).map(e->e.getClass().getSimpleName()+"/"+e.getUUID()+"@"+e.position()+(e instanceof HitboxEntity hitbox&&hitbox.automobile()!=null?" owner="+hitbox.automobile().getUUID():"")).toList().toString());
        result.put("clearanceEntityShapes",Integer.toString(level.getEntityCollisions(null,clearance).size()));
        result.putAll(com.huntersandgates.transport.roads.RoadFurnitureServer.diagnostics(level,auto.position(),targetPos,auto.getLookAngle(),auto.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList()));
        result.put("state","active");return Map.copyOf(result);
    }
    private static void addDiagnosticFacts(Map<String,String> target,String prefix,Map<String,String> facts){
        facts.forEach((key,value)->target.put(prefix.isEmpty()?key:prefix+Character.toUpperCase(key.charAt(0))+key.substring(1),value));
    }
    private static void addNativeDriverFacts(Map<String,String> target,String prefix,AutomobileEntity auto,Drive drive,
            com.huntersandgates.transport.service.TransportDiagnostics.RegistrationView registration){
        var facts=new java.util.LinkedHashMap<String,String>();var data=auto.getPersistentData();
        facts.put("nativeRegistrationTag",diagnosticUuid(data,AutomobilityAdapter.VEHICLE_TAG));
        facts.put("nativeTripTag",diagnosticUuid(data,AutomobilityAdapter.TRIP_TAG));
        facts.put("nativeIncidentTag",diagnosticUuid(data,com.huntersandgates.citylife.CityDisasterService.ACCIDENT));
        facts.put("nativeIncidentTick",data.contains(com.huntersandgates.citylife.CityDisasterService.ACCIDENT_TICK,net.minecraft.nbt.Tag.TAG_LONG)
                ?Long.toString(data.getLong(com.huntersandgates.citylife.CityDisasterService.ACCIDENT_TICK)):"unobserved");
        facts.put("nativeGeneration",data.contains(GENERATION,net.minecraft.nbt.Tag.TAG_LONG)?Long.toString(data.getLong(GENERATION)):"unobserved");
        facts.put("registrationEntityMatches",registration==null?"unobserved":Boolean.toString(registration.entityId().equals(auto.getUUID())));
        facts.put("registrationTagMatches",registration==null||!data.hasUUID(AutomobilityAdapter.VEHICLE_TAG)?"unobserved"
                :Boolean.toString(registration.id().equals(data.getUUID(AutomobilityAdapter.VEHICLE_TAG))));
        facts.put("activeDriverPresent",Boolean.toString(drive!=null));
        if(drive!=null){
            facts.put("activeDriverVehicle",drive.vehicleId().toString());facts.put("activeDriverTrip",drive.tripId().toString());
            facts.put("activeDriverBodyMatches",Boolean.toString(drive.nativeBody.body==auto));
            facts.put("activeDriverGeneration",Long.toString(drive.nativeBody.generation));
            facts.put("activeDriverPathPresent",Boolean.toString(drive.path!=null));
            facts.put("activeDriverPathDistance",drive.path==null?"unavailable":Long.toString(drive.path.distance()));
            facts.put("activeDriverProgressTag",Double.toString(data.getDouble(PROGRESS)));
            facts.put("activeDriverBoardUntil",Long.toString(data.getLong(BOARD_UNTIL)));
            facts.put("activeDriverStuckTicks",Integer.toString(data.getInt(STUCK)));
            facts.put("activeDriverTrafficDecision",drive.nativeBody.trafficDecision);
            facts.put("activeDriverTrafficDecisionTick",Long.toString(drive.nativeBody.trafficDecisionTick));
            facts.put("activeDriverPassengerOwnership",auto.getPassengers().stream().limit(8)
                    .map(e->e.getUUID()+"/lookup="+(((ServerLevel)auto.level()).getEntity(e.getUUID())==e)
                            +"/registered="+NativeEntityRegistration.contains((ServerLevel)auto.level(),e)
                            +"/alive="+e.isAlive()+"/riding_original="+(e.getVehicle()==auto)
                            +"/civilian_tag="+e.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)).toList().toString());
        }
        addDiagnosticFacts(target,prefix,facts);
    }
    private static String diagnosticUuid(net.minecraft.nbt.CompoundTag data,String key){
        return data.hasUUID(key)?data.getUUID(key).toString():data.contains(key)?"malformed":"absent";
    }
    /** Loaded-only collision observations; the typed entry point also works without optional Society classes. */
    public static Map<String,String> blockDiagnostics(ServerLevel level,net.minecraft.world.phys.AABB clearance){
        // Diagnostics must not turn a missing next-road chunk into a loaded one.
        // Shapes receive the same loaded-only view for their neighboring reads;
        // passing the live level would let those reads request terrain as well.
        var view=new LoadedDiagnosticBlocks(level);
        for(int x=((int)Math.floor(clearance.minX))>>4;x<=((int)Math.floor(clearance.maxX))>>4;x++)
            for(int z=((int)Math.floor(clearance.minZ))>>4;z<=((int)Math.floor(clearance.maxZ))>>4;z++)view.chunk(x,z);
        List<String> blocks=new java.util.ArrayList<>();
        for(var p:BlockPos.betweenClosed(BlockPos.containing(clearance.minX,clearance.minY,clearance.minZ),BlockPos.containing(clearance.maxX,clearance.maxY,clearance.maxZ))){
            var block=view.getBlockState(p);if(block.getCollisionShape(view,p).toAabbs().stream().anyMatch(box->box.move(p).intersects(clearance))){blocks.add(p.toShortString()+"="+block);if(blocks.size()>=8)break;}
        }
        return Map.of("rigidBoxBlocks",blocks.toString(),"rigidBoxBlocksAvailable",Boolean.toString(view.unavailable.isEmpty()),
                "rigidBoxUnloadedChunks",view.unavailable.stream().limit(16).toList().toString());
    }
    private static final class LoadedDiagnosticBlocks implements net.minecraft.world.level.BlockGetter{
        private final ServerLevel level;
        private final Map<Long,net.minecraft.world.level.chunk.LevelChunk> chunks=new HashMap<>();
        private final Set<String> unavailable=new java.util.TreeSet<>();
        LoadedDiagnosticBlocks(ServerLevel level){this.level=level;}
        private net.minecraft.world.level.chunk.LevelChunk chunk(int x,int z){
            long key=net.minecraft.world.level.ChunkPos.asLong(x,z);
            if(!chunks.containsKey(key)){
                var chunk=level.getChunkSource().getChunkNow(x,z);chunks.put(key,chunk);
                if(chunk==null)unavailable.add(x+","+z);
            }
            return chunks.get(key);
        }
        @Override public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos position){
            if(level.isOutsideBuildHeight(position))return net.minecraft.world.level.block.Blocks.VOID_AIR.defaultBlockState();
            var chunk=chunk(position.getX()>>4,position.getZ()>>4);
            return chunk==null?net.minecraft.world.level.block.Blocks.AIR.defaultBlockState():chunk.getBlockState(position);
        }
        @Override public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos position){
            var chunk=chunk(position.getX()>>4,position.getZ()>>4);
            return chunk==null?null:chunk.getBlockEntities().get(position);
        }
        @Override public net.minecraft.world.level.material.FluidState getFluidState(BlockPos position){return getBlockState(position).getFluidState();}
        @Override public int getHeight(){return level.getHeight();}
        @Override public int getMinBuildHeight(){return level.getMinBuildHeight();}
    }
    public static boolean signalAllows(long tick, Vec3 direction) { long phase = Math.floorMod(tick, 240); return Math.abs(direction.x) > Math.abs(direction.z) ? phase >= 20 && phase < 120 : phase >= 140 && phase < 240; }
    private static boolean roadMode(Mode mode) { return mode == Mode.TAXI || mode == Mode.BUS || mode == Mode.CAR || mode == Mode.FREIGHT_ROAD; }
    public static void stopped(MinecraftServer server) { ACTIVE.keySet().removeIf(level -> level.getServer() == server); }
    private static TransportService.TripResult fail(String message) { return new TransportService.TripResult(false, message, null); }
    private static TransportService.TripResult ok(String message, UUID id) { return new TransportService.TripResult(true, message, id); }
}
