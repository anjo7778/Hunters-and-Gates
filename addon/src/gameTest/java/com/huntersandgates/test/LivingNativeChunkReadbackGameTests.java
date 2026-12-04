package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.LivingNationsPlan;
import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingChunkFoundation;
import com.huntersandgates.worldgen.LivingNativeChunkReadback;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Real native serialization and isolated Anvil region write/close/reopen.
 * Does not use the active world's chunk map or region cache. Does not claim
 * actual native scheduler publication, power-loss, or Windows journal support.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingNativeChunkReadbackGameTests {
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNineNativeChunkWitnessSurvivesRegionReopen(GameTestHelper helper) throws IOException {
        var level = helper.getLevel().getServer().overworld();
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 0), 3, 1536, 1024, 512);
        var geometry = CitySitePlan.of(42, LivingNationsPlan.preview(42, settings));
        var origin = new ChunkPos(8, 8);
        var chunks = new ArrayList<ProtoChunk>();
        int loaded = level.getChunkSource().getLoadedChunksCount();
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            var pos = new ChunkPos(origin.x + dx, origin.z + dz);
            helper.assertTrue(geometry.cityAtChunk(pos.x, pos.z).isPresent(), "Fixture occupies actual expanded geometry");
            var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            chunk.setPersistedStatus(ChunkStatus.CARVERS);
            chunk.setBlockState(pos.getBlockAt(0, 60, 0), Blocks.STONE.defaultBlockState(), false);
            LivingChunkFoundation.captureOriginal(chunk, geometry, level.registryAccess());
            if (ModernFeatureOrder.phase(pos.x, pos.z) <= ModernFeatureOrder.phase(origin.x, origin.z)) {
                LivingChunkFoundation.start(chunk, geometry);
                chunk.setBlockState(pos.getBlockAt(0, 70, 0), Blocks.STONE.defaultBlockState(), false);
                int[] floors = new int[256];
                Arrays.fill(floors, CityFoundations.NO_FLOOR);
                floors[0] = 70;
                LivingChunkFoundation.finish(chunk, geometry, floors, "building", 70, 80);
                chunk.setPersistedStatus(ChunkStatus.FEATURES);
            }
            // A real neighboring block change must survive even on chunks whose
            // own FEATURES writer has not yet run.
            chunk.setBlockState(pos.getBlockAt(2, 90, 2), Blocks.GOLD_BLOCK.defaultBlockState(), false);
            chunks.add(chunk);
        }
        refuse(helper, () -> LivingNativeChunkReadback.capture(level, geometry, origin, chunks.subList(0, 8)));
        var duplicate = new ArrayList<>(chunks);
        duplicate.set(8, duplicate.getFirst());
        refuse(helper, () -> LivingNativeChunkReadback.capture(level, geometry, origin, duplicate));
        var witness = LivingNativeChunkReadback.capture(level, geometry, origin, chunks.reversed());
        helper.assertTrue(witness.positions().size() == 9 && witness.positions().get(4).equals(origin),
                "Exact canonical nine-chunk write set");

        Path dir = Files.createTempDirectory("hg-living-region-witness-");
        try {
            var info = new RegionStorageInfo("living-nations-fixture", level.dimension(), "chunk");
            Path file = dir.resolve("r.0.0.mca");
            try (var region = new RegionFile(info, file, dir, true)) {
                // Independent native serializer invocation: do not persist the
                // witness itself or synthetic substitutes for the real chunks.
                for (var chunk : chunks) write(region, chunk.getPos(), ChunkSerializer.write(level, chunk));
                region.flush();
            }
            try (var reopened = new RegionFile(info, file, dir, true)) {
                witness.verify(pos -> read(reopened, pos));
                var altered = witness.expectedAt(origin);
                altered.putString("Status", "minecraft:carvers");
                rejectIo(helper, () -> witness.verify(pos -> pos.equals(origin) ? altered : read(reopened, pos)));
                rejectIo(helper, () -> witness.verify(pos -> pos.equals(origin) ? null : read(reopened, pos)));
                // Preserve the original witness if an actual saved NBT record
                // is modified in storage, not just in a mock reader.
                write(reopened, origin, altered);
                reopened.flush();
            }
            try (var reopened = new RegionFile(info, file, dir, true)) {
                rejectIo(helper, () -> witness.verify(pos -> read(reopened, pos)));
            }
            helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(),
                    "Isolated region fixture does not request any live world chunks");
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        helper.succeed();
    }

    private static void write(RegionFile region, ChunkPos position, CompoundTag tag) throws IOException {
        try (var out = region.getChunkDataOutputStream(position)) {
            NbtIo.write(tag, out);
        }
    }

    private static CompoundTag read(RegionFile region, ChunkPos position) throws IOException {
        try (var in = region.getChunkDataInputStream(position)) {
            return in == null ? null : NbtIo.read(in, NbtAccounter.create(LivingNativeChunkReadback.MAX_CHUNK_NBT));
        }
    }

    private static void refuse(GameTestHelper helper, Runnable action) {
        boolean rejected = false;
        try { action.run(); }
        catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, "Invalid affected chunk set rejected");
    }

    @FunctionalInterface private interface Operation { void run() throws IOException; }
    private static void rejectIo(GameTestHelper helper, Operation action) {
        boolean rejected = false;
        try { action.run(); }
        catch (IOException expected) { rejected = true; }
        helper.assertTrue(rejected, "Missing or modified saved native chunk must fail verification");
    }
}
