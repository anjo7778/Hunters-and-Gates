package com.huntersandgates.integration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Fixed-memory, server-thread-owned observations of disjoint integration work.
 * Not a whole-server TPS meter and never an authorization to skip gameplay. */
public final class IntegrationTickMetrics {
    public static final int WINDOW_TICKS = 120;
    public static final long SOFT_OBSERVATION_NANOS = 10_000_000L;

    public enum Domain {
        SOCIETY_GROWTH, LIFE, CIVIC, COMMERCE, CITY, TRANSPORT_LEDGER,
        WORKSHOPS, HISTORY, MONSTER_ECOLOGY, ROAD_FURNITURE,
        ROAD_TRAFFIC, VEHICLE_RECOVERY, NATIVE_NETWORK, NATIVE_JOURNEYS
    }
    private static final Domain[] DOMAINS = Domain.values();
    // One additional slot preserves the full completed window during current-tick writes.
    private static final int RING_SIZE = WINDOW_TICKS + 1;
    private final long[] ticks = new long[RING_SIZE];
    private final long[][] nanos = new long[RING_SIZE][DOMAINS.length];
    private final long[][] calls = new long[RING_SIZE][DOMAINS.length];
    private long latest = -1;

    public IntegrationTickMetrics() { Arrays.fill(ticks, -1); }

    public record DomainStats(Domain domain, int sampledTicks, long calls,
                              long meanNanos, long maxNanos) {}
    public record Snapshot(int sampledTicks, long latestTick, long meanNanos,
                           long maxNanos, int aboveSoftTarget, List<DomainStats> domains) {
        public Snapshot { domains = List.copyOf(domains); }
    }

    public void record(long tick, Domain domain, long durationNanos) {
        Objects.requireNonNull(domain);
        if (tick < 0 || durationNanos < 0) throw new IllegalArgumentException("Invalid measurement");
        // A server tick-counter reset/wrap cannot be combined with its old epoch.
        if (latest >= 0 && tick < latest) Arrays.fill(ticks, -1);
        latest = tick;
        int slot = (int) (tick % RING_SIZE), index = domain.ordinal();
        if (ticks[slot] != tick) {
            ticks[slot] = tick;
            Arrays.fill(nanos[slot], 0);
            Arrays.fill(calls[slot], 0);
        }
        nanos[slot][index] = add(nanos[slot][index], durationNanos);
        calls[slot][index] = add(calls[slot][index], 1);
    }

    /** Excludes the current partial tick and measurements older than the fixed window.
     * Missing domains/ticks are not interpreted as zero-cost observations. */
    public Snapshot snapshot(long currentTick) {
        if (currentTick < 0) throw new IllegalArgumentException("Invalid tick");
        int sampled = 0, above = 0;
        long last = -1, total = 0, max = 0;
        var sums = new long[DOMAINS.length];
        var maxima = new long[DOMAINS.length];
        var counts = new long[DOMAINS.length];
        var seen = new int[DOMAINS.length];
        if (latest <= currentTick) for (int slot = 0; slot < RING_SIZE; slot++) {
            long tick = ticks[slot];
            if (tick < 0 || tick >= currentTick || currentTick - tick > WINDOW_TICKS) continue;
            long thisTick = 0;
            for (int i = 0; i < DOMAINS.length; i++) {
                if (calls[slot][i] == 0) continue;
                seen[i]++;
                counts[i] = add(counts[i], calls[slot][i]);
                sums[i] = add(sums[i], nanos[slot][i]);
                maxima[i] = Math.max(maxima[i], nanos[slot][i]);
                thisTick = add(thisTick, nanos[slot][i]);
            }
            sampled++;
            last = Math.max(last, tick);
            total = add(total, thisTick);
            max = Math.max(max, thisTick);
            if (thisTick > SOFT_OBSERVATION_NANOS) above++;
        }
        var domains = new ArrayList<DomainStats>();
        for (int i = 0; i < DOMAINS.length; i++) if (seen[i] != 0)
            domains.add(new DomainStats(DOMAINS[i], seen[i], counts[i], sums[i] / seen[i], maxima[i]));
        return new Snapshot(sampled, last, sampled == 0 ? 0 : total / sampled, max, above, domains);
    }

    private static long add(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }
}
