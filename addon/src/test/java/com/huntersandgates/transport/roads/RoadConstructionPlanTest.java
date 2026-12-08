package com.huntersandgates.transport.roads;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadConstructionPlanTest {
    private record Fixture(CitySitePlan cities, CityTerrainSurvey.Result terrain, RoadNetworkPlan roads) {}

    @Test void terrainGradeHasContinuousHalfBlockStepsAcrossCitiesBordersAndAllSampleSeams() {
        var f = fixture(23, new CountryConfig(4, 1024, 2));
        var construction = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(), List.of(),
                (x, z) -> new CityTerrainSurvey.Heights(Math.floorMod(x / 64 + z / 64, 4) == 0 ? 35 : 150, 160));
        assertNotEquals(f.roads.fingerprint(), construction.fingerprint());
        long measured = 0;
        for (var edge : f.roads.edges()) for (int i = 1; i < edge.waypoints().size(); i++) {
            Point a = edge.waypoints().get(i - 1), b = edge.waypoints().get(i);
            int steps = Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z());
            int dx = Integer.compare(b.x(), a.x()), dz = Integer.compare(b.z(), a.z());
            int prior = construction.surface(a.x(), a.z()).orElseThrow().halfY();
            for (int at = 1; at <= steps; at++) {
                int x = a.x() + at * dx, z = a.z() + at * dz;
                int next = construction.surface(x, z).orElseThrow().halfY();
                assertTrue(Math.abs(next - prior) <= 1, "No impassable full-block step at " + x + "," + z);
                prior = next; measured++;
            }
        }
        assertTrue(measured > 4096);
        for (var site : f.cities.sites()) {
            int grade = construction.cityGrade(site.countryId(), site.cityId()).orElseThrow();
            assertEquals(77, grade);
            for (var vertex : construction.vertices()) if (site.containsChunk(vertex.point().x() >> 4, vertex.point().z() >> 4))
                assertEquals((grade + 1) * 2, vertex.halfY(), "Every city entrance and building uses the saved tier");
        }
        assertConnected(construction);
    }

    @Test void frozenSurveyReloadIsExactAndDoesNotRequestAnyNewTerrain() {
        var f = fixture(9, new CountryConfig(2, 1024, 1)); AtomicInteger requests = new AtomicInteger();
        var original = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(), List.of(), (x, z) -> {
            requests.incrementAndGet(); return new CityTerrainSurvey.Heights(63, 63);
        });
        int before = requests.get();
        var restored = RoadConstructionPlan.restore(original.snapshot(), f.roads, f.cities, f.terrain, List.of(), List.of());
        assertNotSame(original, restored); assertEquals(before, requests.get()); assertEquals(original.snapshot(), restored.snapshot());
        assertEquals(original.fingerprint(), restored.fingerprint());
        assertEquals(original.snapshot().samples().size(), before);
        assertTrue(before < original.vertices().size(), "Only actual coarse sources are counted as native terrain measurements");
        var altered = fixture(10, new CountryConfig(2, 1024, 1));
        assertThrows(IllegalArgumentException.class, () -> RoadConstructionPlan.restore(original.snapshot(), altered.roads, altered.cities, altered.terrain, List.of(), List.of()));
    }

    @Test void facilitySpurSharesRealJunctionAndFixedEntranceGrade() {
        var f = fixture(6, new CountryConfig(1, 1024, 0));
        var edge = f.roads.edges().stream().filter(e -> e.waypoints().size() > 1).findFirst().orElseThrow();
        Point start = edge.waypoints().getFirst(); Point door = new Point(start.x() + 224, start.z() + 160);
        var spur = new RoadConstructionPlan.AccessSpur("facility/test", new SiteKey(0, 0), door, 77,
                List.of(start, new Point(door.x(), start.z()), door));
        var plan = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(spur), List.of(), (x, z) -> new CityTerrainSurvey.Heights(65, 65));
        assertEquals(156, plan.surface(door.x(), door.z()).orElseThrow().halfY());
        assertTrue(plan.vertices().stream().anyMatch(v -> v.point().equals(door)));
        assertConnected(plan);
        assertEquals(plan.snapshot(), RoadConstructionPlan.restore(plan.snapshot(), f.roads, f.cities, f.terrain, List.of(spur), List.of()).snapshot());
        var changed = new RoadConstructionPlan.AccessSpur(spur.id(), spur.city(), door, 83, spur.waypoints());
        assertThrows(IllegalArgumentException.class, () -> RoadConstructionPlan.restore(plan.snapshot(), f.roads, f.cities, f.terrain, List.of(changed), List.of()));
    }

    @Test void shortConflictingFixedGradesAndDisconnectedStreetAreRefusedRatherThanFlattened() {
        var f = fixture(6, new CountryConfig(1, 1024, 0));
        var anchor = f.roads.snapshot().anchors().getFirst().anchors().north().point();
        Point door = new Point(anchor.x(), anchor.z() - 12);
        var impossible = new RoadConstructionPlan.AccessSpur("facility/too_steep", new SiteKey(0, 0), door, 119, List.of(anchor, door));
        assertThrows(IllegalArgumentException.class, () -> RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(impossible), List.of(),
                (x, z) -> new CityTerrainSurvey.Heights(80, 80)));
        var city = f.cities.sites().getFirst();
        Point a = new Point(city.minChunkX() * 16 + 2, city.minChunkZ() * 16 + 2);
        var isolated = new RoadConstructionPlan.LocalStreet(new SiteKey(0, 0), a, new Point(a.x() + 2, a.z()));
        assertThrows(IllegalArgumentException.class, () -> RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(), List.of(isolated),
                (x, z) -> new CityTerrainSurvey.Heights(80, 80)));
    }

    @Test void turningApronsCoverTheWholeVehicleFootprintAndReserveAdjacentChunks() {
        var f = fixture(6, new CountryConfig(1, 1024, 0));
        var anchor = f.roads.snapshot().anchors().getFirst().anchors().north().point();
        Point corner = new Point(Math.floorDiv(anchor.x() + 160, 16) * 16, anchor.z() - 160);
        Point door = new Point(corner.x(), corner.z() - 64);
        var spur = new RoadConstructionPlan.AccessSpur("facility/turn", new SiteKey(0, 0), door, 77,
                List.of(anchor, new Point(anchor.x(), corner.z()), corner, door));
        var plan = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(spur), List.of(),
                (x, z) -> new CityTerrainSurvey.Heights(80, 80));
        int grade = plan.surface(corner.x(), corner.z()).orElseThrow().halfY();
        for (int dz = -RoadConstructionPlan.HALF_WIDTH; dz <= RoadConstructionPlan.HALF_WIDTH; dz++)
            for (int dx = -RoadConstructionPlan.HALF_WIDTH; dx <= RoadConstructionPlan.HALF_WIDTH; dx++) {
                int x = corner.x() + dx, z = corner.z() + dz;
                var column = plan.surface(x, z).orElseThrow(() -> new AssertionError("Unbuilt vehicle turning footprint at " + x + "," + z));
                assertFalse(column.shoulder(), "A complete junction square is driveable, including its outer quarter");
                assertEquals(grade, column.halfY());
                assertTrue(plan.reservesChunk(Math.floorDiv(x, 16), Math.floorDiv(z, 16)));
                assertTrue(plan.reserved(x, column.floorY() + 3, z), "Other generation must preserve vehicle headroom");
            }
        assertTrue(plan.surface(door.x(), door.z() - 1).isEmpty(),
                "A degree-one entrance must not gain an apron inside the destination building");
        var restored = RoadConstructionPlan.restore(plan.snapshot(), f.roads, f.cities, f.terrain, List.of(spur), List.of());
        assertEquals(plan.snapshot(), restored.snapshot());
        assertEquals(plan.surface(corner.x() + 3, corner.z() + 3), restored.surface(corner.x() + 3, corner.z() + 3));
    }

    @Test void maximumCountryGraphUsesFiniteSamplesWithoutEnumeratingEveryRoadBlockOrChunk() {
        var f = fixture(Long.MIN_VALUE, new CountryConfig(32, 65536, 8)); AtomicInteger count = new AtomicInteger();
        var plan = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(), List.of(), (x, z) -> {
            count.incrementAndGet(); return new CityTerrainSurvey.Heights(80, 80);
        });
        assertEquals(288, plan.snapshot().cityGrades().size()); assertConnected(plan);
        assertTrue(count.get() <= RoadConstructionPlan.MAX_TERRAIN_SAMPLES);
        assertEquals(count.get(), plan.snapshot().samples().size());
        assertTrue(plan.snapshot().surveyPolicy().cellSize() >= RoadConstructionPlan.MIN_SURVEY_CELL);
        var sampledCells = new HashSet<String>(); int cell = plan.snapshot().surveyPolicy().cellSize();
        for (var sample : plan.snapshot().samples()) assertTrue(sampledCells.add(Math.floorDiv(sample.point().x(), cell) + ":" + Math.floorDiv(sample.point().z(), cell)),
                "Exactly one deterministic raw source represents each occupied spatial survey cell");
        assertTrue(plan.snapshot().samples().stream().mapToInt(s -> s.point().x()).min().orElseThrow() < -100_000
                        && plan.snapshot().samples().stream().mapToInt(s -> s.point().x()).max().orElseThrow() > 100_000,
                "The global cap must retain national coverage rather than truncating the first coordinates");
        assertTrue(plan.spans().size() <= RoadConstructionPlan.MAX_SEGMENTS);
        long blocks = f.roads.edges().stream().mapToLong(RoadNetworkPlan.Edge::distanceBlocks).sum();
        assertTrue(count.get() * 16L < blocks, "Raw sampling is sparse; creating a world does not walk every road block");
        assertEquals(plan.snapshot(), RoadConstructionPlan.restore(plan.snapshot(), f.roads, f.cities, f.terrain, List.of(), List.of()).snapshot());
    }

    @Test void signedImpossibleGeometryIsStillRejectedByCanonicalRestore() {
        var f = fixture(5, new CountryConfig(1, 1024, 1));
        var plan = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(), List.of(), (x, z) -> new CityTerrainSurvey.Heights(80, 80));
        var original = plan.snapshot(); var vertices = new ArrayList<>(original.vertices());
        var v = vertices.getFirst(); vertices.set(0, new RoadConstructionPlan.Vertex(v.point(), v.halfY() + 1));
        var forged = new RoadConstructionPlan.Snapshot(original.policy(), original.graph(), original.geometry(), original.terrain(), original.surveyPolicy(), original.access(),
                original.streets(), original.samples(), original.cityGrades(), vertices, original.spans(), "");
        var signed = new RoadConstructionPlan.Snapshot(forged.policy(), forged.graph(), forged.geometry(), forged.terrain(), forged.surveyPolicy(), forged.access(),
                forged.streets(), forged.samples(), forged.cityGrades(), forged.vertices(), forged.spans(), RoadConstructionPlan.fingerprint(forged));
        assertThrows(IllegalArgumentException.class, () -> RoadConstructionPlan.restore(signed, f.roads, f.cities, f.terrain, List.of(), List.of()));
    }

    @Test void derivedChunkReservationsPreserveEveryExistingSegmentShoulderTurnAndReloadFingerprint() {
        var f = fixture(23, new CountryConfig(4, 1024, 2));
        var plan = RoadConstructionPlan.create(f.roads, f.cities, f.terrain, List.of(), List.of(),
                (x,z) -> new CityTerrainSurvey.Heights(80,80));
        var restored = RoadConstructionPlan.restore(plan.snapshot(), f.roads, f.cities, f.terrain, List.of(), List.of());
        var expected = new HashSet<Long>(); var axes = new int[plan.vertices().size()];
        int padding = RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER;
        for (var span : plan.spans()) {
            var a = plan.vertices().get(span.from()).point(); var b = plan.vertices().get(span.to()).point();
            boolean horizontal = a.z() == b.z();
            int minX = Math.min(a.x(),b.x()) - (horizontal ? 0 : padding);
            int maxX = Math.max(a.x(),b.x()) + (horizontal ? 0 : padding);
            int minZ = Math.min(a.z(),b.z()) - (horizontal ? padding : 0);
            int maxZ = Math.max(a.z(),b.z()) + (horizontal ? padding : 0);
            for (int z = Math.floorDiv(minZ,16); z <= Math.floorDiv(maxZ,16); z++)
                for (int x = Math.floorDiv(minX,16); x <= Math.floorDiv(maxX,16); x++) expected.add(chunkKey(x,z));
            axes[span.from()] |= horizontal ? 1 : 2; axes[span.to()] |= horizontal ? 1 : 2;
        }
        for (int i = 0; i < axes.length; i++) if (axes[i] == 3) {
            var p = plan.vertices().get(i).point();
            for (int z = Math.floorDiv(p.z()-padding,16); z <= Math.floorDiv(p.z()+padding,16); z++)
                for (int x = Math.floorDiv(p.x()-padding,16); x <= Math.floorDiv(p.x()+padding,16); x++) expected.add(chunkKey(x,z));
        }
        var queries = new HashSet<Long>();
        for (long key : expected) {
            int x = (int) key, z = (int) (key >> 32);
            for (int dz=-1;dz<=1;dz++) for (int dx=-1;dx<=1;dx++) queries.add(chunkKey(x+dx,z+dz));
        }
        for (long key : queries) {
            int x = (int) key, z = (int) (key >> 32); boolean reserved = expected.contains(key);
            assertEquals(reserved,plan.reservesChunk(x,z),x+","+z);
            assertEquals(reserved,restored.reservesChunk(x,z),"restored "+x+","+z);
        }
        assertEquals(plan.snapshot(), restored.snapshot()); assertEquals(plan.fingerprint(), restored.fingerprint());
        assertThrows(ArithmeticException.class, () -> plan.reservesChunk(Integer.MAX_VALUE,0));
        assertThrows(ArithmeticException.class, () -> plan.reservesChunk(0,Integer.MIN_VALUE));
    }
    private static long chunkKey(int x,int z) { return (x & 0xffffffffL) | ((long) z << 32); }

    private static Fixture fixture(long seed, CountryConfig config) {
        var countries = CountryModel.generate(seed, config);
        var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(80, 80));
        var cities = CitySitePlan.of(seed, terrain.countries());
        return new Fixture(cities, terrain, RoadNetworkPlan.create(seed, terrain.countries(), cities, terrain));
    }
    private static void assertConnected(RoadConstructionPlan plan) {
        Map<Integer, List<Integer>> graph = new HashMap<>();
        for (var span : plan.spans()) { graph.computeIfAbsent(span.from(), ignored -> new ArrayList<>()).add(span.to()); graph.computeIfAbsent(span.to(), ignored -> new ArrayList<>()).add(span.from()); }
        var reached = new HashSet<Integer>(); var queue = new ArrayDeque<Integer>(); reached.add(0); queue.add(0);
        while (!queue.isEmpty()) for (int next : graph.getOrDefault(queue.remove(), List.of())) if (reached.add(next)) queue.add(next);
        assertEquals(plan.vertices().size(), reached.size());
    }
}
