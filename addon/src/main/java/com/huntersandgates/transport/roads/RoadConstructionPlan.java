package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Frozen construction geometry, separate from the historical logical road plan.
 * Heights are half-block units measured at the top of the road surface. Every
 * junction is solved once, including overlaps and facility access spurs. This
 * object does not load chunks or claim that an ungenerated road is operational.
 */
public final class RoadConstructionPlan {
    public static final int POLICY = 2;
    public static final int HALF_WIDTH = 6;
    public static final int SHOULDER = 1;
    public static final int CLEARANCE = 7;
    public static final int APRON = 8;
    public static final int SAMPLE_INTERVAL = 128;
    public static final int MAX_RAW_SEGMENTS = 65_536;
    public static final int MAX_POINTS = 131_072;
    public static final int MAX_TERRAIN_SAMPLES = 4_096;
    public static final int MIN_SURVEY_CELL = 512;
    public static final String SURVEY_POLICY = "stratified_nearest_graph_v1";
    public static final int MAX_SEGMENTS = 196_608;
    public static final int MAX_ACCESS = 8_192;
    public static final int MAX_PATH_POINTS = 128;
    public static final int MIN_GRADE = 64;
    public static final int MAX_GRADE = 192;
    private static final Comparator<Point> POINT_ORDER = Comparator.comparingInt(Point::z).thenComparingInt(Point::x);

    public record AccessSpur(String id, SiteKey city, Point entrance, int groundY, List<Point> waypoints) {
        public AccessSpur {
            checkId(id); Objects.requireNonNull(city); Objects.requireNonNull(entrance);
            if (groundY < MIN_GRADE - 1 || groundY >= MAX_GRADE) throw new IllegalArgumentException("Access grade outside construction range");
            waypoints = path(waypoints);
            if (!waypoints.getLast().equals(entrance)) throw new IllegalArgumentException("Access path does not end at its entrance");
        }
    }
    /** Additional native street links are captured before world generation. */
    public record LocalStreet(SiteKey city, Point first, Point second) {
        public LocalStreet { Objects.requireNonNull(city); requireAxis(first, second); }
    }
    public record SurveyPoint(Point point, int oceanFloor, int surface) {
        public SurveyPoint {
            Objects.requireNonNull(point);
            if (oceanFloor < -64 || surface < oceanFloor || surface > 320)
                throw new IllegalArgumentException("Unsupported corridor survey height");
        }
    }
    public record Vertex(Point point, int halfY) {
        public Vertex {
            Objects.requireNonNull(point);
            if (halfY < MIN_GRADE * 2 || halfY > MAX_GRADE * 2) throw new IllegalArgumentException("Invalid road grade");
        }
    }
    public record Span(int from, int to) {
        public Span { if (from < 0 || to <= from) throw new IllegalArgumentException("Invalid canonical road span"); }
    }
    public record CityGrade(SiteKey city, int groundY) {
        public CityGrade {
            Objects.requireNonNull(city);
            if (groundY < 71 || groundY > 119 || (groundY - 71) % 6 != 0)
                throw new IllegalArgumentException("City grade must use a reviewed native tier");
        }
    }
    /** Actual sources are spatially stratified. Dense graph grades are derived,
     * never represented as additional native height measurements. */
    public record SurveyPolicy(String interpolation, int cellSize) {
        public SurveyPolicy {
            if (!SURVEY_POLICY.equals(interpolation) || cellSize < MIN_SURVEY_CELL || cellSize > 4_194_304
                    || (cellSize & (cellSize - 1)) != 0) throw new IllegalArgumentException("Unknown corridor survey policy");
        }
    }
    public record Snapshot(int policy, String graph, String geometry, String terrain,
                           SurveyPolicy surveyPolicy,
                           List<AccessSpur> access, List<LocalStreet> streets, List<SurveyPoint> samples,
                           List<CityGrade> cityGrades, List<Vertex> vertices, List<Span> spans, String fingerprint) {
        public Snapshot {
            if (policy != POLICY) throw new IllegalArgumentException("Unsupported road construction policy");
            digest(graph); digest(geometry); digest(terrain);
            Objects.requireNonNull(surveyPolicy);
            if (fingerprint != null && !fingerprint.isEmpty()) digest(fingerprint);
            access = List.copyOf(access); streets = List.copyOf(streets); samples = List.copyOf(samples);
            cityGrades = List.copyOf(cityGrades); vertices = List.copyOf(vertices); spans = List.copyOf(spans);
            if (access.size() > MAX_ACCESS || streets.size() > MAX_RAW_SEGMENTS || samples.size() > MAX_TERRAIN_SAMPLES
                    || cityGrades.size() > 288 || vertices.size() > MAX_POINTS || spans.size() > MAX_SEGMENTS)
                throw new IllegalArgumentException("Road construction exceeds fixed bounds");
        }
    }
    /** halfY is the collision top; integral levels use full blocks, odd levels use bottom slabs. */
    public record Column(int halfY, int distanceFromCenter, boolean shoulder, boolean intersection) {
        public int floorY() { return Math.floorDiv(halfY - 1, 2); }
        public double surfaceY() { return halfY / 2.0; }
        public boolean slab() { return (halfY & 1) != 0; }
    }
    @FunctionalInterface public interface Sampler { CityTerrainSurvey.Heights sample(int x, int z); }
    public static final class GradeConflictException extends IllegalArgumentException {
        private final List<String> accessIds;
        private GradeConflictException(Point first, List<String> accessIds) {
            super("Fixed city or facility grades need a longer ramp at " + first); this.accessIds = List.copyOf(accessIds);
        }
        /** Every fixed access pin involved in an infeasible grade envelope. */
        public List<String> accessIds() { return accessIds; }
    }
    private record Raw(Point first, Point second) {}
    private record Split(List<Raw> sections, List<Raw> contacts) {}
    private record Link(int to, int rise, int distance) {}
    private record Visit(int index, int height) {}
    private record SampleVisit(int index, long distance, int source) {}
    private record Selection(int cellSize, List<Integer> indices) {}
    private record Line(boolean horizontal, int fixed) implements Comparable<Line> {
        @Override public int compareTo(Line other) {
            int direction = Boolean.compare(horizontal, other.horizontal);
            return direction != 0 ? direction : Integer.compare(fixed, other.fixed);
        }
    }
    private record Indexed(Vertex first, Vertex second) {
        boolean horizontal() { return first.point().z() == second.point().z(); }
        int minimum() { return horizontal() ? Math.min(first.point().x(), second.point().x()) : Math.min(first.point().z(), second.point().z()); }
        int maximum() { return horizontal() ? Math.max(first.point().x(), second.point().x()) : Math.max(first.point().z(), second.point().z()); }
        int fixed() { return horizontal() ? first.point().z() : first.point().x(); }
        int heightAt(int varying) {
            Vertex low = (horizontal() ? first.point().x() : first.point().z()) == minimum() ? first : second;
            Vertex high = low == first ? second : first;
            int length = maximum() - minimum(), apron = Math.min(APRON, length / 2);
            int run = length - 2 * apron, at = Math.clamp(varying - minimum() - apron, 0, Math.max(0, run));
            if (run == 0) return low.halfY();
            long rise = (long) high.halfY() - low.halfY();
            return low.halfY() + (int) Math.floorDiv(rise * at, run);
        }
    }

    private final Snapshot snapshot;
    private final Map<String,AccessSpur> accessById;
    private final Map<SiteKey, Integer> cityGrades;
    private final Map<Integer, List<Indexed>> horizontal, vertical;
    private final Map<Integer, List<Vertex>> junctions;

    private RoadConstructionPlan(Snapshot snapshot) {
        this.snapshot = snapshot;
        var access=new HashMap<String,AccessSpur>();
        for(var spur:snapshot.access())if(access.putIfAbsent(spur.id(),spur)!=null)throw new IllegalArgumentException("Duplicate original road access owner");
        accessById=Map.copyOf(access);
        var grades = new TreeMap<SiteKey, Integer>(); snapshot.cityGrades().forEach(g -> grades.put(g.city(), g.groundY()));
        cityGrades = Map.copyOf(grades);
        var h = new HashMap<Integer, List<Indexed>>(); var v = new HashMap<Integer, List<Indexed>>();
        int[] axes = new int[snapshot.vertices().size()];
        for (Span span : snapshot.spans()) {
            var indexed = new Indexed(snapshot.vertices().get(span.from()), snapshot.vertices().get(span.to()));
            (indexed.horizontal() ? h : v).computeIfAbsent(indexed.fixed(), ignored -> new ArrayList<>()).add(indexed);
            int axis = indexed.horizontal() ? 1 : 2;
            axes[span.from()] |= axis; axes[span.to()] |= axis;
        }
        horizontal = freezeIndex(h); vertical = freezeIndex(v);
        var turns = new HashMap<Integer, List<Vertex>>();
        for (int i = 0; i < axes.length; i++) if (axes[i] == 3) {
            var vertex = snapshot.vertices().get(i);
            turns.computeIfAbsent(vertex.point().z(), ignored -> new ArrayList<>()).add(vertex);
        }
        var frozenTurns = new HashMap<Integer, List<Vertex>>();
        turns.forEach((z, row) -> frozenTurns.put(z, row.stream()
                .sorted(Comparator.comparingInt(vertex -> vertex.point().x())).toList()));
        junctions = Map.copyOf(frozenTurns);
    }

    public static int initialCityGrade(CityTerrainSurvey.Decision decision) {
        if (!decision.admitted()) throw new IllegalArgumentException("Unadmitted city has no construction grade");
        int[] levels = decision.samples().stream().mapToInt(s -> CityTerrainSurvey.nativeLevel(s.oceanFloorHeight())).sorted().toArray();
        return 71 + 6 * Math.clamp(levels[levels.length / 2], 0, 8);
    }

    public static RoadConstructionPlan create(RoadNetworkPlan roads, CitySitePlan geometry,
                                             CityTerrainSurvey.Result terrain, List<AccessSpur> access,
                                             List<LocalStreet> streets, Sampler sampler) {
        return create(roads, geometry, terrain, access, streets, sampler, null);
    }

    /** Pure pre-freeze fitting. Temporary preferences are never published as
     * native terrain measurements or persisted construction evidence. */
    static Map<String, Integer> fitAccessGrades(RoadNetworkPlan roads, CitySitePlan geometry,
                                               CityTerrainSurvey.Result terrain, List<AccessSpur> access,
                                               List<LocalStreet> streets, Set<String> fixedAccess) {
        var fitted = create(roads, geometry, terrain, access, streets,
                (x, z) -> new CityTerrainSurvey.Heights(72, 72), fixedAccess);
        Map<Point, Integer> heights = new HashMap<>();
        fitted.vertices().forEach(vertex -> heights.put(vertex.point(), vertex.halfY() / 2 - 1));
        Map<String, Integer> result = new TreeMap<>();
        for (var spur : access) result.put(spur.id(), heights.get(spur.entrance()));
        return Map.copyOf(result);
    }

    private static RoadConstructionPlan create(RoadNetworkPlan roads, CitySitePlan geometry,
                                              CityTerrainSurvey.Result terrain, List<AccessSpur> access,
                                              List<LocalStreet> streets, Sampler sampler, Set<String> fixedAccess) {
        Objects.requireNonNull(roads); Objects.requireNonNull(geometry); Objects.requireNonNull(terrain); Objects.requireNonNull(sampler);
        if (!roads.snapshot().geometryFingerprint().equals(geometry.fingerprint())
                || !roads.snapshot().terrainFingerprint().equals(terrain.fingerprint()))
            throw new IllegalArgumentException("Physical roads require the exact frozen surveyed city plan");
        if (access.size() > MAX_ACCESS || streets.size() > MAX_RAW_SEGMENTS) throw new IllegalArgumentException("Too many road additions");
        List<AccessSpur> orderedAccess = access.stream().sorted(Comparator.comparing(AccessSpur::id)).toList();
        for (int i = 1; i < orderedAccess.size(); i++) if (orderedAccess.get(i - 1).id().equals(orderedAccess.get(i).id()))
            throw new IllegalArgumentException("Duplicate road access identity");
        List<LocalStreet> orderedStreets = streets.stream().sorted(Comparator.comparing(LocalStreet::city)
                .thenComparing(LocalStreet::first, POINT_ORDER).thenComparing(LocalStreet::second, POINT_ORDER)).toList();
        var grades = new TreeMap<SiteKey, Integer>();
        for (var decision : terrain.decisions()) if (decision.admitted())
            grades.put(new SiteKey(decision.countryId(), decision.cityId()), initialCityGrade(decision));
        List<Raw> raw = new ArrayList<>();
        for (var edge : roads.edges()) addPath(raw, edge.waypoints());
        for (var street : orderedStreets) {
            var site = site(geometry, street.city());
            if (!grades.containsKey(street.city()) || !site.containsChunk(street.first().x() >> 4, street.first().z() >> 4)
                    || !site.containsChunk(street.second().x() >> 4, street.second().z() >> 4))
                throw new IllegalArgumentException("Additional street escaped its admitted city");
            addRaw(raw, street.first(), street.second());
        }
        List<Raw> backbone = new ArrayList<>(raw);
        for (var spur : orderedAccess) {
            if (!grades.containsKey(spur.city()) || !onAny(backbone, spur.waypoints().getFirst()))
                throw new IllegalArgumentException("Facility access must begin on an existing road of an admitted city");
            addPath(raw, spur.waypoints()); addPath(backbone, spur.waypoints());
        }
        var split = split(raw); List<Raw> sections = split.sections();
        TreeSet<Point> pointSet = new TreeSet<>(POINT_ORDER);
        for (Raw section : sections) { pointSet.add(section.first()); pointSet.add(section.second()); }
        if (pointSet.size() > MAX_POINTS) throw new IllegalArgumentException("Corridor survey exceeds its coordinate budget");
        List<Point> points = List.copyOf(pointSet); Map<Point, Integer> indices = new HashMap<>();
        for (int i = 0; i < points.size(); i++) indices.put(points.get(i), i);
        List<Span> spans = new ArrayList<>();
        for (Raw section : sections) {
            int a = indices.get(section.first()), b = indices.get(section.second());
            spans.add(new Span(Math.min(a, b), Math.max(a, b)));
        }
        spans = spans.stream().distinct().sorted(Comparator.comparingInt(Span::from).thenComparingInt(Span::to)).toList();
        if (spans.size() > MAX_SEGMENTS) throw new IllegalArgumentException("Too many construction spans");
        List<List<Link>> adjacent = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) adjacent.add(new ArrayList<>());
        for (Span span : spans) {
            int distance = distance(points.get(span.from()), points.get(span.to()));
            // Junctions and doorways use a whole block surface. The stretches
            // between them still use half-block steps at no more than 1:8.
            int rise = 2 * (Math.max(0, distance - 2 * APRON) / 8);
            adjacent.get(span.from()).add(new Link(span.to(), rise, distance)); adjacent.get(span.to()).add(new Link(span.from(), rise, distance));
        }
        if (!points.isEmpty()) {
            Set<Integer> reached = new HashSet<>(); var pending = new java.util.ArrayDeque<Integer>(); reached.add(0); pending.add(0);
            while (!pending.isEmpty()) for (Link next : adjacent.get(pending.remove())) if (reached.add(next.to())) pending.add(next.to());
            if (reached.size() != points.size()) throw new IllegalArgumentException("Construction contains a disconnected street or access spur");
        }
        // Nearby strips already share a physical pavement volume. Their
        // projected junctions must agree in height even when grid alignment
        // leaves their mathematical centerlines one or two blocks apart.
        // These contacts add no pavement and cannot enter a building footprint.
        for (var contact : split.contacts()) {
            int a = indices.get(contact.first()), b = indices.get(contact.second()), distance = distance(contact.first(), contact.second());
            adjacent.get(a).add(new Link(b, 0, distance)); adjacent.get(b).add(new Link(a, 0, distance));
        }
        grades = coherentCityGrades(points, adjacent, geometry, grades);
        int[] pins = new int[points.size()]; java.util.Arrays.fill(pins, Integer.MIN_VALUE);
        for (int i = 0; i < points.size(); i++) {
            Point point = points.get(i);
            var city = geometry.cityAtChunk(point.x() >> 4, point.z() >> 4);
            if (city.isPresent()) {
                Integer grade = grades.get(new SiteKey(city.get().countryId(), city.get().cityId()));
                if (grade != null) pins[i] = (grade + 1) * 2;
            }
        }
        for (var spur : orderedAccess) if (fixedAccess == null || fixedAccess.contains(spur.id())) {
            int index = indices.get(spur.entrance()), pin = (spur.groundY() + 1) * 2;
            if (pins[index] != Integer.MIN_VALUE && pins[index] != pin) throw new IllegalArgumentException("Access grade conflicts with its city");
            pins[index] = pin;
        }
        Selection selection = selectSamples(points, pins);
        List<SurveyPoint> samples = new ArrayList<>();
        for (int index : selection.indices()) {
            Point point = points.get(index); var sampled = sampler.sample(point.x(), point.z());
            samples.add(new SurveyPoint(point, sampled.oceanFloorHeight(), sampled.surfaceHeight()));
        }
        int[] desired = interpolate(selection.indices(), samples, adjacent);
        int[] upperSeeds = new int[points.size()], lowerSeeds = new int[points.size()];
        for (int i = 0; i < points.size(); i++) {
            upperSeeds[i] = pins[i] == Integer.MIN_VALUE ? (MAX_GRADE * 2) : pins[i];
            lowerSeeds[i] = pins[i] == Integer.MIN_VALUE ? -(MIN_GRADE * 2) : -pins[i];
        }
        int[] upper = envelope(upperSeeds, adjacent), negativeLower = envelope(lowerSeeds, adjacent);
        for (int i = 0; i < desired.length; i++) if (-negativeLower[i] > upper[i]) {
            var conflicting = orderedAccess.stream().filter(spur -> {
                int at = indices.get(spur.entrance()); return -negativeLower[at] > upper[at];
            }).map(AccessSpur::id).toList();
            throw new GradeConflictException(points.get(i), conflicting);
        }
        for (int i = 0; i < desired.length; i++) {
            int lower = -negativeLower[i];
            desired[i] = Math.clamp(desired[i], lower, upper[i]);
        }
        int[] heights = envelope(desired, adjacent); List<Vertex> vertices = new ArrayList<>();
        for (int i = 0; i < heights.length; i++) {
            if (pins[i] != Integer.MIN_VALUE && heights[i] != pins[i]) throw new IllegalStateException("Solver moved a reserved entrance");
            vertices.add(new Vertex(points.get(i), heights[i]));
        }
        List<CityGrade> cityGrades = grades.entrySet().stream().map(e -> new CityGrade(e.getKey(), e.getValue())).toList();
        Snapshot unsigned = new Snapshot(POLICY, roads.fingerprint(), geometry.fingerprint(), terrain.fingerprint(), new SurveyPolicy(SURVEY_POLICY, selection.cellSize()),
                orderedAccess, orderedStreets, samples, cityGrades, vertices, spans, "");
        Snapshot signed = new Snapshot(POLICY, unsigned.graph(), unsigned.geometry(), unsigned.terrain(), unsigned.surveyPolicy(), unsigned.access(),
                unsigned.streets(), unsigned.samples(), unsigned.cityGrades(), unsigned.vertices(), unsigned.spans(), fingerprint(unsigned));
        validate(signed);
        return new RoadConstructionPlan(signed);
    }

    /** Replay the exact frozen survey. No terrain or chunk request can occur on reload. */
    public static RoadConstructionPlan restore(Snapshot snapshot, RoadNetworkPlan roads, CitySitePlan geometry,
                                              CityTerrainSurvey.Result terrain, List<AccessSpur> expectedAccess,
                                              List<LocalStreet> expectedStreets) {
        validate(snapshot);
        if (!snapshot.access().equals(expectedAccess.stream().sorted(Comparator.comparing(AccessSpur::id)).toList()))
            throw new IllegalArgumentException("Facility reservation and road access changed");
        Map<Point, SurveyPoint> samples = new HashMap<>();
        snapshot.samples().forEach(sample -> { if (samples.put(sample.point(), sample) != null) throw new IllegalArgumentException("Duplicate survey point"); });
        Set<Point> used = new HashSet<>();
        var rebuilt = create(roads, geometry, terrain, expectedAccess, expectedStreets, (x, z) -> {
            Point point = new Point(x, z); SurveyPoint sample = samples.get(point);
            if (sample == null) throw new IllegalArgumentException("Missing saved corridor sample");
            used.add(point); return new CityTerrainSurvey.Heights(sample.oceanFloor(), sample.surface());
        });
        if (used.size() != samples.size() || !snapshot.equals(rebuilt.snapshot))
            throw new IllegalArgumentException("Noncanonical saved road construction");
        return rebuilt;
    }

    public Snapshot snapshot() { return snapshot; }
    public Optional<AccessSpur> access(String facility){return Optional.ofNullable(accessById.get(facility));}
    /** Original bounded driveway membership, including its authored shoulders.
     * This is not nearest-city inference or an expansion of the saved road. */
    public boolean accessSurface(String facility,int x,int z){
        var access=accessById.get(facility);if(access==null)return false;int padding=HALF_WIDTH+SHOULDER;
        for(int i=1;i<access.waypoints().size();i++){
            var a=access.waypoints().get(i-1);var b=access.waypoints().get(i);
            if(x>=Math.min(a.x(),b.x())-padding&&x<=Math.max(a.x(),b.x())+padding
                    &&z>=Math.min(a.z(),b.z())-padding&&z<=Math.max(a.z(),b.z())+padding)return surface(x,z).isPresent();
        }
        return false;
    }
    public String fingerprint() { return snapshot.fingerprint(); }
    public OptionalInt cityGrade(int country, int city) {
        Integer value = cityGrades.get(new SiteKey(country, city));
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }
    public List<Vertex> vertices() { return snapshot.vertices(); }
    public List<Span> spans() { return snapshot.spans(); }
    public boolean coversCenterline(Point first, Point last) {
        if (first.equals(last)) return surface(first.x(), first.z()).filter(c -> !c.shoulder()).isPresent();
        if (first.x() != last.x() && first.z() != last.z()) return false;
        boolean h = first.z() == last.z(); List<Indexed> line = (h ? horizontal : vertical).get(h ? first.z() : first.x());
        if (line == null) return false;
        int minimum = h ? Math.min(first.x(), last.x()) : Math.min(first.z(), last.z());
        int maximum = h ? Math.max(first.x(), last.x()) : Math.max(first.z(), last.z());
        int at = minimum;
        for (Indexed span : line) {
            if (span.maximum() < at) continue;
            if (span.minimum() > at) return false;
            at = span.maximum(); if (at >= maximum) return true;
        }
        return false;
    }

    /** A small number of line lookups, independent of world size or route length. */
    public Optional<Column> surface(int x, int z) {
        int halfY = Integer.MIN_VALUE, nearest = Integer.MAX_VALUE, directions = 0;
        for (int side = -HALF_WIDTH - SHOULDER; side <= HALF_WIDTH + SHOULDER; side++) {
            var h = at(horizontal.get(z + side), x); var v = at(vertical.get(x + side), z);
            if (h != null) { halfY = Math.max(halfY, h.heightAt(Math.clamp(x, h.minimum(), h.maximum()))); nearest = Math.min(nearest, Math.abs(side)); directions |= 1; }
            if (v != null) { halfY = Math.max(halfY, v.heightAt(Math.clamp(z, v.minimum(), v.maximum()))); nearest = Math.min(nearest, Math.abs(side)); directions |= 2; }
            // Two rectangles meeting at their endpoints leave an unbuilt outer
            // quarter at an L turn. A real vehicle's footprint needs that apron,
            // even when its reference point stays on the surveyed centerline.
            // Terminal-only vertices are deliberately excluded: a road must not
            // extend through a reserved building entrance into its interior.
            var row = junctions.get(z + side);
            if (row != null) for (int i = firstJunction(row, x - HALF_WIDTH - SHOULDER);
                    i < row.size() && row.get(i).point().x() <= x + HALF_WIDTH + SHOULDER; i++) {
                var turn = row.get(i);
                halfY = Math.max(halfY, turn.halfY());
                nearest = Math.min(nearest, Math.max(Math.abs(side), Math.abs(x - turn.point().x())));
                directions |= 3;
            }
        }
        return halfY == Integer.MIN_VALUE ? Optional.empty()
                : Optional.of(new Column(halfY, nearest, nearest > HALF_WIDTH, directions == 3));
    }
    public boolean reservesChunk(int chunkX, int chunkZ) {
        int minX = Math.multiplyExact(chunkX, 16), minZ = Math.multiplyExact(chunkZ, 16);
        int padding = HALF_WIDTH + SHOULDER;
        for (int z = minZ - padding; z <= minZ + 15 + padding; z++) if (overlaps(horizontal.get(z), minX, minX + 15)) return true;
        for (int x = minX - padding; x <= minX + 15 + padding; x++) if (overlaps(vertical.get(x), minZ, minZ + 15)) return true;
        for (int z = minZ - padding; z <= minZ + 15 + padding; z++) {
            var row = junctions.get(z); if (row == null) continue;
            int i = firstJunction(row, minX - padding);
            if (i < row.size() && row.get(i).point().x() <= minX + 15 + padding) return true;
        }
        return false;
    }
    /** Exact upper road floor in a small rectangle, using the frozen segment
     * index rather than querying every block of each native rail candidate. */
    public OptionalInt maximumFloor(int minX, int minZ, int maxX, int maxZ) {
        if (minX > maxX || minZ > maxZ || (long) maxX - minX > 1024 || (long) maxZ - minZ > 1024)
            throw new IllegalArgumentException("Road clearance query exceeds its bounded rectangle");
        int halfY = Integer.MIN_VALUE, padding = HALF_WIDTH + SHOULDER;
        for (int z = minZ - padding; z <= maxZ + padding; z++) {
            halfY = Math.max(halfY, maximumHeight(horizontal.get(z), minX, maxX));
            var row = junctions.get(z);
            if (row != null) for (int i = firstJunction(row, minX - padding);
                    i < row.size() && row.get(i).point().x() <= maxX + padding; i++)
                halfY = Math.max(halfY, row.get(i).halfY());
        }
        for (int x = minX - padding; x <= maxX + padding; x++)
            halfY = Math.max(halfY, maximumHeight(vertical.get(x), minZ, maxZ));
        return halfY == Integer.MIN_VALUE ? OptionalInt.empty() : OptionalInt.of(Math.floorDiv(halfY - 1, 2));
    }
    private static int maximumHeight(List<Indexed> line, int minimum, int maximum) {
        int result = Integer.MIN_VALUE;
        if (line == null) return result;
        int lo=0,hi=line.size();
        while(lo<hi){int mid=(lo+hi)>>>1;if(line.get(mid).maximum()<minimum)lo=mid+1;else hi=mid;}
        for (int i=lo;i<line.size();i++) {
            var span=line.get(i);
            if (span.minimum() > maximum) break;
            result = Math.max(result, Math.max(span.heightAt(Math.max(minimum, span.minimum())),
                    span.heightAt(Math.min(maximum, span.maximum()))));
        }
        return result;
    }
    public boolean reserved(int x, int y, int z) {
        var column = surface(x, z);
        return column.isPresent() && y >= -64 && y <= column.get().floorY() + CLEARANCE + 2;
    }

    public static void validate(Snapshot snapshot) {
        if (!fingerprint(snapshot).equals(snapshot.fingerprint())) throw new IllegalArgumentException("Road construction digest mismatch");
        Point previous = null;
        for (Vertex vertex : snapshot.vertices()) {
            if (previous != null && POINT_ORDER.compare(previous, vertex.point()) >= 0) throw new IllegalArgumentException("Unordered road vertices");
            previous = vertex.point();
        }
        Span prior = null;
        for (Span span : snapshot.spans()) {
            if (span.to() >= snapshot.vertices().size()) throw new IllegalArgumentException("Unknown road vertex");
            var a = snapshot.vertices().get(span.from()); var b = snapshot.vertices().get(span.to()); requireAxis(a.point(), b.point());
            if (Math.abs(a.halfY() - b.halfY()) > Math.max(0, distance(a.point(), b.point()) - 2 * APRON) / 4)
                throw new IllegalArgumentException("Road grade exceeds bounded handling policy");
            if (prior != null && (span.from() < prior.from() || span.from() == prior.from() && span.to() <= prior.to()))
                throw new IllegalArgumentException("Unordered road spans");
            prior = span;
        }
    }
    public static String fingerprint(Snapshot snapshot) {
        StringBuilder value = new StringBuilder("huntersgates:road-construction:2\ngrade:coherent_city_annex_v1\njunction_aprons:square_v1\n").append(snapshot.graph()).append('\n')
                .append(snapshot.geometry()).append('\n').append(snapshot.terrain()).append('\n')
                .append("survey:").append(snapshot.surveyPolicy().interpolation()).append(':').append(snapshot.surveyPolicy().cellSize()).append('\n');
        for (var access : snapshot.access()) { value.append("access:").append(access.id()).append(':').append(access.city()).append(':').append(access.groundY()).append(':'); for (Point p : access.waypoints()) value.append(p.x()).append(',').append(p.z()).append(';'); value.append('\n'); }
        for (var street : snapshot.streets()) value.append("street:").append(street.city()).append(':').append(street.first()).append(':').append(street.second()).append('\n');
        for (var sample : snapshot.samples()) value.append("sample:").append(sample.point()).append(':').append(sample.oceanFloor()).append(':').append(sample.surface()).append('\n');
        for (var grade : snapshot.cityGrades()) value.append("city:").append(grade.city()).append(':').append(grade.groundY()).append('\n');
        for (var vertex : snapshot.vertices()) value.append("v:").append(vertex.point()).append(':').append(vertex.halfY()).append('\n');
        for (var span : snapshot.spans()) value.append("e:").append(span.from()).append(':').append(span.to()).append('\n');
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toString().getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static Split split(List<Raw> raw) {
        Map<Line, List<Raw>> lines = new TreeMap<>(); Map<Line, TreeSet<Integer>> breaks = new TreeMap<>();
        for (Raw section : raw) {
            boolean h = section.first().z() == section.second().z(); Line line = new Line(h, h ? section.first().z() : section.first().x());
            lines.computeIfAbsent(line, ignored -> new ArrayList<>()).add(section);
            var split = breaks.computeIfAbsent(line, ignored -> new TreeSet<>());
            int min = Math.min(varying(line, section.first()), varying(line, section.second())), max = Math.max(varying(line, section.first()), varying(line, section.second()));
            split.add(min); split.add(max);
            for (long p = (long) Math.floorDiv(min, SAMPLE_INTERVAL) * SAMPLE_INTERVAL + SAMPLE_INTERVAL; p < max; p += SAMPLE_INTERVAL) split.add((int) p);
        }
        TreeMap<Integer, List<Raw>> vertical = new TreeMap<>();
        lines.forEach((line, sections) -> { if (!line.horizontal()) vertical.put(line.fixed(), sections); });
        for (var line : lines.entrySet()) if (line.getKey().horizontal()) for (Raw h : line.getValue()) {
            int min = Math.min(h.first().x(), h.second().x()), max = Math.max(h.first().x(), h.second().x()), z = h.first().z();
            for (var entry : vertical.subMap(min, true, max, true).entrySet()) for (Raw v : entry.getValue()) {
                if (z >= Math.min(v.first().z(), v.second().z()) && z <= Math.max(v.first().z(), v.second().z())) {
                    breaks.get(line.getKey()).add(entry.getKey()); breaks.get(new Line(false, entry.getKey())).add(z);
                }
            }
        }
        TreeMap<Integer, Line> horizontalLines = new TreeMap<>(), verticalLines = new TreeMap<>();
        lines.keySet().forEach(line -> (line.horizontal() ? horizontalLines : verticalLines).put(line.fixed(), line));
        var known = new HashSet<Point>(); var pending = new java.util.ArrayDeque<Point>(); var contacts = new HashSet<Raw>();
        breaks.forEach((line, values) -> values.forEach(at -> { var p = point(line, at); if (known.add(p)) pending.add(p); }));
        int padding = HALF_WIDTH + SHOULDER;
        while (!pending.isEmpty()) {
            Point p = pending.remove();
            for (boolean horizontal : new boolean[]{true, false}) {
                int fixed = horizontal ? p.z() : p.x(), varying = horizontal ? p.x() : p.z();
                var nearby = (horizontal ? horizontalLines : verticalLines).subMap(fixed - padding, true, fixed + padding, true);
                for (var line : nearby.values()) {
                    if (line.fixed() == fixed || lines.get(line).stream().noneMatch(section -> varying >= Math.min(varying(line, section.first()), varying(line, section.second()))
                            && varying <= Math.max(varying(line, section.first()), varying(line, section.second())))) continue;
                    Point projected = point(line, varying);
                    contacts.add(POINT_ORDER.compare(p, projected) < 0 ? new Raw(p, projected) : new Raw(projected, p));
                    breaks.get(line).add(varying);
                    if (known.add(projected)) pending.add(projected);
                }
            }
            if (known.size() > MAX_POINTS || contacts.size() > MAX_SEGMENTS * 2)
                throw new IllegalArgumentException("Merged road junctions exceed their fixed geometry budget");
        }
        Set<Raw> result = new HashSet<>();
        for (var line : lines.entrySet()) for (Raw section : line.getValue()) {
            int min = Math.min(varying(line.getKey(), section.first()), varying(line.getKey(), section.second()));
            int max = Math.max(varying(line.getKey(), section.first()), varying(line.getKey(), section.second()));
            Integer last = null;
            for (int at : breaks.get(line.getKey()).subSet(min, true, max, true)) {
                if (last != null) result.add(new Raw(point(line.getKey(), last), point(line.getKey(), at)));
                last = at;
            }
            if (result.size() > MAX_SEGMENTS) throw new IllegalArgumentException("Road intersections exceed their budget");
        }
        var order = Comparator.comparing(Raw::first, POINT_ORDER).thenComparing(Raw::second, POINT_ORDER);
        return new Split(result.stream().sorted(order).toList(), contacts.stream().sorted(order).toList());
    }
    private static int[] envelope(int[] seeds, List<List<Link>> adjacent) {
        int[] values = seeds.clone(); PriorityQueue<Visit> queue = new PriorityQueue<>(Comparator.comparingInt(Visit::height).thenComparingInt(Visit::index));
        for (int i = 0; i < values.length; i++) queue.add(new Visit(i, values[i]));
        while (!queue.isEmpty()) {
            Visit current = queue.remove(); if (current.height() != values[current.index()]) continue;
            for (Link link : adjacent.get(current.index())) {
                int next = current.height() + link.rise();
                if (next < values[link.to()]) { values[link.to()] = next; queue.add(new Visit(link.to(), next)); }
            }
        }
        return values;
    }

    /** Greatest native six-block city tiers no higher than the surveyed tiers
     * that fit this exact connected geometry. A feasible original assignment
     * is unchanged. Lowering propagates only through actual road constraints,
     * including annex-created shortcuts, before any foundation is frozen.
     * Each city can decrease at most eight times; every coordinate label is
     * bounded to the finite 144..240 half-block native tier range. */
    private static TreeMap<SiteKey, Integer> coherentCityGrades(List<Point> points, List<List<Link>> adjacent,
                                                              CitySitePlan geometry, Map<SiteKey, Integer> original) {
        var identities = List.copyOf(original.keySet()); Map<SiteKey, Integer> cityIndex = new HashMap<>();
        List<List<Integer>> cityPoints = new ArrayList<>(); int[] owners = new int[points.size()]; java.util.Arrays.fill(owners, -1);
        for (int i = 0; i < identities.size(); i++) { cityIndex.put(identities.get(i), i); cityPoints.add(new ArrayList<>()); }
        for (int i = 0; i < points.size(); i++) {
            var p = points.get(i); var city = geometry.cityAtChunk(p.x() >> 4, p.z() >> 4);
            if (city.isPresent()) {
                Integer owner = cityIndex.get(new SiteKey(city.get().countryId(), city.get().cityId()));
                if (owner != null) { owners[i] = owner; cityPoints.get(owner).add(i); }
            }
        }
        int count = points.size(), base = 144, maximum = 240;
        int[] labels = new int[count + identities.size()]; java.util.Arrays.fill(labels, Integer.MAX_VALUE);
        var queue = new PriorityQueue<Visit>(Comparator.comparingInt(Visit::height).thenComparingInt(Visit::index));
        for (int i = 0; i < identities.size(); i++) {
            int value = (original.get(identities.get(i)) + 1) * 2; labels[count + i] = value; queue.add(new Visit(count + i, value));
        }
        while (!queue.isEmpty()) {
            var at = queue.remove(); if (at.height() != labels[at.index()]) continue;
            if (at.index() >= count) {
                for (int index : cityPoints.get(at.index() - count)) if (at.height() < labels[index]) {
                    labels[index] = at.height(); queue.add(new Visit(index, at.height()));
                }
                continue;
            }
            int owner = owners[at.index()];
            if (owner >= 0) {
                int tier = base + Math.floorDiv(at.height() - base, 12) * 12;
                if (tier < labels[count + owner]) { labels[count + owner] = tier; queue.add(new Visit(count + owner, tier)); }
            }
            for (var link : adjacent.get(at.index())) {
                int next = at.height() + link.rise();
                if (next <= maximum && next < labels[link.to()]) { labels[link.to()] = next; queue.add(new Visit(link.to(), next)); }
            }
        }
        var result = new TreeMap<SiteKey, Integer>();
        for (int i = 0; i < identities.size(); i++) result.put(identities.get(i), labels[count + i] / 2 - 1);
        return result;
    }
    private static Selection selectSamples(List<Point> points, int[] pins) {
        for (int size = MIN_SURVEY_CELL; size <= 4_194_304; size *= 2) {
            Map<Long, Integer> selected = new HashMap<>();
            for (int i = 0; i < points.size(); i++) if (pins[i] == Integer.MIN_VALUE) {
                Point p = points.get(i); int x = Math.floorDiv(p.x(), size), z = Math.floorDiv(p.z(), size);
                long key = ((long) x << 32) | (z & 0xffffffffL); Integer prior = selected.get(key);
                if (prior == null || distanceToCellCenter(p, x, z, size) < distanceToCellCenter(points.get(prior), x, z, size)) selected.put(key, i);
            }
            if (selected.size() <= MAX_TERRAIN_SAMPLES) return new Selection(size, selected.values().stream().sorted().toList());
        }
        throw new IllegalStateException("Finite road geometry escaped its terrain stratification bound");
    }
    private static long distanceToCellCenter(Point p, int x, int z, int size) {
        long dx = p.x() - ((long) x * size + size / 2), dz = p.z() - ((long) z * size + size / 2); return dx * dx + dz * dz;
    }
    /** Nearest measured source by physical graph distance, with stable source
     * ordering at ties. The following grade envelope enforces every half-step
     * and exact fixed pin; chunk terrain decides bridges and tunnels later. */
    private static int[] interpolate(List<Integer> indices, List<SurveyPoint> samples, List<List<Link>> adjacent) {
        int size = adjacent.size(); int[] source = new int[size], desired = new int[size]; long[] distance = new long[size];
        java.util.Arrays.fill(source, Integer.MAX_VALUE); java.util.Arrays.fill(distance, Long.MAX_VALUE);
        java.util.Arrays.fill(desired, MIN_GRADE * 2);
        var pending = new PriorityQueue<SampleVisit>(Comparator.comparingLong(SampleVisit::distance).thenComparingInt(SampleVisit::source).thenComparingInt(SampleVisit::index));
        for (int i = 0; i < indices.size(); i++) { int index = indices.get(i); source[index] = i; distance[index] = 0; pending.add(new SampleVisit(index, 0, i)); }
        while (!pending.isEmpty()) {
            var at = pending.remove(); if (at.distance() != distance[at.index()] || at.source() != source[at.index()]) continue;
            for (var link : adjacent.get(at.index())) {
                long next = at.distance() + link.distance();
                if (next < distance[link.to()] || next == distance[link.to()] && at.source() < source[link.to()]) {
                    distance[link.to()] = next; source[link.to()] = at.source(); pending.add(new SampleVisit(link.to(), next, at.source()));
                }
            }
        }
        for (int i = 0; i < size; i++) if (source[i] != Integer.MAX_VALUE) {
            var sampled = samples.get(source[i]); desired[i] = Math.clamp(Math.max(sampled.oceanFloor(), sampled.surface() + 2), MIN_GRADE, MAX_GRADE) * 2;
        }
        return desired;
    }
    private static Map<Integer, List<Indexed>> freezeIndex(Map<Integer, List<Indexed>> source) {
        var result = new HashMap<Integer, List<Indexed>>();
        source.forEach((key, list) -> result.put(key, list.stream().sorted(Comparator.comparingInt(Indexed::minimum)).toList()));
        return Map.copyOf(result);
    }
    private static Indexed at(List<Indexed> list, int coordinate) {
        if (list == null) return null;
        int lo = 0, hi = list.size();
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (list.get(mid).minimum() <= coordinate) lo = mid + 1; else hi = mid; }
        if (lo > 0 && list.get(lo - 1).maximum() >= coordinate) return list.get(lo - 1);
        return null;
    }
    private static int firstJunction(List<Vertex> row, int x) {
        int lo = 0, hi = row.size();
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (row.get(mid).point().x() < x) lo = mid + 1; else hi = mid; }
        return lo;
    }
    private static boolean overlaps(List<Indexed> list, int minimum, int maximum) {
        if (list == null) return false;
        int lo = 0, hi = list.size();
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (list.get(mid).minimum() <= maximum) lo = mid + 1; else hi = mid; }
        return lo > 0 && list.get(lo - 1).maximum() >= minimum;
    }
    private static boolean onAny(Collection<Raw> sections, Point point) {
        for (Raw section : sections) if ((section.first().x() == section.second().x() ? point.x() == section.first().x() : point.z() == section.first().z())
                && point.x() >= Math.min(section.first().x(), section.second().x()) && point.x() <= Math.max(section.first().x(), section.second().x())
                && point.z() >= Math.min(section.first().z(), section.second().z()) && point.z() <= Math.max(section.first().z(), section.second().z())) return true;
        return false;
    }
    private static CitySitePlan.Site site(CitySitePlan geometry, SiteKey key) {
        return geometry.sites().stream().filter(s -> s.countryId() == key.countryId() && s.cityId() == key.cityId()).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown construction city"));
    }
    private static void addPath(List<Raw> raw, List<Point> path) { for (int i = 1; i < path.size(); i++) addRaw(raw, path.get(i - 1), path.get(i)); }
    private static void addRaw(List<Raw> raw, Point a, Point b) {
        if (a.equals(b)) return; requireAxis(a, b); raw.add(new Raw(a, b));
        if (raw.size() > MAX_RAW_SEGMENTS) throw new IllegalArgumentException("Too many source road segments");
    }
    private static List<Point> path(List<Point> points) {
        points = List.copyOf(points);
        if (points.size() < 2 || points.size() > MAX_PATH_POINTS) throw new IllegalArgumentException("Invalid access path length");
        for (int i = 1; i < points.size(); i++) requireAxis(points.get(i - 1), points.get(i));
        return points;
    }
    private static int varying(Line line, Point point) { return line.horizontal() ? point.x() : point.z(); }
    private static Point point(Line line, int varying) { return line.horizontal() ? new Point(varying, line.fixed()) : new Point(line.fixed(), varying); }
    private static int distance(Point a, Point b) { return Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()); }
    private static void requireAxis(Point a, Point b) {
        Objects.requireNonNull(a); Objects.requireNonNull(b);
        if (a.equals(b) || a.x() != b.x() && a.z() != b.z()) throw new IllegalArgumentException("Road path requires distinct orthogonal points");
    }
    private static void checkId(String id) { if (id == null || !id.matches("[a-zA-Z0-9_:/.-]{1,128}")) throw new IllegalArgumentException("Invalid road access identity"); }
    private static void digest(String digest) { if (digest == null || !digest.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid construction fingerprint"); }
}
