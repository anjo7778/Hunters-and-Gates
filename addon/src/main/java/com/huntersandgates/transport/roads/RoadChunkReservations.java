package com.huntersandgates.transport.roads;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Immutable, derived corridor intervals; never enumerates a road's length. */
final class RoadChunkReservations {
    private record Range(int minimum, int maximum) {}
    private final Map<Integer, List<Range>> rows, columns;

    private RoadChunkReservations(Map<Integer, List<Range>> rows, Map<Integer, List<Range>> columns) {
        this.rows = freeze(rows); this.columns = freeze(columns);
    }
    boolean contains(int chunkX, int chunkZ) {
        return contains(rows.get(chunkZ), chunkX) || contains(columns.get(chunkX), chunkZ);
    }
    private static boolean contains(List<Range> ranges, int coordinate) {
        if (ranges == null) return false;
        int lo = 0, hi = ranges.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (ranges.get(mid).minimum() <= coordinate) lo = mid + 1; else hi = mid;
        }
        return lo > 0 && ranges.get(lo - 1).maximum() >= coordinate;
    }
    private static Map<Integer, List<Range>> freeze(Map<Integer, List<Range>> source) {
        var result = new HashMap<Integer, List<Range>>();
        source.forEach((key, input) -> {
            var ordered = new ArrayList<>(input);
            ordered.sort(Comparator.comparingInt(Range::minimum).thenComparingInt(Range::maximum));
            var merged = new ArrayList<Range>();
            for (var next : ordered) {
                if (!merged.isEmpty() && next.minimum() <= (long) merged.getLast().maximum() + 1) {
                    var previous = merged.removeLast();
                    merged.add(new Range(previous.minimum(), Math.max(previous.maximum(), next.maximum())));
                } else merged.add(next);
            }
            result.put(key, List.copyOf(merged));
        });
        return Collections.unmodifiableMap(result);
    }
    static final class Builder {
        private final int padding;
        private final Map<Integer, List<Range>> rows = new HashMap<>(), columns = new HashMap<>();
        Builder(int padding) {
            if (padding < 0 || padding > 15) throw new IllegalArgumentException("Unbounded road shoulder");
            this.padding = padding;
        }
        void horizontal(int z, int minimumX, int maximumX) {
            add(rows, (long) z - padding, (long) z + padding, minimumX, maximumX);
        }
        void vertical(int x, int minimumZ, int maximumZ) {
            add(columns, (long) x - padding, (long) x + padding, minimumZ, maximumZ);
        }
        void junction(int x, int z) {
            add(rows, (long) z - padding, (long) z + padding, (long) x - padding, (long) x + padding);
        }
        private static void add(Map<Integer, List<Range>> index, long lowFixed, long highFixed, long low, long high) {
            if (low > high) throw new IllegalArgumentException("Inverted road interval");
            var range = new Range(Math.toIntExact(Math.floorDiv(low, 16)), Math.toIntExact(Math.floorDiv(high, 16)));
            int last = Math.toIntExact(Math.floorDiv(highFixed, 16));
            for (int key = Math.toIntExact(Math.floorDiv(lowFixed, 16)); key <= last; key++)
                index.computeIfAbsent(key, ignored -> new ArrayList<>()).add(range);
        }
        RoadChunkReservations build() { return new RoadChunkReservations(rows, columns); }
    }
}
