package com.huntersandgates.test;

import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import net.minecraft.Util;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reproduces the native completed-save-future/live-generation-claim unload loop. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesUnloadDrainGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final int FAILURE_GUARD = 4_096;

    private LostCitiesUnloadDrainGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nativeUnloadYieldsUntilAnExpiredServerWaitReleasesItsClaim(GameTestHelper helper) throws Exception {
        try (Fixture fixture = new Fixture(helper)) {
            fixture.publish(true, true);
            fixture.installSession();
            CityGenerationCoordinator.retainDrainingTickets(fixture.level);
            var saveFuture = fixture.holder.getSaveSyncFuture();
            helper.assertTrue(saveFuture.isDone() && fixture.holder.getLatestChunk() == null,
                    "The isolated actual holder starts with its native completed save future and no chunk to write");
            fixture.scheduleHeldUnload();

            AtomicInteger firstCalls = new AtomicInteger();
            fixture.unloadPass(guardedBudget(firstCalls));
            helper.assertTrue(firstCalls.get() > 1 && firstCalls.get() < FAILURE_GUARD
                            && !fixture.released.get() && fixture.holder.getGenerationRefCount() == 1
                            && !fixture.holder.isReadyForSaving() && fixture.unloads.size() == 1
                            && fixture.pending.get(fixture.key) == fixture.holder,
                    "The transformed native pass yields after actual self-rescheduling without dropping the callback or its live claim");

            // The first pass has restored every borrowed ChunkMap field before
            // the actual server boundary polls its real chunk-main executor.
            // An expired deadline models a pass that used up stopServer's 1 ms
            // allowance. Calling source.pollTask here would hide the outer bug.
            int boundaries = 0;
            while (!fixture.released.get() && boundaries++ < 64) fixture.expiredNativeWait();
            helper.assertTrue(fixture.released.get() && fixture.holder.getGenerationRefCount() == 0
                            && fixture.holder.isReadyForSaving() && fixture.unloads.size() == 1
                            && fixture.pending.get(fixture.key) == fixture.holder,
                    "The actual transformed MinecraftServer wait boundary executes the queued release despite its expired deadline");

            fixture.unloadPass(guardedBudget(new AtomicInteger()));
            helper.assertTrue(fixture.unloads.isEmpty() && !fixture.pending.containsKey(fixture.key)
                            && fixture.holder.getSaveSyncFuture() == saveFuture && saveFuture.isDone(),
                    "The next native unload pass completes the preserved callback only after its original generation claim is released");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void unloadBudgetsPreserveUnownedLifecycleScopeAndNativeFalse(GameTestHelper helper) throws Exception {
        try (Fixture fixture = new Fixture(helper)) {
            BooleanSupplier original = () -> true;
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, original) == original,
                    "An absent coordinator leaves the native supplier identity unchanged");
            fixture.publish(false, false);
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, original) == original,
                    "A legacy schema-1 plan does not acquire a shutdown unload budget");
            fixture.publish(true, false);
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, original) == original,
                    "A legacy terrain-policy plan does not acquire a shutdown unload budget");
            fixture.publish(true, true);
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, original) == original,
                    "A schema-3 plan without a started coordinator keeps the native supplier");
            fixture.installSession();
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, original) == original,
                    "An owned session that is not draining keeps the native supplier");

            CityGenerationCoordinator.retainDrainingTickets(fixture.level);
            AtomicInteger delegated = new AtomicInteger();
            BooleanSupplier nativeChanges = () -> delegated.incrementAndGet() == 2;
            BooleanSupplier limited = CityGenerationCoordinator.limitUnloadPass(fixture.level, nativeChanges);
            helper.assertTrue(limited != nativeChanges && !limited.getAsBoolean() && limited.getAsBoolean()
                            && !limited.getAsBoolean() && delegated.get() == 3,
                    "A draining budget delegates native false/true decisions without turning a native false into permission");

            field(CityGenerationCoordinator.class, "stopped").setBoolean(fixture.coordinator, true);
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, original) == original,
                    "A stopped session keeps the native supplier instead of continuing to own shutdown work");
        }
        helper.succeed();
    }

    /** Declared stopped checkpoint, not a real stopServer invocation. The original
     * worksite controls independently exercise the actual shutdown call site. */
    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    @SuppressWarnings("unchecked")
    public static void witnessedUnownedShutdownRetryPreservesItsNativeClaimUntilTaskPolling(GameTestHelper helper) throws Exception {
        try (Fixture fixture = new Fixture(helper)) {
            Field stopped = field(MinecraftServer.class, "stopped");
            boolean originalStopped = stopped.getBoolean(fixture.server);
            Set<ServerLevel> witnesses = (Set<ServerLevel>) field(CityGenerationCoordinator.class,
                    "NATIVE_SHUTDOWN_RETRIES").get(null);
            helper.assertTrue(!originalStopped && !witnesses.contains(fixture.level),
                    "The logical stopped checkpoint starts without a stopped server or prior native retry witness");
            BooleanSupplier unchanged = () -> true;
            helper.assertTrue(CityGenerationCoordinator.limitUnloadPass(fixture.level, unchanged) == unchanged
                            && CityGenerationCoordinator.limitObservedNativeShutdownPass(fixture.level, unchanged) == unchanged,
                    "The ordinary unowned level keeps both original budget identities");
            fixture.scheduleHeldUnload();
            var saveFuture = fixture.holder.getSaveSyncFuture();
            helper.assertTrue(saveFuture.isDone() && fixture.holder.getGenerationRefCount() == 1
                            && !fixture.holder.isReadyForSaving() && !fixture.sessions.containsKey(fixture.level),
                    "The real native holder has one live claim and its completed save future without a city session");
            try {
                stopped.setBoolean(fixture.server, true);
                AtomicInteger unwitnessedCalls = new AtomicInteger();
                BooleanSupplier unwitnessed = CityGenerationCoordinator.limitObservedNativeShutdownPass(fixture.level,
                        () -> { unwitnessedCalls.incrementAndGet(); return true; });
                for (int i = 0; i < 600; i++)
                    helper.assertTrue(unwitnessed.getAsBoolean(),
                            "Actual stopped state without a retry witness does not impose an unload allowance");
                helper.assertTrue(unwitnessedCalls.get() == 600 && !witnesses.contains(fixture.level),
                        "More than 512 original decisions remain unchanged before the native callback supplies the witness");

                AtomicInteger firstCalls = new AtomicInteger();
                fixture.unloadPass(guardedBudget(firstCalls));
                helper.assertTrue(firstCalls.get() > 1 && firstCalls.get() <= 512
                                && witnesses.contains(fixture.level) && !fixture.released.get()
                                && fixture.holder.getGenerationRefCount() == 1 && !fixture.holder.isReadyForSaving()
                                && fixture.holder.getSaveSyncFuture() == saveFuture && saveFuture.isDone()
                                && fixture.unloads.size() == 1 && fixture.pending.get(fixture.key) == fixture.holder
                                && !fixture.sessions.containsKey(fixture.level),
                        "The first actual native retry bounds its own pass while preserving its callback, save future and generation claim");

                Runnable retry = fixture.unloads.peek();
                AtomicInteger falseCalls = new AtomicInteger();
                fixture.unloadPass(() -> { falseCalls.incrementAndGet(); return false; });
                helper.assertTrue(falseCalls.get() == 2 && fixture.unloads.peek() == retry
                                && fixture.unloads.size() == 1 && fixture.holder.getGenerationRefCount() == 1
                                && fixture.holder.getSaveSyncFuture() == saveFuture && !fixture.released.get(),
                        "Both original native false budget decisions remain false without executing or replacing the preserved retry");

                // unloadPass has restored all borrowed ChunkMap fields. The
                // fallback now uses the real native executor outside its iterator.
                int boundaries = 0;
                while (!fixture.released.get() && boundaries++ < 64)
                    CityGenerationCoordinator.pollObservedNativeShutdownTasks(fixture.server);
                helper.assertTrue(fixture.released.get() && fixture.holder.getGenerationRefCount() == 0
                                && fixture.holder.isReadyForSaving() && fixture.unloads.size() == 1
                                && fixture.unloads.peek() == retry && fixture.pending.get(fixture.key) == fixture.holder
                                && fixture.holder.getSaveSyncFuture() == saveFuture,
                        "Only the original queued native task releases the claim, leaving the unload callback for its next native pass");
                fixture.unloadPass(guardedBudget(new AtomicInteger()));
                helper.assertTrue(fixture.unloads.isEmpty() && !fixture.pending.containsKey(fixture.key)
                                && fixture.holder.getSaveSyncFuture() == saveFuture && saveFuture.isDone()
                                && !fixture.sessions.containsKey(fixture.level),
                        "Native readiness completes the original callback without a replacement future or generation owner");
            } finally {
                stopped.setBoolean(fixture.server, originalStopped);
                // The precondition proved no prior witness. Remove only this
                // fixture's level entry, never another level's native work.
                witnesses.remove(fixture.level);
            }
        }
        helper.succeed();
    }

    private static BooleanSupplier guardedBudget(AtomicInteger calls) {
        return () -> {
            if (calls.incrementAndGet() > FAILURE_GUARD) {
                // processUnloads invokes this outside the CompletableFuture
                // callback, so its logging handler cannot swallow the failure.
                throw new GameTestAssertException("Native unload self-rescheduling exceeded its finite regression guard");
            }
            return true;
        };
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = owner.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static void invoke(Method method, Object receiver, Object... arguments) throws Exception {
        try { method.invoke(receiver, arguments); }
        catch (InvocationTargetException wrapped) { rethrow(wrapped.getCause()); }
    }

    private static void rethrow(Throwable failure) throws Exception {
        if (failure instanceof Error error) throw error;
        if (failure instanceof Exception exception) throw exception;
        throw new IllegalStateException(failure);
    }

    /** No real holder, block, ticket, saved data or native unload callback is replaced. */
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final ServerChunkCache source;
        final ChunkMap chunkMap;
        final BlockableEventLoop<Runnable> main;
        final Map<ServerLevel, Object> sessions;
        final Map<ServerLevel, Object> plans;
        final Constructor<?> activePlan;
        final CitySitePlan geometry;
        final CityTerrainSurvey.Result terrain;
        final Object coordinator;
        final ChunkHolder holder;
        final long key;
        final Queue<Runnable> unloads = new ConcurrentLinkedQueue<>();
        final Long2ObjectLinkedOpenHashMap<ChunkHolder> pending = new Long2ObjectLinkedOpenHashMap<>();
        final AtomicBoolean claimHeld = new AtomicBoolean();
        final AtomicBoolean released = new AtomicBoolean();
        final Runnable release;
        final Queue<Runnable> mainTasks;
        final List<Field> borrowedFields;
        final List<Object> isolatedValues;
        final Method scheduleUnload = method(ChunkMap.class, "scheduleUnload", long.class, ChunkHolder.class);
        final Method processUnloads = method(ChunkMap.class, "processUnloads", BooleanSupplier.class);
        final Method haveTime = method(MinecraftServer.class, "haveTime");
        final MethodHandle nativeWait;

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            level = helper.getLevel().getServer().overworld();
            server = level.getServer();
            source = level.getChunkSource();
            chunkMap = source.chunkMap;
            main = (BlockableEventLoop<Runnable>) field(ChunkMap.class, "mainThreadExecutor").get(chunkMap);
            mainTasks = (Queue<Runnable>) field(BlockableEventLoop.class, "pendingRunnables").get(main);
            sessions = (Map<ServerLevel, Object>) field(CityGenerationCoordinator.class, "SESSIONS").get(null);
            plans = (Map<ServerLevel, Object>) field(WorldCityServer.class, "PLANS").get(null);
            helper.assertTrue(!sessions.containsKey(level) && !plans.containsKey(level),
                    "Unload isolation starts without a real city coordinator or published city plan");
            helper.assertTrue(!server.tickRateManager().isSprinting(),
                    "The expired-deadline regression does not borrow native sprinting's separate poll exemption");
            int x = 320_000, z = -320_000;
            var country = new CountryModel.Country(0, "Unload Fixture", "Council", "Fixture Association",
                    new CountryModel.Bounds(x - 2_048, z - 2_048, x + 2_048, z + 2_048),
                    List.of(new CountryModel.City(0, "Rejected Site", x, z, 16, true)), CountryModel.Policy.defaults());
            terrain = CityTerrainSurvey.survey(level.getSeed(), List.of(country),
                    (a, b) -> new CityTerrainSurvey.Heights(64, 90));
            geometry = CitySitePlan.of(level.getSeed(), terrain.countries());
            activePlan = Class.forName(WorldCityServer.class.getName() + "$ActivePlan").getDeclaredConstructor(
                    CitySitePlan.class, CityTerrainSurvey.Result.class, CityTerrainSampler.Diagnostics.class, List.class);
            activePlan.setAccessible(true);
            var worldgen = (ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>>)
                    field(ChunkMap.class, "worldgenMailbox").get(chunkMap);
            var constructor = CityGenerationCoordinator.class.getDeclaredConstructor(ServerLevel.class, ChunkMap.class,
                    BlockableEventLoop.class, ProcessorHandle.class, List.class);
            constructor.setAccessible(true);
            coordinator = constructor.newInstance(level, chunkMap, main, worldgen, List.of());
            holder = new ChunkHolder(new ChunkPos(1_700_011, -1_700_011), ChunkLevel.MAX_LEVEL + 1,
                    level, source.getLightEngine(), (position, previous, next, changed) -> {
                        throw new AssertionError("The isolated unload holder cannot acquire native tickets");
                    }, (position, boundaryOnly) -> List.of());
            key = holder.getPos().toLong();
            release = () -> {
                if (claimHeld.compareAndSet(true, false)) {
                    holder.decreaseGenerationRefCount();
                    released.set(true);
                }
            };
            borrowedFields = List.of(field(ChunkMap.class, "toDrop"), field(ChunkMap.class, "pendingUnloads"),
                    field(ChunkMap.class, "unloadQueue"), field(ChunkMap.class, "visibleChunkMap"));
            isolatedValues = List.of(new LongOpenHashSet(), pending, unloads,
                    new Long2ObjectLinkedOpenHashMap<ChunkHolder>());
            // GameTestServer overrides the wait with an unpaced test loop. A
            // normal reflective invoke would dispatch to it and miss the exact
            // transformed base method used by IntegratedServer. This legitimate
            // invokespecial handle executes that base body on the real server.
            Class<?> caller = server instanceof GameTestServer ? GameTestServer.class : MinecraftServer.class;
            nativeWait = MethodHandles.privateLookupIn(caller, MethodHandles.lookup())
                    .findSpecial(MinecraftServer.class, "waitUntilNextTick", MethodType.methodType(void.class), caller)
                    .bindTo(server);
        }

        void publish(boolean withTerrain, boolean coordinated) throws ReflectiveOperationException {
            plans.put(level, activePlan.newInstance(geometry, withTerrain ? terrain : null, null,
                    coordinated ? List.of() : null));
        }

        void installSession() { sessions.put(level, coordinator); }

        void scheduleHeldUnload() throws Exception {
            holder.increaseGenerationRefCount();
            claimHeld.set(true);
            pending.put(key, holder);
            isolated(() -> invoke(scheduleUnload, chunkMap, key, holder));
            helper.assertTrue(unloads.size() == 1, "The actual completed save future enqueues its native unload callback");
            main.execute(release);
            helper.assertTrue(!released.get() && mainTasks.contains(release),
                    "The actual chunk-main executor queues the release instead of running it inline");
        }

        void unloadPass(BooleanSupplier budget) throws Exception {
            isolated(() -> invoke(processUnloads, chunkMap, budget));
        }

        void isolated(CheckedAction action) throws Exception {
            var originals = new ArrayList<Object>();
            try {
                for (int index = 0; index < borrowedFields.size(); index++) {
                    Field field = borrowedFields.get(index);
                    originals.add(field.get(chunkMap));
                    field.set(chunkMap, isolatedValues.get(index));
                }
                action.run();
            } finally {
                for (int index = originals.size() - 1; index >= 0; index--)
                    borrowedFields.get(index).set(chunkMap, originals.get(index));
            }
        }

        void expiredNativeWait() throws Exception {
            Field next = field(MinecraftServer.class, "nextTickTimeNanos");
            Field delayed = field(MinecraftServer.class, "delayedTasksMaxNextTickTimeNanos");
            Field mayDelay = field(MinecraftServer.class, "mayHaveDelayedTasks");
            long oldNext = next.getLong(server), oldDelayed = delayed.getLong(server);
            boolean oldMayDelay = mayDelay.getBoolean(server);
            try {
                long expired = Util.getNanos() - 1_000_000_000L;
                next.setLong(server, expired);
                delayed.setLong(server, expired);
                mayDelay.setBoolean(server, false);
                helper.assertTrue(Boolean.FALSE.equals(haveTime.invoke(server)),
                        "The real server deadline is expired before entering the transformed native wait");
                try { nativeWait.invokeExact(); }
                catch (Throwable failure) { rethrow(failure); }
            } finally {
                next.setLong(server, oldNext);
                delayed.setLong(server, oldDelayed);
                mayDelay.setBoolean(server, oldMayDelay);
            }
        }

        @Override public void close() {
            // A failed guard never leaves a live claim or an executable test
            // release behind on the shared server. Only our exact task is removed.
            mainTasks.remove(release);
            release.run();
            unloads.clear();
            pending.clear();
            sessions.remove(level, coordinator);
            plans.remove(level);
        }
    }

    @FunctionalInterface private interface CheckedAction { void run() throws Exception; }
}
