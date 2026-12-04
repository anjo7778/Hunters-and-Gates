package com.huntersandgates.test;

import fr.saruki.slrdungeons.content.LandmarkHandler;
import fr.saruki.slrdungeons.content.Landmarks;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native ticks, region tickets, FEATURES/FULL futures and the original
 * Farwatch builder. The existing development-only future gate delays one chunk;
 * no readiness result, world clock, native tick or placement is fabricated. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeLandmarkReadinessGameTests {
    private NativeLandmarkReadinessGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 1_000_000, batch = "huntersgates_native_landmark_readiness")
    public static void originalLandmarkWaitsBeyondPatienceBuildsOnceAndReleasesItsTicket(GameTestHelper helper) throws Exception {
        if (!ModList.get().isLoaded("slrdungeons")) { helper.succeed(); return; }
        Fixture fixture = new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        try { fixture.start(); }
        catch (Throwable error) { fixture.close(); throw error; }
        // The native GameTest server is unpaced. As in the existing asynchronous
        // generation regression, wall time bounds worker progress independently
        // of the actual 650-tick observation below.
        helper.startSequence().thenWaitUntil(() -> {
            if (fixture.closed) return;
            try { fixture.tick(); }
            catch (Throwable error) { fixture.close(); helper.testInfo.fail(error); return; }
            if (!fixture.closed) throw new GameTestAssertException("Waiting for the original native landmark lifecycle");
        });
    }

    private enum Stage { DELAY, COMPLETION, SETTLED, RESET_PENDING, RESET_SETTLED, EXCEPTION }

    private static final class Fixture implements CityGenerationTestControl.Observer, NativeLandmarkTestControl.Observer, AutoCloseable {
        private static final String DATA_NAME = "slrdungeons_landmarks";
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final Map<String, Object> savedCache;
        private final LandmarkHandler.Data oldSaved;
        private final Map<Field, Object> nativeFields = new LinkedHashMap<>();
        private final LandmarkHandler.Data data = new LandmarkHandler.Data();
        private final Landmarks.Kind kind = Landmarks.Kind.FARWATCH;
        private final TicketType<ChunkPos> ticket;
        private final Map<Long, Paused> paused = new ConcurrentHashMap<>();
        private final List<BlockPos> bases = List.of(new BlockPos(1_408_008, 80, 1_408_008),
                new BlockPos(1_410_056, 80, 1_408_008), new BlockPos(1_412_104, 80, 1_408_008));
        private final DeliberateBuildFailure deliberateFailure = new DeliberateBuildFailure();
        private final long startedNanos = System.nanoTime();
        private volatile boolean closed, fuseExpired;
        private volatile long pauseCoordinate = Long.MIN_VALUE;
        private BlockPos base;
        private Stage stage;
        private int builds, returnedBuilders, totalBuilds;
        private long observedSince = Long.MIN_VALUE, completedAt;
        private boolean readyAtBuild, ticketAtBuild, ticketAfterBuilder;
        private Throwable caughtFailure;

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            level = helper.getLevel();
            helper.assertTrue(level.dimension() == Level.OVERWORLD, "Native landmarks belong to the original overworld");
            oldSaved = LandmarkHandler.Data.get(level);
            savedCache = (Map<String, Object>) field(DimensionDataStorage.class, "cache").get(level.getDataStorage());
            helper.assertTrue(savedCache.get(DATA_NAME) == oldSaved,
                    "The native saved-data owner supplies the exact original cache object before fixture isolation");
            for (String name : List.of("raising", "raisingAt", "raisingSince", "nowhereAt", "unraisedChecked")) {
                Field field = field(LandmarkHandler.class, name); nativeFields.put(field, field.get(null));
            }
            ticket = (TicketType<ChunkPos>) field(LandmarkHandler.class, "TICKET").get(null);
        }

        void start() throws Exception {
            CityGenerationTestControl.install(this);
            NativeLandmarkTestControl.install(this);
            savedCache.put(DATA_NAME, data);
            // Preserve any unrelated pending native claim and its existing ticket
            // while this disposable batch owns the handler; restore it on close.
            field(LandmarkHandler.class, "raising").set(null, null);
            field(LandmarkHandler.class, "raisingAt").set(null, null);
            seedClaim(0, Stage.DELAY, true);
            // Safety fuse for a broken implementation: completing only the held
            // future allows a native managedBlock to unwind and report failure.
            // It never ticks a world or executes a builder on this timer thread.
            CompletableFuture.delayedExecutor(60, TimeUnit.SECONDS).execute(() -> {
                if (!closed) { fuseExpired = true; releasePaused(); }
            });
        }

        void seedClaim(int index, Stage next, boolean pause) throws Exception {
            base = bases.get(index); stage = next;
            builds = 0; returnedBuilders = 0; observedSince = Long.MIN_VALUE;
            readyAtBuild = false; ticketAtBuild = false; ticketAfterBuilder = false;
            helper.assertTrue(level.getChunkSource().getChunkNow(base.getX() >> 4, base.getZ() >> 4) == null,
                    "The next fixture landmark starts in a genuinely unloaded chunk");
            // Only the selected pending claim needs physical generation here.
            // Other kinds are represented as already-recorded native landmarks,
            // so the ordinary poll cannot add unrelated fixture claims.
            for (Landmarks.Kind other : Landmarks.Kind.values()) if (other != kind)
                data.record(other, base.offset(0, 0, 4096 + other.ordinal() * 2048));
            data.record(kind, base);
            Method mark = LandmarkHandler.Data.class.getDeclaredMethod("markUnraised", Landmarks.Kind.class);
            mark.setAccessible(true); mark.invoke(data, kind);
            pauseCoordinate = pause ? new ChunkPos(base).toLong() : Long.MIN_VALUE;
            field(LandmarkHandler.class, "unraisedChecked").setBoolean(null, false);
        }

        @Override public CompletableFuture<ChunkAccess> after(ServerLevel generatedLevel,
                StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk, CompletableFuture<ChunkAccess> original) {
            long coordinate = chunk.getPos().toLong();
            if (closed || generatedLevel != level || coordinate != pauseCoordinate) return original;
            CompletableFuture<ChunkAccess> held = new CompletableFuture<>();
            original.whenComplete((value, error) -> {
                if (error != null) held.completeExceptionally(error);
                else if (closed || fuseExpired) held.complete(value);
                else if (paused.putIfAbsent(coordinate, new Paused(value, held)) != null)
                    held.completeExceptionally(new AssertionError("The original native FEATURES ran twice for a fixture chunk"));
                else if (closed || fuseExpired) held.complete(value);
            });
            return held;
        }

        @Override public void build(ServerLevel generatedLevel, BlockPos generatedBase, Landmarks.Kind generatedKind, Runnable original) {
            if (closed || generatedLevel != level || !generatedBase.equals(base) || generatedKind != kind) {
                original.run(); return;
            }
            builds++; totalBuilds++;
            readyAtBuild = chunksReady();
            ticketAtBuild = hasTicket();
            original.run();
            returnedBuilders++;
            ticketAfterBuilder = hasTicket();
            if (stage == Stage.EXCEPTION) throw deliberateFailure;
        }

        @Override public void levelTick(Runnable original) {
            try { original.run(); }
            catch (DeliberateBuildFailure error) {
                // Catch only this fixture's deliberately injected object after
                // it has crossed original finish and production ticket cleanup.
                if (closed || stage != Stage.EXCEPTION || error != deliberateFailure) throw error;
                caughtFailure = error;
            }
        }

        void tick() throws Exception {
            helper.assertTrue(!fuseExpired && System.nanoTime() - startedNanos < TimeUnit.SECONDS.toNanos(90),
                    "Native landmark validation exceeded its wall bound at " + stage);
            if (stage == Stage.DELAY) {
                if (!paused.containsKey(pauseCoordinate)) return;
                long since = field(LandmarkHandler.class, "raisingSince").getLong(null);
                if (observedSince == Long.MIN_VALUE) observedSince = since;
                helper.assertTrue(since == observedSince && field(LandmarkHandler.class, "raising").get(null) == kind
                                && base.equals(field(LandmarkHandler.class, "raisingAt").get(null))
                                && data.where(kind).equals(base) && unraised() && hasTicket() && builds == 0,
                        "The same native pending claim and ticket survive while its original FULL future is incomplete");
                helper.assertTrue(!chunksReady(), "The held original FEATURES result genuinely prevents FULL readiness");
                long age = level.getGameTime() - since;
                if (age < 650) return;
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_LANDMARK_UNREADY age={} base={} ticket=true builds=0", age, base);
                paused.get(pauseCoordinate).release(); pauseCoordinate = Long.MIN_VALUE;
                stage = Stage.COMPLETION;
            } else if (stage == Stage.COMPLETION) {
                if (builds == 0) return;
                assertOriginalCompletion();
                completedAt = level.getGameTime(); stage = Stage.SETTLED;
            } else if (stage == Stage.SETTLED) {
                helper.assertTrue(builds == 1 && returnedBuilders == 1 && !unraised() && !hasTicket(),
                        "Further actual ticks cannot rebuild or retain the completed native claim");
                if (level.getGameTime() - completedAt < 20) return;
                seedClaim(1, Stage.RESET_PENDING, true);
            } else if (stage == Stage.RESET_PENDING) {
                if (!paused.containsKey(pauseCoordinate)) return;
                helper.assertTrue(hasTicket() && !chunksReady() && builds == 0 && unraised(),
                        "Native reset starts with a real pending claim and incomplete FULL chunk");
                LandmarkHandler.reset(level);
                helper.assertTrue(!hasTicket() && field(LandmarkHandler.class, "raising").get(null) == null
                                && data.all().isEmpty() && !unraised(),
                        "Original native reset removes its pending claim and original region ticket");
                paused.get(pauseCoordinate).release(); pauseCoordinate = Long.MIN_VALUE;
                completedAt = level.getGameTime(); stage = Stage.RESET_SETTLED;
            } else if (stage == Stage.RESET_SETTLED) {
                helper.assertTrue(builds == 0 && !hasTicket(), "A reset native claim never builds when its generation finishes later");
                if (level.getGameTime() - completedAt < 20) return;
                seedClaim(2, Stage.EXCEPTION, false);
            } else if (stage == Stage.EXCEPTION && caughtFailure != null) {
                helper.assertTrue(caughtFailure == deliberateFailure && builds == 1 && returnedBuilders == 1
                                && readyAtBuild && ticketAtBuild && ticketAfterBuilder && !hasTicket() && unraised(),
                        "The injected native build-call failure propagates unchanged, releases its ticket and cannot falsely mark the native claim raised");
                helper.assertTrue(field(LandmarkHandler.class, "raising").get(null) == null && totalBuilds == 2,
                        "Only the successful and deliberately failing original builders ran, once each");
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_NATIVE_LANDMARK_READY originalBuilderOnce=true realFullReady=true ticketThroughBuild=true markRaised=true resetCleanup=true exceptionCleanup=true");
                close(); helper.succeed();
            }
        }

        void assertOriginalCompletion() throws Exception {
            helper.assertTrue(builds == 1 && returnedBuilders == 1 && readyAtBuild && ticketAtBuild && ticketAfterBuilder
                            && chunksReady() && !unraised() && !hasTicket()
                            && field(LandmarkHandler.class, "raising").get(null) == null,
                    "Actual FULL readiness admits the original builder once, marks its native claim raised and then releases its ticket");
            helper.assertTrue(level.getBlockState(base).is(Blocks.COBBLESTONE)
                            && level.getBlockState(base.offset(-2, 1, -2)).is(Blocks.STRIPPED_SPRUCE_LOG),
                    "The original Farwatch foundation and timber corner were physically placed");
            for (int y = 1; y <= 20; y++) helper.assertTrue(level.getBlockState(base.offset(0, y, -1)).is(Blocks.LADDER),
                    "The original Farwatch ladder remains continuous through the native tower");
            for (int y : new int[]{7, 14, 21}) helper.assertTrue(level.getBlockState(base.offset(1, y, 0)).is(Blocks.SPRUCE_PLANKS),
                    "Both original interior floors and the original top platform exist");
            for (int x : new int[]{-3, 3}) for (int z : new int[]{-3, 3})
                helper.assertTrue(level.getBlockState(base.offset(x, 23, z)).is(Blocks.LANTERN),
                        "All four original Farwatch corner lights exist");
        }

        boolean chunksReady() {
            ChunkPos center = new ChunkPos(base);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                if (level.getChunkSource().getChunkNow(center.x + dx, center.z + dz) == null) return false;
            return true;
        }

        @SuppressWarnings("unchecked")
        boolean hasTicket() {
            try {
                DistanceManager distance = (DistanceManager) field(level.getChunkSource().getClass(), "distanceManager").get(level.getChunkSource());
                Map<Long, ? extends Collection<Ticket<?>>> tickets =
                        (Map<Long, ? extends Collection<Ticket<?>>>) field(DistanceManager.class, "tickets").get(distance);
                Collection<Ticket<?>> at = tickets.get(new ChunkPos(base).toLong());
                return at != null && at.stream().anyMatch(value -> value.getType() == ticket);
            } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
        }

        @SuppressWarnings("unchecked")
        boolean unraised() throws ReflectiveOperationException {
            return ((Set<String>) field(LandmarkHandler.Data.class, "unraised").get(data)).contains(kind.id());
        }

        void releasePaused() { paused.values().forEach(Paused::release); }

        @Override public void close() {
            if (closed) return;
            closed = true;
            NativeLandmarkTestControl.remove(this);
            CityGenerationTestControl.remove(this);
            releasePaused();
            for (BlockPos at : bases) {
                ChunkPos chunk = new ChunkPos(at);
                level.getChunkSource().removeRegionTicket(ticket, chunk, 2, chunk);
            }
            savedCache.put(DATA_NAME, oldSaved);
            // A normal autosave may have persisted the temporary dirty Data.
            // Queue the original contents at the next native save; NeoForge's
            // SavedData IO chain orders that write after any temporary snapshot.
            oldSaved.setDirty();
            try {
                for (var entry : nativeFields.entrySet()) entry.getKey().set(null, entry.getValue());
            } catch (IllegalAccessException error) { throw new IllegalStateException(error); }
        }
    }

    private record Paused(ChunkAccess chunk, CompletableFuture<ChunkAccess> future) {
        void release() { future.complete(chunk); }
    }
    private static final class DeliberateBuildFailure extends RuntimeException {}
    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name); field.setAccessible(true); return field;
    }
}
