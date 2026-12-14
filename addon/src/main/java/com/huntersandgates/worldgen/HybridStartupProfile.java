package com.huntersandgates.worldgen;

import java.lang.management.ManagementFactory;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Installed only by the dedicated construction probe. No retained world, sampler, terrain or
 * generation decisions. Workers count completed queries; the startup thread alone ends phases.
 * Query times overlap on the existing pool and must not be added to elapsed wall time.
 */
public final class HybridStartupProfile {
    public enum Query { PAIRED_COLUMN, WATER_COLUMN, BRIDGE_HEIGHT }
    private static final int MAX_COORDINATES = 65_536;
    private static final int MAX_PHASES = 48;
    private static volatile HybridStartupProfile current;
    private final Thread owner = Thread.currentThread();
    private final Consumer<Map<String,Object>> output;
    private final HashSet<Long> seen = new HashSet<>();
    private final java.lang.management.OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
    private long began, cpu, queries, repeats, unclassified, queryNs, peakNs, failed;
    private final long[] counts = new long[Query.values().length];
    private long hits, misses, roadHits, roadMisses;
    private int phases;
    private String name = "before_level_load";

    private HybridStartupProfile(Consumer<Map<String,Object>> output) {
        this.output = output;
        resetClock();
    }

    public static boolean installed() { return current != null; }

    public static synchronized void start(Consumer<Map<String,Object>> output) {
        if (current != null) throw new IllegalStateException("Startup profile already in progress");
        current = new HybridStartupProfile(java.util.Objects.requireNonNull(output));
    }

    public static void phase(String next) {
        phase(next, Map.of());
    }

    public static void phase(String next, Map<String,Object> detail) {
        var active = current;
        if (active != null && active.owner == Thread.currentThread()) active.advance(next, detail);
    }

    public static synchronized void finish(String result) {
        var active = current;
        if (active == null || active.owner != Thread.currentThread()) return;
        try { active.advance(result, Map.of()); }
        finally { current = null; }
    }

    public static void lookup(boolean road, boolean hit) {
        var active = current;
        if (active == null || active.owner != Thread.currentThread()) return;
        if (road) { if (hit) active.roadHits++; else active.roadMisses++; }
        else { if (hit) active.hits++; else active.misses++; }
    }

    public static <T> T measure(Query kind, int x, int z, Supplier<T> operation) {
        var active = current;
        if (active == null) return operation.get();
        long start = System.nanoTime();
        boolean ok = false;
        try {
            T value = operation.get();
            ok = true;
            return value;
        } finally {
            active.record(kind, x, z, System.nanoTime() - start, ok);
        }
    }

    private synchronized void record(Query kind, int x, int z, long elapsed, boolean ok) {
        long key = ((long)x << 32) | (z & 0xffffffffL);
        if (seen.size() < MAX_COORDINATES) {
            if (!seen.add(key)) repeats++;
        } else if (seen.contains(key)) repeats++;
        else unclassified++;
        counts[kind.ordinal()]++;
        queries++;
        queryNs += elapsed;
        peakNs = Math.max(peakNs, elapsed);
        if (!ok) failed++;
    }

    private long processCpu() {
        return os instanceof com.sun.management.OperatingSystemMXBean jvm ? jvm.getProcessCpuTime() : -1;
    }

    private void resetClock() {
        cpu = processCpu();
        began = System.nanoTime();
    }

    private synchronized void advance(String next, Map<String,Object> detail) {
        if (phases >= MAX_PHASES) return;
        var report = new LinkedHashMap<String,Object>();
        long wall = System.nanoTime() - began, nowCpu = processCpu();
        report.put("sequence", ++phases);
        report.put("phase", name);
        report.put("next", next);
        report.put("wall_ns", wall);
        report.put("process_cpu_ns", cpu < 0 || nowCpu < cpu ? -1L : nowCpu - cpu);
        report.put("heap_used_bytes", ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
        report.put("queries", queries);
        report.put("query_sum_ns", queryNs);
        report.put("query_peak_ns", peakNs);
        report.put("query_failures", failed);
        report.put("known_xz_cumulative", seen.size());
        report.put("repeat_xz", repeats);
        report.put("unclassified_xz", unclassified);
        report.put("city_cache_hits", hits);
        report.put("city_cache_misses", misses);
        report.put("road_cache_hits", roadHits);
        report.put("road_cache_misses", roadMisses);
        for (var kind : Query.values()) report.put(kind.name(), counts[kind.ordinal()]);
        report.put("detail", detail);
        report.put("phase_limit_reached", phases == MAX_PHASES);
        output.accept(java.util.Collections.unmodifiableMap(report));
        name = next;
        queries = repeats = unclassified = queryNs = peakNs = failed = 0;
        hits = misses = roadHits = roadMisses = 0;
        java.util.Arrays.fill(counts, 0);
        resetClock();
    }
}
