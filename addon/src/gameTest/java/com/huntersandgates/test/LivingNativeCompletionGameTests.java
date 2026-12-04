package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingLocalFeatureTransaction;
import com.huntersandgates.worldgen.LivingLocalSchedule;
import com.huntersandgates.worldgen.LivingLocalWriteJournal;
import com.huntersandgates.worldgen.LivingNativeChunkReadback;
import com.huntersandgates.worldgen.LivingNativeFeatureCompletion;
import com.huntersandgates.worldgen.living.mixin.LivingChunkMapAccess;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Explicit qualification of the dormant live completion bridge in a disposable
 * game-test world. The real ChunkMap, generation mailbox, holders, ChunkStep
 * publication, native save events, I/O worker and region cache participate.
 * The feature body is a bounded fixture, not expanded city generation.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingNativeCompletionGameTests {
    private static final ChunkPos LIVE_ORIGIN = new ChunkPos(15000, 15000);
    private static final ChunkPos DETACHED_ORIGIN = new ChunkPos(18000, 18000);

    @GameTest(template = "empty", timeoutTicks = 400, batch = "living_native_completion_live")
    public static void livingNationsLiveNativeCompletionPublishesOnlyAfterNineChunkDurability(GameTestHelper helper)
            throws IOException {
        var level = helper.getLevel().getServer().overworld();
        var geometry = geometry(level);
        var serverThread = Thread.currentThread();
        var map = level.getChunkSource().chunkMap;
        var access = (LivingChunkMapAccess) map;
        Path data = worldData(level);
        Path marker = data.resolve(LivingLocalWriteJournal.FILE_NAME);
        LivingLocalWriteJournal.requireClean(data);
        helper.assertTrue(ModernFeatureOrder.phase(LIVE_ORIGIN.x, LIVE_ORIGIN.z) == 0,
                "A fresh phase-zero origin has no preceding FEATURES dependencies");

        // No request advances beyond CARVERS. Capture original provenance on
        // each actual native holder before any fixture FEATURES can execute.
        Map<Long, ChunkAccess> prepared = new HashMap<>();
        Map<Long, GenerationChunkHolder> holders = new HashMap<>();
        for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
            var pos = new ChunkPos(LIVE_ORIGIN.x + dx, LIVE_ORIGIN.z + dz);
            helper.assertTrue(geometry.cityAtChunk(pos.x, pos.z).isEmpty(), "Fixture preparation stays exterior");
            var chunk = level.getChunk(pos.x, pos.z, ChunkStatus.CARVERS, true);
            helper.assertTrue(chunk != null && chunk.getPersistedStatus() == ChunkStatus.CARVERS,
                    "Fixture starts with original native CARVERS terrain");
            helper.assertTrue(ModernTerrainBaseline.capture(chunk, level.registryAccess()),
                    "Original terrain is captured once before neighboring FEATURES");
            var holder = access.huntersgates$livingHolder(pos.toLong());
            helper.assertTrue(holder != null && holder.getChunkIfPresentUnchecked(ChunkStatus.CARVERS) == chunk,
                    "Prepared chunks belong to the actual native holders");
            prepared.put(pos.toLong(), chunk);
            holders.put(pos.toLong(), holder);
        }
        helper.assertTrue(prepared.size() == LivingLocalFeatureTransaction.PREPARED_COUNT,
                "Exact radius-eight native preparation");
        // Native CARVERS futures may complete just before their generation
        // tasks release their own references. Drain that bounded native tail
        // before measuring the completion bridge's separate reference lifetime.
        long releaseDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        level.getServer().managedBlock(() -> holders.values().stream().allMatch(holder -> holder.getGenerationRefCount() == 0)
                || System.nanoTime() >= releaseDeadline);
        helper.assertTrue(holders.values().stream().allMatch(holder -> holder.getGenerationRefCount() == 0),
                "Original native preparation tasks release their generation references");
        var retained = Map.copyOf(prepared);
        var holderCache = StaticCache2D.<GenerationChunkHolder>create(LIVE_ORIGIN.x, LIVE_ORIGIN.z, 8,
                (x, z) -> holders.get(ChunkPos.asLong(x, z)));
        var origin = retained.get(LIVE_ORIGIN.toLong());
        var affected = affected(retained, LIVE_ORIGIN);
        var schedule = new LivingLocalSchedule();
        var demand = demand(LIVE_ORIGIN);
        helper.assertTrue(schedule.admit(demand, pos -> false) == LivingLocalSchedule.Admission.ACCEPTED,
                "Fresh native origin admitted once");
        var claim = schedule.claimNext().orElseThrow();
        var calls = new AtomicInteger();
        var nativeStep = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);

        var published = LivingNativeFeatureCompletion.submit(level, geometry, schedule, claim, retained, guard -> {
            helper.assertTrue(Thread.currentThread() != serverThread && Files.exists(marker),
                    "Actual worldgen worker starts only after the durable journal exists");
            helper.assertTrue(calls.incrementAndGet() == 1, "Native callback executes exactly once");
            holders.values().forEach(holder -> helper.assertTrue(holder.getGenerationRefCount() == 1,
                    "The bridge owns one additional native reference throughout the actual task"));
            var step = new ChunkStep(ChunkStatus.FEATURES, nativeStep.directDependencies(),
                    nativeStep.accumulatedDependencies(), nativeStep.blockStateWriteRadius(),
                    (context, currentStep, cache, chunk) -> {
                        helper.assertTrue(chunk == origin && chunk.getPersistedStatus() == ChunkStatus.CARVERS,
                                "Native ChunkMap supplies the exact unadvanced origin");
                        for (var target : affected) {
                            var position = target.getPos().getBlockAt(2, 80, 2);
                            helper.assertTrue(guard.allowsNaturalWrite(target, position),
                                    "The active guard authorizes this actual neighboring receiver");
                            target.setBlockState(position, Blocks.GOLD_BLOCK.defaultBlockState(), false);
                        }
                        return CompletableFuture.completedFuture(chunk);
                    });
            // ChunkStep itself performs the status transition after the
            // production prepublication mixin verifies and closes the guard.
            return map.applyStep(holders.get(LIVE_ORIGIN.toLong()), step, holderCache);
        });
        helper.assertTrue(!published.isDone() && schedule.collectReady().isEmpty(),
                "Neither the public result nor its demand publishes during native dispatch");

        // This callback runs in the same owning-server invocation that commits
        // persistence. Capture before another tick can change native LastUpdate.
        var verified = published.thenCompose(result -> {
            helper.assertTrue(Thread.currentThread() == serverThread && result == origin,
                    "Durable completion publishes the exact native origin on its server owner");
            helper.assertTrue(origin.getPersistedStatus() == ChunkStatus.FEATURES
                            && Files.notExists(marker) && calls.get() == 1,
                    "Real native status, durable journal removal and one callback precede publication");
            helper.assertTrue(schedule.collectReady().equals(List.of(demand)),
                    "Only the durably committed origin satisfies its scheduled demand");
            holders.values().forEach(holder -> helper.assertTrue(holder.getGenerationRefCount() == 0,
                    "Public completion follows release of the bridge's private native references"));
            var witness = LivingNativeChunkReadback.capture(level, geometry, LIVE_ORIGIN, affected);
            Map<Long, CompletableFuture<Optional<CompoundTag>>> reads = new HashMap<>();
            for (var position : witness.positions()) reads.put(position.toLong(), map.read(position));
            return CompletableFuture.allOf(reads.values().toArray(CompletableFuture[]::new)).thenRun(() -> {
                try {
                    witness.verify(position -> reads.get(position.toLong()).join().orElse(null));
                } catch (IOException mismatch) {
                    throw new CompletionException(mismatch);
                }
            });
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(verified.isDone(), "Waiting for exact native saved NBT of all nine affected chunks");
            verified.join();
            helper.assertTrue(!schedule.counts().active() && schedule.counts().origins() == 0,
                    "Durable completion releases its scheduling claim");
            for (var target : affected) {
                var position = target.getPos().getBlockAt(2, 80, 2);
                helper.assertTrue(target.getBlockState(position).is(Blocks.GOLD_BLOCK)
                                && !ModernTerrainBaseline.required(target).blockState(position).is(Blocks.GOLD_BLOCK),
                        "Actual new terrain survives while original CARVERS provenance remains unchanged");
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "living_native_completion_preflight")
    public static void livingNationsNativeCompletionRejectsDetachedPreparationBeforeDispatch(GameTestHelper helper)
            throws IOException {
        var level = helper.getLevel().getServer().overworld();
        var geometry = geometry(level);
        int loaded = level.getChunkSource().getLoadedChunksCount();
        Path data = worldData(level);
        LivingLocalWriteJournal.requireClean(data);
        Map<Long, ChunkAccess> detached = new HashMap<>();
        for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
            var pos = new ChunkPos(DETACHED_ORIGIN.x + dx, DETACHED_ORIGIN.z + dz);
            var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            chunk.setPersistedStatus(ChunkStatus.CARVERS);
            ModernTerrainBaseline.capture(chunk, level.registryAccess());
            detached.put(pos.toLong(), chunk);
        }
        var schedule = new LivingLocalSchedule();
        schedule.admit(demand(DETACHED_ORIGIN), pos -> false);
        var claim = schedule.claimNext().orElseThrow();
        boolean rejected = false;
        try {
            LivingNativeFeatureCompletion.submit(level, geometry, schedule, claim, detached, guard -> {
                throw new AssertionError("Detached native preparation reached the actual worker");
            });
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        helper.assertTrue(rejected && loaded == level.getChunkSource().getLoadedChunksCount(),
                "Detached chunks cannot acquire native ownership or load replacement world chunks");
        helper.assertTrue(schedule.counts().active() && !schedule.counts().failed()
                        && schedule.counts().outstanding() == 1,
                "Rejected input creates no native work and preserves the caller's unexecuted claim");
        LivingLocalWriteJournal.requireClean(data);
        helper.assertTrue(detached.values().stream().allMatch(chunk -> chunk.getPersistedStatus() == ChunkStatus.CARVERS),
                "Preflight rejection never advances a native status");
        helper.succeed();
    }

    private static LivingLocalSchedule.Demand demand(ChunkPos origin) {
        return new LivingLocalSchedule.Demand(LivingLocalSchedule.Kind.ORIGIN,
                new ModernFeatureOrder.Coordinate(origin.x, origin.z));
    }

    private static List<ChunkAccess> affected(Map<Long, ChunkAccess> retained, ChunkPos origin) {
        var affected = new ArrayList<ChunkAccess>(9);
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
            affected.add(retained.get(ChunkPos.asLong(origin.x + dx, origin.z + dz)));
        return List.copyOf(affected);
    }

    private static Path worldData(ServerLevel level) {
        return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
    }

    private static CitySitePlan geometry(ServerLevel level) {
        var country = new CountryModel.Country(0, "Fixture", "Council", "Association",
                new CountryModel.Bounds(-1024, -1024, 1024, 1024),
                List.of(new CountryModel.City(0, "Capital", 136, 136, 16, true)),
                CountryModel.Policy.defaults());
        return CitySitePlan.of(level.getSeed(), List.of(country));
    }
}
