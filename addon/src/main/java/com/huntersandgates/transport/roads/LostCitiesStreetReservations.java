package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.lostcities.LostCitiesRoadCandidates;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import mcjty.lostcities.config.ProfileSetup;
import mcjty.lostcities.worldgen.street.HierarchicalStreetPlanner;
import mcjty.lostcities.worldgen.street.PlannedStreetInfo;
import mcjty.lostcities.worldgen.street.StreetPlannerSettings;

/** Exact-version pure native street geometry; only loaded behind the reviewed Lost Cities facade. */
public final class LostCitiesStreetReservations {
    private static final int MAX_QUERIES = 65_536;
    private record Chunk(int x, int z) {}
    private record Connection(Point a, Point b, long distance) {}
    private LostCitiesStreetReservations() {}

    public static List<RoadConstructionPlan.LocalStreet> create(long seed, String dimension, String profile,
                                                               CitySitePlan cities, CityTerrainSurvey.Result terrain,
                                                               RoadNetworkPlan roads) {
        LostCitiesRoadCandidates.policyFingerprint(dimension, profile); // validates the actual registered settings
        var nativePlanner = new HierarchicalStreetPlanner(seed, dimension,
                StreetPlannerSettings.fromProfile(ProfileSetup.STANDARD_PROFILES.get(profile)));
        if (cities.coveredChunkCount() > MAX_QUERIES) throw new IllegalArgumentException("Native street reservation budget exceeded");
        var result = new ArrayList<RoadConstructionPlan.LocalStreet>();
        for (var city : cities.sites()) {
            if (!terrain.admitted(city.countryId(), city.cityId())) continue;
            SiteKey key = new SiteKey(city.countryId(), city.cityId());
            Map<Chunk, PlannedStreetInfo> raw = new HashMap<>();
            Map<Chunk, List<Chunk>> adjacent = new HashMap<>();
            for (int z = city.minChunkZ(); z <= city.maxChunkZ(); z++) for (int x = city.minChunkX(); x <= city.maxChunkX(); x++) {
                var info = nativePlanner.getStreetInfo(x, z);
                if (info.isRoad()) { raw.put(new Chunk(x, z), info); adjacent.put(new Chunk(x, z), new ArrayList<>()); }
            }
            for (var entry : raw.entrySet()) {
                Chunk chunk = entry.getKey(); var info = entry.getValue();
                for (Chunk next : List.of(new Chunk(chunk.x() + 1, chunk.z()), new Chunk(chunk.x(), chunk.z() + 1))) {
                    var other = raw.get(next); if (other == null) continue;
                    if (next.x() != chunk.x() ? info.east() && other.west() : info.south() && other.north()) {
                        result.add(new RoadConstructionPlan.LocalStreet(key, point(chunk), point(next)));
                        adjacent.get(chunk).add(next); adjacent.get(next).add(chunk);
                    }
                }
            }
            // Isolated native pieces must be connected to the authoritative major
            // street, rather than being decorative unreachable street fragments.
            List<List<Point>> main = roads.edges().stream().map(RoadNetworkPlan.Edge::waypoints)
                    .filter(points -> points.stream().anyMatch(p -> city.containsChunk(p.x() >> 4, p.z() >> 4))).toList();
            var visited = new HashSet<Chunk>();
            for (Chunk origin : raw.keySet().stream().sorted(Comparator.comparingInt(Chunk::z).thenComparingInt(Chunk::x)).toList()) {
                if (!visited.add(origin)) continue;
                var queue = new ArrayDeque<Chunk>(); queue.add(origin); Connection best = null;
                while (!queue.isEmpty()) {
                    Chunk chunk = queue.remove(); Point center = point(chunk);
                    for (var path : main) for (int i = 1; i < path.size(); i++) {
                        Point a = path.get(i - 1), b = path.get(i);
                        Point target = a.x() == b.x() ? new Point(a.x(), Math.clamp(center.z(), Math.min(a.z(), b.z()), Math.max(a.z(), b.z())))
                                : new Point(Math.clamp(center.x(), Math.min(a.x(), b.x()), Math.max(a.x(), b.x())), a.z());
                        if (!city.containsChunk(target.x() >> 4, target.z() >> 4)) continue;
                        long distance = Math.abs((long) center.x() - target.x()) + Math.abs((long) center.z() - target.z());
                        Connection candidate = new Connection(center, target, distance);
                        if (best == null || compare(candidate, best) < 0) best = candidate;
                    }
                    for (Chunk next : adjacent.get(chunk)) if (visited.add(next)) queue.add(next);
                }
                if (best == null) throw new IllegalStateException("Native street component lacks a major road anchor");
                if (best.distance() != 0) {
                    Point corner = new Point(best.b().x(), best.a().z());
                    add(result, key, best.a(), corner); add(result, key, corner, best.b());
                }
            }
        }
        return result.stream().distinct().sorted(Comparator.comparing(RoadConstructionPlan.LocalStreet::city)
                .thenComparing(s -> s.first().z()).thenComparing(s -> s.first().x())
                .thenComparing(s -> s.second().z()).thenComparing(s -> s.second().x())).toList();
    }
    private static void add(List<RoadConstructionPlan.LocalStreet> result, SiteKey city, Point a, Point b) {
        if (!a.equals(b)) result.add(new RoadConstructionPlan.LocalStreet(city, a, b));
    }
    private static Point point(Chunk chunk) { return new Point(chunk.x() * 16 + 8, chunk.z() * 16 + 8); }
    private static int compare(Connection a, Connection b) {
        int result = Long.compare(a.distance(), b.distance());
        if (result == 0) result = Integer.compare(a.a().z(), b.a().z());
        if (result == 0) result = Integer.compare(a.a().x(), b.a().x());
        if (result == 0) result = Integer.compare(a.b().z(), b.b().z());
        return result == 0 ? Integer.compare(a.b().x(), b.b().x()) : result;
    }
}
