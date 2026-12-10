package com.huntersandgates.test;

import com.huntersandgates.integration.CheckpointObservations;
import com.huntersandgates.integration.IntegrationDiagnosticCenter;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real server observations with the optional Society runtime either present or absent. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class IntegrationDiagnosticsGameTests {
    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 100, batch = "huntersgates_integration_diagnostics")
    public static void nativeSnapshotCannotLoadSavedOwnersOrChunks(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        var server = level.getServer();
        var field = DimensionDataStorage.class.getDeclaredField("cache"); field.setAccessible(true);
        var cache = (Map<String, SavedData>) field.get(level.getDataStorage());
        var before = new HashMap<>(cache);
        var dirty = new HashMap<String, Boolean>(); before.forEach((key, value) -> { if (value != null) dirty.put(key, value.isDirty()); });
        var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
        var files = CheckpointObservations.inspect(directory);
        var forced = Set.copyOf(level.getForcedChunks());
        int chunks = level.getChunkSource().getLoadedChunksCount();
        var remote = new ChunkPos(117001, -117001);
        helper.assertTrue(level.getChunkSource().getChunkNow(remote.x, remote.z) == null, "The native remote control is actually absent");
        for (int i = 0; i < 3; i++) {
            var snapshot = IntegrationDiagnosticCenter.snapshot(server);
            helper.assertTrue(snapshot.rows().size() <= IntegrationDiagnosticSnapshot.MAX_ROWS
                            && snapshot.rows().stream().anyMatch(row -> row.section() == IntegrationDiagnosticSnapshot.Section.SAVES)
                            && snapshot.rows().stream().anyMatch(row -> row.section() == IntegrationDiagnosticSnapshot.Section.TRANSPORT),
                    "Actual owner observations produce the bounded save and transport sections");
            helper.assertTrue(before.equals(cache) && dirty.entrySet().stream().allMatch(row -> cache.get(row.getKey()).isDirty() == row.getValue()),
                    "Inspection neither initializes a saved owner nor changes the exact existing carrier or dirty flags");
            helper.assertTrue(files.equals(CheckpointObservations.inspect(directory)) && forced.equals(Set.copyOf(level.getForcedChunks()))
                            && chunks == level.getChunkSource().getLoadedChunksCount()
                            && level.getChunkSource().getChunkNow(remote.x, remote.z) == null,
                    "Repeated diagnostics preserve native checkpoints, loaded chunks and forced-chunk ownership");
        }
        System.out.println("HG_INTEGRATION_DIAGNOSTICS_NO_LOAD_PASSED reads=3 saved_owner_cache_unchanged=true chunks_unchanged=true");
        helper.succeed();
    }
}
