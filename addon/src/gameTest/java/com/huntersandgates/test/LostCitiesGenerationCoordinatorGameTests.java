package com.huntersandgates.test;

import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.worldgen.CityGenerationQuarantineSavedData;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CityGenerationDomains.Coordinate;
import com.huntersandgates.worldgen.CityGenerationDomains.Domain;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityStructureOracleSavedData;
import com.huntersandgates.worldgen.CityStructureReferenceOracle;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.TickingTracker;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Uses actual chunk holders, native FEATURES, status futures and the native shutdown-ticket hook. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesGenerationCoordinatorGameTests {
    private static final TicketType<ChunkPos> FIXTURE_TICKET = TicketType.create("huntersgates_city_regression",
            java.util.Comparator.comparingLong(ChunkPos::toLong));
    private LostCitiesGenerationCoordinatorGameTests() {}

    // A separate batch keeps this asynchronous published plan out of the synchronous
    // optional-city isolation regressions. Only this test uses this batch.
    @GameTest(template = "empty", timeoutTicks = 1_000_000, batch = "huntersgates_city_coordinator_async")
    public static void outsideApproachOrdersBothDomainsHoldsPublicationAndDrainsOrCancelsSafely(GameTestHelper helper) throws Exception {
        Fixture fixture = new Fixture(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { fixture.close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { fixture.close(); }
        });
        try { fixture.start(); }
        catch (Throwable error) { fixture.close(); throw error; }
        // GameTestServer runs unpaced ticks. A tick-count deadline alone can expire
        // before the real async workers receive even two seconds of wall time.
        // A sequence also avoids onEachTick's million-entry preallocated schedule.
        helper.startSequence().thenWaitUntil(() -> {
            if (fixture.closed) return;
            try { fixture.tick(); }
            catch (Throwable error) {
                fixture.close();
                helper.testInfo.fail(error);
                return;
            }
            if (!fixture.closed) throw new GameTestAssertException("Waiting for native asynchronous city generation");
        });
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 80, batch = "huntersgates_lostcities_isolation")
    public static void failedCarversWriterRemainsQuarantinedBeforeAnyNewAdmission(GameTestHelper helper) throws Exception {
        try (var fixture = new Fixture(helper)) {
            var level = fixture.level;
            ChunkMap chunkMap = fixture.source.chunkMap;
            var main = (BlockableEventLoop<Runnable>) field(ChunkMap.class, "mainThreadExecutor").get(chunkMap);
            var worldgen = (ProcessorHandle<net.minecraft.server.level.ChunkTaskPriorityQueueSorter.Message<Runnable>>)
                    field(ChunkMap.class, "worldgenMailbox").get(chunkMap);
            var constructor = CityGenerationCoordinator.class.getDeclaredConstructor(ServerLevel.class, ChunkMap.class,
                    BlockableEventLoop.class, ProcessorHandle.class, List.class);
            constructor.setAccessible(true);
            var coordinator = constructor.newInstance(level, chunkMap, main, worldgen, fixture.domains);
            Object batch = ((List<?>) field(CityGenerationCoordinator.class, "batches").get(coordinator)).getFirst();
            Domain domain = fixture.domains.getFirst();
            Coordinate first = domain.writers().getFirst();
            var partial = new ProtoChunk(new ChunkPos(first.x(), first.z()), UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            partial.setPersistedStatus(ChunkStatus.CARVERS);
            var position = partial.getPos().getMiddleBlockPosition(72);
            partial.setBlockState(position, Blocks.STONE_BRICKS.defaultBlockState(), false);
            ((Map<Long, ChunkAccess>) field(batch.getClass(), "prepared").get(batch)).put(first.key(), partial);
            field(batch.getClass(), "nativeStarted").setBoolean(batch, true);
            Method fail = CityGenerationCoordinator.class.getDeclaredMethod("fail", batch.getClass(), Throwable.class);
            fail.setAccessible(true);
            // No native public status waiter is attached to this isolated failure;
            // the shared GameTest server must not receive an intentional fatal error.
            fail.invoke(coordinator, batch, new IllegalStateException("isolated first-writer failure"));
            var saved = (CityGenerationQuarantineSavedData) fixture.savedCache.get(CityGenerationQuarantineSavedData.NAME);
            helper.assertTrue(saved != null && saved.isDirty() && "failed native batch".equals(saved.failures().get(domain.id()))
                            && partial.getPersistedStatus() == ChunkStatus.CARVERS && partial.getBlockState(position).is(Blocks.STONE_BRICKS),
                    "A first-writer failure records quarantine even with zero FEATURES chunks and preserves the partial blocks");
            var reopened = CityGenerationQuarantineSavedData.load(saved.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            fixture.savedCache.put(CityGenerationQuarantineSavedData.NAME, reopened);
            boolean rejected = false;
            try { CityGenerationQuarantineSavedData.requireUsable(level); }
            catch (IllegalStateException expected) { rejected = true; }
            helper.assertTrue(rejected && reopened.failures().equals(saved.failures()),
                    "The saved quarantine survives its native NBT reload and refuses reactivation");
            GenerationChunkHolder holder = new GenerationChunkHolder(partial.getPos()) {
                @Override public int getTicketLevel() { return 0; }
                @Override public int getQueueLevel() { return 0; }
            };
            var originals = new java.util.concurrent.atomic.AtomicInteger();
            var retried = CityGenerationCoordinator.features(level, chunkMap, main, worldgen, holder, () -> {
                originals.incrementAndGet(); return CompletableFuture.completedFuture(partial);
            });
            String beforeDispatch = "done=" + retried.isDone() + ", originals=" + originals.get()
                    + ", tickets=" + CityGenerationCoordinator.diagnostics(level).get("held_tickets");
            // The native chunk executor always queues execute(), even on its owning
            // thread. Pump that executor without yielding this isolation fixture to
            // another GameTest; asserting immediately would inspect an unrun admission.
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
            main.managedBlock(() -> retried.isDone() || System.nanoTime() >= deadline);
            Throwable rejection = retried.handle((ignored, error) -> error).getNow(null);
            int heldTickets = ((Number) CityGenerationCoordinator.diagnostics(level).get("held_tickets")).intValue();
            helper.assertTrue(retried.isCompletedExceptionally() && originals.get() == 0 && heldTickets == 0
                            && rejection != null && "City generation world is quarantined".equals(rejection.getMessage())
                            && rejection.getCause() instanceof IllegalStateException
                            && "A prior native city generation failure quarantined this world; coordinated generation is blocked"
                                    .equals(rejection.getCause().getMessage()),
                    "A new coordinator refuses the saved failure before admitting tickets or replaying native FEATURES"
                            + " (before dispatch: " + beforeDispatch + "; after dispatch: done=" + retried.isDone()
                            + ", originals=" + originals.get() + ", tickets=" + heldTickets + ", rejection=" + rejection + ")");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable, CityGenerationTestControl.Observer {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final ServerChunkCache source;
        private final CityGenerationCoordinator.ChunkSourceAccess access;
        private final Map<ServerLevel, Object> plans;
        private final Map<String, Object> savedCache;
        private final boolean hadSaved;
        private final Object oldSaved;
        private final boolean hadQuarantine;
        private final Object oldQuarantine;
        private final List<Domain> domains;
        private final Coordinate approach;
        private final Map<Long, Paused> paused = new ConcurrentHashMap<>();
        private final Map<Long, GenerationChunkHolder> observedHolders = new ConcurrentHashMap<>();
        private final List<Long> operations = java.util.Collections.synchronizedList(new ArrayList<>());
        private final Set<Long> pauseCoordinates;
        private final List<ChunkPos> requestedTickets = new ArrayList<>();
        private CompletableFuture<ChunkResult<ChunkAccess>> outside, first, cancellation, cancelledWriter;
        private int stage;
        private volatile boolean closed;
        private final long startedNanos = System.nanoTime();

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper; level = helper.getLevel(); source = level.getChunkSource();
            access = (CityGenerationCoordinator.ChunkSourceAccess) source;
            Field planField = field(WorldCityServer.class, "PLANS");
            plans = (Map<ServerLevel, Object>) planField.get(null);
            helper.assertTrue(!plans.containsKey(level), "The scheduler regression starts without an active physical city plan");
            savedCache = (Map<String, Object>) field(DimensionDataStorage.class, "cache").get(level.getDataStorage());
            hadSaved = savedCache.containsKey(CityStructureOracleSavedData.NAME);
            oldSaved = savedCache.get(CityStructureOracleSavedData.NAME);
            savedCache.remove(CityStructureOracleSavedData.NAME);
            hadQuarantine = savedCache.containsKey(CityGenerationQuarantineSavedData.NAME);
            oldQuarantine = savedCache.get(CityGenerationQuarantineSavedData.NAME);
            savedCache.remove(CityGenerationQuarantineSavedData.NAME);
            int x = 320_000, z = 320_000;
            var country = new CountryModel.Country(0, "Scheduler Fixture", "Council", "Fixture Association",
                    new CountryModel.Bounds(x - 2048, z - 2048, x + 2048, z + 2048), List.of(
                    new CountryModel.City(0, "First", x, z, 16, true),
                    new CountryModel.City(1, "Second", x + 14 * 16, z, 16, false),
                    new CountryModel.City(2, "Cancellation", x + 100 * 16, z, 16, false)), CountryModel.Policy.defaults());
            var terrain = CityTerrainSurvey.survey(level.getSeed(), List.of(country), (a, b) -> new CityTerrainSurvey.Heights(72, 72));
            var geometry = CitySitePlan.of(level.getSeed(), terrain.countries());
            domains = CityGenerationDomains.create(geometry, terrain);
            helper.assertTrue(domains.size() == 3, "The fixture has independent writer domains with two overlapping activation aprons");
            approach = new Coordinate((domains.get(0).protectedChunks().getFirst().x()
                    + domains.get(1).protectedChunks().getFirst().x()) / 2,
                    domains.get(0).protectedChunks().getFirst().z());
            helper.assertTrue(domains.get(0).activates(approach.x(), approach.z()) && domains.get(1).activates(approach.x(), approach.z())
                            && domains.stream().noneMatch(domain -> domain.writes(approach.x(), approach.z())),
                    "The initial actual FULL request is outside every city and writer apron, inside both activation aprons");
            pauseCoordinates = Set.of(domains.get(0).writers().getLast().key(), domains.get(1).writers().getLast().key(),
                    domains.get(2).writers().getFirst().key());
            Class<?> active = Class.forName(WorldCityServer.class.getName() + "$ActivePlan");
            Constructor<?> constructor = active.getDeclaredConstructor(CitySitePlan.class, CityTerrainSurvey.Result.class,
                    CityTerrainSampler.Diagnostics.class, List.class);
            constructor.setAccessible(true);
            try {
                plans.put(level, constructor.newInstance(geometry, terrain, null, domains));
                CityStructureReferenceOracle.initialize(level, domains);
                CityGenerationTestControl.install(this);
            } catch (Exception | Error error) { close(); throw error; }
        }

        void start() {
            // Exercise the actual off-main public API. Its own continuation admits
            // work on the chunk executor, as asynchronous player loading does.
            holdRequest(approach.x(), approach.z());
            outside = CompletableFuture.supplyAsync(() -> source.getChunkFuture(approach.x(), approach.z(), ChunkStatus.FULL, true))
                    .thenCompose(result -> result);
        }

        @Override public CompletableFuture<ChunkAccess> after(ServerLevel generatedLevel,
                StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk, CompletableFuture<ChunkAccess> nativeResult) {
            if (generatedLevel != level || domains.stream().noneMatch(domain -> domain.activates(chunk.getPos().x, chunk.getPos().z))) return nativeResult;
            long key = chunk.getPos().toLong(); operations.add(key);
            observedHolders.put(key, cache.get(chunk.getPos().x, chunk.getPos().z));
            if (!pauseCoordinates.contains(key)) return nativeResult;
            CompletableFuture<ChunkAccess> held = new CompletableFuture<>();
            nativeResult.whenComplete((value, error) -> {
                if (error != null) held.completeExceptionally(error);
                else if (closed) held.complete(value);
                else if (paused.putIfAbsent(key, new Paused(value, held)) != null)
                    held.completeExceptionally(new AssertionError("Native FEATURES ran twice for one writer"));
            });
            return held;
        }

        void tick() throws Exception {
            helper.assertTrue(System.nanoTime() - startedNanos < java.util.concurrent.TimeUnit.SECONDS.toNanos(90),
                    "Native city coordinator exceeded its 90-second wall-clock deadline at stage " + stage
                            + ": " + CityGenerationCoordinator.diagnostics(level));
            if (stage == 0) {
                if (!paused.containsKey(domains.get(0).writers().getLast().key())
                        || !paused.containsKey(domains.get(1).writers().getLast().key())) return;
                helper.assertTrue(!outside.isDone(), "Exterior FULL cannot publish while either transaction is unfinished");
                for (int index = 0; index < 2; index++) {
                    Domain domain = domains.get(index);
                    Coordinate coordinate = domain.writers().getFirst();
                    var result = access.huntersgates$requestChunk(coordinate.x(), coordinate.z(), ChunkStatus.FEATURES, true);
                    helper.assertTrue(!result.isDone() && observedHolders.get(coordinate.key()).getGenerationRefCount() > 0,
                            "A completed earlier native writer retains its public future and generation claims until the last writer finishes");
                    if (index == 0) first = result;
                    assertCanonical(domain);
                }
                helper.assertTrue(!operations.contains(approach.key()), "The incoming exterior operation waits for both domains");
                assertNativeStopRetainsOwnedTickets();
                release(domains.get(0).writers().getLast().key());
                release(domains.get(1).writers().getLast().key());
                stage = 1;
                progress();
            } else if (stage == 1) {
                if (!outside.isDone()) return;
                helper.assertTrue(success(outside) && success(first), "The genuine asynchronous FULL and FEATURES requests finish successfully");
                Map<String, Object> diagnostics = CityGenerationCoordinator.diagnostics(level);
                helper.assertTrue(((Number) diagnostics.get("completed_domains")).intValue() == 2
                                && ((Number) diagnostics.get("started_domains")).intValue() == 2,
                        "A shared outside approach completes exactly its two independent domains");
                helper.assertTrue(operations.contains(approach.key()), "The original incoming native FEATURES executes after both writers finish");
                CityGenerationQuarantineSavedData.requireUsable(level);
                helper.assertTrue(savedCache.get(CityGenerationQuarantineSavedData.NAME) == null,
                        "Normal native ticket draining and completed batches create no quarantine checkpoint");
                for (int index = 0; index < 2; index++) assertCanonical(domains.get(index));
                Domain third = domains.get(2);
                Coordinate core = third.protectedChunks().getFirst();
                holdRequest(core.x() + 8, core.z());
                cancellation = access.huntersgates$requestChunk(core.x() + 8, core.z(), ChunkStatus.FULL, true);
                stage = 2;
                progress();
            } else if (stage == 2) {
                Coordinate coordinate = domains.get(2).writers().getFirst();
                if (!paused.containsKey(coordinate.key())) return;
                cancelledWriter = access.huntersgates$requestChunk(coordinate.x(), coordinate.z(), ChunkStatus.FEATURES, true);
                helper.assertTrue(!cancelledWriter.isDone() && paused.get(coordinate.key()).chunk().getPersistedStatus() == ChunkStatus.CARVERS,
                        "The first actual native writer is paused before its FEATURES status bump");
                CityGenerationCoordinator.unload(level);
                var quarantine = (CityGenerationQuarantineSavedData) savedCache.get(CityGenerationQuarantineSavedData.NAME);
                helper.assertTrue(quarantine != null && "canceled started batch".equals(quarantine.failures().get(domains.get(2).id())),
                        "Forced unload marks an unfinished first CARVERS writer before releasing its native operation");
                helper.assertTrue(!cancelledWriter.isDone() && observedHolders.get(coordinate.key()).getGenerationRefCount() > 0,
                        "Forced unload keeps an already-running operation's claims until its native future returns");
                release(coordinate.key());
                stage = 3;
                progress();
            } else if (stage == 3) {
                Coordinate coordinate = domains.get(2).writers().getFirst();
                if (!cancelledWriter.isDone() || !cancellation.isDone()
                        || observedHolders.get(coordinate.key()).getGenerationRefCount() != 0) return;
                helper.assertTrue(!success(cancelledWriter) && !success(cancellation),
                        "Expected unload resolves native status requests as UNLOADED, never Success(null) or a false FEATURES status");
                helper.assertTrue(MinecraftServer.throwIfFatalException(), "Expected cancellation does not poison the native static fatal exception");
                helper.assertTrue(((Number) CityGenerationCoordinator.diagnostics(level).get("held_features")).intValue() == 0
                                && ((Number) CityGenerationCoordinator.diagnostics(level).get("held_tickets")).intValue() == 0,
                        "All coordinator futures and owned tickets are released after cancellation");
                close(); helper.succeed();
            }
        }

        private void assertCanonical(Domain domain) {
            List<Long> observed;
            synchronized (operations) {
                observed = operations.stream().filter(key -> domain.writes(ChunkPos.getX(key), ChunkPos.getZ(key))).toList();
            }
            helper.assertTrue(observed.equals(domain.writers().stream().map(Coordinate::key).toList()),
                    "Every original native writer executes once in Z/X order regardless of outside activation order");
        }

        @SuppressWarnings("unchecked")
        private void assertNativeStopRetainsOwnedTickets() throws Exception {
            DistanceManager distance = access.huntersgates$distanceManager();
            var ticketMap = (Map<Long, ? extends Collection<Ticket<?>>>) field(DistanceManager.class, "tickets").get(distance);
            TickingTracker ticking = (TickingTracker) field(DistanceManager.class, "tickingTicketsTracker").get(distance);
            var tickingMap = (Map<Long, ? extends Collection<Ticket<?>>>) field(TickingTracker.class, "tickets").get(ticking);
            Map<Long, List<Ticket<?>>> originalTickets = copyTickets(ticketMap), originalTicking = copyTickets(tickingMap);
            Method add = DistanceManager.class.getDeclaredMethod("addTicket", long.class, Ticket.class); add.setAccessible(true);
            Field created = field(Ticket.class, "createdTick");
            Map<Ticket<?>, Long> ages = new java.util.IdentityHashMap<>();
            originalTickets.values().forEach(values -> values.forEach(ticket -> {
                try { ages.put(ticket, created.getLong(ticket)); } catch (IllegalAccessException error) { throw new IllegalStateException(error); }
            }));
            try {
                source.removeTicketsOnClosing();
                long retained = ticketMap.values().stream().flatMap(Collection::stream)
                        .filter(ticket -> ticket.getType().toString().equals("huntersgates_city_generation")).count();
                helper.assertTrue(retained > 0 && Boolean.TRUE.equals(CityGenerationCoordinator.diagnostics(level).get("draining")),
                        "The transformed native stop hook preserves in-progress status tickets and drains instead of cancelling");
            } finally {
                // No distance-manager tick occurs inside this synchronous check.
                // Restore all unrelated fixture tickets and their original clocks.
                for (var entry : originalTickets.entrySet()) for (Ticket<?> ticket : entry.getValue()) {
                    add.invoke(distance, entry.getKey(), ticket);
                    created.setLong(ticket, ages.get(ticket));
                }
                for (var entry : originalTicking.entrySet()) for (Ticket<?> ticket : entry.getValue()) ticking.addTicket(entry.getKey(), ticket);
            }
        }

        private void release(long coordinate) {
            Paused pause = paused.get(coordinate);
            if (pause != null) pause.result().complete(pause.chunk());
        }
        private void holdRequest(int x, int z) {
            ChunkPos position = new ChunkPos(x, z);
            requestedTickets.add(position);
            access.huntersgates$distanceManager().addTicket(FIXTURE_TICKET, position, ChunkLevel.byStatus(ChunkStatus.FULL), position);
        }
        private void progress() {
            com.mojang.logging.LogUtils.getLogger().info("HG_CITY_COORDINATOR_FIXTURE stage {}: {}", stage,
                    CityGenerationCoordinator.diagnostics(level));
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            plans.remove(level);
            CityGenerationTestControl.remove(this);
            for (long key : paused.keySet()) release(key);
            CityGenerationCoordinator.unload(level);
            CityStructureReferenceOracle.unload(level);
            for (ChunkPos position : requestedTickets)
                access.huntersgates$distanceManager().removeTicket(FIXTURE_TICKET, position, ChunkLevel.byStatus(ChunkStatus.FULL), position);
            try {
                @SuppressWarnings("unchecked") var sessions = (Map<ServerLevel, ?>) field(CityGenerationCoordinator.class, "SESSIONS").get(null);
                sessions.remove(level); // The real server discards its level only at ServerStopped.
            } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
            if (hadSaved) savedCache.put(CityStructureOracleSavedData.NAME, oldSaved);
            else savedCache.remove(CityStructureOracleSavedData.NAME);
            if (hadQuarantine) savedCache.put(CityGenerationQuarantineSavedData.NAME, oldQuarantine);
            else savedCache.remove(CityGenerationQuarantineSavedData.NAME);
        }
    }

    private record Paused(ChunkAccess chunk, CompletableFuture<ChunkAccess> result) {}
    private static boolean success(CompletableFuture<ChunkResult<ChunkAccess>> future) {
        ChunkResult<ChunkAccess> result = future.getNow(null);
        return result != null && result.isSuccess() && result.orElse(null) != null;
    }
    private static Map<Long, List<Ticket<?>>> copyTickets(Map<Long, ? extends Collection<Ticket<?>>> source) {
        Map<Long, List<Ticket<?>>> copy = new LinkedHashMap<>();
        source.forEach((coordinate, tickets) -> copy.put(coordinate, List.copyOf(tickets)));
        return copy;
    }
    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name); field.setAccessible(true); return field;
    }
}
