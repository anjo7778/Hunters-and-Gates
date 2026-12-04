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

/** Native detached preflight only; deliberately never starts a world write. */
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
