package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;

/** Immutable physical witnesses for one approved service index. Digest belongs in the
 * install receipt. Compare each candidate with all adjacent districts before staging. */
public final class PremisesProof {
    private static final Gson JSON = new Gson();
    public record Column(String support, String feet, boolean sidewalk, boolean reviewedUpperFloor) {
        public Column {
            CityLifeState.text(support, 512);
            CityLifeState.text(feet, 512);
        }
    }
    public record Counter(Position position, String support, String desk, String top) {
        public Counter {
            Objects.requireNonNull(position);
            CityLifeState.text(support, 512);
            CityLifeState.text(desk, 512);
            CityLifeState.text(top, 512);
        }
        public boolean matches(Site site, Counter observed) {
            return !site.kind().residential() && ImportedRoom.adjacent(site.destination(),position)
                    && equals(observed);
        }
    }

    private final ImportedPremises index;
    private final Map<Position,Column> columns;
    private final Map<Site,ImportedRoom> rooms;
    private final Map<Site,Counter> counters;
    private final String digest;

    public PremisesProof(ImportedPremises index, Map<Position,Column> columns,
                         Map<Site,ImportedRoom> rooms, Map<Site,Counter> counters) {
        this.index = Objects.requireNonNull(index);
        if (columns.size() > 256 * 128 || rooms.size() + counters.size() != index.sites().size())
            throw new IllegalArgumentException("Incomplete or surplus premises proof");
        this.columns = Map.copyOf(columns);
        this.rooms = Map.copyOf(rooms);
        this.counters = Map.copyOf(counters);
        var used = new HashSet<Position>();
        var desks = new HashSet<Position>();
        for (var site : index.sites().values()) {
            used.addAll(site.route());
            if (site.kind().residential()) {
                var room = this.rooms.get(site);
                if (room == null || !room.fits(site)) throw new IllegalArgumentException("Missing or misplaced room");
            } else {
                var desk = this.counters.get(site);
                if (desk == null || !ImportedRoom.adjacent(site.destination(),desk.position())
                        || !desks.add(desk.position())) throw new IllegalArgumentException("Missing or shared counter");
            }
        }
        if (!used.equals(this.columns.keySet()) || desks.stream().anyMatch(used::contains))
            throw new IllegalArgumentException("Route evidence mismatch");
        // Only a single contiguous climb may reuse a route column vertically. A gap,
        // a second route through that shaft or a counter above it still fails.
        var climbs = new HashMap<Position,Integer>();
        int flight = 0;
        for (var site : index.sites().values()) {
            Position last = null;
            for (var p : site.route()) {
                if (last != null && p.x()==last.x() && p.z()==last.z()) {
                    if (!ladder(p) || !ladder(last) || !columns.get(p).feet().equals(columns.get(last).feet())
                            || !columns.get(p.y()>last.y()?p:last).support().equals(columns.get(p).feet()))
                        throw new IllegalArgumentException("Unsupported vertical route");
                    if (!climbs.containsKey(last)) climbs.put(last,++flight);
                    if (climbs.putIfAbsent(p,climbs.get(last)) != null)
                        throw new IllegalArgumentException("Overlapping climbs");
                }
                last = p;
            }
        }
        for (var p : used)
            if (verticalConflict(p,used,climbs) || verticalConflict(p,desks)) throw new IllegalArgumentException("Route lacks headroom");
        for (var p : desks)
            if (verticalConflict(p,desks)) throw new IllegalArgumentException("Counters share support or headroom");
        checkVolumes(this);
        this.digest = calculate();
    }

    /** Canonical order avoids relying on map iteration. Hash structured records, including
     * the owner of each room and counter, so moving a valid witness changes the receipt. */
    private String calculate() {
        try {
            var hash = MessageDigest.getInstance("SHA-256");
            append(hash,"hg-premises-1");
            append(hash,index.encode());
            columns.keySet().stream().sorted(Comparator.comparingInt(Position::x)
                    .thenComparingInt(Position::y).thenComparingInt(Position::z)).forEach(p -> {
                append(hash,p);
                append(hash,columns.get(p));
            });
            index.sites().keySet().stream().sorted().forEach(id -> {
                var site = index.sites().get(id);
                append(hash,id);
                append(hash,site.kind().residential() ? rooms.get(site) : counters.get(site));
            });
            return HexFormat.of().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static void append(MessageDigest hash,Object value) {
        hash.update(JSON.toJson(value).getBytes(StandardCharsets.UTF_8));
        hash.update((byte)'\n');
    }

    boolean identifies(ImportedPremises district, Site site, Position position) {
        var counter = counters.get(site);
        return index.sameIndex(district) && counter != null && counter.position().equals(position);
    }

    public boolean matchesCounter(Site site, Counter observed) {
        Counter expected = counters.get(site);
        return expected != null && expected.matches(site,observed);
    }

    public String digest() { return digest; }
    public void verify(String installedDigest) {
        if (!digest.equals(installedDigest)) throw new IllegalArgumentException("Premises proof mismatch");
    }

    /**
     * Staging only. Check the complete district against independently retained single-site
     * proof digests keyed by stable facility ID. Each proof includes its original index.
     * The combined index and proof still need their own approval before installation.
     */
    public void verifySites(Map<String,String> reviewedDigests) {
        if (!index.sites().keySet().equals(reviewedDigests.keySet()))
            throw new IllegalArgumentException("District review coverage mismatch");
        index.sites().forEach((id,site) -> {
            var path = new HashMap<Position,Column>();
            for (var cell : site.route()) path.put(cell,columns.get(cell));
            var single = new PremisesProof(index.singleSite(id),path,
                    site.kind().residential() ? Map.of(site,rooms.get(site)) : Map.of(),
                    site.kind().residential() ? Map.of() : Map.of(site,counters.get(site)));
            if (!single.digest().equals(reviewedDigests.get(id)))
                throw new IllegalArgumentException("Site proof mismatch for " + id);
        });
    }

    /** Shared walls, ceilings and public sidewalks are allowed. Private volumes,
     * thresholds, dispatch cells and physical desks are exclusive in all three axes. */
    public void requireSeparate(PremisesProof other) {
        if (!index.infrastructure().equals(other.index.infrastructure()))
            throw new IllegalArgumentException("Different infrastructure");
        if (index.districtId().equals(other.index.districtId()))
            throw new IllegalArgumentException("Duplicate district identity");
        for (var p : columns.keySet()) {
            var shared = other.columns.get(p);
            if (shared != null && !shared.equals(columns.get(p)))
                throw new IllegalArgumentException("Conflicting route witnesses");
        }
        checkVolumes(other);
        other.checkVolumes(this);
    }

    // Both columns occupy support, feet and head. Equal feet may be shared public
    // pavement and are checked separately. An offset of three allows stacked floors.
    private boolean ladder(Position p) {
        return columns.get(p).feet().startsWith("minecraft:ladder[");
    }

    private static boolean verticalConflict(Position p, java.util.Set<Position> cells) {
        return verticalConflict(p,cells,Map.of());
    }

    private static boolean verticalConflict(Position p, java.util.Set<Position> cells, Map<Position,Integer> climbs) {
        for (int dy=-2; dy<=2; dy++) {
            if (dy == 0 || p.y()+dy < -63 || p.y()+dy > 318) continue;
            var neighbor = new Position(p.x(),p.y()+dy,p.z());
            if (cells.contains(neighbor) && (!climbs.containsKey(p) || !climbs.get(p).equals(climbs.get(neighbor))))
                return true;
        }
        return false;
    }

    private void checkVolumes(PremisesProof other) {
        for (var entry : rooms.entrySet()) {
            var room = entry.getValue();
            for (var candidate : other.rooms.entrySet()) {
                if (this == other && entry.getKey().equals(candidate.getKey())) continue;
                var neighbor = candidate.getValue();
                if (room.overlaps(neighbor)) throw new IllegalArgumentException("Overlapping private rooms");
            }
            for (var site : other.index.sites().values()) {
                if (this == other && entry.getKey().equals(site)) continue;
                for (var p : site.route()) {
                    if (room.intersectsColumn(p))
                        throw new IllegalArgumentException("Route enters another dwelling");
                }
            }
            for (var desk : other.counters.values())
                if (room.intersectsColumn(desk.position())) throw new IllegalArgumentException("Counter inside another dwelling");
        }
        if (this == other) return;
        for (var site : index.sites().values())
            if (other.columns.containsKey(site.destination())) throw new IllegalArgumentException("Shared service cell");
        var desks = new HashSet<Position>();
        for (var desk : other.counters.values()) desks.add(desk.position());
        for (var p : columns.keySet())
            if (verticalConflict(p,other.columns.keySet()) || verticalConflict(p,desks))
                throw new IllegalArgumentException("Cross-district headroom conflict");
        for (var desk : counters.values())
            if (desks.contains(desk.position()) || other.columns.containsKey(desk.position())
                    || verticalConflict(desk.position(),desks))
                throw new IllegalArgumentException("Counter conflict");
    }
}
