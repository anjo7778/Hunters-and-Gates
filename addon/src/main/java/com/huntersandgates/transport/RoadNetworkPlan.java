package com.huntersandgates.transport;

import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Immutable planning obligations. No world, chunks, block writes, terrain or
 * vehicle API is consulted here. Every corridor remains UNSURVEYED: topology
 * alone never establishes a mainland, a constructed road or usable travel.
 */
public final class RoadNetworkPlan {
    public static final int POLICY = 1;
    public static final int MAX_SITES = 288;
    public static final int MAX_NODES = 8192;
    public static final int MAX_EDGES = 16384;
    public static final int MAX_WAYPOINTS = 64;
    public static final int MAX_ID_LENGTH = 96;
    private static final int MAX_COORDINATE = 2_000_000;

    public enum Admission { READY, RELOCATED, UNSUITABLE, UNSUPPORTED, LEGACY_UNVERIFIED, NOT_APPLICABLE }
    public enum NodeKind { CITY_JUNCTION, CITY_ENTRANCE, BORDER, ROAD_JUNCTION }
    public enum EdgeKind { LOCAL, REGIONAL, NATIONAL, INTERNATIONAL, BORDER_CROSSING }
    public enum CorridorState { UNSURVEYED }

    public record SiteKey(int countryId, int cityId) implements Comparable<SiteKey> {
        public SiteKey {
            if (countryId < 0 || countryId > 31 || cityId < 0 || cityId > 8)
                throw new IllegalArgumentException("Invalid road city identity");
        }
        @Override public int compareTo(SiteKey other) {
            int c = Integer.compare(countryId, other.countryId);
            return c != 0 ? c : Integer.compare(cityId, other.cityId);
        }
    }
    public record Point(int x, int z) {
        public Point {
            if (Math.abs((long) x) > MAX_COORDINATE || Math.abs((long) z) > MAX_COORDINATE)
                throw new IllegalArgumentException("Road coordinate outside bounded geography");
        }
    }
    public record Anchor(Point point, boolean nativeStreetCandidate) {
        public Anchor { Objects.requireNonNull(point); }
    }
    public record LocalAnchors(Anchor junction, Anchor north, Anchor east, Anchor south, Anchor west) {
        public LocalAnchors {
            Objects.requireNonNull(junction); Objects.requireNonNull(north); Objects.requireNonNull(east);
            Objects.requireNonNull(south); Objects.requireNonNull(west);
        }
    }
    public record SiteAnchors(SiteKey site, LocalAnchors anchors) {
        public SiteAnchors { Objects.requireNonNull(site); Objects.requireNonNull(anchors); }
    }
    public record Node(String id, NodeKind kind, int countryId, int cityId, Point point,
                       Admission admission, boolean nativeStreetCandidate) {
        public Node {
            checkId(id); Objects.requireNonNull(kind); Objects.requireNonNull(point); Objects.requireNonNull(admission);
            if (countryId < 0 || countryId > 31 || cityId < -1 || cityId > 8)
                throw new IllegalArgumentException("Invalid road node identity");
            boolean local = kind == NodeKind.CITY_JUNCTION || kind == NodeKind.CITY_ENTRANCE;
            if (local != (cityId >= 0) || local == (admission == Admission.NOT_APPLICABLE)
                    || !local && nativeStreetCandidate)
                throw new IllegalArgumentException("Invalid road node admission");
        }
    }
    public record Edge(String id, EdgeKind kind, String from, String to, List<Point> waypoints,
                       boolean alternative, CorridorState state) {
        public Edge {
            checkId(id); checkId(from); checkId(to); Objects.requireNonNull(kind); Objects.requireNonNull(state);
            waypoints = List.copyOf(waypoints);
            if (from.equals(to) || waypoints.isEmpty() || waypoints.size() > MAX_WAYPOINTS)
                throw new IllegalArgumentException("Invalid road edge");
            for (int i = 1; i < waypoints.size(); i++) {
                Point a = waypoints.get(i - 1), b = waypoints.get(i);
                if (a.equals(b) || a.x() != b.x() && a.z() != b.z())
                    throw new IllegalArgumentException("Road corridors must have distinct orthogonal points");
            }
        }
        public long distanceBlocks() {
            long total = 0;
            for (int i = 1; i < waypoints.size(); i++) total = Math.addExact(total, distance(waypoints.get(i - 1), waypoints.get(i)));
            return total;
        }
    }
    public record Snapshot(int policy, long seed, String geometryFingerprint, String terrainFingerprint,
                           List<SiteAnchors> anchors, List<Node> nodes, List<Edge> edges, String fingerprint) {
        public Snapshot {
            checkDigest(geometryFingerprint, false); checkDigest(terrainFingerprint, true);
            checkDigest(fingerprint, true);
            anchors = List.copyOf(anchors); nodes = List.copyOf(nodes); edges = List.copyOf(edges);
            if (policy != POLICY || anchors.isEmpty() || anchors.size() > MAX_SITES
                    || nodes.isEmpty() || nodes.size() > MAX_NODES || edges.size() > MAX_EDGES)
                throw new IllegalArgumentException("Unsupported or unbounded road snapshot");
        }
    }
    public record PlannedRoute(List<String> nodeIds, List<String> edgeIds, long distanceBlocks) {
        public PlannedRoute {
            nodeIds = List.copyOf(nodeIds); edgeIds = List.copyOf(edgeIds);
            if (nodeIds.isEmpty() || nodeIds.size() != edgeIds.size() + 1 || distanceBlocks < 0)
                throw new IllegalArgumentException("Invalid planned route");
        }
    }

    private record Pair(SiteKey first, SiteKey second, long weight) {}
    private record Alternatives(Country country, List<Pair> candidates) {}
    private record Border(Country first, Country second, Point firstPoint, Point secondPoint, long weight) {}
    private record Rect(int minX, int minZ, int maxX, int maxZ) {
        boolean contains(Point point) { return point.x() >= minX && point.x() <= maxX && point.z() >= minZ && point.z() <= maxZ; }
    }
    private record Position(int country, Point point) {}
    private record Segment(String edgeId, int index, int country, Point first, Point second) {}
    private record QueuePoint(int index, long cost) {}
    private record RouteQueue(String node, long cost) {}
    private final Snapshot snapshot;
    private final Map<String, Node> nodes;
    private final Map<String, List<Edge>> adjacency;

    private RoadNetworkPlan(Snapshot snapshot) {
        this.snapshot = snapshot;
        Map<String, Node> nodes = new HashMap<>();
        Map<String, List<Edge>> adjacent = new HashMap<>();
        for (Node node : snapshot.nodes()) { nodes.put(node.id(), node); adjacent.put(node.id(), new ArrayList<>()); }
        for (Edge edge : snapshot.edges()) {
            adjacent.get(edge.from()).add(edge); adjacent.get(edge.to()).add(edge);
        }
        adjacent.replaceAll((id, list) -> list.stream().sorted(Comparator.comparing(Edge::id)).toList());
        this.nodes = Map.copyOf(nodes); this.adjacency = Map.copyOf(adjacent);
    }

    public static RoadNetworkPlan create(long seed, List<Country> countries, CitySitePlan geometry,
                                         CityTerrainSurvey.Result terrain) {
        return create(seed, countries, geometry, terrain, Map.of());
    }
    public static RoadNetworkPlan create(long seed, List<Country> countries, CitySitePlan geometry,
                                         CityTerrainSurvey.Result terrain, Map<SiteKey, LocalAnchors> supplied) {
        Objects.requireNonNull(geometry); Objects.requireNonNull(supplied);
        List<Country> ordered = countries.stream().sorted(Comparator.comparingInt(Country::id)).toList();
        if (!CitySitePlan.of(seed, ordered).fingerprint().equals(geometry.fingerprint()))
            throw new IllegalArgumentException("Road geometry belongs to another seed or country plan");
        if (terrain != null && !CityTerrainSurvey.restore(seed, ordered, terrain.decisions()).fingerprint().equals(terrain.fingerprint()))
            throw new IllegalArgumentException("Road terrain admission disagrees with frozen city survey");
        Map<SiteKey, CitySitePlan.Site> sites = new TreeMap<>();
        for (var site : geometry.sites()) sites.put(new SiteKey(site.countryId(), site.cityId()), site);
        if (!sites.keySet().containsAll(supplied.keySet())) throw new IllegalArgumentException("Unknown local road anchor site");
        Map<SiteKey, LocalAnchors> anchors = new TreeMap<>();
        Map<SiteKey, Admission> admissions = new TreeMap<>();
        if (terrain != null) for (var decision : terrain.decisions()) admissions.put(new SiteKey(decision.countryId(), decision.cityId()),
                Admission.valueOf(decision.outcome().name()));
        Map<String, Node> nodes = new TreeMap<>(); List<Edge> edges = new ArrayList<>();
        for (var entry : sites.entrySet()) {
            SiteKey key = entry.getKey(); var site = entry.getValue();
            LocalAnchors local = supplied.getOrDefault(key, fallback(site)); validateAnchors(site, local);
            Admission admission = admissions.getOrDefault(key, Admission.LEGACY_UNVERIFIED);
            if ((admission == Admission.UNSUITABLE || admission == Admission.UNSUPPORTED) && anchorList(local).stream().anyMatch(Anchor::nativeStreetCandidate))
                throw new IllegalArgumentException("Unadmitted cities cannot have native street candidates");
            anchors.put(key, local);
            String[] roles = {"junction", "north", "east", "south", "west"};
            var values = anchorList(local);
            for (int i = 0; i < roles.length; i++) {
                String id = cityNodeId(key, roles[i]); Anchor anchor = values.get(i);
                nodes.put(id, new Node(id, i == 0 ? NodeKind.CITY_JUNCTION : NodeKind.CITY_ENTRANCE,
                        key.countryId(), key.cityId(), anchor.point(), admission, anchor.nativeStreetCandidate()));
            }
            for (int i = 1; i < roles.length; i++) addEdge(edges, EdgeKind.LOCAL, cityNodeId(key, "junction"),
                    cityNodeId(key, roles[i]), elbow(local.junction().point(), values.get(i).point()), false);
        }
        boolean geographic=ordered.stream().allMatch(c->c.geography()!=null);
        List<Alternatives> alternatives = new ArrayList<>();
        for (Country country : ordered) {
            List<Pair> pairs = new ArrayList<>();
            for (int i = 0; i < country.cities().size(); i++) for (int j = i + 1; j < country.cities().size(); j++) {
                SiteKey a = new SiteKey(country.id(), i), b = new SiteKey(country.id(), j);
                pairs.add(new Pair(a, b, squared(anchors.get(a).junction().point(), anchors.get(b).junction().point())));
            }
            pairs.sort(Comparator.comparingLong(Pair::weight).thenComparing(Pair::first).thenComparing(Pair::second));
            Disjoint set = new Disjoint(country.cities().size()); Set<Pair> selected = new HashSet<>();
            for (Pair pair : pairs) if (set.root(pair.first().cityId())!=set.root(pair.second().cityId())) {
                try{if(domestic(edges,country,pair,anchors,false)){set.join(pair.first().cityId(),pair.second().cityId());selected.add(pair);}}
                catch(GeographicRouteUnavailable noLandRoute){if(!geographic)throw noLandRoute;}
            }
            alternatives.add(new Alternatives(country, pairs.stream().filter(pair -> !selected.contains(pair)).toList()));
        }
        List<Border> borders = borders(ordered, anchors);
        Disjoint nations = new Disjoint(32); int connected = 0;
        for (Border border : borders) {
            boolean alternative = !nations.join(border.first().id(), border.second().id());
            if (!alternative) connected++;
            String first = borderNodeId(border.first().id(), border.second().id(), border.first().id());
            String second = borderNodeId(border.first().id(), border.second().id(), border.second().id());
            nodes.put(first, new Node(first, NodeKind.BORDER, border.first().id(), -1, border.firstPoint(), Admission.NOT_APPLICABLE, false));
            nodes.put(second, new Node(second, NodeKind.BORDER, border.second().id(), -1, border.secondPoint(), Admission.NOT_APPLICABLE, false));
            internationalLeg(edges, border.first(), first, border.firstPoint(), anchors, alternative);
            internationalLeg(edges, border.second(), second, border.secondPoint(), anchors, alternative);
            addEdge(edges, EdgeKind.BORDER_CROSSING, first, second, List.of(border.firstPoint(), border.secondPoint()), alternative);
        }
        if (!geographic&&connected != ordered.size() - 1)
            throw new IllegalArgumentException("Countries lack a continuous shared-border planning graph; no route was invented across gaps");
        // Plan extras after every international leg: an apparent domestic detour
        // must not merely duplicate a later backbone corridor. At most 36 pairs
        // per country are considered. A country with no distinct candidate has
        // no extra route; a parallel alias is never advertised as an alternative.
        for (Alternatives option : alternatives) for (Pair pair : option.candidates()){
            try{if(domestic(edges,option.country(),pair,anchors,true))break;}
            catch(GeographicRouteUnavailable noLandRoute){if(!geographic)throw noLandRoute;}
        }
        List<Edge> joined = joinIntersections(nodes, edges);
        List<SiteAnchors> savedAnchors = anchors.entrySet().stream().map(e -> new SiteAnchors(e.getKey(), e.getValue())).toList();
        Snapshot unsigned = new Snapshot(POLICY, seed, geometry.fingerprint(), terrain == null ? "" : terrain.fingerprint(),
                savedAnchors, List.copyOf(nodes.values()), joined, "");
        Snapshot result = new Snapshot(POLICY, seed, unsigned.geometryFingerprint(), unsigned.terrainFingerprint(),
                unsigned.anchors(), unsigned.nodes(), unsigned.edges(), fingerprint(unsigned));
        validateSnapshotStructure(result);
        RoadNetworkPlan plan = new RoadNetworkPlan(result);
        String root = cityNodeId(sites.keySet().iterator().next(), "junction");
        Set<String> reached = plan.reachable(root);
        for (SiteKey site : sites.keySet()) if (!geographic&&!reached.contains(cityNodeId(site, "junction")))
            throw new IllegalStateException("Road planning left a logical city disconnected");
        return plan;
    }

    /** Validates exact persisted decisions without terrain sampling or new native anchor discovery. */
    public static RoadNetworkPlan restore(Snapshot snapshot, List<Country> countries, CitySitePlan geometry,
                                          CityTerrainSurvey.Result terrain) {
        validateSnapshotStructure(snapshot);
        Map<SiteKey, LocalAnchors> anchors = new TreeMap<>();
        for (SiteAnchors row : snapshot.anchors()) if (anchors.put(row.site(), row.anchors()) != null)
            throw new IllegalArgumentException("Duplicate road site anchors");
        RoadNetworkPlan expected = create(snapshot.seed(), countries, geometry, terrain, anchors);
        if (!snapshot.equals(expected.snapshot())) throw new IllegalArgumentException("Saved road topology does not match its canonical policy");
        return expected;
    }
    public Snapshot snapshot() { return snapshot; }
    public String fingerprint() { return snapshot.fingerprint(); }
    public List<Node> nodes() { return snapshot.nodes(); }
    public List<Edge> edges() { return snapshot.edges(); }
    public List<SiteKey> sites() { return snapshot.anchors().stream().map(SiteAnchors::site).toList(); }

    public Optional<PlannedRoute> plannedRoute(SiteKey from, SiteKey to) {
        Objects.requireNonNull(from); Objects.requireNonNull(to);
        String start = cityNodeId(from, "junction"), target = cityNodeId(to, "junction");
        if (!nodes.containsKey(start) || !nodes.containsKey(target)) return Optional.empty();
        Map<String, Long> costs = new HashMap<>(); Map<String, String> previous = new HashMap<>(); Map<String, Edge> incoming = new HashMap<>();
        PriorityQueue<RouteQueue> queue = new PriorityQueue<>(Comparator.comparingLong(RouteQueue::cost).thenComparing(RouteQueue::node));
        costs.put(start, 0L); queue.add(new RouteQueue(start, 0)); Set<String> settled = new HashSet<>();
        while (!queue.isEmpty()) {
            RouteQueue current = queue.remove(); if (!settled.add(current.node())) continue;
            if (current.node().equals(target)) break;
            for (Edge edge : adjacency.get(current.node())) {
                String next = edge.from().equals(current.node()) ? edge.to() : edge.from();
                if (settled.contains(next)) continue;
                long candidate = Math.addExact(current.cost(), edge.distanceBlocks());
                if (candidate < costs.getOrDefault(next, Long.MAX_VALUE)) {
                    costs.put(next, candidate); previous.put(next, current.node()); incoming.put(next, edge);
                    queue.add(new RouteQueue(next, candidate));
                }
            }
        }
        if (!costs.containsKey(target)) return Optional.empty();
        List<String> routeNodes = new ArrayList<>(), routeEdges = new ArrayList<>();
        for (String current = target; ; current = previous.get(current)) {
            routeNodes.add(current); if (current.equals(start)) break; routeEdges.add(incoming.get(current).id());
        }
        Collections.reverse(routeNodes); Collections.reverse(routeEdges);
        return Optional.of(new PlannedRoute(routeNodes, routeEdges, costs.get(target)));
    }
    /** No Phase-4.3 planning edge is authorized for real-world travel. */
    public Optional<PlannedRoute> operationalRoute(SiteKey from, SiteKey to) {
        Objects.requireNonNull(from); Objects.requireNonNull(to); return Optional.empty();
    }

    public static void validateSnapshotStructure(Snapshot value) {
        Objects.requireNonNull(value);
        if (!value.fingerprint().equals(fingerprint(value))) throw new IllegalArgumentException("Road fingerprint mismatch");
        Map<String, Node> nodes = new HashMap<>(); String previous = "";
        for (Node node : value.nodes()) {
            if (node.id().compareTo(previous) <= 0 || nodes.put(node.id(), node) != null)
                throw new IllegalArgumentException("Road nodes are not unique and canonical");
            previous = node.id();
        }
        previous = "";
        for (Edge edge : value.edges()) {
            Node from = nodes.get(edge.from()), to = nodes.get(edge.to());
            if (edge.id().compareTo(previous) <= 0 || from == null || to == null
                    || !edge.waypoints().getFirst().equals(from.point()) || !edge.waypoints().getLast().equals(to.point()))
                throw new IllegalArgumentException("Invalid canonical road edge endpoints");
            previous = edge.id();
        }
        SiteKey last = null;
        for (SiteAnchors row : value.anchors()) {
            if (last != null && row.site().compareTo(last) <= 0) throw new IllegalArgumentException("Duplicate or unordered road anchors");
            last = row.site();
        }
    }

    /** Canonical UTF-8 lines; this intentionally excludes the stored fingerprint itself. */
    public static String fingerprint(Snapshot value) {
        StringBuilder out = new StringBuilder("huntersgates:road-plan:v1\n");
        out.append(value.policy()).append('\n').append(value.seed()).append('\n').append(value.geometryFingerprint()).append('\n')
                .append(value.terrainFingerprint()).append('\n');
        for (SiteAnchors row : value.anchors()) {
            out.append("A|").append(row.site().countryId()).append('|').append(row.site().cityId());
            for (Anchor anchor : anchorList(row.anchors())) out.append('|').append(anchor.point().x()).append(',').append(anchor.point().z())
                    .append(',').append(anchor.nativeStreetCandidate() ? 1 : 0);
            out.append('\n');
        }
        for (Node node : value.nodes()) out.append("N|").append(node.id()).append('|').append(node.kind()).append('|')
                .append(node.countryId()).append('|').append(node.cityId()).append('|').append(node.point().x()).append('|').append(node.point().z())
                .append('|').append(node.admission()).append('|').append(node.nativeStreetCandidate() ? 1 : 0).append('\n');
        for (Edge edge : value.edges()) {
            out.append("E|").append(edge.id()).append('|').append(edge.kind()).append('|').append(edge.from()).append('|').append(edge.to())
                    .append('|').append(edge.alternative() ? 1 : 0).append('|').append(edge.state());
            for (Point point : edge.waypoints()) out.append('|').append(point.x()).append(',').append(point.z());
            out.append('\n');
        }
        return sha256(out.toString());
    }

    private static boolean domestic(List<Edge> edges, Country country, Pair pair, Map<SiteKey, LocalAnchors> anchors, boolean alternative) {
        String aRole = side(anchors.get(pair.first()).junction().point(), anchors.get(pair.second()).junction().point());
        String bRole = side(anchors.get(pair.second()).junction().point(), anchors.get(pair.first()).junction().point());
        Point a = anchor(anchors.get(pair.first()), aRole).point(), b = anchor(anchors.get(pair.second()), bRole).point();
        List<Rect> obstacles = obstacles(country, Set.of(pair.first().cityId(), pair.second().cityId()));
        List<Point> path = corridor(a, b, country, obstacles);
        if (alternative && !addsCorridorGeometry(path, edges)) return false;
        addEdge(edges, pair.first().cityId() == 0 || pair.second().cityId() == 0 ? EdgeKind.NATIONAL : EdgeKind.REGIONAL,
                cityNodeId(pair.first(), aRole), cityNodeId(pair.second(), bRole), path, alternative);
        return true;
    }

    /** A positive new line span is a planning detour, still UNSURVEYED and never proof of vehicle clearance. */
    private static boolean addsCorridorGeometry(List<Point> path, List<Edge> existing) {
        for (int i = 1; i < path.size(); i++) {
            Point a = path.get(i - 1), b = path.get(i); boolean vertical = a.x() == b.x();
            int low = vertical ? Math.min(a.z(), b.z()) : Math.min(a.x(), b.x());
            int high = vertical ? Math.max(a.z(), b.z()) : Math.max(a.x(), b.x());
            List<int[]> spans = new ArrayList<>();
            for (Edge edge : existing) for (int j = 1; j < edge.waypoints().size(); j++) {
                Point c = edge.waypoints().get(j - 1), d = edge.waypoints().get(j);
                if (vertical ? c.x() != d.x() || c.x() != a.x() : c.z() != d.z() || c.z() != a.z()) continue;
                int start = vertical ? Math.min(c.z(), d.z()) : Math.min(c.x(), d.x());
                int end = vertical ? Math.max(c.z(), d.z()) : Math.max(c.x(), d.x());
                if (start < high && end > low) spans.add(new int[]{Math.max(low, start), Math.min(high, end)});
            }
            spans.sort(Comparator.comparingInt(span -> span[0])); int covered = low;
            for (int[] span : spans) {
                if (span[0] > covered) return true;
                covered = Math.max(covered, span[1]);
                if (covered >= high) break;
            }
            if (covered < high) return true;
        }
        return false;
    }
    private static void internationalLeg(List<Edge> edges, Country country, String borderId, Point border,
                                         Map<SiteKey, LocalAnchors> anchors, boolean alternative) {
        SiteKey capital = new SiteKey(country.id(), 0); LocalAnchors local = anchors.get(capital);
        String role = side(local.junction().point(), border);
        addEdge(edges, EdgeKind.INTERNATIONAL, cityNodeId(capital, role), borderId,
                corridor(anchor(local, role).point(), border, country, obstacles(country, Set.of(0))), alternative);
    }
    private static List<Border> borders(List<Country> countries, Map<SiteKey, LocalAnchors> anchors) {
        List<Border> result = new ArrayList<>();
        for (int i = 0; i < countries.size(); i++) for (int j = i + 1; j < countries.size(); j++) {
            Country a = countries.get(i), b = countries.get(j); Bounds first = a.bounds(), second = b.bounds();
            if(a.geography()!=null||b.geography()!=null){
                for(var candidate:com.huntersandgates.country.CountryGeography.borderCandidates(a,b)){
                    Point pa=new Point(candidate.firstX(),candidate.firstZ()),pb=new Point(candidate.secondX(),candidate.secondZ());
                    var la=anchors.get(new SiteKey(a.id(),0));var lb=anchors.get(new SiteKey(b.id(),0));
                    try{
                        corridor(anchor(la,side(la.junction().point(),pa)).point(),pa,a,obstacles(a,Set.of(0)));
                        corridor(anchor(lb,side(lb.junction().point(),pb)).point(),pb,b,obstacles(b,Set.of(0)));
                        result.add(new Border(a,b,pa,pb,squared(la.junction().point(),lb.junction().point())));break;
                    }catch(GeographicRouteUnavailable unavailable){/* An actual polygon connection, not a rectangular alias, is required. */}
                }
                continue;
            }
            Point pa = null, pb = null;
            int lowZ = Math.max(first.minZ(), second.minZ()), highZ = Math.min(first.maxZ(), second.maxZ());
            int lowX = Math.max(first.minX(), second.minX()), highX = Math.min(first.maxX(), second.maxX());
            if (lowZ < highZ && (first.maxX() == second.minX() || second.maxX() == first.minX())) {
                int z = Math.toIntExact(Math.floorDiv((long) lowZ + highZ - 1, 2));
                pa = new Point(first.maxX() == second.minX() ? first.maxX() - 1 : first.minX(), z);
                pb = new Point(first.maxX() == second.minX() ? second.minX() : second.maxX() - 1, z);
            } else if (lowX < highX && (first.maxZ() == second.minZ() || second.maxZ() == first.minZ())) {
                int x = Math.toIntExact(Math.floorDiv((long) lowX + highX - 1, 2));
                pa = new Point(x, first.maxZ() == second.minZ() ? first.maxZ() - 1 : first.minZ());
                pb = new Point(x, first.maxZ() == second.minZ() ? second.minZ() : second.maxZ() - 1);
            }
            if (pa != null) result.add(new Border(a, b, pa, pb, squared(anchors.get(new SiteKey(a.id(), 0)).junction().point(),
                    anchors.get(new SiteKey(b.id(), 0)).junction().point())));
        }
        result.sort(Comparator.comparingLong(Border::weight).thenComparingInt(b -> b.first().id()).thenComparingInt(b -> b.second().id()));
        return result;
    }

    /** Small orthogonal visibility grid, bounded by two coordinates per obstacle plus the endpoints and national rim. */
    private static final class GeographicRouteUnavailable extends IllegalArgumentException {
        private GeographicRouteUnavailable(String message){super(message);}
    }
    private static List<Point> corridor(Point from, Point to, Country country, List<Rect> obstacles) {
        Bounds bounds=country.bounds();
        if(country.geography()!=null&&(!country.contains(from.x(),from.z())||!country.contains(to.x(),to.z())))throw new GeographicRouteUnavailable("Road endpoint leaves its real country polygon");
        if (!bounds.contains(from.x(), from.z()) || !bounds.contains(to.x(), to.z())) throw new IllegalArgumentException("Road endpoint leaves country");
        TreeSet<Integer> xs = new TreeSet<>(), zs = new TreeSet<>();
        xs.add(from.x()); xs.add(to.x()); xs.add(bounds.minX()); xs.add(bounds.maxX() - 1);
        zs.add(from.z()); zs.add(to.z()); zs.add(bounds.minZ()); zs.add(bounds.maxZ() - 1);
        for (Rect obstacle : obstacles) {
            if (obstacle.minX() > bounds.minX()) xs.add(obstacle.minX() - 1);
            if (obstacle.maxX() < bounds.maxX() - 1) xs.add(obstacle.maxX() + 1);
            if (obstacle.minZ() > bounds.minZ()) zs.add(obstacle.minZ() - 1);
            if (obstacle.maxZ() < bounds.maxZ() - 1) zs.add(obstacle.maxZ() + 1);
        }
        List<Integer> x = List.copyOf(xs), z = List.copyOf(zs); int width = x.size(), count = width * z.size();
        Point[] points = new Point[count]; boolean[] allowed = new boolean[count];
        for (int row = 0; row < z.size(); row++) for (int column = 0; column < width; column++) {
            int index = row * width + column; Point point = new Point(x.get(column), z.get(row)); points[index] = point;
            allowed[index] = country.contains(point.x(),point.z())&&obstacles.stream().noneMatch(rect -> rect.contains(point));
        }
        int start = z.indexOf(from.z()) * width + x.indexOf(from.x()), target = z.indexOf(to.z()) * width + x.indexOf(to.x());
        if (!allowed[start] || !allowed[target]) throw new IllegalArgumentException("Road endpoint lies inside an unrelated city");
        long[] costs = new long[count]; java.util.Arrays.fill(costs, Long.MAX_VALUE); costs[start] = 0;
        int[] previous = new int[count]; java.util.Arrays.fill(previous, -1); boolean[] settled = new boolean[count];
        PriorityQueue<QueuePoint> queue = new PriorityQueue<>(Comparator.comparingLong(QueuePoint::cost).thenComparingInt(QueuePoint::index));
        queue.add(new QueuePoint(start, 0));
        while (!queue.isEmpty()) {
            QueuePoint current = queue.remove(); int index = current.index(); if (settled[index]) continue; settled[index] = true;
            if (index == target) break;
            int column = index % width, row = index / width;
            int[] neighbors = {column > 0 ? index - 1 : -1, row > 0 ? index - width : -1,
                    column + 1 < width ? index + 1 : -1, row + 1 < z.size() ? index + width : -1};
            for (int next : neighbors) if (next >= 0 && allowed[next] && !settled[next] && clear(points[index], points[next], obstacles)
                    &&(country.geography()==null||country.containsRectangle(Math.min(points[index].x(),points[next].x()),Math.min(points[index].z(),points[next].z()),Math.max(points[index].x(),points[next].x()),Math.max(points[index].z(),points[next].z())))) {
                long candidate = Math.addExact(current.cost(), distance(points[index], points[next]));
                if (candidate < costs[next]) { costs[next] = candidate; previous[next] = index; queue.add(new QueuePoint(next, candidate)); }
            }
        }
        if (costs[target] == Long.MAX_VALUE){
            if(country.geography()!=null)throw new GeographicRouteUnavailable("No bounded land corridor remains inside its real country polygon");
            throw new IllegalArgumentException("No bounded road corridor avoids existing city footprints");
        }
        List<Point> result = new ArrayList<>();
        for (int index = target; ; index = previous[index]) { result.add(points[index]); if (index == start) break; }
        Collections.reverse(result); return compact(result);
    }
    private static List<Rect> obstacles(Country country, Set<Integer> endpoints) {
        List<Rect> result = new ArrayList<>();
        for (City city : country.cities()) if (!endpoints.contains(city.id()))
            result.add(new Rect(city.x() - city.radius(), city.z() - city.radius(), city.x() + city.radius(), city.z() + city.radius()));
        return result;
    }
    private static boolean clear(Point a, Point b, List<Rect> obstacles) {
        for (Rect rect : obstacles) {
            if (a.x() == b.x() && a.x() >= rect.minX() && a.x() <= rect.maxX()
                    && Math.max(a.z(), b.z()) >= rect.minZ() && Math.min(a.z(), b.z()) <= rect.maxZ()) return false;
            if (a.z() == b.z() && a.z() >= rect.minZ() && a.z() <= rect.maxZ()
                    && Math.max(a.x(), b.x()) >= rect.minX() && Math.min(a.x(), b.x()) <= rect.maxX()) return false;
        }
        return true;
    }

    /** Split every planned crossing/overlap into shared graph vertices; this is an at-grade obligation, not a built intersection. */
    private static List<Edge> joinIntersections(Map<String, Node> nodes, List<Edge> source) {
        Map<Position, String> at = new HashMap<>();
        for (Node node : nodes.values()) at.merge(new Position(node.countryId(), node.point()), node.id(), (a, b) -> a.compareTo(b) < 0 ? a : b);
        Map<String, List<Set<Point>>> cuts = new HashMap<>(); Map<Integer, List<Segment>> byCountry = new TreeMap<>();
        for (Edge edge : source) {
            List<Set<Point>> edgeCuts = new ArrayList<>(); cuts.put(edge.id(), edgeCuts);
            for (int i = 1; i < edge.waypoints().size(); i++) {
                Point a = edge.waypoints().get(i - 1), b = edge.waypoints().get(i);
                var points = new HashSet<Point>(); points.add(a); points.add(b); edgeCuts.add(points);
                if (edge.kind() != EdgeKind.BORDER_CROSSING) {
                    int country = nodes.get(edge.from()).countryId();
                    byCountry.computeIfAbsent(country, ignored -> new ArrayList<>()).add(new Segment(edge.id(), i - 1, country, a, b));
                }
            }
        }
        Set<Position> intersections = new HashSet<>();
        for (var group : byCountry.values()) for (int i = 0; i < group.size(); i++) {
            Segment a = group.get(i);
            // Every existing anchor lying on a corridor is a true graph join, including zero-length aliases.
            for (var entry : at.entrySet()) if (entry.getKey().country() == a.country() && on(entry.getKey().point(), a.first(), a.second()))
                cuts.get(a.edgeId()).get(a.index()).add(entry.getKey().point());
            for (int j = i + 1; j < group.size(); j++) {
                Segment b = group.get(j);
                if (a.edgeId().equals(b.edgeId())) continue;
                for (Point point : intersection(a, b)) {
                    cuts.get(a.edgeId()).get(a.index()).add(point); cuts.get(b.edgeId()).get(b.index()).add(point);
                    intersections.add(new Position(a.country(), point));
                }
            }
        }
        List<Position> sorted = intersections.stream().sorted(Comparator.comparingInt(Position::country)
                .thenComparingInt(p -> p.point().x()).thenComparingInt(p -> p.point().z())).toList();
        for (Position position : sorted) if (!at.containsKey(position)) {
            String id = "junction/" + position.country() + "/" + position.point().x() + "/" + position.point().z();
            nodes.put(id, new Node(id, NodeKind.ROAD_JUNCTION, position.country(), -1, position.point(), Admission.NOT_APPLICABLE, false));
            at.put(position, id);
        }
        List<Edge> result = new ArrayList<>();
        for (Edge edge : source) {
            if (edge.kind() == EdgeKind.BORDER_CROSSING || edge.waypoints().size() == 1) { result.add(edge); continue; }
            int country = nodes.get(edge.from()).countryId(); List<Point> expanded = new ArrayList<>();
            for (int i = 0; i < cuts.get(edge.id()).size(); i++) {
                Point start = edge.waypoints().get(i);
                var ordered = cuts.get(edge.id()).get(i).stream().sorted(Comparator.comparingLong(p -> distance(start, p))).toList();
                for (Point point : ordered) if (expanded.isEmpty() || !expanded.getLast().equals(point)) expanded.add(point);
            }
            String from = edge.from(); List<Point> path = new ArrayList<>(); path.add(expanded.getFirst()); int part = 0;
            String coincident = at.get(new Position(country, expanded.getFirst()));
            if (coincident != null && !coincident.equals(from)) {
                result.add(new Edge(edge.id() + "/" + part++, edge.kind(), from, coincident, List.copyOf(path), edge.alternative(), edge.state()));
                from = coincident;
            }
            for (int i = 1; i < expanded.size(); i++) {
                Point point = expanded.get(i); path.add(point); String join = at.get(new Position(country, point));
                boolean last = i == expanded.size() - 1;
                if (last && join == null) join = edge.to();
                if (join != null && !join.equals(from)) {
                    result.add(new Edge(edge.id() + "/" + part++, edge.kind(), from, join, compact(path), edge.alternative(), edge.state()));
                    from = join; path = new ArrayList<>(); path.add(point);
                }
                if (last && !from.equals(edge.to())) result.add(new Edge(edge.id() + "/" + part++, edge.kind(), from, edge.to(),
                        compact(path), edge.alternative(), edge.state()));
            }
        }
        if (nodes.size() > MAX_NODES || result.size() > MAX_EDGES) throw new IllegalArgumentException("Road intersection budget exceeded");
        result.sort(Comparator.comparing(Edge::id)); return List.copyOf(result);
    }
    private static List<Point> intersection(Segment a, Segment b) {
        List<Point> result = new ArrayList<>();
        boolean av = a.first().x() == a.second().x(), bv = b.first().x() == b.second().x();
        if (av != bv) {
            Point point = av ? new Point(a.first().x(), b.first().z()) : new Point(b.first().x(), a.first().z());
            if (on(point, a.first(), a.second()) && on(point, b.first(), b.second())) result.add(point);
        } else {
            for (Point point : List.of(a.first(), a.second(), b.first(), b.second()))
                if (on(point, a.first(), a.second()) && on(point, b.first(), b.second()) && !result.contains(point)) result.add(point);
        }
        return result;
    }
    private static boolean on(Point point, Point a, Point b) {
        return (a.x() == b.x() && point.x() == a.x() || a.z() == b.z() && point.z() == a.z())
                && point.x() >= Math.min(a.x(), b.x()) && point.x() <= Math.max(a.x(), b.x())
                && point.z() >= Math.min(a.z(), b.z()) && point.z() <= Math.max(a.z(), b.z());
    }

    private Set<String> reachable(String root) {
        Set<String> seen = new HashSet<>(); List<String> queue = new ArrayList<>(); seen.add(root); queue.add(root);
        for (int i = 0; i < queue.size(); i++) for (Edge edge : adjacency.get(queue.get(i))) {
            String next = edge.from().equals(queue.get(i)) ? edge.to() : edge.from(); if (seen.add(next)) queue.add(next);
        }
        return seen;
    }
    private static void addEdge(List<Edge> edges, EdgeKind kind, String from, String to, List<Point> points, boolean alternative) {
        List<Point> path = compact(points);
        if (from.compareTo(to) > 0) { String swap = from; from = to; to = swap; var reverse = new ArrayList<>(path); Collections.reverse(reverse); path = List.copyOf(reverse); }
        StringBuilder identity = new StringBuilder().append(kind).append('|').append(from).append('|').append(to)
                .append('|').append(alternative ? 1 : 0);
        for (Point point : path) identity.append('|').append(point.x()).append(',').append(point.z());
        edges.add(new Edge("edge/" + sha256(identity.toString()), kind, from, to, path, alternative, CorridorState.UNSURVEYED));
    }
    private static LocalAnchors fallback(CitySitePlan.Site site) {
        int minX = site.minChunkX() * 16, maxX = site.maxChunkX() * 16 + 15;
        int minZ = site.minChunkZ() * 16, maxZ = site.maxChunkZ() * 16 + 15;
        int x = Math.toIntExact(Math.floorDiv((long) minX + maxX, 2)), z = Math.toIntExact(Math.floorDiv((long) minZ + maxZ, 2));
        return new LocalAnchors(new Anchor(new Point(x, z), false), new Anchor(new Point(x, minZ), false),
                new Anchor(new Point(maxX, z), false), new Anchor(new Point(x, maxZ), false), new Anchor(new Point(minX, z), false));
    }
    private static void validateAnchors(CitySitePlan.Site site, LocalAnchors anchors) {
        Rect bounds = new Rect(site.minChunkX() * 16, site.minChunkZ() * 16, site.maxChunkX() * 16 + 15, site.maxChunkZ() * 16 + 15);
        for (Anchor anchor : anchorList(anchors)) if (!bounds.contains(anchor.point())) throw new IllegalArgumentException("City road anchor leaves its full-chunk footprint");
        if (anchors.north().point().z() != bounds.minZ() || anchors.south().point().z() != bounds.maxZ()
                || anchors.west().point().x() != bounds.minX() || anchors.east().point().x() != bounds.maxX())
            throw new IllegalArgumentException("City road entrance is not on its named boundary");
    }
    private static List<Anchor> anchorList(LocalAnchors a) { return List.of(a.junction(), a.north(), a.east(), a.south(), a.west()); }
    private static Anchor anchor(LocalAnchors a, String role) {
        return switch (role) { case "north" -> a.north(); case "east" -> a.east(); case "south" -> a.south(); case "west" -> a.west(); default -> a.junction(); };
    }
    private static String side(Point from, Point to) {
        long dx = (long) to.x() - from.x(), dz = (long) to.z() - from.z();
        return Math.abs(dx) >= Math.abs(dz) ? dx >= 0 ? "east" : "west" : dz >= 0 ? "south" : "north";
    }
    private static String cityNodeId(SiteKey site, String role) { return "city/" + site.countryId() + "/" + site.cityId() + "/" + role; }
    private static String borderNodeId(int a, int b, int owner) { return "border/" + Math.min(a, b) + "/" + Math.max(a, b) + "/" + owner; }
    private static List<Point> elbow(Point a, Point b) { return compact(List.of(a, new Point(b.x(), a.z()), b)); }
    private static List<Point> compact(List<Point> source) {
        List<Point> result = new ArrayList<>();
        for (Point point : source) {
            if (!result.isEmpty() && result.getLast().equals(point)) continue;
            while (result.size() > 1) {
                Point a = result.get(result.size() - 2), b = result.getLast();
                if ((a.x() == b.x() && b.x() == point.x() || a.z() == b.z() && b.z() == point.z()) && on(b, a, point)) result.removeLast(); else break;
            }
            result.add(point);
        }
        if (result.size() > MAX_WAYPOINTS) throw new IllegalArgumentException("Road corridor waypoint budget exceeded");
        return List.copyOf(result);
    }
    private static long distance(Point a, Point b) { return Math.abs((long) a.x() - b.x()) + Math.abs((long) a.z() - b.z()); }
    private static long squared(Point a, Point b) { long x = (long) a.x() - b.x(), z = (long) a.z() - b.z(); return x * x + z * z; }
    private static void checkId(String id) { if (id == null || id.isEmpty() || id.length() > MAX_ID_LENGTH || !id.matches("[a-z0-9/_-]+")) throw new IllegalArgumentException("Invalid road identity"); }
    private static void checkDigest(String value, boolean empty) { if (value == null || !(empty && value.isEmpty()) && !value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid road digest"); }
    private static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static final class Disjoint {
        private final int[] parent;
        private Disjoint(int count) { parent = new int[count]; for (int i = 0; i < count; i++) parent[i] = i; }
        private int root(int a) { while (parent[a] != a) a = parent[a]; return a; }
        private boolean join(int a, int b) { int ra = root(a), rb = root(b); if (ra == rb) return false; parent[Math.max(ra, rb)] = Math.min(ra, rb); return true; }
    }
}
