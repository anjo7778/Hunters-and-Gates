package com.huntersandgates.transport;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Policy;
import com.huntersandgates.transport.RoadNetworkPlan.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadNetworkPlanTest {
    @Test void nationalAndInternationalObligationsConnectEverySiteAtSupportedExtremes() {
        for (var config : List.of(new CountryConfig(1, 1024, 0), new CountryConfig(7, 1024, 8),
                new CountryConfig(32, 65536, 8))) {
            var countries = CountryModel.generate(Long.MIN_VALUE, config);
            var geometry = CitySitePlan.of(Long.MIN_VALUE, countries);
            var plan = RoadNetworkPlan.create(Long.MIN_VALUE, countries, geometry, null);
            var reached = independentReachability(plan, plan.nodes().getFirst().id());
            assertEquals(plan.nodes().size(), reached.size(), "All city anchors, border sides and planned junctions connect");
            assertEquals(config.countryCount() * (config.regionalCities() + 1), plan.sites().size());
            assertTrue(plan.nodes().size() <= RoadNetworkPlan.MAX_NODES);
            assertTrue(plan.edges().size() <= RoadNetworkPlan.MAX_EDGES);
            for (var site : plan.sites()) {
                var route = plan.plannedRoute(site, new SiteKey(0, 0)).orElseThrow();
                assertEquals("city/" + site.countryId() + "/" + site.cityId() + "/junction", route.nodeIds().getFirst());
                assertEquals("city/0/0/junction", route.nodeIds().getLast());
                assertTrue(plan.operationalRoute(site, new SiteKey(0, 0)).isEmpty());
            }
            assertTrue(plan.edges().stream().allMatch(e -> e.state() == CorridorState.UNSURVEYED));
        }
    }

    @Test void namesLawsAndInputOrderDoNotRerollTheGraph() {
        long seed = 23;
        var countries = CountryModel.generate(seed, new CountryConfig(7, 4096, 3));
        var original = create(seed, countries);
        var renamed = new ArrayList<Country>();
        for (Country country : countries) renamed.add(country.edited("Country " + country.id(), "Capital " + country.id(),
                new Policy(CountryModel.BorderPolicy.RESIDENTS, false, false)));
        Collections.reverse(renamed);
        var reordered = create(seed, renamed);
        assertEquals(original.snapshot(), reordered.snapshot());
        assertEquals(original.fingerprint(), RoadNetworkPlan.fingerprint(original.snapshot()));
        assertNotEquals(original.fingerprint(), create(seed + 1, renamed).fingerprint());
        assertEquals(original.plannedRoute(new SiteKey(0, 2), new SiteKey(6, 3)), reordered.plannedRoute(new SiteKey(0, 2), new SiteKey(6, 3)));
    }

    @Test void alternateCorridorGoesAroundAnUnrelatedCityInsteadOfThroughIt() {
        Country country = new Country(0, "Country", "Assembly", "Association", new Bounds(-1024, -512, 1024, 512), List.of(
                new City(0, "Capital", -600, 0, 64, true), new City(1, "Middle", 0, 0, 64, false),
                new City(2, "East", 600, 0, 64, false)), Policy.defaults());
        var plan = create(9, List.of(country));
        var alternative = plan.edges().stream().filter(Edge::alternative).toList();
        assertFalse(alternative.isEmpty());
        boolean bendsAround = false;
        for (Edge edge : alternative) for (int i = 1; i < edge.waypoints().size(); i++) {
            Point a = edge.waypoints().get(i - 1), b = edge.waypoints().get(i);
            assertFalse(intersectsRectangle(a, b, -64, -64, 64, 64), "A planned alternate may not erase the middle city footprint");
            if (Math.abs(a.z()) > 64 || Math.abs(b.z()) > 64) bendsAround = true;
        }
        assertTrue(bendsAround);
        assertTrue(plan.plannedRoute(new SiteKey(0, 0), new SiteKey(0, 2)).isPresent());
    }

    @Test void sharedBordersUseTwoOwnedAdjacentBlocksAndNoCornerOnlyCrossings() {
        var countries = CountryModel.generate(4, new CountryConfig(7, 1024, 0));
        var plan = create(4, countries); Map<String, Node> nodes = nodes(plan);
        int crossings = 0;
        for (Edge edge : plan.edges()) if (edge.kind() == EdgeKind.BORDER_CROSSING) {
            crossings++; Node a = nodes.get(edge.from()), b = nodes.get(edge.to());
            assertNotEquals(a.countryId(), b.countryId());
            assertTrue(countries.get(a.countryId()).bounds().contains(a.point().x(), a.point().z()));
            assertTrue(countries.get(b.countryId()).bounds().contains(b.point().x(), b.point().z()));
            assertEquals(1, edge.distanceBlocks());
            assertEquals(2, edge.waypoints().size());
        }
        assertEquals(8, crossings, "Seven row-major grid countries have eight nonzero shared boundaries");
        var corners = List.of(country(0, new Bounds(-128, -128, 0, 0), -64, -64),
                country(1, new Bounds(0, 0, 128, 128), 64, 64));
        assertThrows(IllegalArgumentException.class, () -> create(1, corners));
        var gap = List.of(country(0, new Bounds(-512, -128, -256, 128), -384, 0),
                country(1, new Bounds(256, -128, 512, 128), 384, 0));
        assertThrows(IllegalArgumentException.class, () -> create(1, gap));
    }

    @Test void anAliasedFirstAlternativeIsSkippedForTheNextDistinctCorridor() {
        var countries = List.of(cornerCountry(new int[][]{{-384, -96}, {0, 192}, {96, -192}, {-288, 0}, {-288, -384}}));
        var hints = Map.of(
                new SiteKey(0, 0), cornerAnchors(-369, -112, -400, -112, -369, -112, -400, -81, -400, -81),
                new SiteKey(0, 1), cornerAnchors(15, 176, -16, 176, 15, 176, -16, 207, -16, 207),
                new SiteKey(0, 2), cornerAnchors(111, -177, 80, -208, 111, -208, 80, -177, 80, -208),
                new SiteKey(0, 3), cornerAnchors(-273, -16, -304, -16, -273, 15, -304, 15, -304, -16),
                new SiteKey(0, 4), cornerAnchors(-273, -369, -273, -400, -273, -400, -304, -369, -304, -369));
        var plan = RoadNetworkPlan.create(80, countries, CitySitePlan.of(80, countries), null, hints);
        var extra = plan.edges().stream().filter(Edge::alternative).toList();
        var baseline = plan.edges().stream().filter(edge -> !edge.alternative()).toList();
        assertFalse(extra.isEmpty(), "A later bounded candidate supplies a distinct planned corridor");
        assertTrue(hasNewUnitSegment(extra, baseline), "A duplicated parallel edge is not an alternate road");
        assertEquals(plan.nodes().size(), independentReachability(plan, "city/0/0/junction").size());
    }

    @Test void noAlternativeIsInventedWhenTheOnlyNonTreeCorridorIsFullyAliased() {
        var countries = List.of(cornerCountry(new int[][]{{0, 192}, {-192, 288}, {-192, -384}}));
        var hints = Map.of(
                new SiteKey(0, 0), cornerAnchors(-16, 207, -16, 176, 15, 207, -16, 207, -16, 176),
                new SiteKey(0, 1), cornerAnchors(-208, 303, -177, 272, -177, 303, -177, 303, -208, 303),
                new SiteKey(0, 2), cornerAnchors(-208, -369, -177, -400, -177, -400, -177, -369, -208, -400));
        var plan = RoadNetworkPlan.create(47, countries, CitySitePlan.of(47, countries), null, hints);
        assertTrue(plan.edges().stream().noneMatch(Edge::alternative));
        assertTrue(plan.plannedRoute(new SiteKey(0, 1), new SiteKey(0, 2)).isPresent());
        assertTrue(plan.operationalRoute(new SiteKey(0, 1), new SiteKey(0, 2)).isEmpty());
    }

    @Test void allCountryInternalWaypointsStayInsideTheirHalfOpenNationalBounds() {
        var countries = CountryModel.generate(Long.MAX_VALUE, new CountryConfig(9, 1024, 8));
        var plan = create(Long.MAX_VALUE, countries); var nodes = nodes(plan);
        for (Edge edge : plan.edges()) if (edge.kind() != EdgeKind.BORDER_CROSSING) {
            int country = nodes.get(edge.from()).countryId();
            assertEquals(country, nodes.get(edge.to()).countryId());
            for (Point point : edge.waypoints()) assertTrue(countries.get(country).bounds().contains(point.x(), point.z()));
        }
    }

    @Test void everyGeometricCrossingOrOverlapIsAnExplicitSharedPlannedVertex() {
        var plan = create(31, CountryModel.generate(31, new CountryConfig(2, 1024, 8)));
        var nodes = nodes(plan); var edges = plan.edges();
        for (int i = 0; i < edges.size(); i++) {
            Edge a = edges.get(i); if (a.kind() == EdgeKind.BORDER_CROSSING) continue;
            for (int j = i + 1; j < edges.size(); j++) {
                Edge b = edges.get(j); if (b.kind() == EdgeKind.BORDER_CROSSING || nodes.get(a.from()).countryId() != nodes.get(b.from()).countryId()) continue;
                for (int s = 1; s < a.waypoints().size(); s++) for (int t = 1; t < b.waypoints().size(); t++) {
                    Point a1 = a.waypoints().get(s - 1), a2 = a.waypoints().get(s), b1 = b.waypoints().get(t - 1), b2 = b.waypoints().get(t);
                    for (Point crossing : intersections(a1, a2, b1, b2)) {
                        Set<String> endpointsA = new HashSet<>(), endpointsB = new HashSet<>();
                        for (String id : List.of(a.from(), a.to())) if (nodes.get(id).point().equals(crossing)) endpointsA.add(id);
                        for (String id : List.of(b.from(), b.to())) if (nodes.get(id).point().equals(crossing)) endpointsB.add(id);
                        endpointsA.retainAll(endpointsB);
                        assertFalse(endpointsA.isEmpty(), "Crossing at " + crossing + " must share a graph vertex");
                    }
                }
            }
        }
    }

    @Test void frozenAdmissionNeverBecomesOperationalOrInventsLandmasses() {
        long seed = 57;
        var countries = CountryModel.generate(seed, new CountryConfig(1, 4096, 2));
        City capital = countries.getFirst().cities().getFirst();
        var survey = CityTerrainSurvey.survey(seed, countries, (x, z) ->
                Math.abs(x - capital.x()) <= 400 && Math.abs(z - capital.z()) <= 400
                        ? new CityTerrainSurvey.Heights(60, 71) : new CityTerrainSurvey.Heights(71, 71));
        var plan = RoadNetworkPlan.create(seed, survey.countries(), CitySitePlan.of(seed, survey.countries()), survey);
        assertEquals(Admission.UNSUITABLE, nodes(plan).get("city/0/0/junction").admission());
        assertEquals(Admission.READY, nodes(plan).get("city/0/1/junction").admission());
        assertTrue(plan.plannedRoute(new SiteKey(0, 1), new SiteKey(0, 2)).isPresent());
        assertTrue(plan.operationalRoute(new SiteKey(0, 1), new SiteKey(0, 2)).isEmpty());
        var unsupported = CityTerrainSurvey.unsupported(seed, countries);
        var other = RoadNetworkPlan.create(seed, countries, CitySitePlan.of(seed, countries), unsupported);
        assertTrue(other.nodes().stream().filter(n -> n.cityId() >= 0).allMatch(n -> n.admission() == Admission.UNSUPPORTED));
        assertNotEquals(plan.fingerprint(), other.fingerprint());
    }

    @Test void perAnchorNativeCandidatesAreHintsAndCannotAuthorizeAnUnadmittedSite() {
        long seed = 4; var countries = CountryModel.generate(seed, new CountryConfig(1, 1024, 0));
        var geometry = CitySitePlan.of(seed, countries); var fallback = create(seed, countries).snapshot().anchors().getFirst().anchors();
        var mixed = new LocalAnchors(new Anchor(fallback.junction().point(), true), fallback.north(),
                new Anchor(fallback.east().point(), true), fallback.south(), fallback.west());
        var plan = RoadNetworkPlan.create(seed, countries, geometry, null, Map.of(new SiteKey(0, 0), mixed));
        assertTrue(nodes(plan).get("city/0/0/junction").nativeStreetCandidate());
        assertFalse(nodes(plan).get("city/0/0/north").nativeStreetCandidate());
        assertTrue(nodes(plan).get("city/0/0/east").nativeStreetCandidate());
        assertTrue(plan.operationalRoute(new SiteKey(0, 0), new SiteKey(0, 0)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RoadNetworkPlan.create(seed, countries, geometry,
                CityTerrainSurvey.unsupported(seed, countries), Map.of(new SiteKey(0, 0), mixed)));
        var wrongNorth = new LocalAnchors(fallback.junction(), fallback.junction(), fallback.east(), fallback.south(), fallback.west());
        assertThrows(IllegalArgumentException.class, () -> RoadNetworkPlan.create(seed, countries, geometry, null, Map.of(new SiteKey(0, 0), wrongNorth)));
    }

    @Test void strictRestoreRejectsResignedForgeryAndWrongWorldWithoutDiscoveringNewAnchors() {
        long seed = 81; var countries = CountryModel.generate(seed, new CountryConfig(3, 1024, 2));
        var geometry = CitySitePlan.of(seed, countries); var plan = RoadNetworkPlan.create(seed, countries, geometry, null);
        assertEquals(plan.snapshot(), RoadNetworkPlan.restore(plan.snapshot(), countries, geometry, null).snapshot());
        var missingEdge = new ArrayList<>(plan.edges()); missingEdge.removeLast();
        var forged = resign(plan.snapshot(), plan.snapshot().anchors(), plan.nodes(), missingEdge);
        RoadNetworkPlan.validateSnapshotStructure(forged);
        assertThrows(IllegalArgumentException.class, () -> RoadNetworkPlan.restore(forged, countries, geometry, null));
        var altered = new ArrayList<>(plan.nodes()); Node first = altered.getFirst();
        altered.set(0, new Node(first.id(), first.kind(), first.countryId(), first.cityId(),
                new Point(first.point().x() + 1, first.point().z()), first.admission(), first.nativeStreetCandidate()));
        assertThrows(IllegalArgumentException.class, () -> RoadNetworkPlan.restore(resign(plan.snapshot(), plan.snapshot().anchors(), altered, plan.edges()), countries, geometry, null));
        assertThrows(IllegalArgumentException.class, () -> RoadNetworkPlan.restore(plan.snapshot(), countries, CitySitePlan.of(seed + 1, countries), null));
        var unsupported = CityTerrainSurvey.unsupported(seed, countries);
        assertThrows(IllegalArgumentException.class, () -> RoadNetworkPlan.restore(plan.snapshot(), countries, geometry, unsupported));
    }

    @Test void immutableSnapshotsAndBoundedUntrustedInputsFailClosed() {
        var source = new ArrayList<>(CountryModel.generate(1, new CountryConfig(1, 1024, 1)));
        var plan = create(1, source); source.clear(); assertEquals(2, plan.sites().size());
        assertThrows(UnsupportedOperationException.class, () -> plan.nodes().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.edges().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.edges().getFirst().waypoints().clear());
        assertThrows(IllegalArgumentException.class, () -> new Point(Integer.MAX_VALUE, 0));
        assertThrows(IllegalArgumentException.class, () -> new SiteKey(32, 0));
        assertThrows(IllegalArgumentException.class, () -> new Edge("bad", EdgeKind.NATIONAL, "a", "b",
                List.of(new Point(0, 0), new Point(1, 1)), false, CorridorState.UNSURVEYED));
        assertThrows(IllegalArgumentException.class, () -> new Snapshot(2, 1, plan.snapshot().geometryFingerprint(), "",
                plan.snapshot().anchors(), plan.nodes(), plan.edges(), ""));
        assertTrue(plan.plannedRoute(new SiteKey(31, 8), new SiteKey(0, 0)).isEmpty());
    }

    @Test void coincidentNativeAnchorsRemainConnectedWithoutFakeDistance() {
        long seed = 11; var countries = CountryModel.generate(seed, new CountryConfig(1, 1024, 0));
        var geometry = CitySitePlan.of(seed, countries); var site = geometry.sites().getFirst();
        Point corner = new Point(site.minChunkX() * 16, site.minChunkZ() * 16);
        var original = create(seed, countries).snapshot().anchors().getFirst().anchors();
        var anchors = new LocalAnchors(new Anchor(corner, true), new Anchor(corner, true), original.east(), original.south(), new Anchor(corner, true));
        var plan = RoadNetworkPlan.create(seed, countries, geometry, null, Map.of(new SiteKey(0, 0), anchors));
        assertEquals(plan.nodes().size(), independentReachability(plan, "city/0/0/junction").size());
        assertTrue(plan.edges().stream().anyMatch(e -> e.distanceBlocks() == 0));
        assertEquals(0, plan.plannedRoute(new SiteKey(0, 0), new SiteKey(0, 0)).orElseThrow().distanceBlocks());
    }

    private static RoadNetworkPlan create(long seed, List<Country> countries) { return RoadNetworkPlan.create(seed, countries, CitySitePlan.of(seed, countries), null); }
    private static Map<String, Node> nodes(RoadNetworkPlan plan) {
        Map<String, Node> result = new HashMap<>(); for (Node node : plan.nodes()) result.put(node.id(), node); return result;
    }
    private static Set<String> independentReachability(RoadNetworkPlan plan, String root) {
        Map<String, Set<String>> graph = new HashMap<>();
        for (Node node : plan.nodes()) graph.put(node.id(), new HashSet<>());
        for (Edge edge : plan.edges()) { graph.get(edge.from()).add(edge.to()); graph.get(edge.to()).add(edge.from()); }
        Set<String> seen = new HashSet<>(); ArrayDeque<String> queue = new ArrayDeque<>(); seen.add(root); queue.add(root);
        while (!queue.isEmpty()) for (String next : graph.get(queue.remove())) if (seen.add(next)) queue.add(next);
        return seen;
    }
    private static boolean intersectsRectangle(Point a, Point b, int minX, int minZ, int maxX, int maxZ) {
        return a.x() == b.x() && a.x() >= minX && a.x() <= maxX && Math.max(a.z(), b.z()) >= minZ && Math.min(a.z(), b.z()) <= maxZ
                || a.z() == b.z() && a.z() >= minZ && a.z() <= maxZ && Math.max(a.x(), b.x()) >= minX && Math.min(a.x(), b.x()) <= maxX;
    }
    private static List<Point> intersections(Point a, Point b, Point c, Point d) {
        List<Point> result = new ArrayList<>();
        if ((a.x() == b.x()) != (c.x() == d.x())) {
            Point candidate = a.x() == b.x() ? new Point(a.x(), c.z()) : new Point(c.x(), a.z());
            if (on(candidate, a, b) && on(candidate, c, d)) result.add(candidate);
        } else for (Point candidate : List.of(a, b, c, d)) if (on(candidate, a, b) && on(candidate, c, d) && !result.contains(candidate)) result.add(candidate);
        return result;
    }
    private static boolean on(Point p, Point a, Point b) {
        return (a.x() == b.x() && p.x() == a.x() || a.z() == b.z() && p.z() == a.z())
                && p.x() >= Math.min(a.x(), b.x()) && p.x() <= Math.max(a.x(), b.x()) && p.z() >= Math.min(a.z(), b.z()) && p.z() <= Math.max(a.z(), b.z());
    }
    private static Snapshot resign(Snapshot old, List<SiteAnchors> anchors, List<Node> nodes, List<Edge> edges) {
        var unsigned = new Snapshot(old.policy(), old.seed(), old.geometryFingerprint(), old.terrainFingerprint(), anchors, nodes, edges, "");
        return new Snapshot(unsigned.policy(), unsigned.seed(), unsigned.geometryFingerprint(), unsigned.terrainFingerprint(), anchors, nodes, edges, RoadNetworkPlan.fingerprint(unsigned));
    }
    private static Country country(int id, Bounds bounds, int x, int z) {
        return new Country(id, "Country " + id, "Assembly", "Association", bounds,
                List.of(new City(0, "Capital " + id, x, z, 16, true)), Policy.defaults());
    }
    private static Country cornerCountry(int[][] positions) {
        List<City> cities = new ArrayList<>();
        for (int i = 0; i < positions.length; i++) cities.add(new City(i, "City " + i, positions[i][0], positions[i][1], 16, i == 0));
        return new Country(0, "Country", "Assembly", "Association", new Bounds(-512, -512, 512, 512), cities, Policy.defaults());
    }
    private static LocalAnchors cornerAnchors(int... values) {
        return new LocalAnchors(new Anchor(new Point(values[0], values[1]), false), new Anchor(new Point(values[2], values[3]), false),
                new Anchor(new Point(values[4], values[5]), false), new Anchor(new Point(values[6], values[7]), false),
                new Anchor(new Point(values[8], values[9]), false));
    }
    /** Independent discrete unit-segment oracle for these small integer-coordinate fixtures. */
    private static boolean hasNewUnitSegment(List<Edge> extra, List<Edge> baseline) {
        for (Edge edge : extra) for (int i = 1; i < edge.waypoints().size(); i++) {
            Point start = edge.waypoints().get(i - 1), end = edge.waypoints().get(i);
            int dx = Integer.signum(end.x() - start.x()), dz = Integer.signum(end.z() - start.z());
            for (Point at = start; !at.equals(end); ) {
                Point next = new Point(at.x() + dx, at.z() + dz); boolean covered = false;
                for (Edge existing : baseline) for (int j = 1; j < existing.waypoints().size(); j++)
                    if (on(at, existing.waypoints().get(j - 1), existing.waypoints().get(j))
                            && on(next, existing.waypoints().get(j - 1), existing.waypoints().get(j))) covered = true;
                if (!covered) return true;
                at = next;
            }
        }
        return false;
    }
}
