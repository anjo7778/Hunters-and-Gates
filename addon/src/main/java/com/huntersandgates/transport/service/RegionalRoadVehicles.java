package com.huntersandgates.transport.service;

import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Applies country policy and measured native capabilities to finite original
 * registrations. No purchase, reservation, fuel grant or second fleet ledger. */
public final class RegionalRoadVehicles {
    public static final String FLEET_RUN = "huntersgates_native_fleet_run";
    public static final String LANE = "huntersgates_road_lane";
    private RegionalRoadVehicles() {}
    public static boolean nativeModel(Vehicle vehicle) {
        return vehicle != null && RoadModelBinding.provider(vehicle.model()) == RoadModelBinding.Provider.MTS;
    }
    public static CompoundTag payload(Vehicle vehicle) {
        if (vehicle == null || vehicle.nativeData().isEmpty()) return null;
        try { return TagParser.parseTag(vehicle.nativeData()); } catch (Exception invalid) { return null; }
    }
    public static String run(Trip trip, Route route) {
        return trip.medicalDispatch() ? trip.id() + ":medical" : route.mode() == Mode.BUS
                ? route.id() + ":" + trip.departureCycle() : trip.id() + ":" + trip.leg();
    }
    public static Vehicle boundOriginal(TransportState state, Trip trip) {
        if (state == null || trip == null || trip.terminal()) return null;
        var original=state.nativeOriginal(trip);
        if(original!=null)return original;
        var route = state.route(trip.currentRoute());
        if(route==null||route.mode()!=Mode.BUS)return null;
        return state.trips().stream().filter(t->!t.terminal()&&t.currentRoute().equals(trip.currentRoute())
                &&t.departureCycle()==trip.departureCycle()&&t.elapsed()==trip.elapsed())
                .map(state::nativeOriginal).filter(v->v!=null&&v.owner().kind()==ActorKind.PUBLIC)
                .min(Comparator.comparing(Vehicle::id)).orElse(null);
    }
    public static boolean reserved(TransportState state, Vehicle vehicle) {
        return vehicle.trip()!=null||state.trips().stream().anyMatch(t->!t.terminal()&&vehicle.id().equals(t.vehicle()));
    }
    public static boolean ready(Vehicle vehicle) {
        var saved = payload(vehicle);
        return nativeModel(vehicle) && RoadVehicleBackends.mtsAvailable() && MtsVehicleItems.exactRuntime()
                && saved != null && MtsVehicleItems.autonomousReady(vehicle.model(), saved);
    }
    public static boolean routeReady(ServerLevel level, Vehicle vehicle, Route route, RoadVehicleRoute.Path path) {
        var entry = vehicle == null ? null : RoadVehicleCatalog.nativeEntry(vehicle.model());
        var countries = CountryServer.state(level.getServer());
        if (entry == null || countries == null || path == null || !ready(vehicle)) return false;
        var policy = countries.country(route.country()).policy().road();
        return policy.trafficSide() != CountryModel.TrafficSide.UNSPECIFIED
                && allowed(policy).contains(RoadVehicleCatalog.PACK)
                && nativeCountriesPermit(level,path,policy.trafficSide())
                && Double.isFinite(lane(level, path, route.country()))
                && grade(path) <= entry.maximumGradeBasisPoints();
    }
    private static boolean nativeCountriesPermit(ServerLevel level,RoadVehicleRoute.Path path,CountryModel.TrafficSide side){
        var countries=CountryServer.state(level.getServer());if(countries==null)return false;
        var points=path.points();
        for(int i=1;i<points.size();i++){
            var a=points.get(i-1);var b=points.get(i);
            if(countries.countryAt(a.x()+.5,a.z()+.5)<0||countries.countryAt(b.x()+.5,b.z()+.5)<0)return false;
            var covered=new ArrayList<double[]>();
            boolean vertical=a.x()==b.x();
            double from=vertical?Math.min(a.z(),b.z())+.5:Math.min(a.x(),b.x())+.5;
            double to=vertical?Math.max(a.z(),b.z())+.5:Math.max(a.x(),b.x())+.5;
            for(var country:countries.countries()){
                var bounds=country.bounds();
                double perpendicular=vertical?a.x()+.5:a.z()+.5;
                double low=vertical?bounds.minX():bounds.minZ(),high=vertical?bounds.maxX():bounds.maxZ();
                double start=Math.max(from,vertical?bounds.minZ():bounds.minX());
                double end=Math.min(to,vertical?bounds.maxZ():bounds.maxX());
                // Include the usable road footprint near a national border,
                // not only its centreline. Unknown side is never native proof.
                if(perpendicular+4>=low&&perpendicular-4<high&&end>start
                        &&country.policy().road().trafficSide()!=side)return false;
                if(perpendicular>=low&&perpendicular<high&&end>start)covered.add(new double[]{start,end});
            }
            covered.sort(Comparator.comparingDouble(span->span[0]));double cursor=from;
            for(var span:covered){if(span[0]>cursor)return false;cursor=Math.max(cursor,span[1]);}
            if(cursor<to)return false;
        }
        return true;
    }
    /** Original legacy worlds retain their existing right lane. Native new
     * assignment additionally requires an explicit country side above. Routes
     * crossing opposite policies wait for a designed border transition. */
    public static double lane(ServerLevel level, RoadVehicleRoute.Path path, int country) {
        var countries = CountryServer.state(level.getServer());
        if (countries == null) return 2;
        var side = countries.country(country).policy().road().trafficSide();
        double offset = side == CountryModel.TrafficSide.LEFT ? -2 : 2;
        var points = path.points();
        for (int i = 1; i < points.size(); i++) {
            var a = points.get(i - 1); var b = points.get(i);
            for (var other : countries.countries()) {
                var bounds = other.bounds();
                boolean intersects = a.x() == b.x()
                        ? a.x() >= bounds.minX() && a.x() < bounds.maxX()
                            && Math.max(a.z(), b.z()) > bounds.minZ() && Math.min(a.z(), b.z()) < bounds.maxZ()
                        : a.z() >= bounds.minZ() && a.z() < bounds.maxZ()
                            && Math.max(a.x(), b.x()) > bounds.minX() && Math.min(a.x(), b.x()) < bounds.maxX();
                double otherOffset = other.policy().road().trafficSide() == CountryModel.TrafficSide.LEFT ? -2 : 2;
                if (intersects && otherOffset != offset) return Double.NaN;
            }
        }
        return offset;
    }
    /** Bounded actual surface envelope. Half-block risers count as real
     * collision steps; a flat-only qualification cannot claim a sloped road. */
    public static int grade(RoadVehicleRoute.Path path) {
        if (path == null || path.distance() > 16_384) return Integer.MAX_VALUE;
        double previous = path.sample(0, 0).y(); int maximum = 0;
        for (long at = 1; at <= path.distance(); at++) {
            double y = path.sample(at, 0).y();
            maximum = Math.max(maximum, (int)Math.ceil(Math.abs(y - previous) * 10_000)); previous = y;
        }
        return maximum;
    }
    private static Set<String> preferred(CountryModel.RoadPolicy policy) {
        return switch (policy.supplyRegion()) {
            case GLOBAL -> Set.of(RoadVehicleCatalog.PACK);
            case EAST_ASIA -> Set.of(RoadVehicleCatalog.PACK, "iv_tcp_v3_civil");
            case NORTH_AMERICA -> Set.of("unucivil", "mtsofficialpack");
            case EUROPE -> Set.of("gtcraft", "hypermotors");
        };
    }
    private static Set<String> allowed(CountryModel.RoadPolicy policy) {
        return policy.importsAllowed() ? Set.of(RoadVehicleCatalog.PACK) : preferred(policy);
    }
    public static Vehicle select(MinecraftServer server, int country, UUID selection,
                                 RegionalVehicleSelector.Role role, int seats, int cargo,
                                 int requiredGrade, List<Vehicle> originals) {
        var countries = CountryServer.state(server);
        if (countries == null || !RoadVehicleBackends.mtsAvailable() || !MtsVehicleItems.exactRuntime()) return null;
        var policy = countries.country(country).policy().road();
        if (policy.trafficSide() == CountryModel.TrafficSide.UNSPECIFIED || requiredGrade > 10_000) return null;
        var usable = originals.stream().filter(v -> v.status() == VehicleStatus.STORED && v.renter() == null
                        && v.condition() > 0 && ready(v))
                .filter(v -> MtsVehicleItems.snapshotCargoSlots(payload(v)) >= cargo)
                .sorted(Comparator.comparing(Vehicle::id)).toList();
        if (usable.isEmpty()) return null;
        Set<String> available = new HashSet<>(); usable.forEach(v -> available.add(v.model()));
        var models = new ArrayList<RegionalVehicleSelector.Model>();
        for (var entry : RoadVehicleCatalog.NATIVE) {
            int slots = usable.stream().filter(v -> v.model().equals(entry.model()))
                    .mapToInt(v -> MtsVehicleItems.snapshotCargoSlots(payload(v))).max().orElse(0);
            models.add(new RegionalVehicleSelector.Model(entry.model(), RoadVehicleCatalog.PACK, entry.nativeKey(), entry.roles(),
                    Set.of(RegionalVehicleSelector.TrafficSide.LEFT, RegionalVehicleSelector.TrafficSide.RIGHT),
                    entry.passengerSeats(), slots, entry.widthMilliblocks(), entry.maximumGradeBasisPoints(),
                    RoadVehicleCatalog.PROFILE, true, true));
        }
        var request = new RegionalVehicleSelector.Request(countries.seed(), country, selection, role,
                policy.trafficSide() == CountryModel.TrafficSide.LEFT ? RegionalVehicleSelector.TrafficSide.LEFT : RegionalVehicleSelector.TrafficSide.RIGHT,
                seats, cargo, 4000, requiredGrade, true, RoadVehicleCatalog.PROFILE,
                preferred(policy), allowed(policy), available);
        var chosen = RegionalVehicleSelector.select(request, models).orElse(null);
        return chosen == null ? null : usable.stream().filter(v -> v.model().equals(chosen.logicalId())).findFirst().orElse(null);
    }
    public static Vehicle publicOriginal(ServerLevel level, TransportState state, Trip trip, Route route, RoadVehicleRoute.Path path) {
        var bound = boundOriginal(state, trip);
        if (bound != null) return bound;
        if (trip.purpose() == Purpose.EMERGENCY) return null;
        var role = route.mode() == Mode.BUS ? RegionalVehicleSelector.Role.BUS
                : route.mode() == Mode.FREIGHT_ROAD ? RegionalVehicleSelector.Role.DELIVERY_VAN : RegionalVehicleSelector.Role.TAXI;
        var owner = new Actor(ActorKind.PUBLIC, new UUID(0, route.country() + 1));
        var stock = state.vehicles().stream().filter(v -> v.owner().equals(owner) && v.garage().equals(route.origin())
                && !reserved(state, v)).toList();
        return select(level.getServer(), route.country(), trip.id(), role, route.mode() == Mode.FREIGHT_ROAD ? 0 : 1,
                route.mode() == Mode.FREIGHT_ROAD ? 1 : 0, grade(path), stock);
    }
}
