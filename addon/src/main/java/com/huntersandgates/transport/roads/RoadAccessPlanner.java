package com.huntersandgates.transport.roads;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Bounded deterministic driveways routed around the complete facility reservation ledger. */
public final class RoadAccessPlanner {
    public static final int CELL = 4, MAX_VISITS = 32_768, MAX_MASK_CELLS = 3_000_000, MAX_GOALS = 16;
    public record HarborRejection(SiteKey city, String id, String detail) {}
    public record Assessment(List<RoadConstructionPlan.AccessSpur> access, List<HarborRejection> rejected) {
        public Assessment { access = List.copyOf(access); rejected = List.copyOf(rejected); }
    }
    public static final class HarborAccessException extends IllegalArgumentException {
        private final List<HarborRejection> rejected;
        private HarborAccessException(List<HarborRejection> rejected) {
            super("Harbors lack a safe physical access route: " + rejected); this.rejected = List.copyOf(rejected);
        }
        public List<HarborRejection> rejected() { return rejected; }
    }
    private record Segment(Point a, Point b) {}
    private record Goal(Point road, Point cell, long distance) {}
    private record Visit(Point point, int cost, int estimate) {}
    private record Step(Point previous, int cost) {}
    private static final Comparator<Point> ORDER = Comparator.comparingInt(Point::z).thenComparingInt(Point::x);
    private RoadAccessPlanner() {}

    public static List<RoadConstructionPlan.AccessSpur> create(RoadNetworkPlan roads,
                                                              List<RoadConstructionPlan.LocalStreet> localStreets,
                                                              InfrastructurePlan infrastructure, List<Country> countries) {
        var assessed = assess(roads, localStreets, infrastructure, countries);
        if (!assessed.rejected().isEmpty()) throw new HarborAccessException(assessed.rejected());
        return assessed.access();
    }
    /** The original surveyed tier range keeps harbor geometry independent of
     * the later pre-freeze annex grade correction. */
    public static List<RoadConstructionPlan.AccessSpur> create(RoadNetworkPlan roads,
                                                              List<RoadConstructionPlan.LocalStreet> localStreets,
                                                              InfrastructurePlan infrastructure, List<Country> countries,
                                                              CityTerrainSurvey.Result terrain) {
        var assessed = assess(roads, localStreets, infrastructure, countries, terrain);
        if (!assessed.rejected().isEmpty()) throw new HarborAccessException(assessed.rejected());
        return assessed.access();
    }
    /** A pre-freeze admission pass gathers every unsuitable harbor without
     * publishing or silently dropping a requested constructed route. */
    public static Assessment assess(RoadNetworkPlan roads, List<RoadConstructionPlan.LocalStreet> localStreets,
                                    InfrastructurePlan infrastructure, List<Country> countries) {
        int minimum = infrastructure.facilities().stream().filter(f -> f.kind() != FacilityKind.PORT && f.kind() != FacilityKind.ISLAND_ESTATE).mapToInt(InfrastructurePlan.Facility::groundY).min().orElse(71);
        int maximum = infrastructure.facilities().stream().filter(f -> f.kind() != FacilityKind.PORT && f.kind() != FacilityKind.ISLAND_ESTATE).mapToInt(InfrastructurePlan.Facility::groundY).max().orElse(71);
        return assess(roads, localStreets, infrastructure, countries, minimum, maximum, geographicCoastalGrades(countries, infrastructure.facilities().stream().filter(f->f.kind()!=FacilityKind.PORT&&f.kind()!=FacilityKind.ISLAND_ESTATE).map(f->new SiteGrade(f.site(),f.groundY())).distinct().toList()));
    }
    public static Assessment assess(RoadNetworkPlan roads, List<RoadConstructionPlan.LocalStreet> localStreets,
                                    InfrastructurePlan infrastructure, List<Country> countries, CityTerrainSurvey.Result terrain) {
        int minimum = terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted).mapToInt(RoadConstructionPlan::initialCityGrade).min().orElse(71);
        int maximum = terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted).mapToInt(RoadConstructionPlan::initialCityGrade).max().orElse(71);
        return assess(roads, localStreets, infrastructure, countries, minimum, maximum, geographicCoastalGrades(countries, terrain.decisions().stream().filter(CityTerrainSurvey.Decision::admitted).map(d->new SiteGrade(new SiteKey(d.countryId(),d.cityId()),RoadConstructionPlan.initialCityGrade(d))).toList()));
    }
    private static Assessment assess(RoadNetworkPlan roads, List<RoadConstructionPlan.LocalStreet> localStreets,
                                     InfrastructurePlan infrastructure, List<Country> countries, int minimumGrade, int maximumGrade, java.util.Map<SiteKey,CoastalGrades> scopedGrades) {
        if (!roads.fingerprint().equals(infrastructure.roadFingerprint())) throw new IllegalArgumentException("Access geometry belongs to another graph");
        SegmentIndex network = new SegmentIndex(), original = new SegmentIndex();
        for (var edge : roads.edges()) for (int i = 1; i < edge.waypoints().size(); i++) {
            var segment = new Segment(edge.waypoints().get(i - 1), edge.waypoints().get(i)); network.add(segment); original.add(segment);
        }
        for (var street : localStreets) { var segment = new Segment(street.first(), street.second()); network.add(segment); original.add(segment); }
        Set<Long> blocked = new HashSet<>(), ordinaryBlocked = new HashSet<>(); int padding = RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER;
        for (var facility : infrastructure.facilities()) {
            var box = facility.footprint();
            mask(blocked, box, padding);
            // Reserve the harbor's approach before the other driveways. A short
            // high-level shortcut through this buffer would destroy its low ramp.
            mask(ordinaryBlocked, box, facility.kind() == FacilityKind.PORT ? 96 : padding);
        }
        var geometry = CitySitePlan.of(infrastructure.seed(), countries);
        List<RoadConstructionPlan.AccessSpur> result = new ArrayList<>();
        List<HarborRejection> rejected = new ArrayList<>();
        for (var facility : infrastructure.facilities().stream().filter(f->f.kind()!=FacilityKind.ISLAND_ESTATE).sorted(Comparator
                .comparing((InfrastructurePlan.Facility f) -> f.kind() == FacilityKind.PORT).thenComparing(InfrastructurePlan.Facility::id)).toList()) {
            boolean coastal = facility.kind() == FacilityKind.PORT; Set<Long> obstacles = coastal ? blocked : ordinaryBlocked;
            try {
            Bounds bounds = countries.stream().filter(c -> c.id() == facility.countryId()).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Facility belongs to an unknown country")).bounds();
            var doorway = facility.entrance(); Point entrance = new Point(doorway.getX(), doorway.getZ());
            Point approach = new Point(entrance.x() + facility.facing().getStepX() * (padding + 5),
                    entrance.z() + facility.facing().getStepZ() * (padding + 5));
            Point start = new Point(Math.floorDiv(approach.x() + CELL / 2, CELL) * CELL, Math.floorDiv(approach.z() + CELL / 2, CELL) * CELL);
            if (obstacles.contains(key(start))) throw new IllegalArgumentException("Facility entrance lacks road-width approach clearance: " + facility.id());
            List<Goal> goals = List.of();
            for (int radius : new int[]{2, 4, 8}) {
                goals = goals(start, (coastal ? original : network).near(start, radius), obstacles, infrastructure, bounds);
                if (!goals.isEmpty()) break;
            }
            if (goals.isEmpty()) throw new IllegalArgumentException("No clear major-road endpoint for " + facility.id());
            var path = search(start, goals, obstacles, bounds, coastal && infrastructure.nationalPerimeter());
            if (path == null) throw new IllegalArgumentException("No bounded safe access route for " + facility.id());
            List<Point> all = new ArrayList<>(path);
            // Search returns road -> grid start. Close the few-block alignment
            // gap outside the building, then enter along its declared normal.
            appendAxis(all, approach); appendAxis(all, entrance);
            List<Point> compact = compress(all);
            if (coastal) {
                var grades=scopedGrades.getOrDefault(facility.site(),new CoastalGrades(minimumGrade,maximumGrade));
                compact = coastalRamp(compact, infrastructure, facility, bounds, geometry, network, grades.minimum(), grades.maximum());
            }
            validateClearance(compact, infrastructure, facility);
            var spur = new RoadConstructionPlan.AccessSpur(facility.id(), facility.site(), entrance, facility.groundY(), compact);
            result.add(spur);
            // Completed driveways can share a corridor. They never become a
            // second graph owner: every span is folded into the same road plan.
            for (int i = 1; i < compact.size(); i++) network.add(new Segment(compact.get(i - 1), compact.get(i)));
            } catch (IllegalArgumentException unsafe) {
                if (!coastal) throw unsafe;
                rejected.add(new HarborRejection(facility.site(), facility.id(), unsafe.getMessage()));
            }
        }
        return new Assessment(result, rejected);
    }

    record SiteGrade(SiteKey site,int y){}
    record CoastalGrades(int minimum,int maximum){}
    /** Existing rectangular saves retain their global policy. Geographic coasts use only their own landmass. */
    static java.util.Map<SiteKey,CoastalGrades> geographicCoastalGrades(List<Country> countries,List<SiteGrade> source){
        var result=new java.util.HashMap<SiteKey,CoastalGrades>();
        for(var country:countries){
            var reference=country.geography();if(reference==null)continue;var projection=reference.projection();
            var components=new java.util.HashMap<Integer,Integer>();
            for(var city:country.cities())components.put(city.id(),reference.region().componentContaining(projection.longitude(city.x()),projection.latitude(city.z())));
            for(var city:country.cities()){
                int component=components.get(city.id());if(component<0)throw new IllegalArgumentException("Geographic city lacks its admitted land component");
                var grades=source.stream().filter(g->g.site().countryId()==country.id()&&components.getOrDefault(g.site().cityId(),-1)==component).mapToInt(SiteGrade::y).summaryStatistics();
                if(grades.getCount()>0)result.put(new SiteKey(country.id(),city.id()),new CoastalGrades(grades.getMin(),grades.getMax()));
            }
        }
        return java.util.Map.copyOf(result);
    }

    private static void mask(Set<Long> blocked, InfrastructurePlan.Footprint box, int padding) {
        int minX = Math.toIntExact(Math.ceilDiv(box.minX() - padding, CELL)) * CELL;
        int minZ = Math.toIntExact(Math.ceilDiv(box.minZ() - padding, CELL)) * CELL;
        for (int z = minZ; z <= box.maxZ() + padding; z += CELL) for (int x = minX; x <= box.maxX() + padding; x += CELL) {
            blocked.add(key(x, z));
            if (blocked.size() > MAX_MASK_CELLS) throw new IllegalArgumentException("Facility access mask exceeds its bounded area");
        }
    }

    /** Lengthen a low harbor's approach before fixing any grade. Other roads and
     * city footprints are conservatively treated as high-grade contacts. */
    private static List<Point> coastalRamp(List<Point> direct, InfrastructurePlan plan, InfrastructurePlan.Facility port,
                                           Bounds bounds, CitySitePlan geometry, SegmentIndex network, int minimumGrade, int maximumGrade) {
        int required = 2 * Math.max(Math.abs(minimumGrade - port.groundY()), Math.abs(maximumGrade - port.groundY()));
        List<Segment> nearby = network.near(direct.getLast(), 3);
        List<List<Point>> candidates = new ArrayList<>(); candidates.add(direct);
        Point door = direct.getLast(), road = direct.getFirst();
        int nx = port.facing().getStepX(), nz = port.facing().getStepZ(), tx = -nz, tz = nx;
        int roadV = (road.x() - door.x()) * nx + (road.z() - door.z()) * nz;
        int half = (nx == 0 ? port.footprint().width() : port.footprint().depth()) / 2;
        int depth = nx == 0 ? port.footprint().depth() : port.footprint().width();
        // A broad switchback can use the protected harbor ring while retaining
        // a separate entry and exit. This supplies real ramp length even when a
        // high city is geographically close to sea level.
        for (int offset : new int[]{32, 48, 64, 80}) for (int side : new int[]{-1, 1}) for (int front : new int[]{24, 32}) {
            int first = side * (half + offset), other = -first, back = -depth - offset;
            if (roadV < front + 16) continue;
            candidates.add(compress(List.of(road,
                    relative(door, tx, tz, nx, nz, first, roadV), relative(door, tx, tz, nx, nz, first, back),
                    relative(door, tx, tz, nx, nz, other, back), relative(door, tx, tz, nx, nz, other, front),
                    relative(door, tx, tz, nx, nz, 0, front), door)));
        }
        for (int i = 1; i < direct.size(); i++) {
            Point a = direct.get(i - 1), b = direct.get(i);
            if (distance(a, b) < 24) continue;
            for (int offset = 32; offset <= 640; offset += 32) for (int sign : new int[]{-1, 1}) {
                int dx = a.x() == b.x() ? offset * sign : 0, dz = a.z() == b.z() ? offset * sign : 0;
                var detour = new ArrayList<>(direct.subList(0, i));
                detour.add(new Point(a.x() + dx, a.z() + dz)); detour.add(new Point(b.x() + dx, b.z() + dz));
                detour.addAll(direct.subList(i, direct.size())); candidates.add(compress(detour));
            }
        }
        candidates.sort(Comparator.<List<Point>>comparingInt(RoadAccessPlanner::length).thenComparing(Object::toString));
        for (var candidate : candidates) {
            if (candidate.stream().anyMatch(p -> !within(p, bounds)) || !simple(candidate) || !approachesOutside(candidate, port)) continue;
            boolean clear = true;
            for (int i = 1; i < candidate.size(); i++) if (!clear(candidate.get(i - 1), candidate.get(i), plan,
                    i == candidate.size() - 1 ? port.id() : null)) { clear = false; break; }
            if (clear && availableRise(candidate, nearby, geometry) >= required) return candidate;
        }
        throw new IllegalArgumentException("No bounded grade-safe harbor ramp for " + port.id());
    }
    private static Point relative(Point origin, int tx, int tz, int nx, int nz, int u, int v) {
        return new Point(origin.x() + tx * u + nx * v, origin.z() + tz * u + nz * v);
    }
    private static int length(List<Point> points) {
        int distance = 0; for (int i = 1; i < points.size(); i++) distance += distance(points.get(i - 1), points.get(i)); return distance;
    }
    private static boolean simple(List<Point> points) {
        int padding = 2 * (RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER);
        for (int i = 1; i < points.size(); i++) for (int j = i + 2; j < points.size(); j++) {
            Point a = points.get(i - 1), b = points.get(i), c = points.get(j - 1), d = points.get(j);
            if (Math.min(a.x(), b.x()) <= Math.max(c.x(), d.x()) + padding && Math.max(a.x(), b.x()) >= Math.min(c.x(), d.x()) - padding
                    && Math.min(a.z(), b.z()) <= Math.max(c.z(), d.z()) + padding && Math.max(a.z(), b.z()) >= Math.min(c.z(), d.z()) - padding) return false;
        }
        return true;
    }
    private static int availableRise(List<Point> path, List<Segment> roads, CitySitePlan cities) {
        int capacity = 0, padding = 2 * (RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER);
        for (int i = path.size() - 1; i > 0; i--) {
            Point a = path.get(i - 1), b = path.get(i); int contact = -1;
            for (var road : roads) contact = Math.max(contact, contact(a, b, Math.min(road.a().x(), road.b().x()) - padding,
                    Math.min(road.a().z(), road.b().z()) - padding, Math.max(road.a().x(), road.b().x()) + padding, Math.max(road.a().z(), road.b().z()) + padding));
            for (var city : cities.sites()) contact = Math.max(contact, contact(a, b, city.minChunkX() * 16 - padding,
                    city.minChunkZ() * 16 - padding, city.maxChunkX() * 16 + 15 + padding, city.maxChunkZ() * 16 + 15 + padding));
            int from = contact < 0 ? 0 : contact;
            Point start = new Point(a.x() + Integer.signum(b.x() - a.x()) * from, a.z() + Integer.signum(b.z() - a.z()) * from);
            capacity += segmentRise(start, b);
            if (contact >= 0) return capacity;
        }
        return capacity;
    }
    private static int contact(Point a, Point b, int minX, int minZ, int maxX, int maxZ) {
        boolean horizontal = a.z() == b.z(); int fixed = horizontal ? a.z() : a.x();
        if (fixed < (horizontal ? minZ : minX) || fixed > (horizontal ? maxZ : maxX)) return -1;
        int first = horizontal ? a.x() : a.z(), last = horizontal ? b.x() : b.z();
        int low = Math.max(Math.min(first, last), horizontal ? minX : minZ), high = Math.min(Math.max(first, last), horizontal ? maxX : maxZ);
        if (low > high) return -1;
        return Math.abs((last > first ? high : low) - first);
    }
    private static int segmentRise(Point a, Point b) {
        boolean h = a.z() == b.z(); int min = Math.min(h ? a.x() : a.z(), h ? b.x() : b.z()), max = Math.max(h ? a.x() : a.z(), h ? b.x() : b.z());
        int total = 0, prior = min;
        for (int at = (Math.floorDiv(min, RoadConstructionPlan.SAMPLE_INTERVAL) + 1) * RoadConstructionPlan.SAMPLE_INTERVAL; at < max; at += RoadConstructionPlan.SAMPLE_INTERVAL) {
            total += 2 * (Math.max(0, at - prior - 2 * RoadConstructionPlan.APRON) / 8); prior = at;
        }
        return total + 2 * (Math.max(0, max - prior - 2 * RoadConstructionPlan.APRON) / 8);
    }

    private static List<Goal> goals(Point start, List<Segment> network, Set<Long> blocked, InfrastructurePlan infrastructure, Bounds bounds) {
        Map<Point, Goal> nearest = new HashMap<>();
        for (Segment segment : network) {
            Point target = segment.a().x() == segment.b().x()
                    ? new Point(segment.a().x(), Math.clamp(start.z(), Math.min(segment.a().z(), segment.b().z()), Math.max(segment.a().z(), segment.b().z())))
                    : new Point(Math.clamp(start.x(), Math.min(segment.a().x(), segment.b().x()), Math.max(segment.a().x(), segment.b().x())), segment.a().z());
            Point cell = new Point(Math.floorDiv(target.x() + CELL / 2, CELL) * CELL, Math.floorDiv(target.z() + CELL / 2, CELL) * CELL);
            if (!within(cell, bounds) || !within(target, bounds) || blocked.contains(key(cell)) || !clear(cell, target, infrastructure, null)) continue;
            long distance = distance(start, cell) + distance(cell, target);
            nearest.putIfAbsent(target, new Goal(target, cell, distance));
        }
        return nearest.values().stream().sorted(Comparator.comparingLong(Goal::distance).thenComparing(Goal::road, ORDER)).limit(MAX_GOALS).toList();
    }
    private static List<Point> search(Point start, List<Goal> goals, Set<Long> blocked, Bounds bounds, boolean nationalHarbor) {
        // Diagonal coast-to-street trips can have more equally short grid cells than the
        // entire visit budget. For new national harbors break equal A* scores toward
        // the goal. Preserve the original tie order on saved layouts and other spurs.
        Comparator<Visit> costOrder = Comparator.comparingInt(Visit::cost);
        PriorityQueue<Visit> pending = new PriorityQueue<>(Comparator.comparingInt(Visit::estimate)
                .thenComparing(nationalHarbor ? costOrder.reversed() : costOrder).thenComparing(Visit::point, ORDER));
        Map<Point, Step> visited = new HashMap<>(); visited.put(start, new Step(null, 0)); pending.add(new Visit(start, 0, heuristic(start, goals)));
        int expanded = 0;
        while (!pending.isEmpty()) {
            Visit current = pending.remove(); if (visited.get(current.point()).cost() != current.cost()) continue;
            Goal found = goals.stream().filter(g -> g.cell().equals(current.point())).findFirst().orElse(null);
            if (found != null) {
                List<Point> reverse = new ArrayList<>(); reverse.add(found.road());
                appendAxis(reverse, found.cell()); Point cursor = current.point();
                while (!cursor.equals(start)) { cursor = visited.get(cursor).previous(); reverse.add(cursor); }
                return compress(reverse);
            }
            if (++expanded > MAX_VISITS) return null;
            for (int[] delta : new int[][]{{0, -CELL}, {-CELL, 0}, {CELL, 0}, {0, CELL}}) {
                int x = current.point().x() + delta[0], z = current.point().z() + delta[1];
                if (Math.abs((long) x) > 2_000_000 || Math.abs((long) z) > 2_000_000 || blocked.contains(key(x, z))) continue;
                Point next = new Point(x, z); if (!within(next, bounds)) continue; int cost = current.cost() + CELL;
                Step known = visited.get(next);
                if (known == null || cost < known.cost()) {
                    visited.put(next, new Step(current.point(), cost)); pending.add(new Visit(next, cost, cost + heuristic(next, goals)));
                }
            }
        }
        return null;
    }
    private static int heuristic(Point point, List<Goal> goals) { return goals.stream().mapToInt(g -> distance(point, g.cell())).min().orElseThrow(); }
    private static void appendAxis(List<Point> list, Point target) {
        Point last = list.getLast();
        if (last.x() != target.x() && last.z() != target.z()) list.add(new Point(target.x(), last.z()));
        if (!list.getLast().equals(target)) list.add(target);
    }
    private static List<Point> compress(List<Point> source) {
        List<Point> result = new ArrayList<>();
        for (Point point : source) {
            if (!result.isEmpty() && result.getLast().equals(point)) continue;
            while (result.size() >= 2) {
                Point a = result.get(result.size() - 2), b = result.getLast();
                if (a.x() == b.x() && b.x() == point.x() || a.z() == b.z() && b.z() == point.z()) result.removeLast(); else break;
            }
            result.add(point);
        }
        return List.copyOf(result);
    }
    private static void validateClearance(List<Point> points, InfrastructurePlan plan, InfrastructurePlan.Facility owner) {
        if (!approachesOutside(points, owner)) throw new IllegalArgumentException("Road must approach its declared entrance from outside: " + owner.id());
        for (int i = 1; i < points.size(); i++) if (!clear(points.get(i - 1), points.get(i), plan, i == points.size() - 1 ? owner.id() : null))
            throw new IllegalArgumentException("Road access clips a reserved building away from its entrance: " + owner.id());
    }
    private static boolean approachesOutside(List<Point> points, InfrastructurePlan.Facility owner) {
        var entrance = owner.entrance(); Point last = points.get(points.size() - 2);
        if (last.x() - entrance.getX() != 0 && owner.facing().getStepX() == 0
                || last.z() - entrance.getZ() != 0 && owner.facing().getStepZ() == 0
                || (last.x() - entrance.getX()) * owner.facing().getStepX() + (last.z() - entrance.getZ()) * owner.facing().getStepZ() <= 0)
            return false;
        return true;
    }
    private static boolean clear(Point a, Point b, InfrastructurePlan plan, String exempt) {
        int padding = RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER;
        Set<String> seen = new HashSet<>();
        for (int z = Math.floorDiv(Math.min(a.z(), b.z()) - padding, 16); z <= Math.floorDiv(Math.max(a.z(), b.z()) + padding, 16); z++)
            for (int x = Math.floorDiv(Math.min(a.x(), b.x()) - padding, 16); x <= Math.floorDiv(Math.max(a.x(), b.x()) + padding, 16); x++)
                for (var facility : plan.atChunk(x, z)) {
                    if (!seen.add(facility.id()) || facility.id().equals(exempt)) continue; var box = facility.footprint();
                    if (Math.min(a.x(), b.x()) <= box.maxX() + padding && Math.max(a.x(), b.x()) >= box.minX() - padding
                            && Math.min(a.z(), b.z()) <= box.maxZ() + padding && Math.max(a.z(), b.z()) >= box.minZ() - padding) return false;
        }
        return true;
    }
    private static int distance(Point a, Point b) { return Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()); }
    private static boolean within(Point point, Bounds bounds) {
        int padding = RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER;
        return point.x() >= bounds.minX() + padding && point.z() >= bounds.minZ() + padding
                && point.x() < bounds.maxX() - padding && point.z() < bounds.maxZ() - padding;
    }
    private static long key(Point point) { return key(point.x(), point.z()); }
    private static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }
    /** Long national corridors are indexed sparsely; each driveway only examines its local region. */
    private static final class SegmentIndex {
        private static final int SIZE = 512, MAX_ENTRIES = 1_048_576;
        private final Map<Long, List<Segment>> cells = new HashMap<>();
        private int entries;
        void add(Segment segment) {
            for (int z = Math.floorDiv(Math.min(segment.a().z(), segment.b().z()), SIZE); z <= Math.floorDiv(Math.max(segment.a().z(), segment.b().z()), SIZE); z++)
                for (int x = Math.floorDiv(Math.min(segment.a().x(), segment.b().x()), SIZE); x <= Math.floorDiv(Math.max(segment.a().x(), segment.b().x()), SIZE); x++) {
                    if (++entries > MAX_ENTRIES) throw new IllegalArgumentException("Road access index exceeded its bounded size");
                    cells.computeIfAbsent(key(x, z), ignored -> new ArrayList<>()).add(segment);
                }
        }
        List<Segment> near(Point point, int radius) {
            int cx = Math.floorDiv(point.x(), SIZE), cz = Math.floorDiv(point.z(), SIZE); Set<Segment> result = new HashSet<>();
            for (int z = cz - radius; z <= cz + radius; z++) for (int x = cx - radius; x <= cx + radius; x++) result.addAll(cells.getOrDefault(key(x, z), List.of()));
            return result.stream().sorted(Comparator.comparing(Segment::a, ORDER).thenComparing(Segment::b, ORDER)).toList();
        }
    }
}
