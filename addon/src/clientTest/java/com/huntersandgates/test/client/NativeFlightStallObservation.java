package com.huntersandgates.test.client;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

/** Branch-only observation of the actual AIR passenger's server progress.
 * The daemon receives immutable scalar facts. It never holds a world/player,
 * asks for chunks, drives a native clock, or participates in a fixture deadline.
 * This source set is excluded from the production addon. */
public final class NativeFlightStallObservation {
    private static final long STALL_NANOS = 5_000_000_000L;
    private static final long POLL_NANOS = 250_000_000L;
    private static final int MAX_SESSIONS = 4, MAX_SAMPLES = 32;
    private static final int MAX_CANDIDATES = 128, MAX_EXTRA_THREADS = 4, MAX_FRAMES = 32;
    private static final int MAX_RECORD_CHARS = 16_384, MAX_FILE_BYTES = 262_144;
    private static final int SUMMARY_RESERVE = 8_192;
    private static final Object FILE_LOCK = new Object();
    private static final Object CONTROL = new Object();
    private static final AtomicInteger CAPTURES = new AtomicInteger();
    private static volatile Path output;
    private static volatile Session active;
    private static int sessions, fileBytes;
    private static boolean fileInitialized, abandoned;

    private NativeFlightStallObservation() {}

    /** Called on the render thread, before the disposable native world opens. */
    static void arm(Path directory) {
        if (!Boolean.getBoolean("huntersgates.modernSmoke")) return;
        synchronized (CONTROL) {
            if (output == null && !abandoned) output = directory.resolve("diagnostic-native-flight-stalls.txt");
        }
    }

    /** Called only after the existing exact paid native boarding assertions. */
    static void begin(String journey, String ticket, long vehicle, long tick) {
        final Session session, prior;
        synchronized (CONTROL) {
            if (output == null || abandoned || sessions >= MAX_SESSIONS) return;
            prior = active;
            session = new Session(++sessions, journey, ticket, vehicle, tick);
            active = session;
        }
        stop(prior, "next_flight");
        // Failure may stop this session before start(); its daemon then writes
        // its terminal receipt and exits. No queued boarding can re-arm it.
        session.monitor.start();
    }

    /** The existing tick HEAD hook publishes the actual server-thread identity. */
    static void tickStarting(long tick, long atNanos) {
        Session session = active;
        if (session == null) return;
        Heartbeat prior = session.heartbeat;
        session.heartbeat = new Heartbeat(Thread.currentThread().threadId(), tick,
                "inside_tick", atNanos, prior.lastCompletedTick(), prior.lastCompletedAt());
    }

    /** Same native RETURN timestamp already measured by ModernRuntimeCostProbe. */
    static void tickFinished(long tick, long atNanos) {
        Session session = active;
        if (session == null) return;
        session.heartbeat = new Heartbeat(Thread.currentThread().threadId(), tick,
                "between_ticks", atNanos, tick, atNanos);
    }

    /** Already-read movement facts; no mutable native object crosses threads. */
    static void position(long tick, long nativeMillis, double x, double y, double z,
            double headX, double headY, double headZ) {
        Session session = active;
        if (session != null) session.position = new Position(tick, nativeMillis,
                System.nanoTime(), x, y, z, headX, headY, headZ);
    }

    static void arrived(String ticket, long vehicle) {
        final Session session;
        synchronized (CONTROL) {
            session = active;
            if (session == null || session.vehicle != vehicle || !session.ticket.equals(ticket)) return;
            active = null;
        }
        stop(session, "native_arrived");
    }

    /** Failure teardown is terminal even if an earlier server callback is queued. */
    static void abandon() {
        final Session session;
        synchronized (CONTROL) {
            abandoned = true;
            session = active;
            active = null;
        }
        stop(session, "fixture_failure_cleanup");
    }

    private static void stop(Session session, String reason) {
        if (session == null) return;
        session.lifecycle = new Lifecycle(false, reason);
        LockSupport.unpark(session.monitor);
    }

    private static int reserveCapture() {
        for (;;) {
            int used = CAPTURES.get();
            if (used >= MAX_SAMPLES) return -1;
            if (CAPTURES.compareAndSet(used, used + 1)) return used + 1;
        }
    }

    private record Lifecycle(boolean running, String endReason) {}
    private record Heartbeat(long threadId, long tick, String phase, long atNanos,
            long lastCompletedTick, long lastCompletedAt) {}
    private record Position(long tick, long nativeMillis, long atNanos,
            double x, double y, double z, double headX, double headY, double headZ) {}

    private static final class Session {
        final int index;
        final String journey, ticket;
        final long vehicle, startedAt = System.nanoTime();
        final Thread monitor;
        volatile Heartbeat heartbeat;
        volatile Position position;
        volatile Lifecycle lifecycle = new Lifecycle(true, "unfinished");
        int sampled, retained, dropped, errors;
        long nextSampleAt;

        Session(int index, String journey, String ticket, long vehicle, long tick) {
            this.index = index; this.journey = symbol(journey); this.ticket = symbol(ticket); this.vehicle = vehicle;
            heartbeat = new Heartbeat(Thread.currentThread().threadId(), tick, "entry", startedAt, -1, 0);
            monitor = new Thread(this::monitor, "HuntersGates-native-flight-stall-observer");
            monitor.setDaemon(true);
        }

        void monitor() {
            write("\nHG_NATIVE_FLIGHT_SESSION_BEGIN session=" + index + " recorded_at=" + Instant.now()
                    + " journey=" + journey + " ticket=" + ticket + " native_vehicle=" + vehicle + "\n", true);
            while (lifecycle.running()) {
                long now = System.nanoTime();
                Heartbeat observed = heartbeat;
                if (now - observed.atNanos() >= STALL_NANOS && now >= nextSampleAt) {
                    nextSampleAt = now + STALL_NANOS;
                    int globalSample = payloadFull() ? -1 : reserveCapture();
                    if (globalSample < 0) dropped++;
                    else {
                        sampled++;
                        try {
                            String record = capture(this, observed, now, globalSample);
                            if (write(record, false)) retained++; else dropped++;
                        } catch (Throwable failure) {
                            errors++;
                            write("HG_NATIVE_FLIGHT_STALL_CAPTURE_ERROR session=" + index
                                    + " error_class=" + symbol(failure.getClass().getName()) + "\n", true);
                        }
                    }
                }
                LockSupport.parkNanos(POLL_NANOS);
                Thread.interrupted();
            }
            write("HG_NATIVE_FLIGHT_SESSION_END session=" + index + " recorded_at=" + Instant.now()
                    + " reason=" + lifecycle.endReason() + " wall_millis=" + (System.nanoTime() - startedAt) / 1_000_000L
                    + " sampled=" + sampled + " retained=" + retained + " dropped=" + dropped
                    + " capture_errors=" + errors + " global_captures=" + CAPTURES.get() + "\n", true);
        }
    }

    private static String capture(Session session, Heartbeat heartbeat, long triggeredAt, int globalSample) {
        long captureStarted = System.nanoTime();
        String captureStartedAt = Instant.now().toString();
        Heartbeat captureEntry = session.heartbeat;
        Lifecycle stateEntry = session.lifecycle;
        Position position = session.position;
        // Read time after the immutable position reference so its age cannot
        // become negative if the server published between the trigger and read.
        long contextReadAt = System.nanoTime();
        BoundedText text = new BoundedText();
        text.add("\nHG_NATIVE_FLIGHT_STALL_BEGIN session=" + session.index + " sample=" + session.sampled + " global_sample=" + globalSample
                + " capture_started_at=" + captureStartedAt + " journey=" + session.journey
                + " ticket=" + session.ticket + " native_vehicle=" + session.vehicle + "\n");
        text.add("server_thread_id=" + heartbeat.threadId() + " trigger_heartbeat_tick=" + heartbeat.tick()
                + " trigger_heartbeat_phase=" + heartbeat.phase() + " trigger_heartbeat_age_millis="
                + (triggeredAt - heartbeat.atNanos()) / 1_000_000L + " trigger_last_completed_tick=" + heartbeat.lastCompletedTick()
                + " trigger_completed_tick_age_millis=" + (heartbeat.lastCompletedAt() == 0 ? -1
                        : (triggeredAt - heartbeat.lastCompletedAt()) / 1_000_000L) + "\n");
        text.add("capture_entry_tick=" + captureEntry.tick() + " capture_entry_phase=" + captureEntry.phase()
                + " heartbeat_changed_before_capture=" + (captureEntry.atNanos() != heartbeat.atNanos())
                + " session_running_at_entry=" + stateEntry.running() + " session_end_reason_at_entry=" + stateEntry.endReason() + "\n");
        if (position != null) text.add("last_observation_tick=" + position.tick()
                + " native_millis=" + position.nativeMillis() + " observation_age_at_context_read_millis="
                + (contextReadAt - position.atNanos()) / 1_000_000L + " server_position="
                + position.x() + "," + position.y() + "," + position.z() + " native_head="
                + position.headX() + "," + position.headY() + "," + position.headZ() + "\n");
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] all = bean.getAllThreadIds();
        long[] candidates = Arrays.copyOf(all, Math.min(all.length, MAX_CANDIDATES));
        List<ThreadInfo> relevant = new ArrayList<>();
        int[] categories = new int[10];
        for (ThreadInfo info : bean.getThreadInfo(candidates, 0)) {
            if (info == null) continue;
            String name = info.getThreadName();
            int category = workerCategory(name);
            if (category >= 0) categories[category]++;
            else if (name.equals("Render thread")) categories[9]++;
            if (name.equals("Render thread") || category >= 0) relevant.add(info);
        }
        // These fixed categories describe the earlier bounded metadata read,
        // including eligible renamed workers omitted by the four-extra cap.
        text.add("metadata_worldgen=" + categories[0] + " metadata_light=" + categories[1]
                + " metadata_sorter=" + categories[2] + " metadata_init_biomes=" + categories[3]
                + " metadata_wgen_fill_noise=" + categories[4] + " metadata_ioworker_chunk=" + categories[5]
                + " metadata_ioworker_poi=" + categories[6] + " metadata_ioworker_entities=" + categories[7]
                + " metadata_numbered_workers=" + categories[8] + " metadata_render=" + categories[9] + "\n");
        relevant.sort(Comparator.comparingInt((ThreadInfo info) -> info.getThreadName().equals("Render thread") ? 0
                : info.getThreadState() == Thread.State.RUNNABLE ? 1 : 2).thenComparingLong(ThreadInfo::getThreadId));
        LinkedHashSet<Long> selected = new LinkedHashSet<>();
        selected.add(heartbeat.threadId());
        for (ThreadInfo info : relevant) {
            if (selected.size() >= 1 + MAX_EXTRA_THREADS) break;
            selected.add(info.getThreadId());
        }
        boolean cpuAvailable = bean.isThreadCpuTimeSupported() && bean.isThreadCpuTimeEnabled();
        text.add("observed_thread_count=" + all.length + " candidate_count=" + candidates.length
                + " relevant_candidate_count=" + relevant.size() + " selected_thread_count=" + selected.size()
                + " cpu_time_already_enabled=" + cpuAvailable + "\n");
        ThreadInfo[] captured = bean.getThreadInfo(selected.stream().mapToLong(Long::longValue).toArray(), MAX_FRAMES);
        Heartbeat captureExit = session.heartbeat;
        Lifecycle stateExit = session.lifecycle;
        long captureEnded = System.nanoTime();
        // The trigger is not an assertion that these frames remained blocked.
        // A heartbeat transition while MXBean sampled makes that uncertainty
        // explicit instead of attributing a resumed/idle stack to the old gap.
        text.add("capture_finished_at=" + Instant.now() + " stack_capture_elapsed_millis="
                + (captureEnded - captureStarted) / 1_000_000L + " capture_exit_tick=" + captureExit.tick()
                + " capture_exit_phase=" + captureExit.phase() + " capture_exit_heartbeat_age_millis="
                + (captureEnded - captureExit.atNanos()) / 1_000_000L
                + " heartbeat_changed_since_trigger=" + (captureExit.atNanos() != heartbeat.atNanos())
                + " heartbeat_changed_during_capture=" + (captureExit.atNanos() != captureEntry.atNanos())
                + " tick_advanced_since_trigger=" + (captureExit.tick() > heartbeat.tick())
                + " session_running_at_exit=" + stateExit.running() + " session_end_reason_at_exit=" + stateExit.endReason()
                + " stopped_or_transitional_sample=" + (!stateEntry.running() || !stateExit.running()
                        || captureEntry.atNanos() != heartbeat.atNanos() || captureExit.atNanos() != heartbeat.atNanos()) + "\n");
        for (ThreadInfo info : captured) {
            if (info == null) { text.add("thread_unavailable=true\n"); continue; }
            String name = info.getThreadId() == heartbeat.threadId() ? "Server thread"
                    : info.getThreadName().equals("Render thread") ? "Render thread" : safeWorker(info.getThreadName());
            text.add("thread_id=" + info.getThreadId() + " name=" + name + " state=" + info.getThreadState()
                    + " native=" + info.isInNative() + " suspended=" + info.isSuspended()
                    + " lock_owner_id=" + info.getLockOwnerId() + " blocked_count=" + info.getBlockedCount()
                    + " waited_count=" + info.getWaitedCount() + " thread_lifetime_cpu_nanos="
                    + (cpuAvailable ? bean.getThreadCpuTime(info.getThreadId()) : -1) + "\n");
            if (info.getLockInfo() != null) text.add("  waiting_on=" + symbol(info.getLockInfo().getClassName())
                    + "@" + Integer.toHexString(info.getLockInfo().getIdentityHashCode()) + "\n");
            for (StackTraceElement frame : info.getStackTrace()) text.add("  at " + symbol(frame.getClassName())
                    + "." + symbol(frame.getMethodName()) + ":" + frame.getLineNumber() + "\n");
        }
        return text.finish();
    }

    private static boolean worker(String name) {
        return workerCategory(name) >= 0;
    }
    private static int workerCategory(String name) {
        // Pinned native dev tasks temporarily replace the idle worker name.
        // Exact task aliases avoid excluding the worker while it performs work;
        // arbitrary thread names, storage paths and world names remain excluded.
        return switch (name) {
            case "worldgen" -> 0;
            case "light" -> 1;
            case "sorter" -> 2;
            case "init_biomes" -> 3;
            case "wgen_fill_noise" -> 4;
            case "IOWorker-chunk" -> 5;
            case "IOWorker-poi" -> 6;
            case "IOWorker-entities" -> 7;
            default -> name.matches("(?:Worker-Main-|IO-Worker-|ForkJoinPool\\.commonPool-worker-)[0-9]+") ? 8 : -1;
        };
    }
    private static String safeWorker(String name) { return worker(name) ? name : "<redacted>"; }
    private static String symbol(String value) {
        String safe = value.replaceAll("[^A-Za-z0-9_.$<>/-]", "?");
        return safe.substring(0, Math.min(safe.length(), 256));
    }

    private static boolean payloadFull() {
        synchronized (FILE_LOCK) { return fileBytes >= MAX_FILE_BYTES - SUMMARY_RESERVE - MAX_RECORD_CHARS; }
    }
    /** Only sampler daemons write files; the native server never takes this lock. */
    private static boolean write(String value, boolean summary) {
        synchronized (FILE_LOCK) {
            try {
                if (!fileInitialized) {
                    Files.createDirectories(output.getParent());
                    String header = "HG_NATIVE_FLIGHT_STALLS schema=1 source_commit="
                            + symbol(System.getenv().getOrDefault("GITHUB_SHA", "local")) + "\n"
                            + "scope=Read-only platform thread states, Java symbols, cumulative thread-lifetime CPU counters and immutable native observations; no world reads, clock changes, chunk requests, locals, paths, arguments or environment dump\n"
                            + "heartbeat_scope=Actual tickServer HEAD/RETURN. An aged RETURN includes outer event-loop work and is not a tickServer duration. Changed-heartbeat or stopped-session samples are transitional, not continuous-blocking proof.\n"
                            + "limits=stall_ms 5000, sample_interval_ms 5000, sessions 4, samples_total 32, candidates 128, extra_threads_including_render 4, frames 32, record_chars 16384, file_bytes 262144\n";
                    Files.writeString(output, header, StandardCharsets.US_ASCII, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                    fileBytes = header.length(); fileInitialized = true;
                }
                int limit = summary ? MAX_FILE_BYTES : MAX_FILE_BYTES - SUMMARY_RESERVE;
                if (value.length() > limit - fileBytes) return false;
                Files.writeString(output, value, StandardCharsets.US_ASCII, StandardOpenOption.APPEND);
                fileBytes += value.length();
                return true;
            } catch (IOException failure) {
                System.err.println("HG_NATIVE_FLIGHT_STALL_WRITE_ERROR error_class=" + symbol(failure.getClass().getName()));
                return false;
            }
        }
    }

    private static final class BoundedText {
        private final StringBuilder value = new StringBuilder();
        private boolean truncated;
        void add(String part) {
            int remaining = MAX_RECORD_CHARS - 80 - value.length();
            if (part.length() > remaining) { truncated = true; return; }
            value.append(part);
        }
        String finish() {
            return value + "HG_NATIVE_FLIGHT_STALL_END record_truncated=" + truncated + "\n";
        }
    }
}
