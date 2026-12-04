package com.huntersandgates.worldgen;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernFeatureOrder.Coordinate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Bounded, server-thread-owned work queue for a future local FEATURES driver.
 * An origin request and a final target request intentionally have different
 * closures. Actual holder retention, durable evidence, journal transactions,
 * native execution and future publication remain the responsibility of the
 * native driver. This class does not acquire tickets or enable worldgen.
 */
public final class LivingLocalSchedule {
    public static final int POLICY = 1;
    public static final int MAX_DEMANDS = 8;
    public static final int MAX_ORIGINS = MAX_DEMANDS * ModernFeatureOrder.MAX_WRITERS_PER_TARGET;
    public enum Kind { ORIGIN, FINAL_TARGET }
    public enum Admission { ACCEPTED, ALREADY_PENDING, BACKPRESSURE }
    public record Demand(Kind kind, Coordinate coordinate) {
        public Demand { Objects.requireNonNull(kind); Objects.requireNonNull(coordinate); }
    }
    public record Counts(int demands, int origins, int outstanding, boolean active, boolean failed) {}

    /** Unforgeable identity for the single active origin; not a terrain write permit. */
    public static final class Claim {
        private final Coordinate origin;
        private Claim(Coordinate origin) { this.origin = origin; }
        public Coordinate origin() { return origin; }
    }
    private static final class Entry {
        private int references;
        private boolean durable;
        private Entry(boolean durable) { this.durable = durable; }
    }
    private final Thread owner = Thread.currentThread();
    private final Map<Demand, List<Coordinate>> demands = new LinkedHashMap<>();
    private final TreeMap<Coordinate, Entry> origins = new TreeMap<>();
    private Claim active;
    private boolean probing, failed;

    /**
     * A trusted probe must establish a previously durably committed writer
     * from the exact native storage/receipt authority, not a dirty flag or
     * a pending save. Unknown/uncommitted origins return false. The driver
     * must quarantine ambiguous or unreadable evidence instead of returning
     * false for a partially modified chunk. No queue state changes if probing
     * throws or reveals a durable writer without its durable prerequisites.
     */
    public Admission admit(Demand demand, Predicate<Coordinate> alreadyDurable) {
        requireUsable();
        Objects.requireNonNull(demand);
        Objects.requireNonNull(alreadyDurable);
        if (demands.containsKey(demand)) return Admission.ALREADY_PENDING;
        if (demands.size() == MAX_DEMANDS) return Admission.BACKPRESSURE;
        var p = demand.coordinate();
        var closure = demand.kind() == Kind.ORIGIN
                ? ModernFeatureOrder.closureForOrigin(p.x(), p.z())
                : ModernFeatureOrder.orderedWritersForTarget(p.x(), p.z());
        var additions = new HashMap<Coordinate, Entry>();
        probing = true;
        try {
            for (var c : closure) if (!origins.containsKey(c))
                additions.put(c, new Entry(alreadyDurable.test(c)));
        } finally { probing = false; }
        if (origins.size() + additions.size() > MAX_ORIGINS)
            return Admission.BACKPRESSURE;
        for (var c : closure) {
            Entry e = origins.get(c);
            if (e == null) e = additions.get(c);
            if (!e.durable) continue;
            for (var d : ModernFeatureOrder.dependencies(c.x(), c.z())) {
                Entry dependency = origins.get(d);
                if (dependency == null) dependency = additions.get(d);
                if (dependency == null || !dependency.durable)
                    throw new IllegalStateException("Saved writer has an unresolved lower-phase dependency: " + c);
            }
        }
        origins.putAll(additions);
        for (var c : closure) origins.get(c).references++;
        demands.put(demand, closure);
        return Admission.ACCEPTED;
    }

    /** Stable topological choice; the crash marker permits only one writer globally. */
    public Optional<Claim> claimNext() {
        requireUsable();
        if (active != null) return Optional.empty();
        for (var row : origins.entrySet()) {
            if (row.getValue().durable) continue;
            var c = row.getKey();
            for (var d : ModernFeatureOrder.dependencies(c.x(), c.z())) {
                Entry dependency = origins.get(d);
                if (dependency == null || !dependency.durable)
                    throw new IllegalStateException("Native prerequisite is not durably committed: " + d);
            }
            active = new Claim(c);
            return Optional.of(active);
        }
        return Optional.empty();
    }

    /** Called by the native owner ONLY after the exact journaled transaction commits. */
    public void committed(Claim claim) {
        requireClaim(claim);
        origins.get(claim.origin()).durable = true;
        active = null;
    }

    /** A failed writer permanently closes this session to additional work/publication. */
    public void failed(Claim claim) {
        requireClaim(claim);
        failed = true;
        active = null;
    }

    /**
     * Return only completely durable demands. Their shared coordinate claims
     * remain referenced until the last requesting demand is collected. The
     * native driver must publish results before releasing actual holder tickets.
     */
    public List<Demand> collectReady() {
        requireUsable();
        var ready = new ArrayList<Demand>();
        var iterator = demands.entrySet().iterator();
        while (iterator.hasNext()) {
            var row = iterator.next();
            if (!row.getValue().stream().allMatch(c -> origins.get(c).durable)) continue;
            ready.add(row.getKey());
            for (var c : row.getValue()) {
                var entry = origins.get(c);
                if (--entry.references == 0) origins.remove(c);
            }
            iterator.remove();
        }
        return List.copyOf(ready);
    }

    public Counts counts() {
        requireOwner();
        int outstanding = (int) origins.values().stream().filter(e -> !e.durable).count();
        return new Counts(demands.size(), origins.size(), outstanding, active != null, failed);
    }

    // The native completion owner validates identity before acquiring holders
    // or executing a write, not only after expensive persistence has happened.
    void requireClaim(Claim claim) {
        requireUsable();
        if (claim == null || claim != active) throw new IllegalStateException("Stale or foreign native writer claim");
    }
    private void requireOwner() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Native schedule requires owning server thread");
    }
    private void requireUsable() {
        requireOwner();
        if (failed || probing) throw new IllegalStateException("Local generation session failed or is validating durable evidence");
    }
}
