package com.huntersandgates.transport.roads;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;

/** Frozen, bounded signs and controlled crossings on the physical road registry.
 * Every post remains in an already reserved shoulder; carriageways stay clear. */
public final class RoadFurniturePlan {
    public static final int POLICY = 1, MAX_SIGNALS = 3456, MAX_SIGNS = 16384, MAX_SIGNS_PER_CHUNK = 32;
    private static final Comparator<Point> ORDER = Comparator.comparingInt(Point::z).thenComparingInt(Point::x);
    public record Head(Point point, int groundY, Direction approach) {
        public Head {
            if (point == null || groundY < 63 || groundY > 191 || approach == null || !approach.getAxis().isHorizontal())
                throw new IllegalArgumentException("Invalid physical signal head");
        }
        public boolean eastWest() { return approach.getAxis() == Direction.Axis.X; }
    }
    public record Signal(Point junction, int groundY, List<Head> heads) {
        public Signal {
            heads = List.copyOf(heads);
            if (junction == null || groundY < 63 || groundY > 191 || heads.size() < 3 || heads.size() > 4
                    || heads.stream().map(Head::approach).distinct().count() != heads.size()) throw new IllegalArgumentException("Invalid controlled junction");
        }
    }
    public record Sign(String id, Point point, int y, Direction facing, List<String> lines) {
        public Sign {
            lines = List.copyOf(lines);
            if (id == null || !id.matches("[a-zA-Z0-9_:/.-]{1,160}") || point == null || y < 64 || y > 200
                    || facing == null || !facing.getAxis().isHorizontal() || lines.size() != 4
                    || lines.stream().anyMatch(s -> s == null || s.length() > 24 || s.codePoints().anyMatch(Character::isISOControl)))
                throw new IllegalArgumentException("Invalid native road sign");
        }
    }
    public record Snapshot(int policy, String road, String infrastructure, Map<String, String> labels,
                           List<Signal> signals, List<Sign> signs, String fingerprint) {
        public Snapshot {
            labels = Map.copyOf(labels); signals = List.copyOf(signals); signs = List.copyOf(signs);
            if (policy != POLICY || !digest(road) || !digest(infrastructure) || labels.size() > 320
                    || signals.size() > MAX_SIGNALS || signs.size() > MAX_SIGNS || fingerprint == null || !fingerprint.isEmpty() && !digest(fingerprint))
                throw new IllegalArgumentException("Invalid road furniture policy or bound");
            labels.forEach((key, value) -> {
                if (!key.matches("(?:country/[0-9]{1,2}|city/[0-9]{1,2}/[0-9])")) throw new IllegalArgumentException("Invalid frozen road label identity");
                CountryModel.name(value);
            });
        }
    }
    private final Snapshot snapshot;
    private final Map<Long, List<Signal>> near;
    private final Map<Long, List<Head>> heads;
    private final Map<Long, List<Sign>> signs;
    private RoadFurniturePlan(Snapshot snapshot) {
        if (!fingerprint(snapshot).equals(snapshot.fingerprint())) throw new IllegalArgumentException("Road furniture digest changed");
        this.snapshot = snapshot;
        Map<Long, List<Signal>> near = new HashMap<>(); Map<Long, List<Head>> heads = new HashMap<>(); Map<Long, List<Sign>> signs = new HashMap<>();
        for (var signal : snapshot.signals()) {
            for (int x = (signal.junction().x() - 24) >> 4; x <= (signal.junction().x() + 24) >> 4; x++)
                for (int z = (signal.junction().z() - 24) >> 4; z <= (signal.junction().z() + 24) >> 4; z++)
                    near.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new ArrayList<>()).add(signal);
            for (var head : signal.heads()) heads.computeIfAbsent(key(head.point()), ignored -> new ArrayList<>()).add(head);
        }
        for (var sign : snapshot.signs()) {
            var chunk = signs.computeIfAbsent(key(sign.point()), ignored -> new ArrayList<>()); chunk.add(sign);
            if (chunk.size() > MAX_SIGNS_PER_CHUNK) throw new IllegalArgumentException("Too many road signs in one generation chunk");
        }
        this.near = freeze(near); this.heads = freeze(heads); this.signs = freeze(signs);
    }
    public Snapshot snapshot() { return snapshot; }
    public String fingerprint() { return snapshot.fingerprint(); }
    public List<Signal> signals() { return snapshot.signals(); }
    public List<Signal> near(int chunkX, int chunkZ) { return near.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of()); }
    public List<Head> heads(int chunkX, int chunkZ) { return heads.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of()); }
    public List<Sign> signs(int chunkX, int chunkZ) { return signs.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of()); }

    public static RoadFurniturePlan create(RoadConstructionPlan road, InfrastructurePlan infrastructure, RoadNetworkPlan logical, List<Country> countries) {
        Map<String, String> labels = new TreeMap<>();
        for (var country : countries) {
            labels.put("country/" + country.id(), country.name());
            for (var city : country.cities()) labels.put("city/" + country.id() + "/" + city.id(), city.name());
        }
        return create(road, infrastructure, logical, countries, labels);
    }
    public static RoadFurniturePlan restore(Snapshot frozen, RoadConstructionPlan road, InfrastructurePlan infrastructure, RoadNetworkPlan logical, List<Country> countries) {
        if (!frozen.road().equals(road.fingerprint()) || !frozen.infrastructure().equals(infrastructure.fingerprint()))
            throw new IllegalArgumentException("Road furniture belongs to different physical reservations");
        var rebuilt = create(road, infrastructure, logical, countries, frozen.labels());
        if (!frozen.equals(rebuilt.snapshot())) throw new IllegalArgumentException("Noncanonical saved road furniture");
        return rebuilt;
    }
    private static RoadFurniturePlan create(RoadConstructionPlan road, InfrastructurePlan infrastructure, RoadNetworkPlan logical,
                                            List<Country> countries, Map<String, String> labels) {
        if (!logical.fingerprint().equals(road.snapshot().graph()) || !infrastructure.roadFingerprint().equals(logical.fingerprint()))
            throw new IllegalArgumentException("Road furniture requires the same authoritative graph");
        Set<String> requiredLabels = new HashSet<>(); Map<SiteKey, Point> centers = new TreeMap<>();
        for (var country : countries) {
            requiredLabels.add("country/" + country.id());
            for (var city : country.cities()) { requiredLabels.add("city/" + country.id() + "/" + city.id()); centers.put(new SiteKey(country.id(), city.id()), new Point(city.x(), city.z())); }
        }
        if (!requiredLabels.equals(labels.keySet())) throw new IllegalArgumentException("Frozen road labels lost a country or city");
        Map<Point, Set<Direction>> arms = new HashMap<>();
        for (var span : road.spans()) {
            Point a = road.vertices().get(span.from()).point(), b = road.vertices().get(span.to()).point();
            arms.computeIfAbsent(a, ignored -> new HashSet<>()).add(direction(a, b)); arms.computeIfAbsent(b, ignored -> new HashSet<>()).add(direction(b, a));
        }
        Map<SiteKey, List<Point>> candidates = new TreeMap<>();
        for (var entry : arms.entrySet()) if (entry.getValue().size() >= 3) {
            Point p = entry.getKey(); SiteKey site = null; long nearest = 768L * 768;
            for (var country : countries) if (country.bounds().contains(p.x(), p.z())) for (var city : country.cities()) {
                long distance = squared(p, new Point(city.x(), city.z()));
                if (distance < nearest) { nearest = distance; site = new SiteKey(country.id(), city.id()); }
            }
            if (site != null) candidates.computeIfAbsent(site, ignored -> new ArrayList<>()).add(p);
        }
        List<Signal> signals = new ArrayList<>(); List<Sign> signs = new ArrayList<>(); Set<Point> occupied = new HashSet<>();
        Map<Long, List<Point>> signalCells = new HashMap<>();
        for (var entry : candidates.entrySet()) {
            Point center = centers.get(entry.getKey()); int accepted = 0;
            var ordered = entry.getValue().stream().sorted(Comparator.<Point>comparingInt(p -> -arms.get(p).size())
                    .thenComparingLong(p -> squared(p, center)).thenComparing(ORDER)).toList();
            for (Point junction : ordered) {
                if (accepted >= 12 || closeSignal(junction, signalCells)) continue;
                var floor = road.surface(junction.x(), junction.z()).orElseThrow(); if (floor.slab()) continue;
                List<Head> heads = new ArrayList<>(); boolean safe = true;
                for (var approach : arms.get(junction).stream().sorted().toList()) {
                    Point end = offset(junction, approach, 18, 0), pole = offset(junction, approach, 12, 7);
                    var surface = road.surface(pole.x(), pole.z());
                    if (!road.coversCenterline(junction, end) || surface.isEmpty() || !surface.get().shoulder() || surface.get().halfY() != floor.halfY()
                            || !infrastructure.atChunk(pole.x() >> 4, pole.z() >> 4).isEmpty()) { safe = false; break; }
                    for (int across = -6; across <= 6 && safe; across++) for (int along = 9; along <= 11; along++) {
                        Point at = offset(junction, approach, along, across); var paint = road.surface(at.x(), at.z());
                        if (paint.isEmpty() || paint.get().halfY() != floor.halfY() || paint.get().shoulder()) { safe = false; break; }
                    }
                    heads.add(new Head(pole, floor.floorY(), approach));
                }
                if (!safe) continue;
                signals.add(new Signal(junction, floor.floorY(), heads)); accepted++;
                signalCells.computeIfAbsent(cell(junction), ignored -> new ArrayList<>()).add(junction); heads.forEach(h -> occupied.add(h.point()));
                var first = heads.getFirst();
                signs.add(new Sign("junction/" + junction.x() + "/" + junction.z(), first.point(), first.groundY() + 6, first.approach().getOpposite(),
                        List.of(shorten(labels.get("city/" + entry.getKey().countryId() + "/" + entry.getKey().cityId())),
                                "Avenue " + Math.floorDiv(junction.z(), 16), "Street " + Math.floorDiv(junction.x(), 16), "Cross on WHITE")));
            }
        }
        Map<String, RoadConstructionPlan.AccessSpur> access = new HashMap<>(); road.snapshot().access().forEach(a -> access.put(a.id(), a));
        for (var facility : infrastructure.facilities()) {
            if(facility.kind()==com.huntersandgates.city.infrastructure.FacilityKind.ISLAND_ESTATE)continue; // An offshore helipad has no mainland driveway sign.
            var spur = access.get(facility.id()); if (spur == null) throw new IllegalArgumentException("Address lacks a physical driveway");
            Sign sign = address(road, infrastructure, facility, spur, occupied);
            if (sign == null) throw new IllegalArgumentException("Address lacks a safe reserved sign position: " + facility.id());
            signs.add(sign); occupied.add(sign.point());
        }
        for (var edge : logical.edges()) if (edge.kind() == RoadNetworkPlan.EdgeKind.BORDER_CROSSING) {
            var first = logical.nodes().stream().filter(n -> n.id().equals(edge.from())).findFirst().orElseThrow();
            var second = logical.nodes().stream().filter(n -> n.id().equals(edge.to())).findFirst().orElseThrow();
            addBorder(signs, occupied, road, first.point(), direction(second.point(), first.point()), second.countryId(), labels, edge.id() + "/first");
            addBorder(signs, occupied, road, second.point(), direction(first.point(), second.point()), first.countryId(), labels, edge.id() + "/second");
        }
        signals.sort(Comparator.comparing(Signal::junction, ORDER)); signs.sort(Comparator.comparing(Sign::id));
        var unsigned = new Snapshot(POLICY, road.fingerprint(), infrastructure.fingerprint(), labels, signals, signs, "");
        var signed = new Snapshot(POLICY, unsigned.road(), unsigned.infrastructure(), unsigned.labels(), unsigned.signals(), unsigned.signs(), fingerprint(unsigned));
        return new RoadFurniturePlan(signed);
    }
    private static Sign address(RoadConstructionPlan road, InfrastructurePlan infrastructure, InfrastructurePlan.Facility facility,
                                RoadConstructionPlan.AccessSpur access, Set<Point> occupied) {
        var path = access.waypoints();
        for (int i = path.size() - 1; i > 0; i--) {
            Point doorSide = path.get(i), roadSide = path.get(i - 1); Direction out = direction(doorSide, roadSide);
            int length = Math.abs(roadSide.x() - doorSide.x()) + Math.abs(roadSide.z() - doorSide.z());
            var distances = new java.util.LinkedHashSet<Integer>();
            for (int along : new int[]{12, 16, 20, 24, 8, 28, 32, 48, 64}) if (along <= length) distances.add(along);
            for (int along = 1; along <= Math.min(length, 64); along++) distances.add(along);
            for (int along : distances) for (int side = 7; side <= 64; side++) for (int sign : new int[]{1, -1}) {
                    int lateral = side * sign;
                    Point at = offset(doorSide, out, along, lateral); var surface = road.surface(at.x(), at.z());
                    if (occupied.contains(at) || surface.isEmpty() || !surface.get().shoulder()
                            || infrastructure.atChunk(at.x() >> 4, at.z() >> 4).stream().anyMatch(f -> f.footprint().contains(at.x(), at.z()))) continue;
                    String street = facility.kind().label() + " Way";
                    return new Sign("address/" + facility.id(), at, surface.get().floorY() + 3, out,
                            List.of(shorten(facility.kind().label()), (1 + Math.floorMod(facility.id().hashCode(), 998)) + " " + shorten(street, 17),
                                    "District " + facility.cityId(), "Entrance " + out.getOpposite().getName().toUpperCase(java.util.Locale.ROOT)));
                }
        }
        return null;
    }
    private static void addBorder(List<Sign> signs, Set<Point> occupied, RoadConstructionPlan road, Point boundary, Direction out,
                                  int destination, Map<String, String> labels, String id) {
        for (Direction approach : new Direction[]{out, out.getClockWise(), out.getCounterClockWise()})
            for (int distance : new int[]{16, 24, 32, 8}) for (int side : new int[]{7, -7}) {
            if (!road.coversCenterline(boundary, offset(boundary, approach, distance, 0))) continue;
            Point at = offset(boundary, approach, distance, side); var surface = road.surface(at.x(), at.z());
            if (surface.isEmpty() || !surface.get().shoulder() || occupied.contains(at)) continue;
            signs.add(new Sign("border/" + id, at, surface.get().floorY() + 3, approach,
                    List.of("Border checkpoint", shorten(labels.get("country/" + destination)), "Keep lane / slow", "National crossing")));
            occupied.add(at); return;
        }
        throw new IllegalArgumentException("A national border lacks a physical checkpoint sign");
    }
    public static Point offset(Point p, Direction out, int along, int across) {
        return new Point(p.x() + out.getStepX() * along - out.getStepZ() * across,
                p.z() + out.getStepZ() * along + out.getStepX() * across);
    }
    private static Direction direction(Point from, Point to) {
        if (from.x() == to.x()) return to.z() > from.z() ? Direction.SOUTH : Direction.NORTH;
        if (from.z() == to.z()) return to.x() > from.x() ? Direction.EAST : Direction.WEST;
        throw new IllegalArgumentException("Road furniture requires an axis-aligned approach");
    }
    private static boolean closeSignal(Point p, Map<Long, List<Point>> cells) {
        int cx = Math.floorDiv(p.x(), 64), cz = Math.floorDiv(p.z(), 64);
        for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++)
            for (Point prior : cells.getOrDefault(((long) x << 32) | (z & 0xffffffffL), List.of())) if (squared(p, prior) < 48L * 48) return true;
        return false;
    }
    private static long squared(Point a, Point b) { long dx = (long) a.x() - b.x(), dz = (long) a.z() - b.z(); return dx * dx + dz * dz; }
    private static long cell(Point p) { return ((long) Math.floorDiv(p.x(), 64) << 32) | (Math.floorDiv(p.z(), 64) & 0xffffffffL); }
    private static long key(Point p) { return ChunkPos.asLong(p.x() >> 4, p.z() >> 4); }
    private static <T> Map<Long, List<T>> freeze(Map<Long, List<T>> source) { Map<Long, List<T>> result = new HashMap<>(); source.forEach((k, v) -> result.put(k, List.copyOf(v))); return Map.copyOf(result); }
    private static String shorten(String value) { return shorten(value, 22); }
    private static String shorten(String value, int length) { return value.length() <= length ? value : value.substring(0, length - 1) + "."; }
    public static String fingerprint(Snapshot snapshot) {
        StringBuilder value = new StringBuilder("huntersgates:road-furniture:1\n").append(snapshot.road()).append('\n').append(snapshot.infrastructure()).append('\n');
        new TreeMap<>(snapshot.labels()).forEach((key, label) -> value.append(key).append('=').append(label).append('\n'));
        snapshot.signals().forEach(signal -> value.append("signal:").append(signal).append('\n'));
        snapshot.signs().forEach(sign -> value.append("sign:").append(sign).append('\n'));
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toString().getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static boolean digest(String value) { return value != null && value.matches("[0-9a-f]{64}"); }
}
