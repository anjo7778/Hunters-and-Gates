package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.test.client.mixin.ModernRuntimeLevelAccess;
import com.huntersandgates.transport.service.TransportState;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;

/** Read-only, bounded observations for the disposable modern rendered fixture.
 * No method requests chunks, changes a native work list, or drives simulation. */
public final class ModernRuntimeCostProbe {
    public enum Window { SETUP, JOURNEYS, REOPEN }
    private static final int MAX_SESSIONS = 4, RESOURCE_INTERVAL = 20;
    private static final Object LOCK = new Object();
    private static final WeakHashMap<MinecraftServer, Session> SERVERS = new WeakHashMap<>();
    private static final List<Session> SESSIONS = new ArrayList<>();
    private static final ThreadLocal<Tick> TICK = new ThreadLocal<>();
    private static final ThreadLocal<Advance> ADVANCE = new ThreadLocal<>();
    private static final Metrics TOTAL = new Metrics();
    private static final Metrics[] WINDOWS = {new Metrics(), new Metrics(), new Metrics()};
    private static volatile Window window = Window.SETUP;
    private static volatile boolean armed;
    private static volatile CityFixtureWatchdog tickObserver;
    private static long droppedSessions, unbalancedContexts, activeTicks, activePasses, observerErrors;

    private ModernRuntimeCostProbe() {}

    /** Called once at the actual client fixture's start, before it opens a world. */
    public static void arm() {
        if (!Boolean.getBoolean("huntersgates.modernSmoke")) return;
        synchronized (LOCK) {
            if (armed) throw new IllegalStateException("The disposable modern cost observer was already armed");
            armed = true;
        }
    }

    public static void window(Window value) { window = java.util.Objects.requireNonNull(value); }

    /** One disposable fixture; no owner lookup or native event is added. */
    static void observeTicks(CityFixtureWatchdog observer) { tickObserver = observer; }

    public static void beginTick(MinecraftServer server) {
        if (!armed || server.overworld() == null || !ModernWorldServer.enabled(server.overworld())) return;
        long began = System.nanoTime();
        Tick tick;
        synchronized (LOCK) {
            if (TICK.get() != null) { unbalancedContexts++; TICK.remove(); activeTicks = Math.max(0, activeTicks - 1); }
            Session session = SERVERS.get(server);
            if (session == null) {
                if (SESSIONS.size() >= MAX_SESSIONS) { droppedSessions++; return; }
                session = new Session(SESSIONS.size() + 1); SESSIONS.add(session); SERVERS.put(server, session);
            }
            tick = new Tick(server, session, WINDOWS[window.ordinal()], server.overworld().getGameTime(), began);
            TICK.set(tick);
            activeTicks++;
        }
        publishTick(tick, began, false);
    }

    public static void endTick(MinecraftServer server) {
        Tick tick = TICK.get(); if (tick == null || tick.server != server) return;
        long elapsed = Math.max(0, System.nanoTime() - tick.began);
        TICK.remove();
        synchronized (LOCK) {
            activeTicks--;
            if (ADVANCE.get() != null) { unbalancedContexts++; ADVANCE.remove(); activePasses = Math.max(0, activePasses - 1); }
            tick.session.ticks++; tick.session.first = Math.min(tick.session.first, tick.gameTick); tick.session.last = tick.gameTick;
            TOTAL.tick(tick.gameTick, elapsed); tick.window.tick(tick.gameTick, elapsed);
        }
        publishTick(tick, System.nanoTime(), true);
        // Counting takes place after the native tick's end timestamp. These
        // O(1) sizes do not enumerate holders/entities or join generation futures.
        if (tick.session.ticks % RESOURCE_INTERVAL == 0 || tick.window.resourceSamples == 0) sampleResources(tick);
    }

    private static void publishTick(Tick tick, long observedAt, boolean returned) {
        var observer = tickObserver;
        if (observer == null) return;
        try { observer.serverProgress(tick.session.index, tick.session.ticks, tick.gameTick, observedAt, returned); }
        catch (RuntimeException failure) { synchronized (LOCK) { observerErrors++; } }
    }

    public static void beginAdvance(MinecraftServer server, Object nativeData, int budget) {
        Tick tick = TICK.get(); if (tick == null || tick.server != server) return;
        long began = System.nanoTime();
        // Read the existing saved-data attachment directly. Calling the service
        // lookup here could initialize state before the real owner does so.
        var services = nativeData instanceof SocietyServicesCarrier carrier ? carrier.hg$getServices() : null;
        TransportState expected = services == null ? null : services.transport();
        synchronized (LOCK) {
            if (ADVANCE.get() != null) { unbalancedContexts++; activePasses = Math.max(0, activePasses - 1); }
            ADVANCE.set(new Advance(tick, expected, budget, began)); activePasses++;
        }
    }

    public static void endAdvance(MinecraftServer server) {
        Advance advance = ADVANCE.get(); if (advance == null || advance.tick.server != server) return;
        long elapsed = Math.max(0, System.nanoTime() - advance.began);
        ADVANCE.remove();
        synchronized (LOCK) {
            activePasses--; TOTAL.transportPasses.add(elapsed); advance.tick.window.transportPasses.add(elapsed);
        }
    }

    /** Observes the list the real method returned; it never replaces or consumes it. */
    public static void returnedWork(TransportState owner, int requestedBudget, List<UUID> original) {
        Advance advance = ADVANCE.get();
        if (advance == null || advance.expected != owner || original == null) return;
        int count = original.size();
        boolean violation = requestedBudget != advance.budget || count > Math.min(32, Math.max(0, requestedBudget));
        synchronized (LOCK) {
            TOTAL.work(requestedBudget, count, violation); advance.tick.window.work(requestedBudget, count, violation);
        }
    }

    private static void sampleResources(Tick tick) {
        long began = System.nanoTime(); int chunks = 0, entities = 0, levels = 0;
        try {
            for (var level : tick.server.getAllLevels()) {
                chunks += level.getChunkSource().getLoadedChunksCount();
                entities += ((ModernRuntimeLevelAccess) level).hg$visibleEntityManager().count(); levels++;
            }
            var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            long elapsed = Math.max(0, System.nanoTime() - began);
            synchronized (LOCK) {
                TOTAL.resources(chunks, entities, levels, heap.getUsed(), heap.getCommitted(), elapsed);
                tick.window.resources(chunks, entities, levels, heap.getUsed(), heap.getCommitted(), elapsed);
            }
        } catch (RuntimeException observationFailure) {
            // Diagnostics must not change gameplay if an observation API fails.
            synchronized (LOCK) { observerErrors++; }
        }
    }

    /** All world reads already happened on the native server thread. */
    public static Map<String, Object> snapshot() {
        synchronized (LOCK) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("schema", 1); result.put("clock", "System.nanoTime"); result.put("observer", "native_head_return_v1");
            result.put("scope", "Active MinecraftServer.tickServer calls, including native mods/save/network work; scheduler sleep and paused integrated-server loops are outside. Includes setup, actual journeys and reopen. Transport counts are returned work-list IDs, not asserted completed trips. Diagnostic timing on the recorded JVM, not a machine-independent FPS claim.");
            result.put("resource_scope", "Once per 20 active ticks (plus the first tick of each window), sum ServerChunkCache visible chunk-holder map sizes and PersistentEntitySectionManager visible entity-store counts across loaded levels, and sample MemoryMXBean heap use/commitment. These are not all FULL/ticking chunks, saved civilians, or offscreen native fleet records. Heap samples cover this complete client/server JVM, not the addon alone, and can miss between-sample peaks; they exclude nonheap/native memory and do not force garbage collection.");
            result.put("environment", environment());
            result.put("limits", Map.of("max_sessions", MAX_SESSIONS, "windows", WINDOWS.length, "histogram_buckets", 64, "resource_interval_ticks", RESOURCE_INTERVAL));
            result.put("sessions", SESSIONS.stream().map(Session::snapshot).toList());
            result.put("dropped_sessions", droppedSessions); result.put("unbalanced_contexts", unbalancedContexts);
            result.put("active_ticks", activeTicks); result.put("active_transport_passes", activePasses); result.put("observer_errors", observerErrors);
            result.put("totals", TOTAL.snapshot());
            result.put("windows", Map.of("setup", WINDOWS[0].snapshot(), "journeys", WINDOWS[1].snapshot(), "reopen", WINDOWS[2].snapshot()));
            return Map.copyOf(result);
        }
    }

    private static Map<String, Object> environment() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("available_processors", Runtime.getRuntime().availableProcessors());
        result.put("heap_max_bytes", Runtime.getRuntime().maxMemory());
        result.put("java_version", System.getProperty("java.version")); result.put("vm_name", System.getProperty("java.vm.name"));
        result.put("os_name", System.getProperty("os.name")); result.put("os_arch", System.getProperty("os.arch"));
        result.put("jvm_limits", ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .filter(value -> value.startsWith("-Xmx") || value.startsWith("-Xms") || value.startsWith("-XX:ActiveProcessorCount=")).toList());
        result.put("scope", "JVM-visible processor availability and heap limit; the processor count may be explicitly capped and is not a physical-host core count. The rendered fixture uses its existing 30 FPS cap and five-chunk view/simulation settings.");
        return Map.copyOf(result);
    }

    private record Tick(MinecraftServer server, Session session, Metrics window, long gameTick, long began) {}
    private record Advance(Tick tick, TransportState expected, int budget, long began) {}

    /** Kept after a weak server key disappears; this object retains no world/server. */
    private static final class Session {
        final int index; long first = Long.MAX_VALUE, last = -1, ticks;
        Session(int index) { this.index = index; }
        Map<String, Object> snapshot() { return Map.of("index", index, "first_game_tick", ticks == 0 ? -1 : first, "last_game_tick", last, "tick_samples", ticks); }
    }

    private static final class Metrics {
        final Histogram serverTicks = new Histogram(), transportPasses = new Histogram();
        long first = Long.MAX_VALUE, last = -1, workLists, nonemptyWorkLists, returnedWork, budgetViolations;
        long resourceSamples, resourceObservationNanos, heapUsed, heapCommitted;
        int maxWork, maxBudget, loadedChunks, visibleEntities, levels;
        void tick(long gameTick, long nanos) { first = Math.min(first, gameTick); last = gameTick; serverTicks.add(nanos); }
        void work(int budget, int count, boolean violation) {
            workLists++; if (count > 0) nonemptyWorkLists++; returnedWork = add(returnedWork, count);
            maxWork = Math.max(maxWork, count); maxBudget = Math.max(maxBudget, budget); if (violation) budgetViolations++;
        }
        void resources(int chunks, int entities, int levelCount, long used, long committed, long nanos) {
            resourceSamples++; loadedChunks = Math.max(loadedChunks, chunks); visibleEntities = Math.max(visibleEntities, entities);
            levels = Math.max(levels, levelCount); heapUsed = Math.max(heapUsed, used); heapCommitted = Math.max(heapCommitted, committed);
            resourceObservationNanos = add(resourceObservationNanos, nanos);
        }
        Map<String, Object> snapshot() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("first_game_tick", serverTicks.count == 0 ? -1 : first); result.put("last_game_tick", last);
            result.put("server_ticks", serverTicks.snapshot()); result.put("transport_passes", transportPasses.snapshot());
            result.put("transport_work_lists", workLists); result.put("transport_nonempty_work_lists", nonemptyWorkLists);
            result.put("transport_returned_work_items", returnedWork); result.put("transport_max_work_items", maxWork);
            result.put("transport_max_requested_budget", maxBudget); result.put("transport_budget_violations", budgetViolations);
            result.put("resource_samples", resourceSamples); result.put("loaded_chunk_holders_high_water", loadedChunks);
            result.put("visible_entities_high_water", visibleEntities); result.put("levels_high_water", levels);
            result.put("sampled_jvm_heap_used_high_water_bytes", heapUsed); result.put("sampled_jvm_heap_committed_high_water_bytes", heapCommitted);
            result.put("resource_observation_nanos", resourceObservationNanos); return Map.copyOf(result);
        }
    }

    /** Fixed logarithmic bins retain exact count/sum/min/max and bounded percentile upper bounds. */
    private static final class Histogram {
        final long[] buckets = new long[64]; long count, sum, minimum = Long.MAX_VALUE, maximum;
        void add(long nanos) {
            int bin = nanos == 0 ? 0 : 64 - Long.numberOfLeadingZeros(nanos);
            buckets[bin]++; count++; sum = ModernRuntimeCostProbe.add(sum, nanos);
            minimum = Math.min(minimum, nanos); maximum = Math.max(maximum, nanos);
        }
        long percentile(int percent) {
            if (count == 0) return 0;
            long rank = Math.max(1, (count * percent + 99) / 100), seen = 0;
            for (int i = 0; i < buckets.length; i++) {
                seen += buckets[i]; if (seen >= rank) return i == 63 ? Long.MAX_VALUE : (1L << i) - 1;
            }
            return Long.MAX_VALUE;
        }
        Map<String, Object> snapshot() {
            return Map.of("count", count, "sum_nanos", sum, "min_nanos", count == 0 ? 0 : minimum, "max_nanos", maximum,
                    "mean_nanos", count == 0 ? 0.0 : sum / (double) count, "p50_upper_nanos", percentile(50),
                    "p95_upper_nanos", percentile(95), "p99_upper_nanos", percentile(99),
                    "buckets", java.util.Arrays.stream(buckets).boxed().toList());
        }
    }

    private static long add(long left, long right) { return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right; }
}
