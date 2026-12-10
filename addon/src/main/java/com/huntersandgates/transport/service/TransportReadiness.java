package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.WorldInfrastructureRegistry;
import com.huntersandgates.integration.IntegrationHealthReport.NativeNetwork;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.TransportState.Route;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/**
 * Common public-passenger preflight. This does not reserve tickets, spend,
 * load chunks or move vehicles. Native boarding, access, closures during
 * movement and arrival remain the existing owners' responsibility.
 */
public final class TransportReadiness {
    private TransportReadiness() {}
    public enum Reason {
        ELIGIBLE, NOT_PUBLIC, STALE_ROUTE, SERVICE_UNAVAILABLE,
        STALE_INFRASTRUCTURE, ORIGIN_NOT_COMMISSIONED, DESTINATION_NOT_COMMISSIONED,
        INTERNATIONAL_CLOSED, NATIVE_PROVIDER_ABSENT, NATIVE_NETWORK_NOT_READY,
        NATIVE_LINK_MISMATCH, ROAD_PROVIDER_ABSENT
    }

    public record Providers(boolean roadProvider, boolean roadPlan,
                            boolean nativeProvider, boolean nativeReady, String nativeStatus) {}

    /** Observation only, including when optional native providers are absent. */
    public static Providers providers(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        boolean road = ModList.get().isLoaded("automobility");
        boolean nativeProvider = ModList.get().isLoaded("mtr");
        return new Providers(road, RoadConstructionServer.planFor(level).isPresent(),
                nativeProvider, nativeProvider && RailInfrastructureServer.nativeReady(level),
                nativeProvider ? RailInfrastructureServer.status(level) : "Native MTR provider absent");
    }

    public static NativeNetwork nativeNetworkState(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        return ModList.get().isLoaded("mtr") ? RailInfrastructureServer.networkState(level)
                : NativeNetwork.PROVIDER_ABSENT;
    }

    /**
     * Same public-service admission checks for discovery and booking. Road
     * construction proof is deliberately rechecked separately at booking to
     * keep list/itinerary queries bounded; no new route search is performed here.
     */
    public static Reason publicRoute(ServerLevel level, TransportState state,
                                     InfrastructurePlan plan, Route route) {
        CountryServer.requireThread(level.getServer());
        if (!TransportState.publicPassengerRoute(route)) return Reason.NOT_PUBLIC;
        if (state == null || !route.equals(state.route(route.id()))) return Reason.STALE_ROUTE;
        if (!state.available(route)) return Reason.SERVICE_UNAVAILABLE;
        var current = InfrastructureServer.planFor(level).orElse(null);
        if (plan == null || current == null || !current.fingerprint().equals(plan.fingerprint()))
            return Reason.STALE_INFRASTRUCTURE;
        var from = plan.facility(route.origin()).orElse(null);
        var to = plan.facility(route.destination()).orElse(null);
        if (from == null || !WorldInfrastructureRegistry.facility(level, route.origin())
                .map(v -> v.matchesCommissioned(from)).orElse(false)) return Reason.ORIGIN_NOT_COMMISSIONED;
        if (to == null || !WorldInfrastructureRegistry.facility(level, route.destination())
                .map(v -> v.matchesCommissioned(to)).orElse(false)) return Reason.DESTINATION_NOT_COMMISSIONED;
        if (!state.options().internationalTravel() && from.countryId() != to.countryId())
            return Reason.INTERNATIONAL_CLOSED;
        if (TransportService.nativeMode(route.mode())) {
            if (!ModList.get().isLoaded("mtr")) return Reason.NATIVE_PROVIDER_ABSENT;
            if (!RailInfrastructureServer.nativeReady(level)) return Reason.NATIVE_NETWORK_NOT_READY;
            if (!RailInfrastructureServer.matchesPassengerRoute(level, route)) return Reason.NATIVE_LINK_MISMATCH;
        } else if (!ModList.get().isLoaded("automobility")) return Reason.ROAD_PROVIDER_ABSENT;
        return Reason.ELIGIBLE;
    }

    static boolean matchesRoadGeometry(Route route, String fingerprint, long distance,
                                       List<Point> points, Point origin, Point destination) {
        return route != null && route.verification().equals(fingerprint) && route.distance() == distance
                && points != null && points.size() >= 2 && points.getFirst().equals(origin)
                && points.getLast().equals(destination);
    }

    /** Historical road completion, not proof that the path is currently clear. */
    public static boolean roadCommissioned(ServerLevel level, Route route) {
        CountryServer.requireThread(level.getServer());
        if (route == null || TransportService.nativeMode(route.mode())) return false;
        var from = InfrastructureServer.facility(level, route.origin()).orElse(null);
        var to = InfrastructureServer.facility(level, route.destination()).orElse(null);
        if (from == null || to == null) return false;
        var path = TransportService.roadPath(level, route);
        if (path == null) return false;
        if(path.nativeObserved())return from.nativeParking()&&to.nativeParking()&&path.nativeHalfWidth()>=3
                &&com.huntersandgates.city.infrastructure.NativeParkingAccess.ready(level,from)
                &&com.huntersandgates.city.infrastructure.NativeParkingAccess.ready(level,to)
                &&NativeRoadNavigation.matchesProvider(level,path);
        var a = from.entrance(); var b = to.entrance();
        return matchesRoadGeometry(route, path.fingerprint(), path.distance(), path.points(),
                new Point(a.getX(), a.getZ()), new Point(b.getX(), b.getZ()))
                && RoadConstructionServer.isReady(level, path.points());
    }
}
