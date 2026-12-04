package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.LivingNationsPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingLocalFeatureTransaction;
import com.huntersandgates.worldgen.LivingLocalWriteJournal;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Detached native preflight and failed commit checks; no live world chunk writes. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingLocalFeatureTransactionGameTests {
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsTransactionRejectsMissingAndForeignPreparationBeforeJournal(GameTestHelper helper)
            throws IOException {
        var level = helper.getLevel();
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 0), 3, 1536, 1024, 512);
        var geometry = CitySitePlan.of(42, LivingNationsPlan.preview(42, settings));
        // Exterior origin at a safe distance from every planned city: no
        // foundation receipt is invented just to satisfy this fixture.
        var pos = new ChunkPos(500, 500);
        helper.assertTrue(geometry.cityAtChunk(pos.x, pos.z).isEmpty(), "Actual exterior geometry");
        var origin = raw(level, pos);
        Map<Long, ProtoChunk> prepared = new HashMap<>();
        Path directory = Files.createTempDirectory("hg-living-native-preflight-");
        int loaded = level.getChunkSource().getLoadedChunksCount();
        try {
            refuse(helper, () -> LivingLocalFeatureTransaction.begin(directory, geometry, origin, prepared));
            // Populate exact identities but omit original baseline evidence.
            for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
                var p = new ChunkPos(pos.x + dx, pos.z + dz);
                var chunk = dx == 0 && dz == 0 ? origin : raw(level, p);
                prepared.put(p.toLong(), chunk);
            }
            helper.assertTrue(prepared.size() == LivingLocalFeatureTransaction.PREPARED_COUNT,
                    "Full radius-eight coordinate set alone is not terrain provenance");
            refuse(helper, () -> LivingLocalFeatureTransaction.begin(directory, geometry, origin, prepared));
            // Provide original evidence to the first coordinate so the next
            // mismatched actual receiver is reached, not masked by absence.
            var first = new ChunkPos(pos.x - 8, pos.z - 8);
            ModernTerrainBaseline.capture(prepared.get(first.toLong()), level.registryAccess());
            var second = new ChunkPos(pos.x - 7, pos.z - 8);
            prepared.put(second.toLong(), prepared.get(first.toLong()));
            refuse(helper, () -> LivingLocalFeatureTransaction.begin(directory, geometry, origin, prepared));
            helper.assertTrue(Files.notExists(directory.resolve(LivingLocalWriteJournal.FILE_NAME)),
                    "Rejected preparation cannot create a recovery marker");
            helper.assertTrue(origin.getPersistedStatus() == ChunkStatus.CARVERS
                            && loaded == level.getChunkSource().getLoadedChunksCount(),
                    "Rejected transactions never publish FEATURES or load live chunks");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsCommitPrecheckFailurePermanentlyAbandonsTransaction(GameTestHelper helper)
            throws IOException {
        var level = helper.getLevel().getServer().overworld();
        int loaded = level.getChunkSource().getLoadedChunksCount();
        // Both the origin boundary and the unchanged-neighbor condition are
        // checked before persistence. Neither failure may leave a retryable tx.
        for (boolean changedNeighbor : new boolean[] {false, true}) {
            var f = preparedExterior(level);
            Path directory = Files.createTempDirectory("hg-living-commit-precheck-");
            Path marker = directory.resolve(LivingLocalWriteJournal.FILE_NAME);
            try {
                try (var tx = LivingLocalFeatureTransaction.begin(directory, f.geometry(), f.origin(), f.prepared())) {
                    refuse(helper, () -> tx.commit(affected -> {
                        throw new AssertionError("Unverified transaction invoked persistence");
                    }));
                    helper.assertTrue(tx.stage() == LivingLocalFeatureTransaction.Stage.WRITING
                                    && tx.guard().allowsNaturalWrite(f.origin(), f.origin().getPos().getBlockAt(0, 70, 0)),
                            "An invalid-stage call cannot close the active worker's transaction");
                    tx.verifyBeforeStatusPublication();
                    if (changedNeighbor) {
                        f.origin().setPersistedStatus(ChunkStatus.FEATURES);
                        f.neighbor().setPersistedStatus(ChunkStatus.FEATURES);
                    }
                    refuse(helper, () -> tx.commit(affected -> {
                        throw new AssertionError("Changed native state reached persistence");
                    }));
                    helper.assertTrue(tx.stage() == LivingLocalFeatureTransaction.Stage.ABANDONED,
                            "Commit precheck failure is terminal before caller cleanup");
                    helper.assertTrue(Files.exists(marker), "Failed prechecks retain the unresolved journal");
                    // Restoring the expected state cannot make this transaction
                    // retryable; the driver's world/session must stay failed.
                    f.origin().setPersistedStatus(ChunkStatus.FEATURES);
                    f.neighbor().setPersistedStatus(ChunkStatus.CARVERS);
                    refuse(helper, () -> tx.commit(affected -> {
                        throw new AssertionError("Abandoned transaction retried persistence");
                    }));
                    refuse(helper, tx::guard);
                }
                requireBlocked(helper, directory);
            } finally {
                deleteFixture(directory);
            }
        }
        helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(),
                "Failed detached commits do not request live chunks");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsCommitReentryCannotCloseActivePersistence(GameTestHelper helper)
            throws IOException {
        var f = preparedExterior(helper.getLevel().getServer().overworld());
        Path directory = Files.createTempDirectory("hg-living-commit-reentry-");
        Path marker = directory.resolve(LivingLocalWriteJournal.FILE_NAME);
        try {
            try (var tx = LivingLocalFeatureTransaction.begin(directory, f.geometry(), f.origin(), f.prepared())) {
                tx.verifyBeforeStatusPublication();
                f.origin().setPersistedStatus(ChunkStatus.FEATURES);
                var persistenceFailure = new IOException("Fixture deliberately abandons native persistence");
                boolean failed = false;
                try {
                    tx.commit(affected -> {
                        refuse(helper, () -> tx.commit(nested -> {
                            throw new AssertionError("Reentrant persistence callback ran");
                        }));
                        refuse(helper, tx::close);
                        helper.assertTrue(tx.stage() == LivingLocalFeatureTransaction.Stage.COMMITTING
                                        && Files.exists(marker),
                                "Reentrant calls leave the outer persistence operation and marker intact");
                        // This fixture never asserts successful durability.
                        throw persistenceFailure;
                    });
                } catch (IOException expected) {
                    if (expected != persistenceFailure) throw expected;
                    failed = true;
                }
                helper.assertTrue(failed && tx.stage() == LivingLocalFeatureTransaction.Stage.ABANDONED
                                && Files.exists(marker),
                        "Only the outer operation abandons the failed persistence attempt");
            }
            requireBlocked(helper, directory);
        } finally {
            deleteFixture(directory);
        }
        helper.succeed();
    }

    private record Fixture(CitySitePlan geometry, ProtoChunk origin, ProtoChunk neighbor,
                           Map<Long, ProtoChunk> prepared) {}

    private static Fixture preparedExterior(ServerLevel level) {
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 0), 3, 1536, 1024, 512);
        var geometry = CitySitePlan.of(42, LivingNationsPlan.preview(42, settings));
        // Phase zero has no prior writer dependencies. This entire preparation
        // envelope is well outside every city in the canonical fixture.
        var origin = new ChunkPos(9999, 9999);
        var neighbor = new ChunkPos(origin.x + 1, origin.z);
        Map<Long, ProtoChunk> prepared = new HashMap<>();
        for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
            var pos = new ChunkPos(origin.x + dx, origin.z + dz);
            if (geometry.cityAtChunk(pos.x, pos.z).isPresent())
                throw new IllegalStateException("Expected an entirely exterior native fixture");
            var chunk = raw(level, pos);
            ModernTerrainBaseline.capture(chunk, level.registryAccess());
            prepared.put(pos.toLong(), chunk);
        }
        return new Fixture(geometry, prepared.get(origin.toLong()), prepared.get(neighbor.toLong()),
                Map.copyOf(prepared));
    }

    private static void requireBlocked(GameTestHelper helper, Path directory) throws IOException {
        boolean blocked = false;
        try { LivingLocalWriteJournal.requireClean(directory); }
        catch (IOException expected) { blocked = true; }
        helper.assertTrue(blocked, "A failed commit must block generation on reopen");
    }

    private static void deleteFixture(Path directory) throws IOException {
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    private static ProtoChunk raw(ServerLevel level, ChunkPos pos) {
        var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        return chunk;
    }

    @FunctionalInterface private interface Operation { void run() throws IOException; }

    private static void refuse(GameTestHelper helper, Operation action) throws IOException {
        boolean rejected = false;
        try { action.run(); }
        catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, "Incomplete or foreign native preparation must fail before journal creation");
    }
}
