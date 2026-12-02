package com.huntersandgates.city.infrastructure;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Bounded ordering for native FEATURES origins whose mutable block reads and writes
 * both stay inside the origin's 3-by-3 chunk region. Native algorithms may also
 * read farther: the runtime must prepare their radius-eight CARVERS neighborhood
 * and serve those outer reads from immutable original terrain snapshots. Those
 * reads and immutable structure metadata do not create mutable dependency edges.
 *
 * <p>Two interacting origins are at Chebyshev distance at most two. Coloring chunks
 * by their coordinates modulo three gives nine phases, with no interaction between
 * different origins of the same phase. Every origin depends on all lower-phase
 * origins within that distance. An edge strictly lowers the phase, so a dependency
 * path has at most eight edges and cannot join an unbounded road or country graph.
 *
 * <p>The nine origins able to write a target chunk contain exactly one phase-eight
 * origin. All other eight roots are its direct dependencies, since their pairwise
 * distances are at most two. Their union closure therefore equals that one origin's
 * closure. Translation by a multiple of three preserves every edge. Exhausting the
 * nine origin residues gives closure sizes 1, 3, 6, 19, 27, 36, 73, 90 and 108;
 * consequently every target has exactly 108 writers in its dependency closure.
 * The coordinate-independent bounds below are checked by the accompanying tests.
 *
 * <p>This graph does not replace the existing atomic city-generation gate. A runtime
 * caller must enter that gate first and keep its canonical city writers separate.
 */
public final class ModernFeatureOrder {
    public static final String POLICY = "canonical_native_modern_features_v1";
    public static final int MUTABLE_RADIUS = 1;
    public static final int DEPENDENCY_RADIUS = 2 * MUTABLE_RADIUS;
    public static final int PERIOD = DEPENDENCY_RADIUS + 1;
    public static final int PHASE_COUNT = PERIOD * PERIOD;
    public static final int MAX_DEPENDENCY_DEPTH = PHASE_COUNT - 1;
    public static final int MAX_WRITERS_PER_TARGET = 108;
    public static final int MAX_TARGET_DISTANCE = MUTABLE_RADIUS + DEPENDENCY_RADIUS * MAX_DEPENDENCY_DEPTH;

    private ModernFeatureOrder() {}

    /** Negative coordinates have the same repeating nine-phase pattern. */
    public static int phase(int x, int z) {
        return Math.floorMod(z, PERIOD) * PERIOD + Math.floorMod(x, PERIOD);
    }

    /**
     * Every potentially interacting lower-phase origin, in phase, z, x order.
     * Coordinates are never wrapped or clipped: a required out-of-range origin
     * makes the request fail instead of silently removing a dependency.
     */
    public static List<Coordinate> dependencies(int x, int z) {
        int currentPhase = phase(x, z);
        if (currentPhase == 0) return List.of();
        var result = new ArrayList<Coordinate>();
        for (int dz = -DEPENDENCY_RADIUS; dz <= DEPENDENCY_RADIUS; dz++) {
            for (int dx = -DEPENDENCY_RADIUS; dx <= DEPENDENCY_RADIUS; dx++) {
                long neighborX = (long) x + dx;
                long neighborZ = (long) z + dz;
                int neighborPhase = Math.floorMod(neighborZ, PERIOD) * PERIOD + Math.floorMod(neighborX, PERIOD);
                if (neighborPhase < currentPhase) result.add(coordinate(neighborX, neighborZ));
            }
        }
        result.sort(null);
        return List.copyOf(result);
    }

    /** An origin and all of its transitive prerequisites, in a stable topological order. */
    public static List<Coordinate> closureForOrigin(int x, int z) {
        var origin = new Coordinate(x, z);
        var pending = new ArrayDeque<Coordinate>();
        var closure = new HashSet<Coordinate>();
        pending.add(origin);
        closure.add(origin);
        while (!pending.isEmpty()) {
            var current = pending.removeFirst();
            for (var dependency : dependencies(current.x(), current.z())) {
                if (closure.add(dependency)) {
                    if (closure.size() > MAX_WRITERS_PER_TARGET) {
                        throw new IllegalStateException("Modern feature dependency closure exceeds its fixed policy bound");
                    }
                    pending.addLast(dependency);
                }
            }
        }
        var ordered = new ArrayList<>(closure);
        ordered.sort(null);
        return List.copyOf(ordered);
    }

    /** The nine native origins whose mutable write regions include the target chunk. */
    public static List<Coordinate> incomingWriters(int x, int z) {
        var result = new ArrayList<Coordinate>(PHASE_COUNT);
        for (int dz = -MUTABLE_RADIUS; dz <= MUTABLE_RADIUS; dz++) {
            for (int dx = -MUTABLE_RADIUS; dx <= MUTABLE_RADIUS; dx++) {
                result.add(coordinate((long) x + dx, (long) z + dz));
            }
        }
        result.sort(null);
        return List.copyOf(result);
    }

    /** All writers required before the target's final FEATURES contents can be observed. */
    public static List<Coordinate> orderedWritersForTarget(int x, int z) {
        // Each residue occurs once in this 3-by-3 square. Its phase-eight origin
        // directly depends on all other roots, so no unbounded root union is needed.
        var lastWriter = incomingWriters(x, z).getLast();
        return closureForOrigin(lastWriter.x(), lastWriter.z());
    }

    private static Coordinate coordinate(long x, long z) {
        if (x < Integer.MIN_VALUE || x > Integer.MAX_VALUE || z < Integer.MIN_VALUE || z > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Modern feature dependency coordinate exceeds signed chunk bounds: " + x + "," + z);
        }
        return new Coordinate((int) x, (int) z);
    }

    /** Pure chunk coordinate; packing is compatible with the native signed chunk key. */
    public record Coordinate(int x, int z) implements Comparable<Coordinate> {
        public long key() { return (x & 0xffffffffL) | ((long) z << 32); }
        public int phase() { return ModernFeatureOrder.phase(x, z); }

        @Override
        public int compareTo(Coordinate other) {
            int comparison = Integer.compare(phase(), other.phase());
            if (comparison == 0) comparison = Integer.compare(z, other.z);
            if (comparison == 0) comparison = Integer.compare(x, other.x);
            return comparison;
        }
    }
}
