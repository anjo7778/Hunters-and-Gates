package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingChunkFoundation;
import com.huntersandgates.worldgen.LivingLocalFeatureTransaction;
import com.huntersandgates.worldgen.LivingLocalWriteJournal;
import com.huntersandgates.worldgen.LivingNativeChunkReadback;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Positive and failed native transaction paths with detached real chunks
 * and temporary Anvil storage. No production region cache or actual native
 * generation future is replaced. Explicit status publication is a fixture.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingNativeTransactionRoundtripGameTests {
    private static final ChunkPos ORIGIN = new ChunkPos(8, 8);

    private record Fixture(CitySitePlan geometry, ProtoChunk origin, Map<Long, ProtoChunk> prepared) {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNativeTransactionCommitsAfterExactRegionReadback(GameTestHelper helper)
            throws IOException {
        run(helper, false);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNativeTransactionPreservesJournalOnRegionMismatch(GameTestHelper helper)
            throws IOException {
        run(helper, true);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsWorkerHandoffCommitsOnlyOnServerThread(GameTestHelper helper)
            throws Exception {
        var level = helper.getLevel().getServer().overworld();
        var f = prepare(level);
        var serverThread = Thread.currentThread();
        Path directory = Files.createTempDirectory("hg-living-handoff-");
        Path marker = directory.resolve(LivingLocalWriteJournal.FILE_NAME);
        // Detached chunks only: this worker never requests world chunks, native
        // tickets or server-thread tasks while the test awaits its result.
        var task = new FutureTask<LivingLocalFeatureTransaction>(() -> {
            var tx = LivingLocalFeatureTransaction.begin(directory, f.geometry(), f.origin(), f.prepared());
            try {
                LivingChunkFoundation.start(f.origin(), f.geometry());
                LivingChunkFoundation.finishEmpty(f.origin(), f.geometry());
                boolean earlyDenied = false;
                try { tx.handoffTo(serverThread); }
                catch (IllegalStateException expected) { earlyDenied = true; }
                if (!earlyDenied) throw new AssertionError("Unverified worker handoff");
                tx.verifyBeforeStatusPublication();
                tx.handoffTo(serverThread);
                // The former worker cannot close or commit its old transaction.
                boolean denied = false;
                try { tx.close(); } catch (IllegalStateException expected) { denied = true; }
                if (!denied) throw new AssertionError("Former worker retained transaction ownership");
                return tx;
            } catch (Throwable failure) {
                try { tx.close(); } catch (IllegalStateException foreign) { failure.addSuppressed(foreign); }
                throw failure;
            }
        });
        var worker = new Thread(task, "living-native-test-worker");
        worker.start();
        try {
            try (var tx = task.get(15, TimeUnit.SECONDS)) {
                helper.assertTrue(tx.stage() == LivingLocalFeatureTransaction.Stage.PREPUBLICATION_VERIFIED
                                && Files.exists(marker),
                        "Actual worker handoff retains the exact unresolved journal");
                boolean denied = false;
                try { tx.guard(); } catch (IllegalStateException expected) { denied = true; }
                helper.assertTrue(denied, "Server recipient receives no construction write guard");
                f.origin().setPersistedStatus(ChunkStatus.FEATURES);
                tx.commit(affected -> {
                    helper.assertTrue(level.getServer().isSameThread(), "Native serialization runs on server owner");
                    persist(helper, level, f.geometry(), directory, marker, affected, false);
                });
                helper.assertTrue(tx.stage() == LivingLocalFeatureTransaction.Stage.COMPLETE,
                        "Server recipient completed the exact native readback transaction");
            }
            LivingLocalWriteJournal.requireClean(directory);
        } finally {
            // Never delete the marker underneath an outstanding worker.
            if (task.isDone()) try (var paths = Files.walk(directory)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        helper.succeed();
    }

    private static void run(GameTestHelper helper, boolean corrupt) throws IOException {
        var level = helper.getLevel().getServer().overworld();
        int loaded = level.getChunkSource().getLoadedChunksCount();
        var f = prepare(level);
        Path directory = Files.createTempDirectory("hg-living-transaction-");
        Path marker = directory.resolve(LivingLocalWriteJournal.FILE_NAME);
        try {
            LivingLocalWriteJournal.requireClean(directory);
            try (var tx = LivingLocalFeatureTransaction.begin(directory, f.geometry(), f.origin(), f.prepared())) {
                helper.assertTrue(Files.exists(marker), "Journal precedes native construction writes");
                var guard = tx.guard();
                var floor = ORIGIN.getBlockAt(0, 70, 0);
                LivingChunkFoundation.start(f.origin(), f.geometry());
                helper.assertTrue(guard.allowsOwnConstructionWrite(f.origin(), floor),
                        "Actual retained origin owns construction permission");
                f.origin().setBlockState(floor, Blocks.STONE.defaultBlockState(), false);
                int[] floors = new int[256];
                Arrays.fill(floors, CityFoundations.NO_FLOOR);
                floors[0] = 70;
                var support = LivingChunkFoundation.finish(f.origin(), f.geometry(), floors, "building", 70, 80);
                helper.assertTrue(support.supportedColumns() == 1
                                && f.origin().getBlockState(floor.below()).is(Blocks.STONE_BRICKS),
                        "Actual original anchor and native support kernel construct a supported floor");

                var adjacentPos = new ChunkPos(ORIGIN.x + 1, ORIGIN.z);
                var adjacent = f.prepared().get(adjacentPos.toLong());
                var block = adjacentPos.getBlockAt(2, 90, 2);
                helper.assertTrue(guard.allowsNaturalWrite(adjacent, block),
                        "Native neighboring exterior write is part of the transaction");
                adjacent.setBlockState(block, Blocks.GOLD_BLOCK.defaultBlockState(), false);
                tx.verifyBeforeStatusPublication();
                boolean denied = false;
                try { guard.allowsNaturalWrite(adjacent, block); }
                catch (IllegalStateException expected) { denied = true; }
                helper.assertTrue(denied, "A retained guard reference cannot write after the prepublication gate");

                // Simulated native status publication, not an actual live
                // ChunkMap generation future: only detached chunks are used.
                f.origin().setPersistedStatus(ChunkStatus.FEATURES);
                boolean failed = false;
                try {
                    tx.commit(affected -> persist(helper, level, f.geometry(), directory, marker,
                            affected, corrupt));
                } catch (IOException expected) {
                    if (!corrupt) throw expected;
                    failed = true;
                }
                helper.assertTrue(corrupt == failed, "Commit result must match real disk integrity");
                helper.assertTrue(tx.stage() == (corrupt
                        ? LivingLocalFeatureTransaction.Stage.ABANDONED
                        : LivingLocalFeatureTransaction.Stage.COMPLETE),
                        "Transaction reports completion only after exact readback");
            }
            if (corrupt) {
                helper.assertTrue(Files.exists(marker), "Real region mismatch retains the unresolved marker");
                boolean blocked = false;
                try { LivingLocalWriteJournal.requireClean(directory); }
                catch (IOException expected) { blocked = true; }
                helper.assertTrue(blocked, "Reopen admission fails closed after a real disk mismatch");
            } else {
                helper.assertTrue(Files.notExists(marker), "Only verified durable callback clears marker");
                LivingLocalWriteJournal.requireClean(directory);
            }
            helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(),
                    "Detached native transaction never requests live world chunks");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }

    private static Fixture prepare(ServerLevel level) {
        // One complete urban chunk inside a valid country isolates the full
        // native transaction while limiting original city anchor scans. The
        // existing expanded-capital and seam fixtures test large geometry.
        var country = new CountryModel.Country(0, "Fixture", "Council", "Association",
                new CountryModel.Bounds(-1024, -1024, 1024, 1024),
                List.of(new CountryModel.City(0, "Capital", 136, 136, 16, true)),
                CountryModel.Policy.defaults());
        var geometry = CitySitePlan.of(level.getSeed(), List.of(country));
        if (geometry.sites().getFirst().coveredChunkCount() != 1
                || geometry.cityAtChunk(ORIGIN.x, ORIGIN.z).isEmpty())
            throw new IllegalStateException("Expected one canonical urban fixture chunk");
        Map<Long, ProtoChunk> chunks = new HashMap<>();
        int phase = ModernFeatureOrder.phase(ORIGIN.x, ORIGIN.z);
        for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
            var pos = new ChunkPos(ORIGIN.x + dx, ORIGIN.z + dz);
            var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            chunk.setPersistedStatus(ChunkStatus.CARVERS);
            if (pos.equals(ORIGIN)) {
                chunk.setBlockState(pos.getBlockAt(0, 60, 0), Blocks.STONE.defaultBlockState(), false);
                LivingChunkFoundation.captureOriginal(chunk, geometry, level.registryAccess());
            } else {
                ModernTerrainBaseline.capture(chunk, level.registryAccess());
                if (Math.max(Math.abs(dx), Math.abs(dz)) <= 2
                        && ModernFeatureOrder.phase(pos.x, pos.z) < phase)
                    chunk.setPersistedStatus(ChunkStatus.FEATURES);
            }
            chunks.put(pos.toLong(), chunk);
        }
        return new Fixture(geometry, chunks.get(ORIGIN.toLong()), Map.copyOf(chunks));
    }

    private static void persist(GameTestHelper helper, ServerLevel level, CitySitePlan geometry,
                                Path directory, Path marker, List<ChunkAccess> affected,
                                boolean corrupt) throws IOException {
        helper.assertTrue(affected.size() == 9 && Files.exists(marker),
                "Exact affected set remains journaled throughout native persistence");
        var witness = LivingNativeChunkReadback.capture(level, geometry, ORIGIN, affected);
        var info = new RegionStorageInfo("living-transaction-fixture", level.dimension(), "chunk");
        Path file = directory.resolve("r.0.0.mca");
        try (var region = new RegionFile(info, file, directory, true)) {
            for (var chunk : affected) {
                var tag = ChunkSerializer.write(level, chunk);
                if (corrupt && chunk.getPos().equals(ORIGIN)) tag.putString("Status", "minecraft:carvers");
                try (var out = region.getChunkDataOutputStream(chunk.getPos())) { NbtIo.write(tag, out); }
            }
            region.flush();
        }
        try (var reopened = new RegionFile(info, file, directory, true)) {
            witness.verify(pos -> {
                try (var in = reopened.getChunkDataInputStream(pos)) {
                    return in == null ? null : NbtIo.read(in,
                            NbtAccounter.create(LivingNativeChunkReadback.MAX_CHUNK_NBT));
                }
            });
        }
        helper.assertTrue(Files.exists(marker), "Readback alone does not remove the journal");
    }
}
