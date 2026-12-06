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
    private final Object reportLock = new Object();
    // Only completed report publications are retained. No mutable fixture,
    // client, country or native planning data is traversed by the watchdog.
    private String latestReport = "{}";
    private final AtomicReference<FrozenObservation> charterObservation = new AtomicReference<>();
    private final AtomicReference<RailControllerPublication> railControllerObservation = new AtomicReference<>();

    CityFixtureWatchdog(Fixture fixture, Path output, long startedAt, long totalLimit, long stepLimit) {
        if (!Boolean.getBoolean(fixture.property))
            throw new IllegalStateException("City watchdog requires its explicitly enabled disposable fixture");
        this.fixture = fixture;
        this.output = output;
        deadlines = new Deadlines(startedAt, totalLimit, stepLimit);
        monitor = new Thread(this::monitor, "HuntersGates-city-fixture-watchdog");
        monitor.setDaemon(true);
        monitor.start();
    }

    long beginStep(String name, long startedAt) { return deadlines.beginStep(name, startedAt); }
    long beginNativeStep(String name,long startedAt){return deadlines.beginNativeStep(name,startedAt);}
    boolean nativeProgress(long token,long entry,long limit,long current,long observedAt){
        boolean accepted=deadlines.nativeProgress(token,entry,limit,current,observedAt,System.nanoTime());
        if(!accepted)LockSupport.unpark(monitor);
        return accepted;
    }
    boolean completeStep(long token) {
        boolean completed = deadlines.completeStep(token, System.nanoTime());
        if (!completed) LockSupport.unpark(monitor);
        return completed;
    }
    boolean active() { return deadlines.snapshot().phase() == Phase.ACTIVE; }

    /** Close wins atomically against a pending timeout, before reporting success. */
    boolean finish() {
        boolean completed = deadlines.finish(System.nanoTime());
        monitor.interrupt();
        closeCharterObservation();
        closeRailControllerObservation();
        return completed;
    }

    @Override public void close() { finish(); }

    /** A late render/server callback must never replace a watchdog failure. */
    void publishReport(String json) throws IOException {
        synchronized (reportLock) {
            if (deadlines.snapshot().phase() == Phase.TIMED_OUT) return;
            writeAtomically(output.resolve("result.json"), json);
            latestReport = json;
        }
    }


    /**
     * A pure publication slot: only opaque identities, deadline-state snapshots
     * and already-frozen bounded JSON. No native helper, Supplier or report lock.
     */
    static final class FrozenObservation {
        private final Object owner;
        private final Deadlines deadlines;
        private Object context;
        private long step=-1,version=-1;
        private boolean closed;
        private volatile String json;
        FrozenObservation(Object owner,Deadlines deadlines){this.owner=owner;this.deadlines=deadlines;}
        synchronized boolean bind(Object owner,Object context,long step){
            State state=deadlines.snapshot();
            if(closed||this.owner!=owner||context==null||state.phase()!=Phase.ACTIVE
                    ||state.step().isEmpty()||state.sequence()!=step||step<=this.step)return false;
            this.context=context;this.step=step;version=-1;return true;
        }
        synchronized boolean accepts(Object owner,Object context,long step){
            State state=deadlines.snapshot();
            return !closed&&this.owner==owner&&this.context==context&&this.step==step
                    &&state.phase()==Phase.ACTIVE&&!state.step().isEmpty()&&state.sequence()==step;
        }
        boolean publish(Object owner,Object context,long step,long version,String json,boolean closing){
            if(json==null||json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>8192)return false;
            int lines=1;for(int i=0;i<json.length();i++)if(json.charAt(i)=='\n'&&++lines>512)return false;
            synchronized(this){
                State state=deadlines.snapshot();
                if(closed||this.owner!=owner||this.context!=context||this.step!=step||version<=this.version
                        ||state.phase()!=Phase.ACTIVE||state.sequence()!=step||(!closing&&state.step().isEmpty()))return false;
                this.version=version;this.json=json;
                if(closing){closed=true;this.context=null;}
                return true;
            }
        }
        synchronized void close(Object owner){
            if(this.owner==owner){closed=true;context=null;}
        }
        synchronized void unavailable(Object owner,String type){
            if(this.owner!=owner||closed||json!=null)return;
            JsonObject failure=new JsonObject();
            failure.addProperty("schema",1);failure.addProperty("observer_unavailable",symbol(type));
            failure.addProperty("scope","initialization failed; no native result is inferred");
            json=failure.toString();closed=true;context=null;
        }
    }
    FrozenObservation openCharterObservation(Object owner){
        try{
            if(fixture!=Fixture.MODERN||owner==null||deadlines.snapshot().phase()!=Phase.ACTIVE)return null;
            FrozenObservation slot=new FrozenObservation(owner,deadlines);
            return charterObservation.compareAndSet(null,slot)?slot:null;
        }catch(Throwable ignored){return null;}
    }
    void charterObservationUnavailable(Object owner,String type){
        try{
            FrozenObservation slot=charterObservation.get();
            if(slot==null){
                FrozenObservation failure=new FrozenObservation(owner,deadlines);
                if(charterObservation.compareAndSet(null,failure))slot=failure;else slot=charterObservation.get();
            }
            slot.unavailable(owner,type);
        }catch(Throwable ignored){}
    }
    String charterObservationJson(){
        FrozenObservation slot=charterObservation.get();return slot==null?null:slot.json;
    }
    private void closeCharterObservation(){
        try{FrozenObservation slot=charterObservation.get();if(slot!=null)slot.close(slot.owner);}
        catch(Throwable ignored){}
    }

    /** Separate bounded pure slot; it never retains or invokes the scalar observer. */
    static final class RailControllerPublication {
        private final Object owner;
        private final Deadlines deadlines;
        private Object context;
        private long step=-1,version=-1;
        private boolean closed;
        private volatile String json;
        RailControllerPublication(Object owner,Deadlines deadlines){this.owner=owner;this.deadlines=deadlines;}
        synchronized boolean bind(Object owner,Object context,long step){
            State state=deadlines.snapshot();
            if(closed||this.owner!=owner||context==null||state.phase()!=Phase.ACTIVE
                    ||state.step().isEmpty()||state.sequence()!=step||step<=this.step)return false;
            this.context=context;this.step=step;version=-1;return true;
        }
        synchronized boolean accepts(Object owner,Object context,long step){
            State state=deadlines.snapshot();
            return !closed&&this.owner==owner&&this.context==context&&this.step==step
                    &&state.phase()==Phase.ACTIVE&&!state.step().isEmpty()&&state.sequence()==step;
        }
        private static boolean bounded(String json){
            if(json==null)return false;
            int lines=1,line=0,maxLine=0;
            for(int i=0;i<json.length();i++){
                if(json.charAt(i)=='\n'){lines++;maxLine=Math.max(maxLine,line);line=0;}else line++;
            }
            maxLine=Math.max(maxLine,line);
            return json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+2L*lines+64<=65536
                    &&maxLine+66<=512;
        }
        boolean publish(Object owner,Object context,long step,long version,String json,boolean closing){
            if(!bounded(json))return false;
            synchronized(this){
                State state=deadlines.snapshot();
                if(closed||this.owner!=owner||this.context!=context||this.step!=step||version<=this.version
                        ||state.phase()!=Phase.ACTIVE||state.sequence()!=step||(!closing&&state.step().isEmpty()))return false;
                this.version=version;this.json=json;
                if(closing){closed=true;this.context=null;}
                return true;
            }
        }
        synchronized void close(Object owner){
            if(this.owner==owner){closed=true;context=null;}
        }
        synchronized void unavailable(Object owner,String type){
            if(this.owner!=owner||closed||json!=null)return;
            JsonObject failure=new JsonObject();failure.addProperty("schema",1);
            failure.addProperty("observer_unavailable",type.substring(0,Math.min(type.length(),48)));
            failure.addProperty("scope","Initialization failed; no native result is inferred");
            String value=new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(failure);
            if(bounded(value))json=value;
            closed=true;context=null;
        }
    }
    RailControllerPublication openRailControllerObservation(Object owner){
        try{
            if(fixture!=Fixture.MODERN||owner==null||deadlines.snapshot().phase()!=Phase.ACTIVE)return null;
            RailControllerPublication slot=new RailControllerPublication(owner,deadlines);
            return railControllerObservation.compareAndSet(null,slot)?slot:null;
        }catch(Throwable ignored){return null;}
    }
    void railControllerUnavailable(String type){
        try{
            Object owner=new Object();RailControllerPublication failure=new RailControllerPublication(owner,deadlines);
            if(railControllerObservation.compareAndSet(null,failure))failure.unavailable(owner,type);
        }catch(Throwable ignored){}
    }
    String railControllerJson(){
        RailControllerPublication slot=railControllerObservation.get();return slot==null?null:slot.json;
    }
    private void closeRailControllerObservation(){
        try{RailControllerPublication slot=railControllerObservation.get();if(slot!=null)slot.close(slot.owner);}
        catch(Throwable ignored){}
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
        String diagnostic = "diagnostic-watchdog-" + fixture.label + ".txt";
        closeCharterObservation();
        closeRailControllerObservation();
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
                try{
                    String charterJson=charterObservationJson();
                    if(charterJson!=null){
                        failed.add("journey_charter_availability_observation",JsonParser.parseString(charterJson));
                        details.addProperty("charter_observation_scope","separately timestamped last frozen transition; publication closed at timeout; no world or future query");
                    }
                }catch(Throwable error){details.addProperty("charter_observation_error",symbol(error.getClass().getName()));}
                try{
                    String controllerJson=railControllerJson();
                    if(controllerJson!=null){
                        failed.add("rail_boarding_controller_observation",JsonParser.parseString(controllerJson));
                        details.addProperty("rail_controller_observation_scope","last frozen scalar transition; publication closed at timeout; no world or future query");
                    }
                }catch(Throwable error){details.addProperty("rail_controller_observation_error",symbol(error.getClass().getName()));}
                if (fixture == Fixture.MODERN) {
                    try {
                        java.util.Map<String,Object> roadDriver=RoadDriverDecisionObservation.snapshot(true);
                        if(!roadDriver.isEmpty()){
                            failed.add("road_driver_decision_observation",new GsonBuilder().serializeNulls().create().toJsonTree(roadDriver));
                            details.addProperty("road_driver_observation_scope","Closed references and copied retained scalar rows; no world, native, future or stack query.");
                        }
                    }catch(Throwable error){details.addProperty("road_driver_observation_error",symbol(error.getClass().getName()));}
                    try {
                        if (Boolean.getBoolean("huntersgates.modernSlowTickObservation")) {
                            ModernSlowTickObservation.finish(); // Stop only our daemon; no join or fresh stack request.
                            java.util.Map<String,Object> slowTicks = ModernSlowTickObservation.snapshot();
                            if (!slowTicks.isEmpty()) {
                                JsonObject terminalSlowTicks = new GsonBuilder().serializeNulls().create().toJsonTree(slowTicks).getAsJsonObject();
                                terminalSlowTicks.addProperty("copied_at", Instant.now().toString());
                                terminalSlowTicks.addProperty("terminal_publication_scope", "Observer stop requested, then existing bounded first4/latest12 rows copied. copied_at is a report-assembly observation point, not a new stack sample, completed file write or atomic native state. An in-flight JVM request need not be retained. The older runtime_cost publication remains unchanged; no world, future or fresh stack query.");
                                failed.add("modern_slow_tick_terminal_observation", terminalSlowTicks);
                            }
                        }
                    } catch (Throwable error) { details.addProperty("modern_slow_tick_terminal_error", symbol(error.getClass().getName())); }
                }
                writeAtomically(output.resolve("result.json"), new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(failed));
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
