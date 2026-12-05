package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

/**
 * Independent wall-clock deadline for the explicitly enabled disposable city
 * clients. Never queries Minecraft or the world from its daemon. In particular,
 * disconnect can block the render thread that normally enforces these deadlines.
 * This entire source set is excluded from the production addon JAR.
 */
final class CityFixtureWatchdog implements AutoCloseable {
    enum Fixture {
        SMOKE("huntersgates.citySmoke", "city-smoke"), AUDIT("huntersgates.cityAudit", "city-audit"), MODERN("huntersgates.modernSmoke", "modern-smoke");
        final String property;
        final String label;
        Fixture(String property, String label) { this.property = property; this.label = label; }
    }

    private static final int MAX_THREAD_CANDIDATES = 512;
    private static final int MAX_THREADS = 64;
    private static final int MAX_STACK_DEPTH = 48;
    private static final int MAX_DUMP_CHARS = 131_072;
    private static final long POLL_NANOS = 100_000_000L;
    private static final long DIAGNOSTIC_GRACE_NANOS = 10_000_000_000L;
    private final Fixture fixture;
    private final Path output;
    private final Deadlines deadlines;
    private final Thread monitor;
    private final MovementStalls movementStalls;
    private final Object reportLock = new Object();
    // Only completed report publications are retained. No mutable fixture,
    // client, country or native planning data is traversed by the watchdog.
    private String latestReport = "{}";
    private String publishedMovementStalls = "";

    CityFixtureWatchdog(Fixture fixture, Path output, long startedAt, long totalLimit, long stepLimit) {
        if (!Boolean.getBoolean(fixture.property))
            throw new IllegalStateException("City watchdog requires its explicitly enabled disposable fixture");
        this.fixture = fixture;
        this.output = output;
        deadlines = new Deadlines(startedAt, totalLimit, stepLimit);
        movementStalls = fixture == Fixture.MODERN ? new MovementStalls(deadlines) : null;
        monitor = new Thread(this::monitor, "HuntersGates-city-fixture-watchdog");
        monitor.setDaemon(true);
        monitor.start();
        if (movementStalls != null) movementStalls.start();
    }

    long beginStep(String name, long startedAt) {
        if (movementStalls != null) movementStalls.clear();
        return deadlines.beginStep(name, startedAt);
    }
    long beginNativeStep(String name,long startedAt){
        if (movementStalls != null) movementStalls.clear();
        return deadlines.beginNativeStep(name,startedAt);
    }
    static boolean isMovementCheckpoint(String name) {
        return name != null && name.matches("[a-z_]+ leg [1-9][0-9]* native movement checkpoint [1-9][0-9]*m");
    }
    void observeMovementFuture(long token, String name, long serverThreadId, long submittedAt, CompletableFuture<?> future) {
        if (movementStalls != null) movementStalls.register(token, name, serverThreadId, submittedAt, future);
    }
    void clearMovementFuture(CompletableFuture<?> future) {
        if (movementStalls != null) movementStalls.clear(future);
    }
    boolean nativeProgress(long token,long entry,long limit,long current,long observedAt){
        boolean accepted=deadlines.nativeProgress(token,entry,limit,current,observedAt,System.nanoTime());
        if(!accepted)LockSupport.unpark(monitor);
        return accepted;
    }
    boolean completeStep(long token) {
        boolean completed = deadlines.completeStep(token, System.nanoTime());
        if (completed && movementStalls != null) movementStalls.clear();
        if (!completed) LockSupport.unpark(monitor);
        return completed;
    }
    boolean active() { return deadlines.snapshot().phase() == Phase.ACTIVE; }

    /** Close wins atomically against a pending timeout, before reporting success. */
    boolean finish() {
        boolean completed = deadlines.finish(System.nanoTime());
        if (movementStalls != null) movementStalls.close();
        monitor.interrupt();
        return completed;
    }

    @Override public void close() { finish(); }

    /** A late render/server callback must never replace a watchdog failure. */
    void publishReport(String json) throws IOException {
        synchronized (reportLock) {
            if (deadlines.snapshot().phase() == Phase.TIMED_OUT) return;
            writeAtomically(output.resolve("result.json"), json);
            latestReport = json;
            publishMovementStalls();
        }
    }

    /** Only ordinary report writers do diagnostic I/O; neither sampling nor
     * deadline enforcement waits for the diagnostic worker. */
    private void publishMovementStalls() throws IOException {
        if (movementStalls == null) return;
        String text = movementStalls.snapshot();
        if (text.isEmpty() || text.equals(publishedMovementStalls)) return;
        writeAtomically(output.resolve("diagnostic-movement-stalls-" + fixture.label + ".txt"), text);
        publishedMovementStalls = text;
    }

    private void monitor() {
        while (true) {
            State observed = deadlines.snapshot();
            if (observed.phase() == Phase.FINISHED) return;
            if (observed.phase() == Phase.TIMED_OUT) { timedOut(observed.timeout()); return; }
            Timeout timeout = deadlines.expire(observed, System.nanoTime());
            if (timeout != null) { timedOut(timeout); return; }
            LockSupport.parkNanos(POLL_NANOS);
            // An interrupt is only a wakeup; the atomic phase decides completion.
            Thread.interrupted();
        }
    }

    private void timedOut(Timeout timeout) {
        // A stuck logging system, filesystem or management bean must not defeat
        // the independent deadline. This backup exists only after expiry and
        // cannot keep the JVM alive. Neither path runs normal shutdown hooks.
        Thread terminator = new Thread(() -> {
            long until = System.nanoTime() + DIAGNOSTIC_GRACE_NANOS;
            while (System.nanoTime() - until < 0) LockSupport.parkNanos(until - System.nanoTime());
            terminateDisposableJvm();
        }, "HuntersGates-city-fixture-timeout-exit");
        terminator.setDaemon(true);
        terminator.start();
        if (movementStalls != null) movementStalls.close();
        String diagnostic = "diagnostic-watchdog-" + fixture.label + ".txt";
        try {
            synchronized (reportLock) {
                JsonObject failed = JsonParser.parseString(latestReport).getAsJsonObject();
                failed.addProperty("status", "failed");
                failed.addProperty("recorded_at", Instant.now().toString());
                failed.addProperty("current_step", timeout.step());
                failed.addProperty("error", "Disposable city fixture watchdog: " + timeout.reason() + " deadline exceeded");
                JsonObject details = new JsonObject();
                details.addProperty("reason", timeout.reason());
                details.addProperty("step_sequence", timeout.sequence());
                details.addProperty("step_elapsed_ms", timeout.stepElapsed() / 1_000_000L);
                details.addProperty("total_elapsed_ms", timeout.totalElapsed() / 1_000_000L);
                details.addProperty("step_limit_ms", deadlines.stepLimit / 1_000_000L);
                details.addProperty("total_limit_ms", deadlines.totalLimit / 1_000_000L);
                details.addProperty("diagnostic_file", diagnostic);
                details.addProperty("evidence_scope", "last completed report; no post-timeout world queries");
                failed.add("watchdog", details);
                writeAtomically(output.resolve("result.json"), new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(failed));
                publishMovementStalls();
            }
        } catch (Throwable error) {
            // Class names only: throwable messages can contain unrelated paths.
            System.err.println("HUNTERS_GATES_CITY_WATCHDOG_REPORT_ERROR: " + symbol(error.getClass().getName()));
        }
        try { writeAtomically(output.resolve(diagnostic), threadDump(timeout)); }
        catch (Throwable error) {
            System.err.println("HUNTERS_GATES_CITY_WATCHDOG_DUMP_ERROR: " + symbol(error.getClass().getName()));
        }
        System.err.println("HUNTERS_GATES_CITY_WATCHDOG_FAILED: " + fixture.label + " " + timeout.reason()
                + " deadline; step=" + timeout.step() + "; diagnostic=" + diagnostic);
        terminateDisposableJvm();
    }

    private void terminateDisposableJvm() {
        // Recheck immediately before the only process-termination operation.
        if (Boolean.getBoolean(fixture.property)) Runtime.getRuntime().halt(124);
    }

    private String threadDump(Timeout timeout) {
        StringBuilder text = new StringBuilder();
        append(text, "Disposable city fixture watchdog\nfixture=" + fixture.label + "\nrecorded_at=" + Instant.now()
                + "\nreason=" + timeout.reason() + "\nstep=" + timeout.step() + "\nstep_sequence=" + timeout.sequence()
                + "\nstep_elapsed_ms=" + timeout.stepElapsed() / 1_000_000L
                + "\ntotal_elapsed_ms=" + timeout.totalElapsed() / 1_000_000L
                + "\nstep_limit_ms=" + deadlines.stepLimit / 1_000_000L
                + "\ntotal_limit_ms=" + deadlines.totalLimit / 1_000_000L
                + "\nscope=platform thread states, lock identities and Java symbols only; unknown thread names redacted; no locals, objects, paths, arguments or environment\n"
                + "limits=candidates " + MAX_THREAD_CANDIDATES + ", threads " + MAX_THREADS + ", frames " + MAX_STACK_DEPTH
                + ", characters " + MAX_DUMP_CHARS + "\n");
        try {
            ThreadMXBean bean = ManagementFactory.getThreadMXBean();
            long[] ids = bean.getAllThreadIds();
            append(text, "observed_thread_count=" + ids.length + "\n");
            Arrays.sort(ids);
            ThreadInfo[] candidates = bean.getThreadInfo(Arrays.copyOf(ids, Math.min(ids.length, MAX_THREAD_CANDIDATES)), 0);
            var ordered = Arrays.stream(candidates).filter(info -> info != null)
                    .sorted(Comparator.comparingInt(CityFixtureWatchdog::priority).thenComparingLong(ThreadInfo::getThreadId)).toList();
            var selected = new LinkedHashSet<Long>();
            // Include the owner of a core thread's awaited lock even when its
            // arbitrary thread name would otherwise place it later in the dump.
            for (ThreadInfo info : ordered) {
                if (selected.size() >= MAX_THREADS) break;
                selected.add(info.getThreadId());
                if (priority(info) == 0 && info.getLockOwnerId() >= 0 && selected.size() < MAX_THREADS)
                    selected.add(info.getLockOwnerId());
            }
            ThreadInfo[] captured = bean.getThreadInfo(selected.stream().mapToLong(Long::longValue).toArray(),
                    bean.isObjectMonitorUsageSupported(), bean.isSynchronizerUsageSupported(), MAX_STACK_DEPTH);
            append(text, "selected_thread_count=" + captured.length + "\n");
            for (ThreadInfo info : captured) {
                if (info == null) continue;
                append(text, "\nthread_id=" + info.getThreadId() + " name=" + safeThreadName(info.getThreadName())
                        + " state=" + info.getThreadState() + " native=" + info.isInNative()
                        + " suspended=" + info.isSuspended() + " lock_owner_id=" + info.getLockOwnerId()
                        + " blocked_count=" + info.getBlockedCount() + " waited_count=" + info.getWaitedCount() + "\n");
                if (info.getLockInfo() != null) append(text, "  waiting_on=" + lock(info.getLockInfo()) + "\n");
                for (StackTraceElement frame : info.getStackTrace())
                    append(text, "  at " + symbol(frame.getClassName()) + "." + symbol(frame.getMethodName()) + ":" + frame.getLineNumber() + "\n");
                for (var held : info.getLockedMonitors()) append(text, "  monitor=" + lock(held) + " depth=" + held.getLockedStackDepth() + "\n");
                for (LockInfo held : info.getLockedSynchronizers()) append(text, "  synchronizer=" + lock(held) + "\n");
            }
        } catch (Throwable error) { append(text, "capture_error_class=" + symbol(error.getClass().getName()) + "\n"); }
        return text.toString();
    }

    private static int priority(ThreadInfo info) {
        String name = info.getThreadName();
        if (name.equals("Render thread") || name.equals("Server thread")) return 0;
        if (name.startsWith("Worker-Main-") || name.startsWith("IO-Worker-") || name.startsWith("ForkJoinPool")) return 1;
        return 2;
    }
    private static String safeThreadName(String name) {
        if (name.equals("Render thread") || name.equals("Server thread")
                || name.matches("(?:Worker-Main-|IO-Worker-|ForkJoinPool\\.commonPool-worker-)[0-9]+")) return name;
        return "<redacted>";
    }
    private static String lock(LockInfo info) { return symbol(info.getClassName()) + "@" + Integer.toHexString(info.getIdentityHashCode()); }
    private static String symbol(String value) {
        String safe = value.replaceAll("[^A-Za-z0-9_.$<>/-]", "?");
        return safe.substring(0, Math.min(safe.length(), 256));
    }
    private static void append(StringBuilder text, String value) {
        int remaining = MAX_DUMP_CHARS - text.length();
        if (remaining > 0) text.append(value, 0, Math.min(remaining, value.length()));
    }
    private static void writeAtomically(Path target, String value) throws IOException {
        Files.createDirectories(target.getParent());
        Path pending = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(pending, value);
        try { Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException unsupported) { Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING); }
    }

    /** Read-only pending-future observations. This separate daemon can never
     * hold up the deadline daemon, even if the management bean is slow. It
     * retains no world/thread object and never submits server work or writes
     * files. A pending stack is an observation, not proof of a causal caller. */
    static final class MovementStalls implements AutoCloseable {
        static final long PENDING_NANOS = 2_000_000_000L, SPACING_NANOS = 10_000_000_000L;
        static final int MAX_CAPTURES = 16, STACK_DEPTH = 32;
        @FunctionalInterface interface StackReader { ThreadInfo read(long threadId, int depth); }
        private record Pending(long id, long token, String step, long threadId, long submittedAt, CompletableFuture<?> future) {}
        private final Deadlines deadlines;
        private final StackReader reader;
        private final AtomicReference<Pending> pending = new AtomicReference<>();
        private final AtomicLong identities = new AtomicLong();
        private final Thread worker;
        private volatile boolean closed;
        private volatile String published = "";
        private volatile int captures;
        private long lastIdentity = -1, lastCapture;

        MovementStalls(Deadlines deadlines) {
            this(deadlines, (id, depth) -> ManagementFactory.getThreadMXBean().getThreadInfo(id, depth));
        }
        MovementStalls(Deadlines deadlines, StackReader reader) {
            this.deadlines = deadlines;
            this.reader = reader;
            worker = new Thread(this::monitor, "HuntersGates-city-movement-stall-observer");
            worker.setDaemon(true);
        }
        void start() { worker.start(); }
        boolean register(long token, String name, long threadId, long submittedAt, CompletableFuture<?> future) {
            State state = deadlines.snapshot();
            if (closed || captures >= MAX_CAPTURES || !isMovementCheckpoint(name) || threadId <= 0 || future == null
                    || future.isDone() || state.phase() != Phase.ACTIVE || state.sequence() != token || !state.step().equals(name)) return false;
            Pending value = new Pending(identities.incrementAndGet(), token, name, threadId, submittedAt, future);
            pending.set(value);
            // Close/completion can race registration; never retain a late
            // future or let it attach to another step's observation window.
            if (!current(value) || future.isDone()) { pending.compareAndSet(value, null); return false; }
            LockSupport.unpark(worker);
            return true;
        }
        void clear(CompletableFuture<?> future) {
            Pending value = pending.get();
            if (value != null && value.future() == future) pending.compareAndSet(value, null);
        }
        void clear() { pending.set(null); }
        String snapshot() { return published; }
        @Override public void close() { closed = true; clear(); worker.interrupt(); }

        private void monitor() {
            while (!closed && captures < MAX_CAPTURES && deadlines.snapshot().phase() == Phase.ACTIVE) {
                sample(System.nanoTime());
                LockSupport.parkNanos(POLL_NANOS);
                Thread.interrupted();
            }
            clear();
        }
        private boolean current(Pending value) {
            State state = deadlines.snapshot();
            return !closed && pending.get() == value && state.phase() == Phase.ACTIVE
                    && state.sequence() == value.token() && state.step().equals(value.step());
        }
        /** Also exercised with a controlled reader by the separate JVM checks. */
        void sample(long now) {
            Pending value = pending.get();
            if (value == null || captures >= MAX_CAPTURES || value.id() == lastIdentity || !current(value)
                    || value.future().isDone() || now - value.submittedAt() < PENDING_NANOS
                    || captures > 0 && now - lastCapture < SPACING_NANOS) return;
            lastIdentity = value.id(); lastCapture = now; int number = ++captures;
            long captureStarted = System.nanoTime();
            ThreadInfo info = null; String error = null;
            try { info = reader.read(value.threadId(), STACK_DEPTH); }
            catch (Throwable failure) { error = symbol(failure.getClass().getName()); }
            long captureElapsed = Math.max(0, System.nanoTime() - captureStarted);
            boolean sameScope = current(value), completed = value.future().isDone();
            String association = !sameScope ? "scope_changed_during_capture" : completed ? "future_completed_during_capture"
                    : info == null ? "thread_unavailable" : "pending_before_and_after_capture";
            StringBuilder text = new StringBuilder(published);
            if (text.isEmpty()) append(text, "Bounded native movement checkpoint stall observations\n"
                    + "scope=actual server thread ID; Java symbols and lock identity only; no world queries or mutation; a pending stack is not causal proof\n"
                    + "limits=captures " + MAX_CAPTURES + ", frames " + STACK_DEPTH + ", characters " + MAX_DUMP_CHARS
                    + ", pending_ms 2000, spacing_ms 10000, one_capture_per_future=true\n");
            append(text, "\ncapture=" + number + " recorded_at=" + Instant.now() + " step_sequence=" + value.token()
                    + " step=" + value.step() + "\nthread_id=" + value.threadId() + " pending_before_capture_ms=" + (now - value.submittedAt()) / 1_000_000L
                    + " capture_elapsed_ms=" + captureElapsed / 1_000_000L + " association=" + association
                    + " future_completed_after_capture=" + completed + " same_scope_after_capture=" + sameScope + "\n");
            if (error != null) append(text, "capture_error_class=" + error + "\n");
            if (info != null) {
                append(text, "state=" + info.getThreadState() + " native=" + info.isInNative() + " suspended=" + info.isSuspended()
                        + " lock_owner_id=" + info.getLockOwnerId() + "\n");
                if (info.getLockInfo() != null) append(text, "waiting_on=" + lock(info.getLockInfo()) + "\n");
                StackTraceElement[] stack = info.getStackTrace();
                for (int index = 0; index < Math.min(stack.length, STACK_DEPTH); index++) {
                    StackTraceElement frame = stack[index];
                    append(text, "  at " + symbol(frame.getClassName()) + "." + symbol(frame.getMethodName()) + ":" + frame.getLineNumber() + "\n");
                }
            }
            published = text.toString();
        }
    }

    enum Phase { ACTIVE, FINISHED, TIMED_OUT }
    record NativeClock(long entry,long limit,long current) {}
    record State(long sequence, String step, long stepStart, Phase phase, Timeout timeout,NativeClock nativeClock) {}
    record Timeout(long sequence, String step, String reason, long stepElapsed, long totalElapsed) {}

    /** Pure atomic state machine, also exercised by the separate JVM checks. */
    static final class Deadlines {
        private final AtomicReference<State> state = new AtomicReference<>(new State(0, "", 0, Phase.ACTIVE, null,null));
        private final long totalStart;
        private final long totalLimit;
        private final long stepLimit;
        Deadlines(long totalStart, long totalLimit, long stepLimit) {
            if (totalLimit <= 0 || stepLimit <= 0) throw new IllegalArgumentException("Positive fixture deadlines required");
            this.totalStart = totalStart; this.totalLimit = totalLimit; this.stepLimit = stepLimit;
        }
        State snapshot() { return state.get(); }
        long beginStep(String name, long now) {
            return begin(name,now,false);
        }
        long beginNativeStep(String name,long now){return begin(name,now,true);}
        private long begin(String name,long now,boolean nativeWait){
            String safe = name.replaceAll("[^A-Za-z0-9 _./:,-]", "?");
            safe = safe.substring(0, Math.min(safe.length(), 160));
            while (true) {
                State previous = state.get();
                if (previous.phase() != Phase.ACTIVE) return -1;
                if (expire(previous, now) != null) return -1;
                State next = new State(previous.sequence() + 1, safe, now, Phase.ACTIVE, null,
                        nativeWait?new NativeClock(-1,-1,-1):null);
                if (state.compareAndSet(previous, next)) return next.sequence();
            }
        }
        /** Refresh only on an observed native clock advance for this exact step.
         * Equal observations and late callbacks cannot extend a stalled step. */
        boolean nativeProgress(long token,long entry,long limit,long current,long now){
            return nativeProgress(token,entry,limit,current,now,now);
        }
        boolean nativeProgress(long token,long entry,long limit,long current,long observedAt,long now){
            if(entry<0||limit<=entry||current<entry||(current-entry)%50!=0)
                throw new IllegalArgumentException("Invalid native clock observation");
            while(true){
                State previous=state.get();
                if(previous.phase()!=Phase.ACTIVE||previous.sequence()!=token||previous.nativeClock()==null||previous.step().isEmpty())return false;
                if(expire(previous,now)!=null)return false;
                if(observedAt>now||observedAt<previous.stepStart())throw new IllegalArgumentException("Stale or future native observation time");
                var old=previous.nativeClock();
                if(old.entry()>=0&&(entry!=old.entry()||limit!=old.limit()||current<old.current()))
                    throw new IllegalArgumentException("Native wait identity, deadline or clock changed");
                if(old.entry()>=0&&current==old.current())return true;
                long progressedAt=old.entry()>=0&&current>old.current()?observedAt:previous.stepStart();
                State next=new State(token,previous.step(),progressedAt,Phase.ACTIVE,null,new NativeClock(entry,limit,current));
                if(state.compareAndSet(previous,next))return expire(next,now)==null;
            }
        }
        boolean completeStep(long token, long now) {
            State previous = state.get();
            return previous.phase() == Phase.ACTIVE && previous.sequence() == token && !previous.step().isEmpty()
                    && expire(previous, now) == null
                    && (previous.nativeClock()==null||previous.nativeClock().entry()>=0)
                    && state.compareAndSet(previous, new State(token, "", 0, Phase.ACTIVE, null,null));
        }
        boolean finish(long now) {
            while (true) {
                State previous = state.get();
                if (previous.phase() != Phase.ACTIVE) return previous.phase() == Phase.FINISHED;
                if (expire(previous, now) != null) return false;
                if (state.compareAndSet(previous, new State(previous.sequence(), previous.step(), previous.stepStart(), Phase.FINISHED, null,previous.nativeClock()))) return true;
            }
        }
        Timeout expire(State observed, long now) {
            if (observed.phase() != Phase.ACTIVE) return null;
            long totalElapsed = now - totalStart;
            long stepElapsed = observed.step().isEmpty() ? 0 : now - observed.stepStart();
            String reason = totalElapsed > totalLimit ? "total"
                    : observed.nativeClock()!=null&&observed.nativeClock().entry()>=0&&observed.nativeClock().current()>observed.nativeClock().limit()?"native-schedule"
                    : !observed.step().isEmpty() && stepElapsed > stepLimit ? observed.nativeClock()==null?"step":"native-clock-stall" : null;
            if (reason == null) return null;
            Timeout timeout = new Timeout(observed.sequence(), observed.step().isEmpty() ? "between fixture steps" : observed.step(), reason, stepElapsed, totalElapsed);
            return state.compareAndSet(observed, new State(observed.sequence(), observed.step(), observed.stepStart(), Phase.TIMED_OUT, timeout,observed.nativeClock())) ? timeout : null;
        }
    }
}
