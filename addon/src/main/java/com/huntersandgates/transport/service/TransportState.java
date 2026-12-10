package com.huntersandgates.transport.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Server-thread transport extension in the authoritative native society save. No wall-clock progression. */
public final class TransportState {
    public static final int MAX_ROUTES = 8192, MAX_TRIPS = 8192, MAX_VEHICLES = 4096, MAX_LEGS = 16;
    public static final long MAX_MONEY = 1_000_000_000_000_000L;
    public enum ActorKind { PLAYER, HUNTER, CIVILIAN, GUILD, PUBLIC, BUSINESS }
    public enum Mode { WALK, CAR, TAXI, BUS, METRO, REGIONAL_RAIL, INTERCITY_RAIL, INTERNATIONAL_RAIL, FERRY, FLIGHT, HELICOPTER, FREIGHT_ROAD, FREIGHT_RAIL, FREIGHT_WATER, FREIGHT_AIR }
    public enum Purpose { COMMUTE, SHOP, GATE, EMERGENCY, FREIGHT, PERSONAL }
    public enum Status { WAITING, BOARDING, TRAVELLING, TRANSFER, ARRIVED, CANCELLED, DISRUPTED }
    public enum ServiceStatus { PLANNED, PROVISIONED, INCOMPLETE, READY, CLOSED, FAILED }
    public enum VehicleStatus { STORED, PARKED, TRAVELLING, RENTED, RECOVERING, IMPOUNDED, WRECKED }
    public record Actor(ActorKind kind, UUID id) {
        public Actor { Objects.requireNonNull(kind); Objects.requireNonNull(id); }
    }
    public record Route(String id, String origin, String destination, Mode mode, int country,
                        long distance, long fare, long duration, long interval,
                        ServiceStatus status, String verification, List<String> roadEdges) {
        public Route {
            id = identifier(id); origin = identifier(origin); destination = identifier(destination);
            Objects.requireNonNull(mode); Objects.requireNonNull(status);
            if (origin.equals(destination) || country < 0 || country > 31 || distance < 1 || distance > 16_000_000
                    || fare < 0 || fare > MAX_MONEY || duration < 1 || duration > 4_000_000
                    || interval < 1 || interval > 10_000) throw new IllegalArgumentException("Invalid transport route");
            verification = Objects.requireNonNull(verification);
            if (verification.length() > 128 || (status == ServiceStatus.READY || status == ServiceStatus.PROVISIONED) && verification.isBlank())
                throw new IllegalArgumentException("Ready route requires verified physical/native identity");
            roadEdges = List.copyOf(roadEdges);
            if (roadEdges.size() > 512 || new LinkedHashSet<>(roadEdges).size() != roadEdges.size())
                throw new IllegalArgumentException("Invalid road references");
            roadEdges.forEach(TransportState::identifier);
            if(growthWalkId(id)&&(mode!=Mode.WALK||fare!=0||distance>192
                    ||roadEdges.isEmpty()||!roadEdges.getFirst().matches("growth/[0-9a-f]{64}")))
                throw new IllegalArgumentException("Invalid expansion walking link");
            if(MedicalPickup.privateRoute(id)||MedicalPickup.endpoint(origin)||MedicalPickup.endpoint(destination)){
                if(!MedicalPickup.validRouteId(id)||MedicalPickup.endpoint(origin)==MedicalPickup.endpoint(destination)
                        ||MedicalPickup.parse(MedicalPickup.endpoint(origin)?origin:destination)==null
                        ||mode!=Mode.TAXI||distance>512||fare<1)
                    throw new IllegalArgumentException("Invalid private medical road");
            }
        }
        public Route withStatus(ServiceStatus next, String proof) {
            return new Route(id, origin, destination, mode, country, distance, fare, duration, interval, next, proof, roadEdges);
        }
    }
    private static boolean growthWalkId(String id){return id.startsWith("road/growth-walk/")||id.startsWith("rescue/road/growth-walk/");}
    public static boolean growthWalk(Route route){return route!=null&&growthWalkId(route.id());}
    public static final String MEDICAL_DISPATCH="medical_dispatch_v1";
    public static final String STAFFED_DISPATCH="medical_dispatch_v2/";
    public static String medicalCrewManifest(UUID clinician){
        return STAFFED_DISPATCH+Objects.requireNonNull(clinician);
    }
    public static UUID medicalCrew(String manifest){
        if(manifest==null||!manifest.startsWith(STAFFED_DISPATCH))return null;
        try{
            UUID id=UUID.fromString(manifest.substring(STAFFED_DISPATCH.length()));
            return medicalCrewManifest(id).equals(manifest)?id:null;
        }catch(IllegalArgumentException malformed){return null;}
    }
    public static boolean medicalDispatchManifest(String manifest){
        return MEDICAL_DISPATCH.equals(manifest)||medicalCrew(manifest)!=null;
    }
    public record Trip(UUID id, Actor actor, Purpose purpose, String origin, String destination,
                       List<String> routes, int leg, Status status, long createdCycle, long departureCycle,
                       long lastCycle, long elapsed, long paid, long refundable, UUID vehicle,
                       String cargo, boolean materialized, long completedCycle) {
        public Trip {
            Objects.requireNonNull(id); Objects.requireNonNull(actor); Objects.requireNonNull(purpose); Objects.requireNonNull(status);
            origin = identifier(origin); destination = identifier(destination); routes = List.copyOf(routes);
            if (routes.isEmpty() || routes.size() > MAX_LEGS || leg < 0 || leg >= routes.size()
                    || createdCycle < 0 || departureCycle < createdCycle || lastCycle < createdCycle || elapsed < 0
                    || paid < 0 || paid > MAX_MONEY || refundable < 0 || refundable > paid
                    || completedCycle < -1 || completedCycle > -1 && completedCycle < createdCycle)
                throw new IllegalArgumentException("Invalid transport trip");
            routes.forEach(TransportState::identifier);
            if (cargo == null || cargo.length() > 512) throw new IllegalArgumentException("Invalid cargo manifest");
            var businessFreight = BusinessFreightManifest.parse(cargo);
            if ((actor.kind() == ActorKind.BUSINESS || cargo.startsWith(BusinessFreightManifest.PREFIX))
                    && (businessFreight == null || !businessFreight.actor().equals(actor) || !businessFreight.tripId().equals(id)
                    || purpose != Purpose.FREIGHT || routes.size() != 1 || origin.equals(destination)))
                throw new IllegalArgumentException("Invalid original business freight identity");
            if(cargo.startsWith(STAFFED_DISPATCH)&&medicalCrew(cargo)==null
                    ||medicalDispatchManifest(cargo)&&(actor.kind()!=ActorKind.PLAYER||purpose!=Purpose.EMERGENCY
                    ||routes.size()!=2||!origin.equals(destination)||actor.id().equals(medicalCrew(cargo))))
                throw new IllegalArgumentException("Invalid medical dispatch identity");
            if (materialized && vehicle == null) throw new IllegalArgumentException("Physical trip requires its authoritative vehicle");
            if (TransportState.terminal(status) != (completedCycle >= 0)) throw new IllegalArgumentException("Trip outcome missing");
        }
        public boolean terminal() { return TransportState.terminal(status); }
        public String currentRoute() { return routes.get(leg); }
        public boolean medicalDispatch(){return medicalDispatchManifest(cargo);}
        public UUID clinician(){return medicalCrew(cargo);}
        public boolean dispatching(){return medicalDispatch()&&leg==0&&!terminal();}
    }
    public record Vehicle(UUID id, Actor owner, String model, String garage, VehicleStatus status,
                          UUID entityId, UUID trip, UUID renter, long rentalUntil, long purchasePrice,
                          boolean locked, Set<UUID> keys, long odometer, int condition, String nativeData) {
        public Vehicle {
            Objects.requireNonNull(id); Objects.requireNonNull(owner); Objects.requireNonNull(status); Objects.requireNonNull(entityId);
            model = identifier(model); garage = identifier(garage); keys = Set.copyOf(keys);
            if (keys.size() > 16 || rentalUntil < -1 || purchasePrice < 0 || purchasePrice > MAX_MONEY
                    || odometer < 0 || condition < 0 || condition > 100 || nativeData == null || nativeData.length() > 131_072
                    || renter == null && rentalUntil != -1 || renter != null && rentalUntil < 0)
                throw new IllegalArgumentException("Invalid vehicle registration");
        }
        public boolean canUse(UUID user, long cycle) {
            return !locked || owner.kind == ActorKind.PLAYER && owner.id.equals(user) || keys.contains(user)
                    || user.equals(renter) && cycle <= rentalUntil;
        }
    }
    public record Options(int trafficDensity, boolean internationalTravel, boolean skipTravel,
                          boolean fuel, boolean maintenance, boolean licenses, boolean theft) {
        public Options { if (trafficDensity < 0 || trafficDensity > 64) throw new IllegalArgumentException("Invalid traffic density"); }
        public static Options defaults() { return new Options(12, true, false, false, false, false, false); }
    }

    final LinkedHashMap<String, Route> routes = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Trip> trips = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Vehicle> vehicles = new LinkedHashMap<>();
    final LinkedHashMap<Actor, Long> refunds = new LinkedHashMap<>();
    final LinkedHashMap<Integer, Long> revenue = new LinkedHashMap<>();
    final LinkedHashSet<String> closedRoadEdges = new LinkedHashSet<>();
    private Set<String> effectiveClosures;
    Options options = Options.defaults();
    boolean passportChecks;
    public boolean passportChecks(){return passportChecks;}
    public void configurePassportChecks(boolean enabled){
        if(passportChecks!=enabled){requireRevision();passportChecks=enabled;changed();}
    }
    public static boolean borderAdmission(boolean international,boolean checks,int from,int to,boolean passport){
        return from>=0&&to>=0&&(from==to||international&&(!checks||passport));
    }
    long changes, workCycle = -1;
    int cursor;

    public TransportState() {}
    // Runtime admission only. The existing journal is reconciled before road
    // services can use this restored ledger; no second persistent owner.
    private boolean destructionProjectionReady = true;
    public void destructionProjectionReady(boolean ready) { destructionProjectionReady = ready; }
    public boolean destructionProjectionReady() { return destructionProjectionReady; }
    public long changes() { return changes; }
    public Options options() { return options; }
    public Collection<Route> routes() { return List.copyOf(routes.values()); }
    public Collection<Trip> trips() { return List.copyOf(trips.values()); }
    public Collection<Vehicle> vehicles() { return List.copyOf(vehicles.values()); }
    public Route route(String id) { return routes.get(id); }
    public Trip trip(UUID id) { return trips.get(id); }
    public Vehicle vehicle(UUID id) { return vehicles.get(id); }
    public long refund(Actor actor) { return refunds.getOrDefault(actor, 0L); }
    public long revenue(int country) { return revenue.getOrDefault(country, 0L); }
    public Set<String> closedRoadEdges() {
        if (effectiveClosures == null) { Set<String> result=new LinkedHashSet<>(); for(String id:closedRoadEdges){int cell=id.indexOf("cell/");result.add(cell>=0?id.substring(cell):id);}effectiveClosures=Set.copyOf(result); }
        return effectiveClosures;
    }
    public void configure(Options next) { Objects.requireNonNull(next); requireRevision(); options = next; changed(); }
    /** Server-thread preflight only; does not reserve revisions or change the ledger. */
    public boolean hasRevisionRoom(int count) { return count >= 0 && changes <= Long.MAX_VALUE - count; }
    private void requireRevision() { if (!hasRevisionRoom(1)) throw new IllegalStateException("Transport revision exhausted"); }
    void changed() { requireRevision(); changes++; }

    public void register(Route route) {
        Route old = routes.get(route.id);
        if (old != null && (!old.origin.equals(route.origin) || !old.destination.equals(route.destination)
                || old.mode != route.mode || old.distance != route.distance || old.country != route.country
                || old.fare != route.fare || old.duration != route.duration || old.interval != route.interval))
            throw new IllegalArgumentException("A saved service identity cannot change endpoints or physical mode");
        if (old == null && routes.size() >= MAX_ROUTES) throw new IllegalStateException("Transport route budget exhausted");
        if (!route.equals(old)) { requireRevision(); routes.put(route.id, route); changed(); }
    }

    public boolean available(Route route) {
        return route != null && (route.status == ServiceStatus.READY || route.status == ServiceStatus.PROVISIONED)
                && (destructionProjectionReady || switch (route.mode) { case CAR, TAXI, BUS, FREIGHT_ROAD -> false; default -> true; })
                && route.roadEdges.stream().noneMatch(closedRoadEdges()::contains)
                && (options.internationalTravel || route.mode != Mode.INTERNATIONAL_RAIL);
    }

    /** Public passenger routes cannot borrow a private vehicle reservation,
     * a rescue subsidy, or another customer's exclusive charter. Generated MTR
     * services retain PROVISIONED: native network and endpoint readiness is
     * checked by their callers, independently of unexplored corridor terrain.
     * Unfinished road services still require READY. */
    public static boolean publicPassengerRoute(Route r){
        return r!=null&&(r.status()==ServiceStatus.READY||provisionedNativePassengerRoute(r))
                &&hasPublicPassengerIdentity(r);
    }
    /** Public passenger mode and identity only; each caller must separately
     * enforce service availability and its physical admission requirements. */
    public static boolean hasPublicPassengerIdentity(Route r){
        return r!=null
                &&Set.of(Mode.TAXI,Mode.BUS,Mode.METRO,Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,
                        Mode.INTERNATIONAL_RAIL,Mode.FERRY,Mode.FLIGHT).contains(r.mode())
                &&!r.id().startsWith("rescue/")&&!r.id().startsWith("charter/")
                &&!r.id().startsWith("owned/")&&!r.id().startsWith("ownedwalk/")
                &&!MedicalPickup.privateRoute(r.id());
    }
    private static boolean provisionedNativePassengerRoute(Route r){
        if(r.status()!=ServiceStatus.PROVISIONED
                ||!Set.of(Mode.METRO,Mode.REGIONAL_RAIL,Mode.INTERCITY_RAIL,
                        Mode.INTERNATIONAL_RAIL,Mode.FERRY,Mode.FLIGHT).contains(r.mode())
                ||r.roadEdges().size()!=1)return false;
        String link=r.roadEdges().getFirst();
        return link.startsWith("mtr/")&&link.length()>4
                &&(r.id().equals(link+"/0")||r.id().equals(link+"/1"));
    }
    /** Earliest-arrival planning on registered services. Ties are stable by ID; transfers are explicit legs. */
    public List<Route> itinerary(String origin, String destination, long now, long budget, Set<Mode> allowed) {
        return itinerary(origin,destination,now,budget,allowed,r->true,MAX_LEGS);
    }
    /** The same native planner can restrict a consumer to a bounded subset of
     * actual services, without inserting any speculative roads or tickets. */
    public List<Route> itinerary(String origin,String destination,long now,long budget,Set<Mode> allowed,
                                 java.util.function.Predicate<Route> admitted,int maximumLegs){
        identifier(origin); identifier(destination);
        if(admitted==null||maximumLegs<1||maximumLegs>MAX_LEGS)return List.of();
        if (now < 0 || now > Long.MAX_VALUE - 1_000_000 || budget < 0 || allowed==null||origin.equals(destination)) return List.of();
        record Label(String stop, long arrival, long fare, List<Route> path) {}
        Comparator<Label> order = Comparator.comparingLong(Label::arrival).thenComparingLong(Label::fare)
                .thenComparing(l -> l.path.stream().map(Route::id).reduce("", (a,b) -> a + "/" + b));
        var queue = new java.util.PriorityQueue<>(order);
        Map<String, List<Label>> labels = new HashMap<>();
        queue.add(new Label(origin, now, 0, List.of()));
        var outgoing=new HashMap<String,List<Route>>();
        routes.values().stream().filter(this::available).filter(r -> !MedicalPickup.privateRoute(r.id()))
                .filter(r -> allowed.contains(r.mode)).filter(admitted).sorted(Comparator.comparing(Route::id))
                .forEach(r->outgoing.computeIfAbsent(r.origin,k->new ArrayList<>()).add(r));
        int expanded = 0;
        while (!queue.isEmpty() && expanded++ < MAX_ROUTES * 16) {
            Label current = queue.remove();
            if (current.stop.equals(destination)) return current.path;
            if (current.path.size() >= maximumLegs) continue;
            for (Route route : outgoing.getOrDefault(current.stop,List.of())) {
                if (current.path.stream().anyMatch(r -> r.origin.equals(route.destination))) continue;
                long cost = current.fare + route.fare;
                if (cost < 0 || cost > budget) continue;
                if(current.arrival>Long.MAX_VALUE-route.interval-route.duration)continue;
                long departure = departure(current.arrival, route.interval);
                long arrival = departure + route.duration;
                if (arrival < 0) continue;
                var existing = labels.computeIfAbsent(route.destination, x -> new ArrayList<>());
                // With an explicit smaller leg cap, a cheaper/faster path
                // that has already used more legs cannot dominate a shorter
                // path that still has enough transfers to reach the goal.
                int used=current.path.size()+1;
                if (existing.stream().anyMatch(l -> l.arrival <= arrival && l.fare <= cost
                        &&(maximumLegs==MAX_LEGS||l.path.size()<=used))) continue;
                existing.removeIf(l -> l.arrival >= arrival && l.fare >= cost
                        &&(maximumLegs==MAX_LEGS||l.path.size()>=used));
                if (existing.size() >= 16) continue;
                var path = new ArrayList<>(current.path); path.add(route);
                Label next = new Label(route.destination, arrival, cost, List.copyOf(path));
                existing.add(next); queue.add(next);
            }
        }
        return List.of();
    }

    /** On-demand road quotations are a bounded cache. Routes referenced by any saved ticket are never evicted. */
    public void trimUnusedRoadServices() {
        if(changes==Long.MAX_VALUE||routes.size()<MAX_ROUTES-8)return;
        Set<String> used=new LinkedHashSet<>();trips.values().forEach(t->used.addAll(t.routes));int removed=0;
        var iterator=routes.entrySet().iterator();
        while(iterator.hasNext()&&removed<32){var entry=iterator.next();String id=entry.getKey();
            if((id.startsWith("road/")||id.startsWith("native-service/")||id.startsWith("rescue/road/")||id.startsWith("owned/")||id.startsWith("ownedwalk/"))&&!used.contains(id)){iterator.remove();removed++;}}
        if(removed>0)changed();
    }

    public boolean canBook(Actor actor, List<Route> itinerary, long cycle) {
        return canBook(actor,itinerary,cycle,false);
    }
    private boolean canBook(Actor actor,List<Route> itinerary,long cycle,boolean replacing){
        if (actor == null || changes == Long.MAX_VALUE || cycle < 0 || cycle > Long.MAX_VALUE - 1_000_000 || trips.size() >= MAX_TRIPS+(replacing?1:0)
                || itinerary.isEmpty() || itinerary.size() > MAX_LEGS
                || trips.values().stream().anyMatch(t -> t.actor.equals(actor) && !t.terminal())) return false;
        long fare = 0;
        for (int i=0;i<itinerary.size();i++) {
            Route route=itinerary.get(i);
            if (route == null || !route.equals(routes.get(route.id)) || !available(route)
                    || i>0&&!itinerary.get(i-1).destination.equals(route.origin) || route.fare > MAX_MONEY-fare) return false;
            fare+=route.fare;
        }
        return true;
    }

    /** Structural invariant of a two-leg medical dispatch, also checked on save restore. */
    public static boolean medicalItinerary(List<Route> legs){
        if(legs.size()!=2||legs.get(0)==null||legs.get(1)==null)return false;
        var out=legs.get(0);var back=legs.get(1);
        return out.mode()==Mode.TAXI&&back.mode()==Mode.TAXI&&out.country()==back.country()
                &&out.origin().equals(back.destination())&&out.destination().equals(back.origin())
                &&out.id().startsWith("road/")&&back.id().startsWith("road/")
                &&MedicalPickup.privateRoute(out.id())==MedicalPickup.privateRoute(back.id())
                &&(!MedicalPickup.privateRoute(out.id())||MedicalPickup.parse(out.destination())!=null&&!MedicalPickup.endpoint(out.origin()))
                &&out.fare()>0&&back.fare()>0&&out.distance()<=512&&back.distance()<=512;
    }

    /** One physical medical worker cannot serve two active patients. */
    public Trip activeMedicalCrew(UUID clinician){
        if(clinician==null)return null;
        return trips.values().stream().filter(t->!t.terminal()&&clinician.equals(t.clinician())).findFirst().orElse(null);
    }
    /** Validate the complete booking, including manifest and identity, before a wallet debit.
     * No funds, revision or trip are reserved by this preflight. */
    public boolean canBook(UUID id, Actor actor, Purpose purpose, List<Route> itinerary, long cycle, String cargo) {
        if (id == null || purpose == null || itinerary == null || cargo == null || cargo.length() > 512) return false;
        try { prepareBooking(id, actor, purpose, itinerary, cycle, cargo); return true; }
        catch (IllegalArgumentException | IllegalStateException invalid) { return false; }
    }
    /** Same-thread callers preflight the exact arguments before charging. */
    public Trip book(UUID id, Actor actor, Purpose purpose, List<Route> itinerary, long cycle, String cargo) {
        Trip trip = prepareBooking(id, actor, purpose, itinerary, cycle, cargo);
        trips.put(id, trip); changed(); return trip;
    }
    private Trip prepareBooking(UUID id, Actor actor, Purpose purpose, List<Route> itinerary, long cycle, String cargo) {
        return prepareBooking(id,actor,purpose,itinerary,cycle,cargo,null);
    }
    private Trip prepareBooking(UUID id,Actor actor,Purpose purpose,List<Route> itinerary,long cycle,String cargo,Trip replaced){
        if (id == null || purpose == null || itinerary == null || cargo == null || cargo.length() > 512)
            throw new IllegalArgumentException("Invalid booking identity or manifest");
        if (trips.containsKey(id) || !canBook(actor, itinerary, cycle,replaced!=null)) throw new IllegalStateException("Trip cannot be committed");
        if (actor.kind() == ActorKind.BUSINESS && (itinerary.size() != 1
                || itinerary.getFirst().mode() != Mode.FREIGHT_ROAD || itinerary.getFirst().status() != ServiceStatus.READY))
            throw new IllegalArgumentException("Business freight requires one ready original road service");
        var businessFreight = BusinessFreightManifest.parse(cargo);
        if (businessFreight != null && trips.values().stream().anyMatch(t -> {
            var existing = BusinessFreightManifest.parse(t.cargo);
            return t!=replaced&&existing != null && existing.sequence() == businessFreight.sequence();
        })) throw new IllegalArgumentException("Original Food shipment already has a transport identity");
        boolean dispatch=medicalDispatchManifest(cargo);UUID clinician=medicalCrew(cargo);
        if(cargo!=null&&cargo.startsWith(STAFFED_DISPATCH)&&clinician==null
                ||dispatch&&(!medicalItinerary(itinerary)||purpose!=Purpose.EMERGENCY||actor.kind()!=ActorKind.PLAYER
                ||actor.id().equals(clinician)||activeMedicalCrew(clinician)!=null)
                ||!dispatch&&itinerary.stream().anyMatch(r->MedicalPickup.privateRoute(r.id())))
            throw new IllegalArgumentException("Invalid medical dispatch itinerary");
        long fare = 0;
        for (int i = 0; i < itinerary.size(); i++) {
            Route route = itinerary.get(i); fare = Math.addExact(fare, route.fare);
            if (i > 0 && !itinerary.get(i - 1).destination.equals(route.origin)) throw new IllegalArgumentException("Unconnected transfer");
        }
        if (fare > MAX_MONEY) throw new IllegalArgumentException("Fare exceeds wallet bound");
        return new Trip(id, actor, purpose, itinerary.getFirst().origin, itinerary.getLast().destination,
                itinerary.stream().map(Route::id).toList(), 0, Status.WAITING, cycle,
                departure(cycle, itinerary.getFirst().interval), cycle, 0, fare, fare, null, cargo, false, -1);
    }

    /** Package-private: only the original Food recovery transaction may
     * replace its exact cancelled replay guard, after both primaries agree. */
    Trip prepareBusinessFreightRecovery(Trip previous,BusinessFreightManifest replacement,List<Route> itinerary,long cycle){
        if(previous==null||replacement==null||trips.get(previous.id)!=previous||previous.status!=Status.CANCELLED
                ||previous.materialized||previous.vehicle!=null||previous.refundable!=0
                ||previous.actor.kind()!=ActorKind.BUSINESS||!previous.actor.equals(replacement.actor())
                ||previous.id.equals(replacement.tripId())||cycle<previous.lastCycle)return null;
        var manifest=BusinessFreightManifest.parse(previous.cargo);
        if(manifest==null||manifest.sequence()!=replacement.sequence())return null;
        try{return prepareBooking(replacement.tripId(),replacement.actor(),Purpose.FREIGHT,itinerary,cycle,replacement.cargo(),previous);}
        catch(IllegalArgumentException|IllegalStateException invalid){return null;}
    }
    void replaceBusinessFreightRecovery(Trip previous,Trip replacement){
        // No callbacks or owner mutation intervene between domain preflight,
        // original business debit and this same-thread single revision.
        if(trips.get(previous.id)!=previous||trips.containsKey(replacement.id)||!hasRevisionRoom(1))
            throw new IllegalStateException("Preflighted original freight recovery changed");
        trips.remove(previous.id);trips.put(replacement.id,replacement);cursor=0;changed();
    }

    public boolean cancel(Actor actor, UUID id, long cycle) {
        Trip trip = trips.get(id);
        if (changes == Long.MAX_VALUE || trip == null || !trip.actor.equals(actor) || trip.terminal() || trip.materialized || cycle < trip.lastCycle) return false;
        Vehicle reserved=reservedOwnedVehicle(trip);
        Route current=routes.get(trip.currentRoute());
        if(reserved!=null&&current.mode==Mode.CAR&&trip.elapsed>0)return false;
        if (!addRefund(actor, trip.refundable)) return false;
        if(reserved!=null)vehicles.put(reserved.id,vehicleWithTrip(reserved,null,VehicleStatus.STORED));
        trips.put(id, copy(trip, trip.leg, Status.CANCELLED, trip.departureCycle, cycle, trip.elapsed, 0, null, false, cycle));
        changed(); return true;
    }

    /** A failed external settlement keeps its funded value in the existing native refund owner.
     * Check headroom for retaining and claiming; the trusted caller must prove
     * funding and deduplicate the settlement. This is not a new wallet or a reservation of future revisions. */
    public boolean canRetainRefund(Actor actor, long amount) {
        return actor != null && amount > 0 && amount <= MAX_MONEY && changes <= Long.MAX_VALUE - 2
                && refund(actor) <= MAX_MONEY - amount
                && (refunds.containsKey(actor) || refunds.size() < MAX_TRIPS);
    }
    public boolean retainRefund(Actor actor, long amount) {
        if (!canRetainRefund(actor, amount) || !addRefund(actor, amount)) return false;
        changed(); return true;
    }
    public boolean canClaimRefund(Actor actor, long amount) {
        return actor != null && changes < Long.MAX_VALUE && amount > 0 && refund(actor) == amount;
    }

    public boolean claimRefund(Actor actor, long amount) {
        if (!canClaimRefund(actor, amount)) return false;
        refunds.remove(actor); changed(); return true;
    }

    /** Local evacuation preserves one stopped public body at its scene. The
     * separately authenticated recovery must still pay and traverse its route. */
    public boolean interruptPhysicalPublicService(UUID vehicleId, long cycle, String nativeData) {
        Vehicle vehicle = vehicles.get(vehicleId);
        if (vehicle == null || vehicle.owner.kind != ActorKind.PUBLIC) return false;
        List<Trip> occupants = passengers(vehicleId);
        if (occupants.isEmpty()) return false;
        for (Trip passenger : occupants) {
            Route route = routes.get(passenger.currentRoute());
            if (route == null || passenger.purpose == Purpose.FREIGHT || route.mode != Mode.BUS && route.mode != Mode.TAXI) return false;
        }
        return interruptPhysicalTrips(vehicle, occupants, cycle, vehicle.garage, VehicleStatus.PARKED, nativeData);
    }

    /** The freight owner must attach the exact parcel recovery before its
     * cancelled ticket can release goods at any terminal. */
    public boolean interruptPhysicalPublicFreight(UUID vehicleId,long cycle,String nativeData) {
        Vehicle vehicle=vehicles.get(vehicleId);
        if(vehicle==null||vehicle.owner.kind!=ActorKind.PUBLIC)return false;
        List<Trip> occupants=passengers(vehicleId);if(occupants.size()!=1)return false;
        Trip shipment=occupants.getFirst();Route route=routes.get(shipment.currentRoute());
        if(shipment.purpose!=Purpose.FREIGHT||(shipment.actor.kind!=ActorKind.PLAYER&&shipment.actor.kind!=ActorKind.GUILD
                &&shipment.actor.kind!=ActorKind.BUSINESS&&shipment.actor.kind!=ActorKind.PUBLIC)||shipment.cargo.isBlank()
                ||route==null||route.mode!=Mode.FREIGHT_ROAD||!shipment.id.equals(vehicle.trip))return false;
        if(shipment.actor.kind==ActorKind.BUSINESS){
            var manifest=BusinessFreightManifest.parse(shipment.cargo);
            if(manifest==null||!manifest.matches(shipment))return false;
        }
        return interruptPhysicalTrips(vehicle,occupants,cycle,vehicle.garage,VehicleStatus.PARKED,nativeData);
    }

    /** A private NPC car stops at the real scene; its existing native body is
     * left parked for the separately funded and authenticated recovery. */
    public boolean interruptPhysicalNpcVehicle(UUID vehicleId, long cycle, String nativeData) {
        Vehicle vehicle = vehicles.get(vehicleId);
        if (vehicle == null || vehicle.owner.kind != ActorKind.CIVILIAN && vehicle.owner.kind != ActorKind.HUNTER
                && vehicle.owner.kind != ActorKind.GUILD) return false;
        List<Trip> occupants = passengers(vehicleId);
        if (occupants.size() != 1) return false;
        Trip trip = occupants.getFirst(); Route owned = ownedCarRoute(trip, vehicle);
        if (owned == null || !owned.id.equals(trip.currentRoute()) || !trip.id.equals(vehicle.trip)) return false;
        return interruptPhysicalTrips(vehicle, occupants, cycle, vehicle.garage, VehicleStatus.PARKED, nativeData);
    }

    private boolean interruptPhysicalTrips(Vehicle vehicle, List<Trip> occupants, long cycle,
                                           String garage, VehicleStatus status, String nativeData) {
        if (changes == Long.MAX_VALUE || vehicle.renter != null || vehicle.status != VehicleStatus.TRAVELLING || nativeData == null || nativeData.isBlank()
                || nativeData.length() > 131_072 || !vehicle.model.startsWith("huntersgates:")) return false;
        identifier(garage);
        Map<Actor, Long> amounts = new LinkedHashMap<>();
        for (Trip passenger : occupants) {
            if (passenger.terminal() || cycle < passenger.lastCycle) return false;
            long prior = amounts.getOrDefault(passenger.actor, refund(passenger.actor));
            if (prior > MAX_MONEY - passenger.refundable) return false;
            amounts.put(passenger.actor, prior + passenger.refundable);
        }
        long newAccounts = amounts.entrySet().stream().filter(e -> e.getValue() > 0 && !refunds.containsKey(e.getKey())).count();
        if (refunds.size() + newAccounts > MAX_TRIPS) return false;
        // No mutation occurs until every passenger's money and destination fit.
        amounts.forEach((actor, amount) -> { if (amount > 0) refunds.put(actor, amount); });
        for (Trip passenger : occupants) trips.put(passenger.id,
                copy(passenger, passenger.leg, Status.CANCELLED, passenger.departureCycle,
                        cycle, passenger.elapsed, 0, null, false, cycle));
        vehicles.put(vehicle.id, new Vehicle(vehicle.id, vehicle.owner, vehicle.model, garage, status,
                vehicle.entityId, null, null, -1, vehicle.purchasePrice, vehicle.locked, vehicle.keys,
                vehicle.odometer, vehicle.condition, nativeData));
        changed(); return true;
    }

    public void closeRoad(String edge, boolean closed) {
        identifier(edge);
        if (closedRoadEdges.contains(edge) == closed) return;
        if (closed && closedRoadEdges.size() >= 16_384) throw new IllegalStateException("Closure budget exhausted");
        if (changes == Long.MAX_VALUE) throw new IllegalStateException("Transport revision exhausted");
        if (closed) closedRoadEdges.add(edge); else closedRoadEdges.remove(edge);
        effectiveClosures=null; changed();
    }

    /** Atomically reconcile one incident's exact bounded closure footprint.
     * Other incidents and manual closures keep their independent authority. */
    void replaceIncidentClosures(UUID source, Set<String> cells) {
        replaceSourceClosures("incident", source, cells, 9);
    }

    void replaceDestructionClosure(UUID source, Set<String> cells) {
        replaceSourceClosures("destruction", source, cells, 1);
    }

    private void replaceSourceClosures(String owner, UUID source, Set<String> cells, int maximum) {
        Objects.requireNonNull(source);
        Objects.requireNonNull(cells);
        if(cells.size()>maximum)throw new IllegalArgumentException("Source closure footprint exceeds budget");
        String prefix=owner+"/"+source+"/";
        var next=new LinkedHashSet<String>();
        for(String cell:cells){
            if(cell==null||!cell.matches("cell/-?[0-9]{1,10}/-?[0-9]{1,10}"))
                throw new IllegalArgumentException("Invalid incident closure cell");
            next.add(identifier(prefix+cell));
        }
        var old=new LinkedHashSet<String>();
        for(String id:closedRoadEdges)if(id.startsWith(prefix))old.add(id);
        if(old.equals(next))return;
        if(closedRoadEdges.size()-old.size()+next.size()>16_384)
            throw new IllegalStateException("Closure budget exhausted");
        if(changes==Long.MAX_VALUE)throw new IllegalStateException("Transport revision exhausted");
        closedRoadEdges.removeAll(old);closedRoadEdges.addAll(next);
        effectiveClosures=null;changed();
    }

    public void clearIncidentClosures(UUID source) {
        replaceIncidentClosures(source, Set.of());
    }

    /** Returns at most budget persistent trips; work follows saved game seconds in the existing society coordinator. */
    public List<UUID> work(long cycle, int budget) {
        if (cycle < 0 || budget <= 0 || trips.isEmpty()) return List.of();
        // A new cycle records both the cycle and the cursor. Reserve both
        // increments before changing either so a failed scan cannot skip work.
        if (changes > Long.MAX_VALUE - (workCycle != cycle ? 2 : 1)) return List.of();
        if (workCycle != cycle) { workCycle = cycle; if(cursor>=trips.size())cursor=0; changed(); }
        List<UUID> ids = trips.keySet().stream().sorted().toList();
        if (cursor >= ids.size()) return List.of();
        int end = Math.min(ids.size(), cursor + Math.min(32, budget));
        List<UUID> result = List.copyOf(ids.subList(cursor, end)); cursor = end; changed(); return result;
    }

    /** Distant NPC records advance without entities/chunks. Physical riders are observed by their native adapter. */
    public void advanceOffscreen(UUID id, long cycle) {
        Trip trip = trips.get(id);
        if (changes == Long.MAX_VALUE || trip == null || trip.terminal() || trip.materialized
                || trip.actor.kind == ActorKind.BUSINESS
                || trip.actor.kind == ActorKind.PLAYER && trip.purpose != Purpose.FREIGHT || cycle <= trip.lastCycle) return;
        Route route = routes.get(trip.currentRoute());
        if(route!=null&&route.mode==Mode.CAR&&route.id.startsWith("owned/")&&reservedOwnedVehicle(trip)==null)return;
        if (!available(route)) {
            trips.put(id, copy(trip, trip.leg, Status.DISRUPTED, trip.departureCycle, cycle, trip.elapsed,
                    trip.refundable, null, false, -1)); changed(); return;
        }
        if (cycle < trip.departureCycle) return;
        // A new lot's saved pedestrian link is an observed native journey.
        // Unloaded residents cannot finish this last leg from an estimate.
        if(growthWalk(route)){holdObserved(id,cycle);return;}
        long elapsed = Math.min(route.duration, trip.elapsed + Math.min(10_000, cycle - Math.max(trip.lastCycle, trip.departureCycle)));
        if (elapsed >= route.duration) completeLeg(trip, route, cycle);
        else { trips.put(id, copy(trip, trip.leg, Status.TRAVELLING, trip.departureCycle, cycle, elapsed, trip.refundable, null, false, -1)); changed(); }
    }

    /** Observed waiting is elapsed game time, never abstract travel to credit after the observer leaves. */
    public void holdObserved(UUID id, long cycle) {
        Trip trip = trips.get(id);
        if (changes == Long.MAX_VALUE || trip == null || trip.terminal() || trip.materialized || cycle <= trip.lastCycle) return;
        trips.put(id, copy(trip, trip.leg, trip.status, trip.departureCycle, cycle, trip.elapsed,
                trip.refundable, null, false, -1));
        changed();
    }

    /** A private journey reserves the original registration through its real walking approach. */
    public boolean reserveOwnedVehicle(Actor actor,UUID tripId,UUID vehicleId){
        Trip trip=trips.get(tripId);Vehicle vehicle=vehicles.get(vehicleId);
        if(changes==Long.MAX_VALUE||trip==null||vehicle==null||!trip.actor.equals(actor)||trip.terminal()||trip.materialized||vehicle.trip!=null
                ||vehicle.status!=VehicleStatus.STORED||vehicle.renter!=null||vehicle.condition<1||ownedCarRoute(trip,vehicle)==null
                ||vehicles.values().stream().anyMatch(v->tripId.equals(v.trip)))return false;
        vehicles.put(vehicleId,vehicleWithTrip(vehicle,tripId,VehicleStatus.STORED));changed();return true;
    }
    public Vehicle reservedOwnedVehicle(Trip trip){
        if(trip==null||trip.terminal())return null;
        String route=trip.routes.getLast();if(!route.startsWith("owned/")||route.length()<43||route.charAt(42)!='/')return null;
        try{Vehicle vehicle=vehicles.get(UUID.fromString(route.substring(6,42)));return validOwnedReservation(trip,vehicle)?vehicle:null;}
        catch(IllegalArgumentException malformed){return null;}
    }
    public boolean validOwnedReservation(Trip trip,Vehicle vehicle){
        return trip!=null&&vehicle!=null&&!trip.terminal()&&trip.id.equals(vehicle.trip)&&vehicle.renter==null
                &&(vehicle.status==VehicleStatus.STORED||vehicle.status==VehicleStatus.TRAVELLING)
                &&ownedCarRoute(trip,vehicle)!=null;
    }
    private Route ownedCarRoute(Trip trip,Vehicle vehicle){
        if(trip.actor.kind!=ActorKind.CIVILIAN&&trip.actor.kind!=ActorKind.HUNTER
                ||!vehicle.owner.equals(trip.actor)&&!(vehicle.owner.kind==ActorKind.GUILD&&trip.actor.kind==ActorKind.HUNTER))return null;
        Route car=routes.get(trip.routes.getLast());
        if(car==null||car.mode!=Mode.CAR||!car.id.startsWith("owned/"+vehicle.id+"/")||car.fare!=0||car.interval!=1
                ||!car.origin.equals(vehicle.garage)||vehicle.renter!=null)return null;
        for(int i=0;i<trip.routes.size()-1;i++){Route prior=routes.get(trip.routes.get(i));if(prior==null||prior.mode!=Mode.WALK)return null;}
        return car;
    }

    public boolean materialize(UUID tripId, UUID vehicleId, long cycle) {
        Trip trip = trips.get(tripId); Vehicle vehicle = vehicles.get(vehicleId);
        if (changes == Long.MAX_VALUE || trip == null || trip.terminal() || trip.materialized || vehicle == null || vehicle.trip != null && !validOwnedReservation(trip,vehicle)
                || !available(routes.get(trip.currentRoute())) || cycle < trip.departureCycle) return false;
        Route current=routes.get(trip.currentRoute());
        if(vehicle.trip!=null&&current.mode!=Mode.CAR)return false;
        if(current.mode==Mode.CAR&&current.id.startsWith("owned/")
                &&(!validOwnedReservation(trip,vehicle)||!current.id.startsWith("owned/"+vehicle.id+"/")))return false;
        if (sharedRoad(vehicle)) {
            List<Trip> occupants=passengers(vehicleId);
            if(occupants.size()>=11||occupants.stream().anyMatch(t->!t.currentRoute().equals(trip.currentRoute())
                    ||t.departureCycle!=trip.departureCycle||t.elapsed!=trip.elapsed))return false;
        }
        trips.put(tripId, copy(trip, trip.leg, Status.TRAVELLING, trip.departureCycle, Math.max(cycle, trip.lastCycle), trip.elapsed,
                trip.refundable, vehicleId, true, -1));
        vehicles.put(vehicleId, vehicleWithTrip(vehicle, shared(vehicle) ? null : tripId, VehicleStatus.TRAVELLING)); changed(); return true;
    }

    public boolean dematerialize(UUID tripId, UUID vehicleId, long cycle) {
        Trip trip = trips.get(tripId); Vehicle vehicle = vehicles.get(vehicleId);
        if (changes == Long.MAX_VALUE || trip == null || vehicle == null || !trip.materialized || !vehicleId.equals(trip.vehicle)
                || !shared(vehicle) && !tripId.equals(vehicle.trip)) return false;
        trips.put(tripId, copy(trip, trip.leg, trip.status, trip.departureCycle, Math.max(trip.lastCycle, cycle), trip.elapsed,
                trip.refundable, null, false, -1));
        boolean owned=ownedCarRoute(trip,vehicle)!=null;
        vehicles.put(vehicleId, vehicleWithTrip(vehicle, owned?tripId:null, shared(vehicle) ? VehicleStatus.TRAVELLING : VehicleStatus.STORED)); changed(); return true;
    }

    public boolean arrivePhysical(UUID tripId, UUID vehicleId, long cycle) {
        Trip trip = trips.get(tripId); Vehicle vehicle = vehicles.get(vehicleId);
        if (changes == Long.MAX_VALUE || trip == null || vehicle == null || !trip.materialized || !vehicleId.equals(trip.vehicle)
                || !shared(vehicle) && !tripId.equals(vehicle.trip) || cycle < trip.lastCycle) return false;
        Route route = routes.get(trip.currentRoute());
        if (route == null || revenue(route.country) > MAX_MONEY - Math.min(trip.refundable, route.fare)
                || route.equals(ownedCarRoute(trip,vehicle))&&vehicle.odometer>Long.MAX_VALUE-route.distance) return false;
        vehicles.put(vehicleId, vehicleWithTrip(vehicle, null, shared(vehicle) ? VehicleStatus.TRAVELLING : VehicleStatus.PARKED));
        completeLeg(trip, route, cycle); return true;
    }

    /** Validate the complete shared arrival before anyone leaves a native vehicle. */
    public boolean canArriveTogether(UUID vehicleId,long cycle){
        Vehicle vehicle=vehicles.get(vehicleId);if(vehicle==null)return false;
        var passengers=passengers(vehicleId);if(passengers.isEmpty()||changes>Long.MAX_VALUE-passengers.size())return false;
        Map<Integer,Long> pending=new HashMap<>();
        for(Trip trip:passengers){
            Route route=routes.get(trip.currentRoute());
            if(route==null||cycle<trip.lastCycle||!shared(vehicle)&&!trip.id.equals(vehicle.trip)
                    ||route.equals(ownedCarRoute(trip,vehicle))&&vehicle.odometer>Long.MAX_VALUE-route.distance)return false;
            long previous=pending.getOrDefault(route.country,revenue(route.country));
            long fare=Math.min(trip.refundable,route.fare);if(previous>MAX_MONEY-fare)return false;
            pending.put(route.country,previous+fare);
        }return true;
    }
    public List<Trip> passengers(UUID vehicleId){return trips.values().stream().filter(t->t.materialized&&vehicleId.equals(t.vehicle)).toList();}
    public boolean arriveWalking(Actor actor,UUID id,long cycle){
        Trip trip=trips.get(id);Route route=trip==null?null:routes.get(trip.currentRoute());
        if(changes==Long.MAX_VALUE||trip==null||trip.terminal()||trip.materialized||!trip.actor.equals(actor)||route==null||route.mode!=Mode.WALK
                ||!available(route)||cycle<trip.lastCycle||cycle<trip.departureCycle||revenue(route.country)>MAX_MONEY-Math.min(trip.refundable,route.fare))return false;
        completeLeg(trip,route,cycle);return true;
    }

    public void registerVehicle(Vehicle vehicle) {
        Vehicle old = vehicles.get(vehicle.id);
        if (old == null && vehicles.size() >= MAX_VEHICLES) throw new IllegalStateException("Vehicle registry is full");
        if (old != null && (!old.entityId.equals(vehicle.entityId) || !old.model.equals(vehicle.model)))
            throw new IllegalArgumentException("Native vehicle identity cannot change");
        if (vehicles.values().stream().anyMatch(v -> !v.id.equals(vehicle.id) && v.entityId.equals(vehicle.entityId)))
            throw new IllegalArgumentException("Duplicate vehicle entity identity");
        requireRevision(); vehicles.put(vehicle.id, vehicle); changed();
    }

    public void captureVehicle(UUID id, String nativeData, long odometer, int condition, VehicleStatus status) {
        Vehicle v = vehicles.get(id); if (v == null) throw new IllegalArgumentException("Unknown vehicle");
        requireRevision();
        vehicles.put(id, new Vehicle(v.id, v.owner, v.model, v.garage, status, v.entityId, v.trip,
                v.renter, v.rentalUntil, v.purchasePrice, v.locked, v.keys,
                Math.max(v.odometer, odometer), Math.clamp(condition, 0, 100), nativeData)); changed();
    }

    public boolean setKeys(UUID id, Actor owner, boolean locked, Set<UUID> keys) {
        Vehicle v = vehicles.get(id); if (changes == Long.MAX_VALUE || v == null || !v.owner.equals(owner) || keys.size() > 16) return false;
        vehicles.put(id, new Vehicle(v.id, v.owner, v.model, v.garage, v.status, v.entityId, v.trip,
                v.renter, v.rentalUntil, v.purchasePrice, locked, keys, v.odometer, v.condition, v.nativeData)); changed(); return true;
    }

    public void physicalProgress(UUID id, long elapsed) {
        Trip t = trips.get(id); if (changes == Long.MAX_VALUE || t == null || !t.materialized || t.terminal()) return;
        Route route = routes.get(t.currentRoute()); if (route == null) return;
        long next = Math.clamp(elapsed, t.elapsed, Math.max(0, route.duration - 1));
        if (next != t.elapsed) { trips.put(id, copy(t, t.leg, t.status, t.departureCycle, t.lastCycle, next,
                t.refundable, t.vehicle, true, -1)); changed(); }
    }

    /** Trusted native body observation; visible waiting is not credited as later distant travel. */
    public boolean observeWalking(Actor actor,UUID id,long elapsed,long now){
        Trip trip=trips.get(id);Route route=trip==null?null:routes.get(trip.currentRoute());
        if(changes==Long.MAX_VALUE||trip==null||!trip.actor.equals(actor)||trip.terminal()||trip.materialized||route==null||route.mode!=Mode.WALK
                ||elapsed<0||now<trip.lastCycle||now<trip.departureCycle||!available(route))return false;
        long next=Math.clamp(elapsed,trip.elapsed,Math.max(0,route.duration-1));
        if(next==trip.elapsed&&now==trip.lastCycle&&trip.status==Status.TRAVELLING)return true;
        trips.put(id,copy(trip,trip.leg,Status.TRAVELLING,trip.departureCycle,now,next,trip.refundable,null,false,-1));changed();return true;
    }

    public void removeIdlePublicVehicle(UUID id) {
        Vehicle v = vehicles.get(id);
        if (changes < Long.MAX_VALUE && v != null && v.owner.kind == ActorKind.PUBLIC && v.trip == null && v.nativeData.isEmpty()&&passengers(id).isEmpty()) { vehicles.remove(id); changed(); }
    }

    public boolean transferVehicle(UUID id, Actor seller, Actor buyer, String garage) {
        Vehicle v = vehicles.get(id);
        if (changes == Long.MAX_VALUE || v == null || !v.owner.equals(seller) || v.trip != null || v.renter != null || v.status != VehicleStatus.STORED) return false;
        vehicles.put(id, new Vehicle(v.id, buyer, v.model, garage, v.status, v.entityId, null, null, -1,
                v.purchasePrice, true, Set.of(), v.odometer, v.condition, v.nativeData)); changed(); return true;
    }

    public void prune(long cycle) {
        if (changes == Long.MAX_VALUE || cycle < 0) return;
        int removed = 0;
        var iterator = trips.values().iterator();
        while (iterator.hasNext() && removed < 32) {
            Trip trip = iterator.next();
            if (trip.terminal() && trip.purpose != Purpose.FREIGHT && cycle - trip.completedCycle > 36_000) { iterator.remove(); removed++; }
        }
        if (removed > 0) { cursor = 0; changed(); }
    }

    private void completeLeg(Trip trip, Route route, long cycle) {
        requireRevision();
        long earned = Math.min(trip.refundable, route.fare);
        long oldRevenue = revenue(route.country);
        if (oldRevenue > MAX_MONEY - earned) return; // preserve escrow rather than destroy money
        Vehicle reserved=trip.vehicle==null?reservedOwnedVehicle(trip):vehicles.get(trip.vehicle);
        boolean owned=reserved!=null&&route.equals(ownedCarRoute(trip,reserved));
        if(owned&&reserved.odometer>Long.MAX_VALUE-route.distance)return;
        revenue.put(route.country, oldRevenue + earned);
        if(owned)vehicles.put(reserved.id,new Vehicle(reserved.id,reserved.owner,reserved.model,route.destination,VehicleStatus.STORED,
                reserved.entityId,null,null,-1,reserved.purchasePrice,reserved.locked,reserved.keys,reserved.odometer+route.distance,reserved.condition,reserved.nativeData));
        boolean finished = trip.leg + 1 == trip.routes.size();
        int leg = finished ? trip.leg : trip.leg + 1;
        Route next = finished ? route : routes.get(trip.routes.get(leg));
        long departure = finished ? trip.departureCycle : departure(cycle, next.interval);
        trips.put(trip.id, copy(trip, leg, finished ? Status.ARRIVED : Status.TRANSFER, departure, cycle,
                finished ? route.duration : 0, trip.refundable - earned, null, false, finished ? cycle : -1)); changed();
    }

    /** The physical dispatch must not retire if the authoritative refund ledger cannot accept its unused fare. */
    public boolean canReserveRefund(Actor actor,long amount){
        return changes<Long.MAX_VALUE&&actor!=null&&amount>=0&&amount<=MAX_MONEY&&refund(actor)<=MAX_MONEY-amount
                &&(refunds.containsKey(actor)||refunds.size()<MAX_TRIPS);
    }
    private boolean addRefund(Actor actor, long amount) {
        if (!canReserveRefund(actor,amount)) return false;
        if (amount > 0) refunds.put(actor, refund(actor) + amount); return true;
    }
    public static boolean sharedRoad(Vehicle vehicle){return vehicle.owner.kind==ActorKind.PUBLIC&&vehicle.renter==null&&vehicle.model.equals("huntersgates:city_bus");}
    public static boolean shared(Vehicle vehicle) { return vehicle.model.startsWith("mtr:")||sharedRoad(vehicle); }
    private static Vehicle vehicleWithTrip(Vehicle v, UUID trip, VehicleStatus status) {
        return new Vehicle(v.id, v.owner, v.model, v.garage, status, v.entityId, trip, v.renter, v.rentalUntil,
                v.purchasePrice, v.locked, v.keys, v.odometer, v.condition, v.nativeData);
    }
    private static Trip copy(Trip t, int leg, Status status, long departure, long cycle, long elapsed,
                             long refundable, UUID vehicle, boolean materialized, long completed) {
        return new Trip(t.id, t.actor, t.purpose, t.origin, t.destination, t.routes, leg, status,
                t.createdCycle, departure, cycle, elapsed, t.paid, refundable, vehicle, t.cargo, materialized, completed);
    }
    public static long departure(long cycle, long interval) {
        if (cycle < 0 || interval < 1 || cycle > Long.MAX_VALUE - interval) throw new IllegalArgumentException("Invalid departure time");
        return cycle % interval == 0 ? cycle : cycle + interval - cycle % interval;
    }
    static boolean terminal(Status status) { return status == Status.ARRIVED || status == Status.CANCELLED; }
    static String identifier(String value) {
        if (value == null || value.isBlank() || value.length() > 128 || !value.matches("[A-Za-z0-9_:/.,+\\-]+"))
            throw new IllegalArgumentException("Invalid transport identifier");
        return value;
    }
}
