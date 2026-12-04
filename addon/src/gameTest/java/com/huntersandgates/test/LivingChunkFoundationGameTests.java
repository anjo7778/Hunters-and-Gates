package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.LivingNationsPlan;
import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.LivingChunkFoundation;
import java.util.Arrays;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Real native chunk states, foundation kernel and NeoForge attachment I/O.
 * These detached fixtures do not activate live expanded city generation.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingChunkFoundationGameTests {
    private static final String ATTACHMENT = "huntersgates:living_foundation_receipt";

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void livingNationsOriginalAnchorSurvivesNativeAttachmentReload(GameTestHelper helper) {
        var level = helper.getLevel();
        var geometry = geometry(42);
        var pos = position(geometry);
        var original = chunk(level, pos);
        original.setBlockState(pos.getBlockAt(0, 60, 0), Blocks.STONE.defaultBlockState(), false);
        int loaded = level.getChunkSource().getLoadedChunksCount();
        LivingChunkFoundation.captureOriginal(original, geometry, level.registryAccess());
        helper.assertTrue(LivingChunkFoundation.requireReopen(original, geometry) == LivingChunkFoundation.Stage.CAPTURED,
                "Original CARVERS attachment is ready without claiming a building");
        CompoundTag snapshot = original.writeAttachmentsToNBT(level.registryAccess());
        helper.assertTrue(snapshot != null && snapshot.contains(ATTACHMENT),
                "Native attachment serialization retains the original anchor receipt");

        // The chunk's original mask must survive a reload and an intervening
        // native neighbor write while its own status is still CARVERS.
        var reopened = chunk(level, pos);
        reopened.setBlockState(pos.getBlockAt(0, 60, 0), Blocks.STONE.defaultBlockState(), false);
        reopened.setBlockState(pos.getBlockAt(0, 63, 0), Blocks.STONE.defaultBlockState(), false);
        reopened.readAttachmentsFromNBT(level.registryAccess(), snapshot.copy());
        helper.assertTrue(snapshot.equals(reopened.writeAttachmentsToNBT(level.registryAccess())),
                "Attachment reload preserves the exact original provenance");
        refuse(helper, () -> LivingChunkFoundation.captureOriginal(reopened, geometry, level.registryAccess()));
        LivingChunkFoundation.start(reopened, geometry);
        reopened.setBlockState(pos.getBlockAt(0, 66, 0), Blocks.STONE_BRICKS.defaultBlockState(), false);
        int[] floors = floors();
        floors[0] = 66;
        var result = LivingChunkFoundation.finish(reopened, geometry, floors, "building", 71, 90);
        helper.assertTrue(result.supportedColumns() == 1 && result.minimumSupportY() == 60
                        && result.anchors()[0] == 60 && result.filledBlocks() == 4,
                "The existing native foundation kernel reaches the original anchor, not the later stone pad");
        for (int y : new int[]{61, 62, 64, 65})
            helper.assertTrue(reopened.getBlockState(pos.getBlockAt(0, y, 0)).is(Blocks.STONE_BRICKS),
                    "Native support blocks actually fill the column");
        helper.assertTrue(reopened.getBlockState(pos.getBlockAt(0, 63, 0)).is(Blocks.STONE),
                "Existing sturdy material is not replaced");
        helper.assertTrue(LivingChunkFoundation.protects(reopened, geometry, 60)
                        && LivingChunkFoundation.protects(reopened, geometry, 90)
                        && !LivingChunkFoundation.protects(reopened, geometry, 59)
                        && !LivingChunkFoundation.protects(reopened, geometry, 91),
                "Protection records the original anchor through the completed native volume");
        refuse(helper, () -> LivingChunkFoundation.requireReopen(reopened, geometry));
        reopened.setPersistedStatus(ChunkStatus.FEATURES);
        CompoundTag built = reopened.writeAttachmentsToNBT(level.registryAccess());
        var again = chunk(level, pos);
        again.setPersistedStatus(ChunkStatus.FEATURES);
        again.readAttachmentsFromNBT(level.registryAccess(), built.copy());
        helper.assertTrue(LivingChunkFoundation.requireReopen(again, geometry) == LivingChunkFoundation.Stage.COMPLETE
                        && LivingChunkFoundation.protects(again, geometry, 75)
                        && built.equals(again.writeAttachmentsToNBT(level.registryAccess())),
                "Completed native protection survives independent attachment reload");
        refuse(helper, () -> LivingChunkFoundation.start(again, geometry));
        helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(),
                "Foundation capture, support and reload do not load any live world chunks");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void livingNationsUnfinishedAndInvalidReceiptsFailClosed(GameTestHelper helper) {
        var level = helper.getLevel();
        var geometry = geometry(42);
        var pos = position(geometry);
        var source = chunk(level, pos);
        source.setBlockState(pos.getBlockAt(0, 60, 0), Blocks.STONE.defaultBlockState(), false);
        LivingChunkFoundation.captureOriginal(source, geometry, level.registryAccess());
        LivingChunkFoundation.start(source, geometry);
        var partial = source.writeAttachmentsToNBT(level.registryAccess());
        var resumed = chunk(level, pos);
        resumed.readAttachmentsFromNBT(level.registryAccess(), partial.copy());
        refuse(helper, () -> LivingChunkFoundation.requireReopen(resumed, geometry));
        refuse(helper, () -> LivingChunkFoundation.start(resumed, geometry));
        refuse(helper, () -> LivingChunkFoundation.protects(resumed, geometry, 66));
        // A late unsupported column must reject before filling the earlier one.
        source.setBlockState(pos.getBlockAt(0, 66, 0), Blocks.STONE_BRICKS.defaultBlockState(), false);
        source.setBlockState(pos.getBlockAt(1, 66, 0), Blocks.STONE_BRICKS.defaultBlockState(), false);
        int[] floors = floors();
        floors[0] = floors[1] = 66;
        refuse(helper, () -> LivingChunkFoundation.finish(source, geometry, floors, "building", 71, 90));
        helper.assertTrue(source.getBlockState(pos.getBlockAt(0, 61, 0)).isAir()
                        && source.getData(LivingChunkFoundation.RECEIPT).stage() == LivingChunkFoundation.Stage.FAILED,
                "Failed whole-column preflight does not fill any support and records failure");
        var failed = source.writeAttachmentsToNBT(level.registryAccess());
        var failedReload = chunk(level, pos);
        failedReload.readAttachmentsFromNBT(level.registryAccess(), failed.copy());
        refuse(helper, () -> LivingChunkFoundation.requireReopen(failedReload, geometry));
        refuse(helper, () -> LivingChunkFoundation.captureOriginal(failedReload, geometry, level.registryAccess()));

        var malformed = failed.copy();
        malformed.getCompound(ATTACHMENT).putInt("schema", LivingChunkFoundation.SCHEMA + 1);
        var corrupt = chunk(level, pos);
        corrupt.readAttachmentsFromNBT(level.registryAccess(), malformed.copy());
        helper.assertTrue(corrupt.hasData(LivingChunkFoundation.RECEIPT)
                        && malformed.equals(corrupt.writeAttachmentsToNBT(level.registryAccess())),
                "Invalid attachment remains preserved rather than silently dropped");
        refuse(helper, () -> LivingChunkFoundation.requireReopen(corrupt, geometry));
        var damaged = failed.copy();
        damaged.getCompound(ATTACHMENT).putString("sha256", "0".repeat(64));
        var badHash = chunk(level, pos);
        badHash.readAttachmentsFromNBT(level.registryAccess(), damaged.copy());
        helper.assertTrue(damaged.equals(badHash.writeAttachmentsToNBT(level.registryAccess())),
                "Checksum failure preserves the original payload");
        refuse(helper, () -> LivingChunkFoundation.requireReopen(badHash, geometry));

        var misplaced = chunk(level, new ChunkPos(pos.x + 1, pos.z));
        misplaced.readAttachmentsFromNBT(level.registryAccess(), failed.copy());
        refuse(helper, () -> LivingChunkFoundation.requireReopen(misplaced, geometry));
        refuse(helper, () -> LivingChunkFoundation.requireReopen(failedReload, geometry(43)));
        var advanced = chunk(level, pos);
        advanced.setPersistedStatus(ChunkStatus.FEATURES);
        refuse(helper, () -> LivingChunkFoundation.captureOriginal(advanced, geometry, level.registryAccess()));
        var baselineOnly = chunk(level, pos);
        com.huntersandgates.city.infrastructure.ModernTerrainBaseline.capture(baselineOnly, level.registryAccess());
        refuse(helper, () -> LivingChunkFoundation.captureOriginal(baselineOnly, geometry, level.registryAccess()));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void livingNationsEmptyAndExplicitFailureReceiptsNeverInventBuildings(GameTestHelper helper) {
        var level = helper.getLevel();
        var geometry = geometry(42);
        var pos = position(geometry);
        var empty = chunk(level, pos);
        LivingChunkFoundation.captureOriginal(empty, geometry, level.registryAccess());
        LivingChunkFoundation.start(empty, geometry);
        LivingChunkFoundation.finishEmpty(empty, geometry);
        helper.assertTrue(!LivingChunkFoundation.protects(empty, geometry, 70),
                "An actual no-construction outcome has no invented protection volume");
        empty.setPersistedStatus(ChunkStatus.FEATURES);
        helper.assertTrue(LivingChunkFoundation.requireReopen(empty, geometry) == LivingChunkFoundation.Stage.EMPTY,
                "An empty completed native result can reopen without rerunning construction");
        refuse(helper, () -> LivingChunkFoundation.start(empty, geometry));

        var interrupted = chunk(level, pos);
        LivingChunkFoundation.captureOriginal(interrupted, geometry, level.registryAccess());
        LivingChunkFoundation.start(interrupted, geometry);
        LivingChunkFoundation.fail(interrupted, geometry);
        helper.assertTrue(interrupted.getData(LivingChunkFoundation.RECEIPT).stage() == LivingChunkFoundation.Stage.FAILED,
                "An explicit native writer failure persists its failed state");
        refuse(helper, () -> LivingChunkFoundation.requireReopen(interrupted, geometry));
        refuse(helper, () -> LivingChunkFoundation.finishEmpty(interrupted, geometry));
        helper.succeed();
    }

    private static CitySitePlan geometry(long seed) {
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 0),
                3, 1536, 1024, 512);
        return CitySitePlan.of(seed, LivingNationsPlan.preview(seed, settings));
    }

    private static ChunkPos position(CitySitePlan geometry) {
        var site = geometry.sites().getFirst();
        return new ChunkPos(Math.floorDiv(site.centerX(), 16), Math.floorDiv(site.centerZ(), 16));
    }

    private static ProtoChunk chunk(ServerLevel level, ChunkPos position) {
        var chunk = new ProtoChunk(position, UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        return chunk;
    }

    private static int[] floors() {
        int[] result = new int[256];
        Arrays.fill(result, CityFoundations.NO_FLOOR);
        return result;
    }

    private static void refuse(GameTestHelper helper, Runnable operation) {
        boolean rejected = false;
        try { operation.run(); }
        catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, "Invalid or interrupted local construction must fail closed");
    }
}
