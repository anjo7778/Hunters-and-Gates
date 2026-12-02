package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CityGenerationShutdown;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.setup.ForgeEventHandlers;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.varia.TimedCache;
import mcjty.lostcities.worldgen.gen.Scattered;
import mcjty.lostcities.worldgen.lost.BiomeInfo;
import mcjty.lostcities.worldgen.lost.City;
import mcjty.lostcities.worldgen.lost.CitySphere;
import mcjty.lostcities.worldgen.lost.Highway;
import mcjty.lostcities.worldgen.lost.MultiChunk;
import mcjty.lostcities.worldgen.lost.Railway;
import mcjty.lostcities.worldgen.lost.StructureAvoidance;
import mcjty.lostcities.worldgen.plan.ChunkPlanner;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual transformed native listeners and cache locks; no real world is stopped by a fixture. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesGenerationShutdownGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final String MARKER = "{\"shutdown_fixture\":true}";
    private static final ChunkCoord MARKER_KEY = new ChunkCoord(Level.OVERWORLD, 1_700_001, -1_700_001);
    private static final ChunkCoord WORKER_KEY = new ChunkCoord(Level.OVERWORLD, 1_700_003, -1_700_003);

    private LostCitiesGenerationShutdownGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nativeStoppingWaitsForSuccessfulDrainWithoutClearingAnActiveCache(GameTestHelper helper) throws Exception {
        try (Fixture fixture = new Fixture(helper)) {
            fixture.publish(true);
            fixture.markNativeState();
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var escapedDeadline = new AtomicBoolean();
            var acquiredCityMonitor = new AtomicBoolean();
            var completed = new CompletableFuture<Void>();
            Thread worker = new Thread(() -> {
                try {
                    fixture.styleCache.computeIfAbsent(WORKER_KEY, key -> {
                        entered.countDown();
                        try {
                            // Bound the negative control: an unpatched native clear
                            // blocks until this timeout, then fails the assertions
                            // instead of leaving a real two-lock deadlock behind.
                            if (!release.await(5, TimeUnit.SECONDS)) {
                                escapedDeadline.set(true);
                                return null;
                            }
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(interrupted);
                        }
                        // Native getPredefinedCity uses this same monitor while
                        // its caller holds the actual CITY_STYLE_CACHE reservation.
                        synchronized (City.class) { acquiredCityMonitor.set(true); }
                        return null;
                    });
                    completed.complete(null);
                } catch (Throwable failure) { completed.completeExceptionally(failure); }
            }, "city-shutdown-cache-regression");
            worker.setDaemon(true);
            worker.start();
            try {
                helper.assertTrue(entered.await(5, TimeUnit.SECONDS), "The native cache computation acquired its real entry reservation");
                fixture.handler.onServerStopping(new ServerStoppingEvent(fixture.server));
                helper.assertTrue(!completed.isDone() && !escapedDeadline.get() && fixture.nativeStateMarked()
                                && fixture.pending.containsKey(fixture.server),
                        "Stopping returns with the worker live and the entire native cleanup/reset deferred, including an empty schema-3 domain list");
                release.countDown();
                completed.get(5, TimeUnit.SECONDS);
                helper.assertTrue(acquiredCityMonitor.get() && !escapedDeadline.get(),
                        "The native cache computation can take City.class and finish without a cleanup lock inversion");
                // Level.Unload removes publication before stopServer returns. The
                // pending callback must retain its original server ownership.
                fixture.plans.remove(fixture.level);
                CityGenerationShutdown.afterSuccessfulStop(fixture.server);
                helper.assertTrue(!fixture.rawStyleCache.containsKey(MARKER_KEY) && Config.jsonFromClient == null
                                && !fixture.pending.containsKey(fixture.server),
                        "The successful-drain boundary performs the original native cleanup and Config.reset after publication is removed");
                fixture.markNativeState();
                CityGenerationShutdown.afterSuccessfulStop(fixture.server);
                helper.assertTrue(fixture.nativeStateMarked(), "A repeated completion boundary cannot run the original cleanup twice");
            } finally {
                release.countDown();
                worker.join(6_000);
                helper.assertTrue(!worker.isAlive(), "The bounded cache regression releases its worker on every exit");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nativeStartupAndLegacyStoppingKeepTheirOriginalTiming(GameTestHelper helper) throws Exception {
        try (Fixture fixture = new Fixture(helper)) {
            fixture.publish(true);
            fixture.markNativeState();
            fixture.handler.onServerStarting(new ServerAboutToStartEvent(fixture.server));
            helper.assertTrue(!fixture.rawStyleCache.containsKey(MARKER_KEY) && MARKER.equals(Config.jsonFromClient)
                            && !fixture.pending.containsKey(fixture.server),
                    "Startup immediately performs its original cache cleanup without acquiring deferred stopping state or adding Config.reset");
            for (boolean legacy : List.of(false, true)) {
                if (legacy) fixture.publish(false);
                else fixture.plans.remove(fixture.level);
                fixture.markNativeState();
                fixture.handler.onServerStopping(new ServerStoppingEvent(fixture.server));
                helper.assertTrue(!fixture.rawStyleCache.containsKey(MARKER_KEY) && Config.jsonFromClient == null
                                && !fixture.pending.containsKey(fixture.server),
                        "No-plan and legacy-policy servers keep immediate original native cleanup/reset");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void stoppedFinallyWithoutSuccessfulDrainCannotClearLiveNativeState(GameTestHelper helper) throws Exception {
        try (Fixture fixture = new Fixture(helper)) {
            fixture.publish(true);
            fixture.markNativeState();
            fixture.handler.onServerStopping(new ServerStoppingEvent(fixture.server));
            helper.assertTrue(fixture.pending.containsKey(fixture.server), "The actual native stopping listener registered its owned callback");
            CityGenerationShutdown.stopped(new ServerStoppedEvent(fixture.server));
            helper.assertTrue(fixture.nativeStateMarked() && !fixture.pending.containsKey(fixture.server),
                    "ServerStopped from a failed stopServer finally discards the reference without executing unsafe native cleanup");
            CityGenerationShutdown.afterSuccessfulStop(fixture.server);
            helper.assertTrue(fixture.nativeStateMarked(), "An abandoned callback cannot leak into a later completion boundary");
            CityGenerationShutdown.stopped(new ServerStoppedEvent(fixture.server));
            helper.assertTrue(fixture.nativeStateMarked(), "A crash path with no captured stopping callback does not invent cleanup");
        }
        helper.succeed();
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** Exact restoration of every native cache/reset field touched by the original listener. */
    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final MinecraftServer server;
        final ForgeEventHandlers handler = new ForgeEventHandlers();
        final Map<ServerLevel, Object> plans;
        final Map<MinecraftServer, Runnable> pending;
        final TimedCache<ChunkCoord, Object> styleCache;
        final Map<Object, Object> rawStyleCache;
        final List<Runnable> restores = new ArrayList<>();
        final Constructor<?> active;
        final CitySitePlan geometry;
        final CityTerrainSurvey.Result terrain;

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws Exception {
            level = helper.getLevel().getServer().overworld();
            server = level.getServer();
            plans = (Map<ServerLevel, Object>) field(WorldCityServer.class, "PLANS").get(null);
            pending = (Map<MinecraftServer, Runnable>) field(CityGenerationShutdown.class, "PENDING_NATIVE_CLEANUP").get(null);
            helper.assertTrue(!plans.containsKey(level) && !pending.containsKey(server),
                    "Shutdown isolation starts without a published plan or pending real server cleanup");
            active = Class.forName(WorldCityServer.class.getName() + "$ActivePlan").getDeclaredConstructor(
                    CitySitePlan.class, CityTerrainSurvey.Result.class, CityTerrainSampler.Diagnostics.class, List.class);
            active.setAccessible(true);
            terrain = CityTerrainSurvey.survey(level.getSeed(), CountryServer.data(server).state().countries(),
                    (x, z) -> new CityTerrainSurvey.Heights(64, 90));
            geometry = CitySitePlan.of(level.getSeed(), terrain.countries());
            for (String name : List.of("profileFromClient", "jsonFromClient", "dimensionProfileCache")) preserveField(Config.class, name);
            for (String name : List.of("predefinedCityMap", "predefinedBuildingMap", "predefinedStreetMap",
                    "OCCUPIED_CHUNKS_BUILDING", "OCCUPIED_CHUNKS_STREET")) preserveField(City.class, name);
            preserveTimed(ChunkPlanner.class, "PLANS"); preserveTimed(ChunkPlanner.class, "CITY_LEVELS");
            preserveMap(StructureAvoidance.class, "MULTIBUILDING_DECISIONS");
            preserveTimed(MultiChunk.class, "MULTICHUNKS");
            for (String name : List.of("HIGHWAY_NOISE", "X_HIGHWAY_LEVEL_CACHE", "Z_HIGHWAY_LEVEL_CACHE")) preserveMap(Highway.class, name);
            preserveMap(Railway.class, "RAIL_INFO"); preserveTimed(BiomeInfo.class, "BIOME_INFO_CACHE");
            preserveMap(City.class, "CITY_RARITY_MAP"); preserveTimed(City.class, "CITY_STYLE_CACHE");
            preserveMap(CitySphere.class, "CITY_SPHERE_CACHE"); preserveMap(Scattered.class, "PLANS");
            styleCache = (TimedCache<ChunkCoord, Object>) field(City.class, "CITY_STYLE_CACHE").get(null);
            rawStyleCache = (Map<Object, Object>) field(TimedCache.class, "cache").get(styleCache);
        }

        void publish(boolean coordinated) throws ReflectiveOperationException {
            plans.put(level, active.newInstance(geometry, terrain, null, coordinated ? List.of() : null));
        }

        void markNativeState() {
            Config.profileFromClient = "";
            Config.jsonFromClient = MARKER;
            // The marker is never read as a CityStyle; only native clear removes
            // its real entry, and the private cache contents are restored exactly.
            styleCache.put(MARKER_KEY, null);
        }

        boolean nativeStateMarked() { return rawStyleCache.containsKey(MARKER_KEY) && MARKER.equals(Config.jsonFromClient); }

        void preserveField(Class<?> owner, String name) throws ReflectiveOperationException {
            Field field = field(owner, name);
            Object previous = field.get(null);
            restores.add(() -> {
                try { field.set(null, previous); }
                catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
            });
        }

        @SuppressWarnings("unchecked")
        void preserveMap(Class<?> owner, String name) throws ReflectiveOperationException {
            preserveContents((Map<Object, Object>) field(owner, name).get(null));
        }

        @SuppressWarnings("unchecked")
        void preserveTimed(Class<?> owner, String name) throws ReflectiveOperationException {
            Object cache = field(owner, name).get(null);
            preserveContents((Map<Object, Object>) field(TimedCache.class, "cache").get(cache));
            AtomicLong next = (AtomicLong) field(TimedCache.class, "nextCleanupAt").get(cache);
            long previous = next.get();
            restores.add(() -> next.set(previous));
        }

        void preserveContents(Map<Object, Object> values) {
            var previous = new LinkedHashMap<>(values);
            restores.add(() -> { values.clear(); values.putAll(previous); });
        }

        @Override public void close() {
            pending.remove(server);
            plans.remove(level);
            for (int i = restores.size() - 1; i >= 0; i--) restores.get(i).run();
        }
    }
}
