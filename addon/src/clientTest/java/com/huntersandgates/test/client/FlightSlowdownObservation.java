package com.huntersandgates.test.client;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** Immutable observations only. Neither publication nor sampling drives a clock or a world. */
final class FlightSlowdownObservation {
    static final long STALE_NANOS = 2_000_000_000L, WINDOW_NANOS = 10_000_000_000L;
    static final long CAPTURE_INTERVAL_NANOS = 30_000_000_000L;
    static final int MAX_CAPTURES = 128, MAX_RETAINED = 4, MAX_SAMPLE_CHARS = 30_000;
    static final String FILE = "diagnostic-flight-slowdown-modern-smoke.txt";
    enum TickPhase { HEAD, RETURN }
    record Progress(long session, long serverThread, long completedTicks, long gameTick,
                    long observedAt, TickPhase phase) {}
    record NativeContext(long session, long serverThread, long gameTick, long nativeMillis,
                         long observedAt, String vehicle, String ticket) {}
    record Capture(int sequence, CityFixtureWatchdog.State step, long observedAt, Progress progress,
                   NativeContext nativeContext, String reason, long windowNanos, long completedTicks) {}

    private final AtomicReference<Progress> progress = new AtomicReference<>();
    private final AtomicReference<NativeContext> nativeContext = new AtomicReference<>();
    private final ArrayDeque<String> recent = new ArrayDeque<>();
    private volatile boolean closed;
    private Progress baseline;
    private long baselineAt, lastCapture;
    private int captures, rejected, errors;
    private String first;

    Progress progress() { return progress.get(); }

    boolean publish(Progress next) {
        if (closed || next == null || next.session <= 0 || next.serverThread <= 0
                || next.completedTicks < 0 || next.gameTick < 0 || next.phase == null) return false;
        while (true) {
            Progress previous = progress.get();
            if (previous != null && (next.session < previous.session
                    || next.observedAt < previous.observedAt
                    || next.session == previous.session && (next.serverThread != previous.serverThread
                    || next.completedTicks < previous.completedTicks))) return false;
            if (progress.compareAndSet(previous, next)) return true;
        }
    }

    boolean publish(NativeContext next) {
        Progress current = progress.get();
        if (closed || next == null || current == null || next.session != current.session
                || next.serverThread != current.serverThread || next.gameTick < 0 || next.nativeMillis < 0
                || next.observedAt < current.observedAt || next.vehicle == null || next.ticket == null
                || !next.vehicle.matches("-?[0-9]{1,20}")
                || !next.ticket.matches("[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}")) return false;
        NativeContext previous = nativeContext.get();
        if (previous != null && next.observedAt < previous.observedAt) return false;
        nativeContext.set(next);
        return true;
    }

    void clearNativeContext() { nativeContext.set(null); }
    void close() { closed = true; }
    synchronized void rejected() { rejected++; }
    synchronized void error() { errors++; }

    /** Called only by the independent diagnostic daemon, never by the deadline monitor. */
    synchronized Capture poll(CityFixtureWatchdog.State step, long now) {
        Progress current = progress.get();
        NativeContext context = nativeContext.get();
        if (closed || step.phase() != CityFixtureWatchdog.Phase.ACTIVE
                || !step.step().contains("passenger_flight") || current == null || context == null
                || current.session != context.session || current.serverThread != context.serverThread
                || current.observedAt > now || context.observedAt > now || now < step.stepStart()) {
            baseline = null;
            return null;
        }
        if (baseline == null || baseline.session != current.session || baseline.serverThread != current.serverThread
                || current.completedTicks < baseline.completedTicks || now < baselineAt) {
            baseline = current;
            baselineAt = now;
        }
        long elapsed = now - baselineAt, ticks = current.completedTicks - baseline.completedTicks;
        boolean stale = now - current.observedAt >= STALE_NANOS;
        // Fewer than ten completed original tickServer calls per wall second.
        // Division avoids overflow for an unusually large retained counter.
        boolean slow = elapsed >= WINDOW_NANOS && ticks <= Long.MAX_VALUE / 100_000_000L
                && ticks * 100_000_000L < elapsed;
        if (elapsed >= WINDOW_NANOS) { baseline = current; baselineAt = now; }
        if ((!stale && !slow) || captures >= MAX_CAPTURES
                || captures != 0 && now - lastCapture < CAPTURE_INTERVAL_NANOS) return null;
        lastCapture = now;
        return new Capture(++captures, step, now, current, context,
                stale ? "no_tick_head_or_return_for_two_seconds" : "completed_tick_rate_below_ten_per_second",
                elapsed, ticks);
    }

    synchronized void retain(Capture capture, String utc, long stackStarted, long stackFinished, String stack) {
        if (stackStarted < capture.observedAt || stackFinished < stackStarted) { errors++; return; }
        var tick = capture.progress;
        var nativeClock = capture.nativeContext;
        var step = capture.step;
        String header = "\n--- capture=" + capture.sequence + " recorded_at=" + utc + " trigger_monotonic_nanos=" + capture.observedAt
                + "\nstack_capture_started_nanos=" + stackStarted + " stack_capture_finished_nanos=" + stackFinished
                + "\nreason=" + capture.reason + " step_sequence=" + step.sequence() + " step=" + step.step()
                + "\nstep_start_nanos=" + step.stepStart() + " step_native_clock=" + step.nativeClock()
                + "\nserver_session=" + tick.session + " actual_server_thread_id=" + tick.serverThread
                + " tick_phase=" + tick.phase + " completed_tick_count=" + tick.completedTicks + " game_tick_at_head=" + tick.gameTick
                + "\ntick_observed_nanos=" + tick.observedAt + " tick_observation_age_nanos=" + (capture.observedAt - tick.observedAt)
                + " window_nanos=" + capture.windowNanos + " completed_ticks_in_window=" + capture.completedTicks
                + "\npaid_native_vehicle=" + nativeClock.vehicle + " original_ticket=" + nativeClock.ticket
                + " native_context_game_tick=" + nativeClock.gameTick + " native_millis=" + nativeClock.nativeMillis
                + " native_context_published_nanos=" + nativeClock.observedAt
                + " native_context_age_nanos=" + (capture.observedAt - nativeClock.observedAt)
                + "\n";
        String bounded = bounded(header, MAX_SAMPLE_CHARS);
        bounded += bounded(stack, MAX_SAMPLE_CHARS - bounded.length());
        if (first == null) first = bounded;
        else {
            if (recent.size() == MAX_RETAINED - 1) recent.removeFirst();
            recent.addLast(bounded);
        }
    }

    synchronized String report(String source, long process, String observerSession) {
        StringBuilder result = new StringBuilder();
        result.append("Passive original passenger-flight slowdown observations\nscope=DIAGNOSTIC_ONLY_NO_ACCEPTANCE\n")
                .append("source_commit=").append(source.matches("[a-f0-9]{40}") ? source : "unavailable")
                .append(" process_id=").append(process).append(" observer_session=")
                .append(bounded(observerSession, 36)).append('\n')
                .append("capture_attempts=").append(captures).append(" retained=").append((first == null ? 0 : 1) + recent.size())
                .append(" policy=first_plus_latest_three max_attempts=").append(MAX_CAPTURES)
                .append(" interval_nanos=").append(CAPTURE_INTERVAL_NANOS)
                .append(" rejected_contexts=").append(rejected).append(" observer_errors=").append(errors).append('\n')
                .append("context=immutable scalar observations published on the original server thread; no background world reads\n")
                .append("native_context=last completed paid-flight diagnostic read, not a new clock query; age is explicit\n")
                .append("stack_scope=platform thread states, lock identities and Java symbols; no locals, objects, paths, arguments or environment\n")
                .append("limits=candidates 512, threads 64, frames 48, sample_bytes ").append(MAX_SAMPLE_CHARS)
                .append(", file_bytes ").append(CityFixtureWatchdog.MAX_DUMP_CHARS).append('\n');
        if (first != null) result.append(first);
        recent.forEach(result::append);
        return bounded(result.toString(), CityFixtureWatchdog.MAX_DUMP_CHARS);
    }

    synchronized Map<String, Object> summary() {
        return Map.of("scope", "DIAGNOSTIC_ONLY_NO_ACCEPTANCE", "file", FILE,
                "capture_attempts", captures, "retained", (first == null ? 0 : 1) + recent.size(),
                "rejected_contexts", rejected, "observer_errors", errors, "closed", closed,
                "maximum_file_bytes", CityFixtureWatchdog.MAX_DUMP_CHARS);
    }

    /** ASCII bounds are also UTF-8 byte bounds, including hostile diagnostic inputs. */
    static String bounded(String value, int limit) {
        StringBuilder result = new StringBuilder(Math.min(value.length(), limit));
        for (int i = 0; i < value.length() && result.length() < limit; i++) {
            char c = value.charAt(i);
            result.append(c == '\n' || c == '\r' || c == '\t' || c >= 32 && c <= 126 ? c : '?');
        }
        return result.toString();
    }
}
