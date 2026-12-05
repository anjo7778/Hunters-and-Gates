package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.infrastructure.NativeLandmarkChunks;
import fr.saruki.slrdungeons.content.LandmarkHandler;
import fr.saruki.slrdungeons.content.Landmarks;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Directed structural regression, using the pinned native job, ticket and builder. */
@GameTestHolder("huntersgates")
public final class NativeTransportLandmarkGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> landmarks() {
        if (!ModList.get().isLoaded("slrdungeons")) return List.of();
        return List.of(new TestFunction("native_landmark_ticket", "huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket",
                "huntersgates:empty", 2400, 0, true, NativeTransportLandmarkGameTests::start));
    }
    private static void start(GameTestHelper helper) {
        try {
            Scope scope = new Scope(helper);
            helper.testInfo.addListener(new GameTestListener() {
                public void testStructureLoaded(GameTestInfo info) {}
                public void testPassed(GameTestInfo info, GameTestRunner runner) { scope.close(); }
                public void testFailed(GameTestInfo info, GameTestRunner runner) { scope.close(); }
                public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { scope.close(); }
            });
            helper.startSequence().thenWaitUntil(scope::beginWhenIdle).thenExecuteFor(2301, scope::observe);
        } catch (ReflectiveOperationException failure) { throw new AssertionError("Pinned native landmark ABI changed", failure); }
    }
    private static final class Scope implements NativeLandmarkBuildObservation.Listener {
        private static final long ORDINARY_TICK_NANOS = 50_000_000L;
        private static final long PENDING_WATCHDOG_NANOS = 2300L * ORDINARY_TICK_NANOS;
        final GameTestHelper h;
        final ServerLevel level;
        final LandmarkHandler.Data data;
        final BlockPos at = new BlockPos(6_100_008, 96, 6_100_008);
        final Landmarks.Kind kind = Landmarks.Kind.FARWATCH;
        final Field raising = field(LandmarkHandler.class, "raising"), raisingAt = field(LandmarkHandler.class, "raisingAt");
        final Field checked = field(LandmarkHandler.class, "unraisedChecked");
        final Field manager = field(ServerChunkCache.class, "distanceManager");
        final Method first = method(LandmarkHandler.Data.class, "firstUnraised");
        final Method markPending = method(LandmarkHandler.Data.class, "markUnraised", Landmarks.Kind.class);
        final Method raise = method(LandmarkHandler.class, "raiseTick", ServerLevel.class, LandmarkHandler.Data.class);
        final Method release = method(LandmarkHandler.class, "release", ServerLevel.class, BlockPos.class);
        final Method ticket = method(DistanceManager.class, "getTicketDebugString", long.class);
        final Method load = method(LandmarkHandler.Data.class, "load", CompoundTag.class, HolderLookup.Provider.class);
        final Map<ServerLevel, Boolean> active;
        BlockPos previous;
        Boolean priorActive;
        boolean priorChecked, started, closed, completed, allReadyAtBuild, ticketAtBuild;
        int builds, ticks;
        long beganNanos, beganGameTime;
        @SuppressWarnings("unchecked") Scope(GameTestHelper h) throws ReflectiveOperationException {
            this.h = h; level = h.getLevel(); data = LandmarkHandler.Data.get(level);
            active = (Map<ServerLevel, Boolean>)field(ModernWorldServer.class, "ACTIVE").get(null);
        }
        void beginWhenIdle() {
            h.assertTrue(get(raising) == null && call(first, data) == null,
                    "Wait for any earlier native landmark job without changing it");
            h.assertTrue(!NativeLandmarkChunks.ready(level, at), "The fixture starts with an unloaded, unrequested native region");
            // The test activates the same production boundary as a modern world;
            // newly generated fixture chunks must retain its real failure protection.
            com.huntersandgates.city.infrastructure.ModernGenerationQuarantine.initialize(level);
            previous = data.where(kind); priorChecked = (Boolean)get(checked); priorActive = active.put(level, true);
            NativeLandmarkBuildObservation.watch(this); started = true;
            data.record(kind, at); call(markPending, data, kind);
            beganNanos = System.nanoTime(); beganGameTime = level.getGameTime();
            call(raise, null, level, data);
            h.assertTrue(get(raising) == kind && at.equals(get(raisingAt)) && builds == 0,
                    "Original native admission retains its pending job without synchronous construction");
            h.assertTrue(ticketText().contains("slrdungeons_landmark"), "The native owner actually holds its original chunk ticket");
        }
        @Override public void building(ServerLevel observed, BlockPos pos, Landmarks.Kind observedKind) {
            if (observed != level || !at.equals(pos) || observedKind != kind) return;
            builds++; allReadyAtBuild = NativeLandmarkChunks.ready(level, at);
            ticketAtBuild = ticketText().contains("slrdungeons_landmark");
        }
        void observe() {
            if (completed || closed) return;
            ticks++;
            // Normal LevelTickEvent advances the original pending job; no manual world clock or repeated native driver.
            h.assertTrue(System.nanoTime() - beganNanos < PENDING_WATCHDOG_NANOS,
                    "Native landmark must finish within the real-time budget of 2300 ordinary server ticks");
            if (builds == 0) {
                if (ticks >= 2300) NativeLandmarkFailureObservation.failed(h, data, at, kind, ticks, builds);
                h.assertTrue(ticks < 2300, "Native landmark must eventually finish, rather than being deferred forever");
                h.assertTrue(get(raising) == kind && at.equals(get(raisingAt)) && call(first, data) == kind
                                && ticketText().contains("slrdungeons_landmark"),
                        "While native chunks are pending, the original landmark owner retains its job and ticket");
                pacePendingTick();
                return;
            }
            h.assertTrue(builds == 1 && allReadyAtBuild && ticketAtBuild,
                    "Original native Farwatch builder runs exactly once with the whole held region FULL and its own ticket still present");
            h.assertTrue(get(raising) == null && get(raisingAt) == null && call(first, data) == null,
                    "The original handler settles the pending job and saved unraised state");
            h.assertTrue(!ticketText().contains("slrdungeons_landmark"), "Native ticket is released after actual construction");
            int blocks = 0;
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 32; y++)
                if (!level.getBlockState(at.offset(x, y, z)).isAir()) blocks++;
            h.assertTrue(blocks > 32, "Actual native Farwatch geometry exists; a postponed or synthetic success cannot pass");
            var loaded = (LandmarkHandler.Data)call(load, null, data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            h.assertTrue(at.equals(loaded.where(kind)) && call(first, loaded) == null, "The original native save codec retains the completed site");
            System.out.println("HG_LANDMARK_TICKET_PROOF builds=" + builds + " ready=" + allReadyAtBuild
                    + " nativeTicketDuringBuild=" + ticketAtBuild + " nativeBlocks=" + blocks + " realTicks=" + ticks
                    + " nativeTickDelta=" + (level.getGameTime() - beganGameTime)
                    + " wallMillis=" + (System.nanoTime() - beganNanos) / 1_000_000L);
            completed = true; h.succeed();
        }
        void pacePendingTick() {
            // GameTestServer omits MinecraftServer's ordinary managed wait. Its
            // unpaced loop can consume all 2300 observations in under a second
            // while real async chunk workers still have FULL conversion queued.
            // Give the actual server executor only this tick's remaining 50ms;
            // it services its own callbacks and yields to those workers. The
            // predicate is a fixed clock budget, never readiness or test success.
            // No chunk request, future join, native driver or clock is changed.
            long scheduledElapsed = ticks * ORDINARY_TICK_NANOS;
            level.getServer().managedBlock(() -> System.nanoTime() - beganNanos >= scheduledElapsed);
        }
        String ticketText() { return (String)call(ticket, get(manager, level.getChunkSource()), new ChunkPos(at).toLong()); }
        void close() {
            if (closed) return; closed = true;
            if (!started) return;
            NativeLandmarkBuildObservation.clear(this);
            if (get(raising) == kind && at.equals(get(raisingAt))) { set(raising, null); set(raisingAt, null); }
            call(release, null, level, at);
            data.forget(kind); if (previous != null) data.record(kind, previous);
            if (get(raising) == null) set(checked, priorChecked);
            if (priorActive == null) active.remove(level); else active.put(level, priorActive);
            // Only the unique fixture's initially-air Farwatch volume is removed; no loaded world region is swept.
            if (NativeLandmarkChunks.ready(level, at))
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 32; y++)
                    level.setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        static Field field(Class<?> type, String name) {
            try { Field f = type.getDeclaredField(name); f.setAccessible(true); return f; }
            catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        }
        static Method method(Class<?> type, String name, Class<?>... args) {
            try { Method m = type.getDeclaredMethod(name, args); m.setAccessible(true); return m; }
            catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        }
        static Object get(Field f) { return get(f, null); }
        static Object get(Field f, Object owner) { try { return f.get(owner); } catch (ReflectiveOperationException e) { throw new AssertionError(e); } }
        static void set(Field f, Object value) { try { f.set(null, value); } catch (ReflectiveOperationException e) { throw new AssertionError(e); } }
        static Object call(Method m, Object owner, Object... args) {
            try { return m.invoke(owner, args); } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        }
    }
}
