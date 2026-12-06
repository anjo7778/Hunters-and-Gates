package com.huntersandgates.test.client;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReferenceArray;

/** Diagnostic-only stack observations of original open server ticks and, only
 * during the public-flight fixture phase, the intervals between returned ticks.
 * No world/server object, native clock, task queue or gameplay operation is used. */
public final class ModernSlowTickObservation {
    private static final String PROPERTY = "huntersgates.modernSlowTickObservation";
    private static final int MAX_SESSIONS = 4, MAX_REQUESTS = 64, MAX_FRAMES = 64;
    private static final int FIRST_SAMPLES = 4, TAIL_SAMPLES = 12, FRAME_CHARS = 192, FRAME_TEXT_CHARS = 4096;
    private static final long POLL_MILLIS = 1000, MIN_AGE_NANOS = 2_000_000_000L, SECOND_DELAY_NANOS = 8_000_000_000L;
    private static final Object STORE = new Object();
    private static final AtomicReferenceArray<Active> ACTIVE = new AtomicReferenceArray<>(MAX_SESSIONS);
    private static final AtomicReferenceArray<Active> BETWEEN = new AtomicReferenceArray<>(MAX_SESSIONS);
    private static final AtomicLong FLIGHT_EPOCH = new AtomicLong();
    private static volatile boolean publicFlight;
    private static volatile String fixtureStep = "";
    private static final ArrayList<Map<String, Object>> FIRST = new ArrayList<>();
    private static final ArrayDeque<Map<String, Object>> TAIL = new ArrayDeque<>();
    private static final AtomicLong REQUESTS = new AtomicLong(), ACCEPTED = new AtomicLong(), EVICTED = new AtomicLong();
    private static final AtomicLong ERRORS = new AtomicLong(), STALE = new AtomicLong(), NO_INFO = new AtomicLong();
    private static final AtomicLong NO_TICK_FRAME = new AtomicLong(), DEEP_NO_TICK_FRAME = new AtomicLong(), RETURN_HOOK = new AtomicLong(), REPLACED = new AtomicLong();
    private static final AtomicLong IN_FLIGHT = new AtomicLong();
    private static final AtomicLong GAP_SAMPLES = new AtomicLong(), GAP_CONFIRMED = new AtomicLong(), GAP_UNPROVEN = new AtomicLong();
    private static final AtomicLong POLLS = new AtomicLong(), PER_TICK_LIMIT = new AtomicLong(), DEAD = new AtomicLong();
    private static final AtomicLong QUERY_NANOS = new AtomicLong(), MAX_QUERY_NANOS = new AtomicLong();
    private static volatile boolean requested, running;
    private static volatile Thread worker;
    private static volatile String stopReason = "disabled", lastError = "";
    private static boolean armedOnce;
    private static int nextSlot;

    private ModernSlowTickObservation() {}

    /** Invoked only by the existing modern-smoke cost observer's initial arm. */
    public static void arm() {
        try {
            if (!Boolean.getBoolean("huntersgates.modernSmoke") || !Boolean.getBoolean(PROPERTY)) return;
            synchronized (STORE) {
                if (armedOnce) return;
                armedOnce = true; requested = true; running = true; stopReason = "running";
            }
            Thread sampler = new Thread(null, ModernSlowTickObservation::run, "HG-slow-active-tick-observer", 0L, false);
            sampler.setDaemon(true); worker = sampler; sampler.start();
        } catch (RuntimeException | LinkageError failure) {
            error(failure); running = false; stopReason = "arm_error"; clearActive(); worker = null;
        }
    }

    /** Pure fixture labels only. These two names are the original serial public
     * flight boundaries in RenderedModernTransitJourneys.append; no substring,
     * charter label, actor, future, world or native-state read is used. */
    public static void fixtureStep(String name) {
        if (!requested || !running) return;
        try {
            synchronized (STORE) {
                if (!running) return;
                fixtureStep = bounded(name, FRAME_CHARS);
                if ("select normally generated passenger_flight stops".equals(name)) {
                    publicFlight = false; clearBetween(); FLIGHT_EPOCH.incrementAndGet(); publicFlight = true;
                } else if ("restore normal camera after passenger_flight".equals(name)) {
                    publicFlight = false; FLIGHT_EPOCH.incrementAndGet(); clearBetween();
                }
            }
        } catch (RuntimeException | LinkageError failure) { error(failure); }
    }

    /** The caller supplies only the original probe's already-read scalar context. */
    public static void beginTick(int session, String window, long gameTick, long began) {
        if (!running) return;
        try {
            int slot = session - 1;
            if (slot < 0 || slot >= MAX_SESSIONS) { ERRORS.incrementAndGet(); return; }
            BETWEEN.set(slot, null); // The next original HEAD closes its preceding gap.
            Active value = "journeys".equals(window) ? new Active(Thread.currentThread(), session, window, gameTick, began) : null;
            if (ACTIVE.getAndSet(slot, value) != null) REPLACED.incrementAndGet();
            if (!running) ACTIVE.compareAndSet(slot, value, null); // Close may race this publication; never retain a late token.
        } catch (RuntimeException | LinkageError failure) { error(failure); }
    }

    /** Called immediately after the unchanged original RETURN end timestamp. */
    public static void endTick(int session, long began) {
        if (!requested) return;
        try {
            int slot = session - 1;
            if (slot < 0 || slot >= MAX_SESSIONS) return;
            Active value = ACTIVE.get(slot);
            if (value != null && value.began == began && value.thread == Thread.currentThread()
                    && ACTIVE.compareAndSet(slot, value, null)) {
                if (running && publicFlight && value.epoch == FLIGHT_EPOCH.get()) {
                    // This observer timestamp is after the original cost end timestamp,
                    // not the native return instruction. A stack must independently
                    // prove that tickServer and its RETURN hooks have unwound.
                    Active gap = new Active(value.thread, value.session, value.window, value.gameTick,
                            System.nanoTime(), true, value.epoch, value.began, fixtureStep);
                    BETWEEN.set(slot, gap);
                    if (!current(slot, gap)) BETWEEN.compareAndSet(slot, gap, null);
                }
            }
        } catch (RuntimeException | LinkageError failure) { error(failure); }
    }

    /** Normal terminal report: release references and interrupt only our daemon; never join it. */
    public static void finish() {
        if (!requested) return;
        running = false; stopReason = "terminal_report"; clearActive();
        Thread sampler = worker;
        if (sampler != null) {
            try { sampler.interrupt(); } catch (RuntimeException | LinkageError failure) { error(failure); }
        }
    }

    private static void run() {
        try {
            ThreadMXBean threads = ManagementFactory.getThreadMXBean();
            while (running && REQUESTS.get() < MAX_REQUESTS) {
                try { Thread.sleep(POLL_MILLIS); }
                catch (InterruptedException interrupted) {
                    if (running) stopReason = "sampler_interrupted";
                    break;
                }
                if (!running) break;
                POLLS.incrementAndGet();
                long now = System.nanoTime();
                for (int count = 0; count < MAX_SESSIONS; count++) {
                    int slot = nextSlot; nextSlot = (nextSlot + 1) % MAX_SESSIONS;
                    Active value = ACTIVE.get(slot);
                    if (value == null) value = BETWEEN.get(slot);
                    if (value == null) continue;
                    if (!value.thread.isAlive()) {
                        (value.between ? BETWEEN : ACTIVE).compareAndSet(slot, value, null); DEAD.incrementAndGet(); continue;
                    }
                    if (now - value.began < MIN_AGE_NANOS) continue;
                    if (value.requests >= 2) { PER_TICK_LIMIT.incrementAndGet(); continue; }
                    if (value.requests == 1 && now - value.firstRequest < SECOND_DELAY_NANOS) continue;
                    sample(threads, slot, value);
                    break; // At most one bounded stack request per daemon cadence.
                }
            }
            if (running && REQUESTS.get() >= MAX_REQUESTS) stopReason = "request_budget_exhausted";
        } catch (RuntimeException | LinkageError failure) {
            error(failure); stopReason = "sampler_error";
        } finally {
            running = false; clearActive();
            if (worker == Thread.currentThread()) worker = null;
        }
    }

    private static void sample(ThreadMXBean threads, int slot, Active value) {
        if (!current(slot, value)) { STALE.incrementAndGet(); return; }
        long started = System.nanoTime();
        long request = REQUESTS.incrementAndGet();
        value.requests++; if (value.requests == 1) value.firstRequest = started;
        try {
            String wall = Instant.now().toString();
            // No application lock is held during this bounded JVM request.
            ThreadInfo info; long queryBegan = System.nanoTime(), duration;
            IN_FLIGHT.incrementAndGet();
            try { info = threads.getThreadInfo(value.thread.threadId(), MAX_FRAMES); }
            finally {
                duration = Math.max(0, System.nanoTime() - queryBegan);
                QUERY_NANOS.addAndGet(duration); MAX_QUERY_NANOS.accumulateAndGet(duration, Math::max); IN_FLIGHT.decrementAndGet();
            }
            long ended = System.nanoTime();
            if (!current(slot, value)) { STALE.incrementAndGet(); return; }
            if (info == null) { NO_INFO.incrementAndGet(); return; }
            StackTraceElement[] stack = info.getStackTrace();
            boolean nativeTick = false, returnHook = false, runLoop = false;
            for (StackTraceElement frame : stack) {
                if (frame.getClassName().equals("net.minecraft.server.MinecraftServer") && frame.getMethodName().equals("tickServer")) nativeTick = true;
                if (frame.getClassName().equals("net.minecraft.server.MinecraftServer") && frame.getMethodName().equals("runServer")) runLoop = true;
                if (frame.getClassName().equals(ModernRuntimeCostProbe.class.getName()) && frame.getMethodName().equals("endTick")) returnHook = true;
                if (frame.getClassName().equals(ModernSlowTickObservation.class.getName()) && frame.getMethodName().equals("endTick")) returnHook = true;
            }
            // HEAD/RETURN has no thrown-exit hook. Do not label an unproven
            // outside/deeper-than-64 stack as an active tick, or include our RETURN bookkeeping.
            if (!value.between) {
                if (returnHook) { RETURN_HOOK.incrementAndGet(); return; }
                if (!nativeTick) {
                    NO_TICK_FRAME.incrementAndGet(); if (stack.length >= MAX_FRAMES) DEEP_NO_TICK_FRAME.incrementAndGet(); return;
                }
            }
            boolean confirmedBetween = value.between && runLoop && !nativeTick && !returnHook;
            String stackClass = !value.between ? "active_tick_confirmed" : confirmedBetween ? "between_ticks_confirmed"
                    : returnHook ? "return_hook_still_observed" : nativeTick ? "tick_frame_still_observed"
                    : stack.length >= MAX_FRAMES ? "depth_limited_between_unproven" : "run_loop_unobserved_between_unproven";
            List<String> frames = new ArrayList<>(); int chars = 0, shortened = 0;
            for (int index = 0; index < Math.min(stack.length, MAX_FRAMES); index++) {
                String raw = stack[index].toString(), frame = bounded(raw, FRAME_CHARS);
                if (chars + frame.length() > FRAME_TEXT_CHARS) break;
                if (frame.length() != raw.length()) shortened++;
                frames.add(frame); chars += frame.length();
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("request", request);
            row.put(value.between ? "sample_for_between_tick_interval" : "sample_for_tick", value.requests);
            row.put("session", value.session); row.put("window", value.window);
            row.put(value.between ? "preceding_tick_game_time" : "game_tick", Long.toString(value.gameTick));
            row.put(value.between ? "between_interval_start_nanos" : "tick_start_nanos", Long.toString(value.began));
            if (value.between) {
                row.put("preceding_tick_start_nanos", Long.toString(value.nativeTickBegan));
                row.put("flight_epoch", Long.toString(value.epoch)); row.put("fixture_step_at_gap_publication", value.step);
            }
            row.put("interval_kind", value.between ? "returned_tick_gap_token" : "active_tick_token");
            row.put("stack_classification", stackClass);
            row.put("sample_started_nanos", Long.toString(started));
            row.put("sample_finished_nanos", Long.toString(ended));
            row.put(value.between ? "between_interval_age_start_nanos" : "tick_age_start_nanos", Long.toString(Math.max(0, started - value.began)));
            row.put("jvm_request_elapsed_nanos", Long.toString(duration)); row.put("observed_at", wall);
            row.put("thread_id", Long.toString(info.getThreadId())); row.put("thread_name", bounded(info.getThreadName(), 128));
            row.put("thread_state", info.getThreadState().name()); row.put("in_native", info.isInNative()); row.put("suspended", info.isSuspended());
            row.put("lock_name", bounded(info.getLockName(), 256)); row.put("lock_owner_thread_id", Long.toString(info.getLockOwnerId()));
            row.put("lock_owner_name", bounded(info.getLockOwnerName(), 128));
            row.put("native_tick_frame_observed", nativeTick); row.put("requested_max_frames", MAX_FRAMES);
            if (value.between) {
                row.put("run_loop_frame_observed", runLoop); row.put("return_hook_frame_observed", returnHook);
                row.put("between_tick_stack_confirmed", confirmedBetween);
            }
            row.put("returned_frame_count", stack.length); row.put("max_depth_reached", stack.length >= MAX_FRAMES);
            row.put("frame_text_shortened", shortened); row.put("frames_omitted_by_text_budget", Math.max(0, stack.length - frames.size()));
            row.put("frames", List.copyOf(frames));
            Map<String, Object> immutable = Map.copyOf(row);
            synchronized (STORE) {
                if (!current(slot, value)) { STALE.incrementAndGet(); return; }
                ACCEPTED.incrementAndGet();
                if (value.between) { GAP_SAMPLES.incrementAndGet(); (confirmedBetween ? GAP_CONFIRMED : GAP_UNPROVEN).incrementAndGet(); }
                if (FIRST.size() < FIRST_SAMPLES) FIRST.add(immutable);
                else {
                    if (TAIL.size() == TAIL_SAMPLES) { TAIL.removeFirst(); EVICTED.incrementAndGet(); }
                    TAIL.addLast(immutable);
                }
            }
        } catch (RuntimeException | LinkageError failure) { error(failure); }
    }

    private static boolean current(int slot, Active value) {
        return running && value.thread.isAlive()
                && (value.between ? publicFlight && value.epoch == FLIGHT_EPOCH.get()
                        && BETWEEN.get(slot) == value && ACTIVE.get(slot) == null : ACTIVE.get(slot) == value);
    }

    private static void clearActive() {
        for (int slot = 0; slot < MAX_SESSIONS; slot++) ACTIVE.set(slot, null);
        clearBetween(); publicFlight = false;
    }

    private static void clearBetween() {
        for (int slot = 0; slot < MAX_SESSIONS; slot++) BETWEEN.set(slot, null);
    }

    private static void error(Throwable failure) {
        ERRORS.incrementAndGet(); lastError = bounded(failure.getClass().getName(), 160);
    }

    private static String bounded(String value, int limit) {
        if (value == null) return "";
        return value.length() <= limit ? value : value.substring(0, limit);
    }

    /** Copies fixed retained values; never requests stacks, reads worlds or holds the cost-probe lock. */
    public static Map<String, Object> snapshot() {
        if (!requested) return Map.of();
        List<Map<String, Object>> first, tail;
        synchronized (STORE) { first = List.copyOf(FIRST); tail = List.copyOf(TAIL); }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schema", 1); result.put("property", PROPERTY); result.put("running", running); result.put("stop_reason", stopReason);
        result.put("scope", "The original opt-in JOURNEYS active-tick path retains its HEAD scalars, exact-thread token and tickServer/no-RETURN frame checks before retention. Additional public-flight gap samples have a separate interval kind and stack classification. Every token must remain current before and after the bounded JVM request and before retention. A stack is an instant observation, not whole-interval ownership or a causal profile. Sampling can perturb the measured thread; query latency is reported. HEAD/RETURN has no thrown-exit hook. Original active-path missing/deep frames, races and errors remain explicit omissions; gap samples never imply a confirmed outside-tick stack without their separate proof flags.");
        result.put("retention_scope", "First4 and latest12 accepted samples in request order; at most64 total JVM requests and2 requests per original open tick or returned-tick gap. A second request waits8s after the first. Newer samples can evict only the12-sample tail. Cadence and retention are observation limits, not native timers or runtime acceptance.");
        result.put("between_tick_scope", "Additional exact-server-thread gap tokens only between the existing public-flight select/restore fixture steps. Next original HEAD, phase exit, finish or observer stop releases the gap. The gap timestamp is an observer publication after the original RETURN cost timestamp; its preceding game tick is an anchor, not a new native-clock read. A confirmed between-tick stack requires runServer visible and tickServer/RETURN hooks absent. Unproven, return-hook, native-frame and depth-limited samples remain explicitly classified; none is asserted to own the whole interval. Original active-path predicates remain; gap samples share the same request and retention budgets and can reduce later active coverage or evict retained active rows.");
        result.put("public_flight_scope_active", publicFlight); result.put("flight_epoch", Long.toString(FLIGHT_EPOCH.get()));
        result.put("between_tick_samples", GAP_SAMPLES.get()); result.put("confirmed_between_tick_samples", GAP_CONFIRMED.get());
        result.put("unproven_between_tick_samples", GAP_UNPROVEN.get());
        result.put("limits", Map.of("sessions", MAX_SESSIONS, "requests", MAX_REQUESTS, "frames", MAX_FRAMES,
                "first_samples", FIRST_SAMPLES, "tail_samples", TAIL_SAMPLES, "frame_chars", FRAME_CHARS,
                "frame_text_chars_per_sample", FRAME_TEXT_CHARS, "poll_millis", POLL_MILLIS,
                "minimum_tick_age_nanos", Long.toString(MIN_AGE_NANOS), "second_sample_delay_nanos", Long.toString(SECOND_DELAY_NANOS)));
        result.put("requests", REQUESTS.get()); result.put("accepted_samples", ACCEPTED.get()); result.put("evicted_tail_samples", EVICTED.get());
        result.put("stale_token_samples", STALE.get()); result.put("unavailable_thread_info", NO_INFO.get());
        result.put("missing_tick_frame_samples", NO_TICK_FRAME.get()); result.put("depth_limited_missing_tick_frame_samples", DEEP_NO_TICK_FRAME.get());
        result.put("return_hook_samples_omitted", RETURN_HOOK.get());
        result.put("replaced_open_tokens", REPLACED.get()); result.put("dead_thread_tokens", DEAD.get());
        result.put("polls", POLLS.get()); result.put("per_tick_limit_poll_skips", PER_TICK_LIMIT.get());
        result.put("per_tick_limit_poll_skips_scope", "Legacy key counts polls blocked by the shared two-request limit of either active-tick or returned-tick-gap tokens.");
        result.put("observer_errors", ERRORS.get()); result.put("last_error_type", lastError);
        result.put("in_flight_stack_requests", IN_FLIGHT.get()); Thread sampler = worker;
        result.put("sampler_thread_alive", sampler != null && sampler.isAlive());
        result.put("query_elapsed_nanos_sum", Long.toString(QUERY_NANOS.get())); result.put("query_elapsed_nanos_max", Long.toString(MAX_QUERY_NANOS.get()));
        result.put("first_samples", first); result.put("tail_samples", tail);
        return Map.copyOf(result);
    }

    /** Only the live token retains its Thread; retained samples contain scalar/string values only. */
    private static final class Active {
        final Thread thread; final int session; final String window; final long gameTick, began;
        final boolean between; final long epoch, nativeTickBegan; final String step;
        int requests; long firstRequest; // Accessed only by the single sampler daemon.
        Active(Thread thread, int session, String window, long gameTick, long began) {
            this(thread, session, window, gameTick, began, false, FLIGHT_EPOCH.get(), began, "");
        }
        Active(Thread thread, int session, String window, long gameTick, long began,
                boolean between, long epoch, long nativeTickBegan, String step) {
            this.thread = thread; this.session = session; this.window = window; this.gameTick = gameTick; this.began = began;
            this.between = between; this.epoch = epoch; this.nativeTickBegan = nativeTickBegan; this.step = step;
        }
    }
}
