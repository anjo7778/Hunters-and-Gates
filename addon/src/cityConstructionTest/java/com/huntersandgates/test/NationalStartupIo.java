package com.huntersandgates.test;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import jdk.jfr.consumer.RecordingStream;

/**
 * Disposable server probes only. Bucket observed JDK file operations by completion time,
 * not callback arrival. The recording stays private to the JVM. No filenames or URLs
 * enter the report. File events do not include mmap, OS page faults or GPU transfers.
 */
public final class NationalStartupIo {
    private static final int LIMIT = 49;
    private static final int TICK_LIMIT = 32768;
    private static volatile NationalStartupIo current;
    private static final AtomicBoolean unavailable = new AtomicBoolean();
    private final Path dataset;
    private final RecordingStream events = new RecordingStream();
    // The JFR clock and the wall clock can disagree even on one JVM.
    @jdk.jfr.Name("huntersgates.NationalBoundary")
    @jdk.jfr.StackTrace(false)
    public static final class Boundary extends jdk.jfr.Event { int index; }
    private int ioPhase;
    private final List<String> phases = new ArrayList<>();
    private final List<Bucket> counts = new ArrayList<>();
    private final long[] ticks = new long[TICK_LIMIT];
    private int samples, dropped;
    private final Set<String> failures = ConcurrentHashMap.newKeySet();
    // Only JFR's single consumer thread touches this bounded lookup. Avoid resolving a Path
    // on every byte when the same tile decoder issues a long stream of adjacent reads.
    private final Map<String,Boolean> datasetPaths = new LinkedHashMap<>(128,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,Boolean> e) { return size()>128; }
    };
    private boolean inDataset(String name) {
        return name != null && datasetPaths.computeIfAbsent(name,
                n -> Path.of(n).toAbsolutePath().normalize().startsWith(dataset));
    }
    private long preTick;

    private static final class Bucket {
        long reads, writes, readBytes, writeBytes, readNs, writeNs, requests, finishes, received;
        Map<String,Long> fields() {
            return Map.of("dataset_reads",reads,"dataset_writes",writes,
                    "dataset_read_bytes",readBytes,"dataset_write_bytes",writeBytes,
                    "dataset_read_sum_ns",readNs,"dataset_write_sum_ns",writeNs,
                    "tellus_requests_started",requests,"tellus_requests_finished",finishes,
                    "tellus_reported_bytes",received);
        }
    }

    private NationalStartupIo(Path cache) {
        dataset = cache.toAbsolutePath().normalize();
        events.setMaxSize(32L << 20);
        events.setOrdered(true);
        events.enable(Boundary.class).withoutThreshold().withoutStackTrace();
        events.onEvent("huntersgates.NationalBoundary", e -> {
            synchronized (this) {
                if (e.getInt("index") != ++ioPhase) failures.add("phase_sequence");
            }
        });
        events.setReuse(true);
        events.onError(error -> failures.add("stream_error"));
        events.enable("jdk.DataLoss").withoutStackTrace();
        events.onEvent("jdk.DataLoss", e -> failures.add("jfr_data_loss"));
        for (String event : List.of("jdk.FileRead", "jdk.FileWrite")) {
            boolean read = event.equals("jdk.FileRead");
            events.enable(event).withoutThreshold().withoutStackTrace();
            events.onEvent(event, e -> {
                String name = e.getString("path");
                if (!inDataset(name)) return;
                file(read, Math.max(0,e.getLong(read ? "bytesRead" : "bytesWritten")),
                        e.getDuration().toNanos());
            });
        }
        counts.add(new Bucket());
    }

    static void start(Path cache) {
        if (current != null) throw new IllegalStateException("Overlapping startup profiles");
        NationalStartupIo recorder;
        try {
            recorder = new NationalStartupIo(cache);
        } catch (RuntimeException | LinkageError failure) {
            unavailable.set(true);
            return;
        }
        try {
            recorder.events.startAsync();
            current = recorder;
        } catch (RuntimeException | LinkageError failure) {
            unavailable.set(true);
            recorder.events.close();
        }
    }

    private synchronized void file(boolean read, long bytes, long elapsed) {
        if (ioPhase >= counts.size()) { failures.add("outside_phase"); return; }
        Bucket slot = counts.get(ioPhase);
        if (read) { slot.reads++; slot.readBytes += bytes; slot.readNs += elapsed; }
        else { slot.writes++; slot.writeBytes += bytes; slot.writeNs += elapsed; }
    }

    public static void download(boolean start, boolean finish, int bytes) {
        var instance = current;
        if (instance == null) return;
        synchronized (instance) {
            var slot = instance.counts.getLast();
            if (start) slot.requests++;
            if (finish) slot.finishes++;
            if (bytes > 0) slot.received += bytes;
        }
    }

    static void boundary(String phase) {
        var instance = current;
        if (instance == null) return;
        synchronized (instance) {
            if (instance.phases.size() >= LIMIT) { instance.failures.add("phase_limit"); return; }
            instance.phases.add(phase);
            instance.counts.add(new Bucket());
            Boundary event = new Boundary();
            event.index = instance.phases.size();
            event.commit();
        }
    }

    static void tickStart() {
        if (current != null) current.preTick = System.nanoTime();
    }

    static void tickEnd() {
        var instance = current;
        if (instance == null || instance.preTick == 0) return;
        long elapsed = System.nanoTime() - instance.preTick;
        instance.preTick = 0;
        if (instance.samples < TICK_LIMIT) instance.ticks[instance.samples++] = elapsed;
        else instance.dropped++;
    }

    static Map<String,Object> stop() {
        var instance = current;
        if (instance == null) return unavailable.getAndSet(false)
                ? Map.of("complete",false,"failure","recorder_unavailable") : Map.of();
        boundary("physical_construction");
        current = null;
        // Never let a stalled diagnostic consumer strand a server shutdown.
        var drain = new FutureTask<>(() -> {
            try (var stream = instance.events) {
                if (!stream.stop()) instance.failures.add("stop_failed");
            }
            return instance.report();
        });
        Thread.ofPlatform().daemon().name("HG-geographic-recording-drain").start(drain);
        try {
            return drain.get(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException failure) {
            // The full profile is rejected below. Keep the original construction result.
        }
        drain.cancel(true);
        return Map.of("complete",false,"failure","recorder_drain_incomplete");
    }

    private synchronized Map<String,Object> report() {
        if (phases.size()!=ioPhase) failures.add("phase_count");
        if (dropped!=0) failures.add("tick_limit");
        var observations = new ArrayList<Map<String,Object>>();
        for (int i = 0; i < phases.size(); i++) {
            observations.add(Map.of("sequence",i+1,"phase",phases.get(i),"io",counts.get(i).fields()));
        }
        return Map.of("scope","JFR dataset file events including EOF, Tellus reporter callbacks only",
                "phases", observations, "complete", failures.isEmpty() && dropped == 0 && phases.size() == ioPhase,
                "faults",failures.stream().sorted().toList(),"recorded_boundaries",ioPhase,
                "server_tick_pre_to_probe_post_ns", Arrays.copyOf(ticks,samples),
                "unrecorded_ticks",dropped);
    }
}
