package com.huntersandgates.test;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthLedger.Event;
import com.huntersandgates.society.NpcGrowthLedger.EventKind;
import com.huntersandgates.society.NpcGrowthLedger.Result;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.society.NpcGrowthSavedData;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NpcGrowthStorageGameTests {
    private static Curve curve() {
        var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
        for (var rank : HumanRank.values()) if (rank != X) thresholds.put(rank, 10L);
        return new Curve("storage-fixture-v1", thresholds, 100);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void npcGrowthSurvivesRealSavedDataDiskRoundtrip(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        Path folder = null;
        try {
            folder = Files.createTempDirectory("hg-npc-storage-");
            var registries = helper.getLevel().registryAccess();
            var storage = new DimensionDataStorage(folder.toFile(), DataFixers.getDataFixer(), registries);
            var data = storage.computeIfAbsent(NpcGrowthSavedData.FACTORY, NpcGrowthSavedData.FILE_ID);
            helper.assertTrue(data.register(id, E, C, X, curve()), "New hunter is registered");
            helper.assertTrue(data.apply(id, new Event(1, EventKind.TRAINING, 15)) == Result.APPLIED,
                    "Training is applied");
            helper.assertTrue(data.apply(id, new Event(2, EventKind.REAWAKENING, 0)) == Result.APPLIED,
                    "Capacity unlock is applied");
            storage.save();
            helper.assertTrue(Files.isRegularFile(folder.resolve(NpcGrowthSavedData.FILE_ID + ".dat")),
                    "Minecraft writes the actual saved-data file");

            var reloadedStorage = new DimensionDataStorage(folder.toFile(), DataFixers.getDataFixer(), registries);
            var loaded = reloadedStorage.get(NpcGrowthSavedData.FACTORY, NpcGrowthSavedData.FILE_ID);
            helper.assertTrue(loaded != null, "A fresh vanilla storage instance loads the file");
            var entry = loaded.privateEntry(id).orElseThrow();
            helper.assertTrue(entry.equals(data.privateEntry(id).orElseThrow()), "All private state survives disk reload");
            helper.assertTrue(entry.growth().currentRank() == D && entry.growth().trainingProgress() == 5
                    && entry.growth().unlockedCeiling() == B && entry.growth().potentialCeiling() == X,
                    "Actual rank, partial training and ceilings persist");
            helper.assertTrue(!loaded.register(id, A, X, X, curve()), "Repeated registration cannot reroll potential");
            helper.assertTrue(loaded.apply(id, new Event(2, EventKind.REAWAKENING, 0)) == Result.STALE,
                    "A saved event cannot be replayed");
            helper.assertTrue(loaded.publicStatus(id).orElseThrow().registeredRank() == E,
                    "Public evaluation remains independent of actual rank");
            helper.assertTrue(loaded.apply(id, new Event(3, EventKind.REASSESSMENT, 0)) == Result.APPLIED,
                    "Next legitimate event is accepted");
            helper.assertTrue(loaded.publicStatus(id).orElseThrow().registeredRank() == D,
                    "Reassessment updates the public rank");
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Could not exercise temporary NPC storage", error);
        } finally {
            if (folder != null) {
                try (var paths = Files.walk(folder)) {
                    for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
                } catch (java.io.IOException error) {
                    throw new IllegalStateException("Could not clean temporary NPC storage", error);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void npcGrowthRejectsInvalidSaveData(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var data = new NpcGrowthSavedData();
        data.register(UUID.randomUUID(), E, C, X, curve());
        var original = data.save(new CompoundTag(), registries);
        var unknown = original.copy();
        unknown.putInt("schema", 99);
        reject(helper, unknown);
        var missing = original.copy();
        missing.getList("hunters", Tag.TAG_COMPOUND).getCompound(0).remove("potential");
        reject(helper, missing);
        var wrong = original.copy();
        wrong.getList("hunters", Tag.TAG_COMPOUND).getCompound(0).putString("potential", "GOD");
        reject(helper, wrong);
        var duplicate = original.copy();
        var hunters = duplicate.getList("hunters", Tag.TAG_COMPOUND);
        hunters.add(hunters.getCompound(0).copy());
        reject(helper, duplicate);
        helper.succeed();
    }

    private static void reject(GameTestHelper helper, CompoundTag tag) {
        boolean rejected = false;
        try {
            NpcGrowthSavedData.load(tag, helper.getLevel().registryAccess());
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        helper.assertTrue(rejected, "Invalid saved data must fail rather than silently regenerate a hunter");
    }
}
