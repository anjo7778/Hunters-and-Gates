package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Finite roadside recovery on the existing road and vehicle ledgers. Pickup
 * captures the real loaded automobile; timed offscreen transport owns that
 * same native body until the normal garage collection restores it. */
public final class VehicleRecoveryService {
    public static final int MAX_RECOVERIES = 64, MAX_WORK_PER_SECOND = 8, MAX_DISTANCE = 8192;
    private static final String KEY = "HuntersGatesRecovery", GENERATION = "huntersgates_generation";
    private static final Set<FacilityKind> DESTINATIONS = Set.of(FacilityKind.GARAGE, FacilityKind.PARKING, FacilityKind.SERVICE_AREA);
    private static final Map<ServerLevel, Integer> CURSORS = new WeakHashMap<>();
    private record CachedPath(List<String> references, RoadVehicleRoute.Path path) {}
    private static final class Geometry {
        final String fingerprint; final RoadVehicleRoute router; final Map<UUID, CachedPath> paths = new HashMap<>();
        Geometry(com.huntersandgates.transport.roads.RoadConstructionPlan plan) { fingerprint = plan.fingerprint(); router = new RoadVehicleRoute(plan); }
    }
    private static final Map<ServerLevel, Geometry> GEOMETRY = new WeakHashMap<>();
    public record Quote(boolean available, String message, UUID vehicle, String destination, long fare, long seconds,
                        long generation, String routeFingerprint) {}
    public record Status(boolean recovering, String message, String destination, long elapsed, long duration) {}
    private record Prepared(Vehicle vehicle, AutomobileEntity body, InfrastructurePlan.Facility destination,
                            RoadVehicleRoute.Path path, Actor payer, long generation, long fare, long seconds) {}
    private record Job(UUID vehicle, String road, String destination, int country, long paid, long duration,
                       long elapsed, long last, long generation, List<String> references) {
        Job {
            references = List.copyOf(references);
            if (vehicle == null || road == null || !road.matches("[0-9a-f]{64}") || destination == null || destination.length() > 128
                    || country < 0 || country > 31 || paid < 1 || paid > TransportState.MAX_MONEY || duration < 1 || duration > 3600
                    || elapsed < 0 || elapsed > duration || last < 0 || generation < 1 || references.isEmpty() || references.size() > 512
                    || references.stream().anyMatch(s -> s == null || s.length() > 128)) throw new IllegalArgumentException("Invalid saved roadside recovery");
        }
    }
    private VehicleRecoveryService() {}

    public static List<Vehicle> nearby(ServerPlayer player) {
        CountryServer.requireThread(player.server); var state = TransportService.state(player.server);
        if (state == null || !ModList.get().isLoaded("automobility")) return List.of();
        return state.vehicles().stream().filter(v -> mayManage(player, v) && (v.status() == VehicleStatus.PARKED || v.status() == VehicleStatus.RENTED))
                .filter(v -> { var body = player.serverLevel().getEntity(v.entityId()); return body instanceof AutomobileEntity && player.distanceToSqr(body) <= 16 * 16; })
                .sorted(Comparator.comparing(Vehicle::id)).limit(16).toList();
    }
    public static List<Vehicle> recoveries(ServerPlayer player) {
        CountryServer.requireThread(player.server); var state = TransportService.state(player.server); if (state == null) return List.of();
        return state.vehicles().stream().filter(v -> mayManage(player, v) && (v.status() == VehicleStatus.RECOVERING || v.nativeData().contains(KEY)))
                .sorted(Comparator.comparing(Vehicle::id)).limit(16).toList();
    }

    public static List<InfrastructurePlan.Facility> destinations(ServerPlayer player, UUID vehicleId) {
        CountryServer.requireThread(player.server); var state = TransportService.state(player.server);
        var vehicle = state == null ? null : state.vehicle(vehicleId);
        if (vehicle == null || !mayManage(player, vehicle)) return List.of();
        var infrastructure = InfrastructureServer.planFor(player.serverLevel()).orElse(null); if (infrastructure == null) return List.of();
        return infrastructure.facilities().stream().filter(f -> DESTINATIONS.contains(f.kind()) && InfrastructureServer.isReady(player.serverLevel(), f.id())
                        && CityLifeService.canUseGarage(player, f.id()) && (vehicle.renter() == null || f.id().equals(vehicle.garage()))
                        && player.distanceToSqr(Vec3.atCenterOf(f.entrance())) <= (long) MAX_DISTANCE * MAX_DISTANCE)
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f) -> player.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(16).toList();
    }

    public static Quote quote(ServerPlayer player, UUID vehicleId, String destination) {
        var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(vehicleId);
        if (vehicle == null || !mayManage(player, vehicle)) return unavailable(vehicleId, destination, "Only the registered owner, authorized guild manager or current renter may request recovery.");
        Actor payer = vehicle.owner().kind() == ActorKind.GUILD ? vehicle.owner() : new Actor(ActorKind.PLAYER, player.getUUID());
        try { return quote(prepare(player.serverLevel(), payer, player, vehicleId, destination)); }
        catch (IllegalArgumentException | IllegalStateException refused) { return unavailable(vehicleId, destination, refused.getMessage()); }
    }

    /** Server-owned NPC/guild callers supply their already authenticated actor. */
    public static Quote quote(ServerLevel level, Actor actor, UUID vehicleId, String destination) {
        try { return quote(prepare(level, actor, null, vehicleId, destination)); }
        catch (IllegalArgumentException | IllegalStateException refused) { return unavailable(vehicleId, destination, refused.getMessage()); }
    }

    public static TransportService.TripResult request(ServerPlayer player, UUID vehicleId, String destination, long expectedFare) {
        var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(vehicleId);
        if (vehicle == null || !mayManage(player, vehicle)) return fail("You do not manage that registered vehicle.");
        Actor payer = vehicle.owner().kind() == ActorKind.GUILD ? vehicle.owner() : new Actor(ActorKind.PLAYER, player.getUUID());
        try { return accept(player.serverLevel(), prepare(player.serverLevel(), payer, player, vehicleId, destination), expectedFare); }
        catch (IllegalArgumentException | IllegalStateException refused) { return fail(refused.getMessage()); }
    }

    public static TransportService.TripResult request(ServerLevel level, Actor actor, UUID vehicleId, String destination, long expectedFare) {
        try { return accept(level, prepare(level, actor, null, vehicleId, destination), expectedFare); }
        catch (IllegalArgumentException | IllegalStateException refused) { return fail(refused.getMessage()); }
    }

    private static Prepared prepare(ServerLevel level, Actor payer, ServerPlayer player, UUID id, String destinationId) {
        CountryServer.requireThread(level.getServer());
        if (!ModList.get().isLoaded("automobility")) throw refused("The native road vehicle service is unavailable.");
        var state = TransportService.state(level.getServer()); var vehicle = state == null ? null : state.vehicle(id);
        if (vehicle == null || payer == null || player == null && (!vehicle.owner().equals(payer) || payer.kind() == ActorKind.PUBLIC || payer.kind() == ActorKind.PLAYER))
            throw refused("Recovery requires the registered owner account.");
        if (vehicle.trip() != null || !state.passengers(id).isEmpty() || vehicle.status() != VehicleStatus.PARKED && vehicle.status() != VehicleStatus.RENTED)
            throw refused("Only an idle, physically present private vehicle can be recovered.");
        if (state.vehicles().stream().filter(v -> v.status() == VehicleStatus.RECOVERING).count() >= MAX_RECOVERIES)
            throw refused("The bounded roadside recovery queue is currently full.");
        if (!(level.getEntity(vehicle.entityId()) instanceof AutomobileEntity body) || body.isRemoved()
                || !body.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                || !body.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG).equals(id))
            throw refused("The original registered automobile must be loaded; recovery never spawns an offscreen copy.");
        if (!body.getPassengers().isEmpty() || Math.abs(body.getHSpeed()) > .02 || body.getDeltaMovement().horizontalDistanceSqr() > .0004)
            throw refused("Stop the vehicle and let every passenger leave before pickup.");
        if (player != null && player.distanceToSqr(body) > 16 * 16) throw refused("Stand within sixteen blocks of the stalled vehicle to request pickup.");
        CompoundTag original;
        try { original = TagParser.parseTag(vehicle.nativeData()); }
        catch (Exception malformed) { throw refused("The native registration is quarantined; its original contents are preserved."); }
        long generation = body.getPersistentData().getLong(GENERATION);
        if (generation < 1 || original.getCompound("NeoForgeData").getLong(GENERATION) != generation)
            throw refused("The loaded vehicle is not the current registered generation.");
        var destination = InfrastructureServer.facility(level, destinationId).orElse(null);
        if (destination == null || !DESTINATIONS.contains(destination.kind()) || !InfrastructureServer.isReady(level, destinationId))
            throw refused("Choose a completed garage, public parking facility or roadside service area.");
        if (vehicle.renter() != null && !vehicle.garage().equals(destinationId)) throw refused("A rental must return to its registered garage.");
        boolean access;
        if (player != null) access = CityLifeService.canUseGarage(player, destinationId);
        else {
            var life = CityLifeService.state(level.getServer()); var property = life == null ? null : life.property(destinationId);
            access = property != null && property.mayEnter(payer.id(), Math.max(0, SocietyServices.nativeData(level.getServer()).getSimulationCycle()));
        }
        if (!access) throw refused("The owner has no storage permission at that destination.");
        if (body.position().distanceToSqr(Vec3.atBottomCenterOf(destination.entrance())) <= 32 * 32)
            throw refused("The vehicle is already at this garage; use its normal storage service.");
        var plan = RoadConstructionServer.planFor(level).orElseThrow(() -> refused("Physical road construction is unavailable."));
        var surface = plan.surface(body.getBlockX(), body.getBlockZ());
        if (surface.isEmpty() || Math.abs(surface.get().surfaceY() - body.getY()) > 8)
            throw refused("Roadside pickup requires a vehicle on the constructed road or its shoulder.");
        var candidates = plan.vertices().stream().filter(v -> squared(v.point(), body.position()) <= 128 * 128)
                .sorted(Comparator.comparingDouble((com.huntersandgates.transport.roads.RoadConstructionPlan.Vertex v) -> squared(v.point(), body.position()))
                        .thenComparingInt(v -> v.point().z()).thenComparingInt(v -> v.point().x())).limit(8).toList();
        var router = geometry(level, plan).router; Point end = new Point(destination.entrance().getX(), destination.entrance().getZ());
        RoadVehicleRoute.Path path = null;
        for (var start : candidates) {
            var candidate = router.route(start.point(), end, state.closedRoadEdges()).orElse(null);
            if (candidate != null && candidate.distance() <= MAX_DISTANCE && candidate.references().size() <= 512
                    && RoadConstructionServer.isReady(level, candidate.points())) { path = candidate; break; }
        }
        if (path == null) throw refused("No completed, open recovery route reaches that garage within the service range.");
        long fare = 40 + Math.ceilDiv(path.distance(), 128) * 2, seconds = 10 + Math.ceilDiv(path.distance(), 10);
        return new Prepared(vehicle, body, destination, path, payer, generation, fare, seconds);
    }

    private static TransportService.TripResult accept(ServerLevel level, Prepared prepared, long expectedFare) {
        var state = TransportService.state(level.getServer()); var vehicle = prepared.vehicle();
        if (prepared.fare() != expectedFare) return fail("The quoted recovery fare changed; review the current route before paying.");
        if (state.vehicle(vehicle.id()) != vehicle || state.changes() > Long.MAX_VALUE - 4) return fail("The vehicle record changed before pickup.");
        var nativeData = AutomobilityAdapter.capture(prepared.body());
        var plan = RoadConstructionServer.planFor(level).orElseThrow();
        var job = new Job(vehicle.id(), plan.fingerprint(), prepared.destination().id(), prepared.destination().countryId(), prepared.fare(),
                prepared.seconds(), 0, TransportService.clock(level.getServer()), prepared.generation(), prepared.path().references());
        nativeData.put(KEY, encode(job));
        var pending = copy(vehicle, prepared.destination().id(), VehicleStatus.RECOVERING, nativeData.toString());
        if (state.revenue(job.country()) > TransportState.MAX_MONEY - job.paid()
                || !TransportService.spend(level.getServer(), prepared.payer(), job.paid())) return fail("The shared owner account cannot pay the quoted recovery fare.");
        // One registration holds the complete body before its native view is
        // retired. Every repeat request now fails the RECOVERING status check.
        state.registerVehicle(pending); state.revenue.merge(job.country(), job.paid(), Math::addExact); state.changed();
        SocietyServices.changed(level.getServer()); RoadTrafficServer.retireForRecovery(level, vehicle.id());
        return new TransportService.TripResult(true, "Recovery accepted for " + job.paid() + " gold. Vehicle, installed parts and cargo remain together until collection at "
                + prepared.destination().address() + ".", vehicle.id());
    }

    /** Called only by the existing transport tick; no scheduler or chunk ticket. */
    public static void tick(ServerLevel level) {
        CountryServer.requireThread(level.getServer()); if (level.getGameTime() % 20 != 0) return;
        var state = TransportService.state(level.getServer()); if (state == null) return;
        var work = state.vehicles().stream().filter(v -> v.status() == VehicleStatus.RECOVERING).sorted(Comparator.comparing(Vehicle::id)).toList();
        if (work.isEmpty()) { CURSORS.remove(level); var geometry = GEOMETRY.get(level); if (geometry != null) geometry.paths.clear(); return; }
        int cursor = Math.floorMod(CURSORS.getOrDefault(level, 0), work.size()), count = Math.min(MAX_WORK_PER_SECOND, work.size());
        for (int i = 0; i < count; i++) advance(level, state, work.get((cursor + i) % work.size()));
        CURSORS.put(level, (cursor + count) % work.size());
    }

    private static void advance(ServerLevel level, TransportState state, Vehicle vehicle) {
        try {
            CompoundTag body = TagParser.parseTag(vehicle.nativeData()); Job job = decode(body.getCompound(KEY));
            if (!job.vehicle().equals(vehicle.id()) || !job.destination().equals(vehicle.garage())
                    || job.generation() != body.getCompound("NeoForgeData").getLong(GENERATION)) return;
            // If pickup was interrupted, release cannot race the remaining
            // original entity. Only its checked native retirement is retried.
            if (level.getEntity(vehicle.entityId()) != null && !RoadTrafficServer.retireForRecovery(level, vehicle.id())) return;
            var plan = RoadConstructionServer.planFor(level).orElse(null);
            if (plan == null || !plan.fingerprint().equals(job.road())) return;
            var geometry = geometry(level, plan); var cached = geometry.paths.get(vehicle.id());
            var path = cached != null && cached.references().equals(job.references()) ? cached.path() : geometry.router.restore(job.references()).orElse(null);
            if (path == null || path.distance() > MAX_DISTANCE || !RoadConstructionServer.isReady(level, path.points())) return;
            if (cached == null && geometry.paths.size() >= MAX_RECOVERIES) return;
            geometry.paths.put(vehicle.id(), new CachedPath(job.references(), path));
            long now = TransportService.clock(level.getServer()); if (now < job.last()) return;
            boolean open = InfrastructureServer.isReady(level, job.destination()) && path.cells().stream().noneMatch(state.closedRoadEdges()::contains);
            long elapsed = open ? Math.min(job.duration(), job.elapsed() + Math.min(job.duration(), now - job.last())) : job.elapsed();
            if (now == job.last()) return;
            var next = new Job(job.vehicle(), job.road(), job.destination(), job.country(), job.paid(), job.duration(), elapsed, now, job.generation(), job.references());
            body.put(KEY, encode(next));
            state.registerVehicle(copy(vehicle, vehicle.garage(), elapsed == job.duration() ? VehicleStatus.STORED : VehicleStatus.RECOVERING, body.toString()));
            if (elapsed == job.duration()) geometry.paths.remove(vehicle.id());
            SocietyServices.changed(level.getServer());
        } catch (RuntimeException | com.mojang.brigadier.exceptions.CommandSyntaxException malformed) {
            // Preserve an unknown or malformed recovery and its native cargo.
            // Never refund/recreate a body merely because proof cannot replay.
        }
    }

    public static Status status(ServerLevel level, UUID id) {
        CountryServer.requireThread(level.getServer()); var state = TransportService.state(level.getServer()); var vehicle = state == null ? null : state.vehicle(id);
        if (vehicle == null) return new Status(false, "Vehicle registration is unavailable.", "", 0, 0);
        try {
            var data = TagParser.parseTag(vehicle.nativeData());
            if (!data.contains(KEY, Tag.TAG_COMPOUND)) return new Status(false, "No roadside recovery is pending.", vehicle.garage(), 0, 0);
            var job = decode(data.getCompound(KEY)); boolean active = vehicle.status() == VehicleStatus.RECOVERING;
            return new Status(active, active ? "Recovery follows its completed road route; closures pause progress." : "Recovered vehicle is stored for normal garage collection.",
                    vehicle.garage(), job.elapsed(), job.duration());
        } catch (Exception malformed) { return new Status(vehicle.status() == VehicleStatus.RECOVERING, "Saved recovery proof is unavailable; the original vehicle contents are preserved.", vehicle.garage(), 0, 0); }
    }

    public static Status status(ServerPlayer player, UUID id) {
        CountryServer.requireThread(player.server); var state = TransportService.state(player.server); var vehicle = state == null ? null : state.vehicle(id);
        return vehicle != null && mayManage(player, vehicle) ? status(player.serverLevel(), id) : new Status(false, "You do not manage that vehicle.", "", 0, 0);
    }

    private static boolean mayManage(ServerPlayer player, Vehicle vehicle) {
        return VehicleOwnershipService.mayManage(player, vehicle);
    }
    private static Geometry geometry(ServerLevel level, com.huntersandgates.transport.roads.RoadConstructionPlan plan) {
        var current = GEOMETRY.get(level);
        if (current == null || !current.fingerprint.equals(plan.fingerprint())) { current = new Geometry(plan); GEOMETRY.put(level, current); }
        return current;
    }
    private static Vehicle copy(Vehicle v, String garage, VehicleStatus status, String nativeData) {
        return new Vehicle(v.id(), v.owner(), v.model(), garage, status, v.entityId(), v.trip(), v.renter(), v.rentalUntil(),
                v.purchasePrice(), v.locked(), v.keys(), v.odometer(), v.condition(), nativeData);
    }
    private static Quote quote(Prepared prepared) { return new Quote(true, "Loaded native pickup, then timed recovery over an already constructed route.",
            prepared.vehicle().id(), prepared.destination().id(), prepared.fare(), prepared.seconds(), prepared.generation(), prepared.path().fingerprint()); }
    private static Quote unavailable(UUID id, String destination, String message) { return new Quote(false, message, id, destination == null ? "" : destination, 0, 0, 0, ""); }
    private static TransportService.TripResult fail(String message) { return new TransportService.TripResult(false, message, null); }
    private static IllegalArgumentException refused(String message) { return new IllegalArgumentException(message); }
    private static double squared(Point point, Vec3 position) { double dx = point.x() + .5 - position.x, dz = point.z() + .5 - position.z; return dx * dx + dz * dz; }

    private static CompoundTag encode(Job job) {
        var tag = new CompoundTag(); tag.putInt("schema", 1); tag.putUUID("vehicle", job.vehicle()); tag.putString("road", job.road());
        tag.putString("destination", job.destination()); tag.putInt("country", job.country()); tag.putLong("paid", job.paid());
        tag.putLong("duration", job.duration()); tag.putLong("elapsed", job.elapsed()); tag.putLong("last", job.last()); tag.putLong("generation", job.generation());
        var references = new ListTag(); job.references().forEach(s -> references.add(StringTag.valueOf(s))); tag.put("references", references); return tag;
    }
    private static Job decode(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("schema", "vehicle", "road", "destination", "country", "paid", "duration", "elapsed", "last", "generation", "references"))
                || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1 || !tag.hasUUID("vehicle") || !tag.contains("country", Tag.TAG_INT)
                || !tag.contains("road", Tag.TAG_STRING) || !tag.contains("destination", Tag.TAG_STRING) || !tag.contains("references", Tag.TAG_LIST)) throw refused("Unknown recovery policy");
        for (String key : List.of("paid", "duration", "elapsed", "last", "generation")) if (!tag.contains(key, Tag.TAG_LONG)) throw refused("Invalid recovery clock or payment");
        var raw = (ListTag) tag.get("references"); if (raw == null || raw.size() > 512 || raw.getElementType() != Tag.TAG_STRING) throw refused("Invalid recovery route");
        var references = new ArrayList<String>(); for (Tag item : raw) references.add(item.getAsString());
        return new Job(tag.getUUID("vehicle"), tag.getString("road"), tag.getString("destination"), tag.getInt("country"), tag.getLong("paid"), tag.getLong("duration"),
                tag.getLong("elapsed"), tag.getLong("last"), tag.getLong("generation"), references);
    }
}
