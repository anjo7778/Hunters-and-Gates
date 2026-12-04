package com.huntersandgates.test;

import com.huntersandgates.evolution.time.CalendarPreferences;
import com.huntersandgates.evolution.time.CalendarPreferencesSavedData;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native storage acceptance in private directories, without rewriting the live clock checkpoint. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CalendarPreferencesGameTests {
    private static final String FILE = "calendar_preferences_fixture";

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void countryOffsetsAnnualNoticesAndOpeningWindowsSurviveNativeDiskReopen(GameTestHelper helper) throws Exception {
        Path directory = Files.createTempDirectory("hg-calendar-preferences-");
        try {
            var registries = helper.getLevel().registryAccess(); long seed = helper.getLevel().getSeed();
            var expected = CalendarPreferences.defaults(seed).withOffset(0, 0, 330)
                    .withNotice(1, new CalendarPreferences.AnnualNotice("festival", 0, 3, 21, "Spring Gathering"))
                    .withOpening(2, 0, CalendarPreferences.Service.SHOPS, new CalendarPreferences.OpeningWindow(31, 540, 1020));
            var storage = storage(directory, registries); storage.set(FILE, CalendarPreferencesSavedData.create(expected));
            storage.save(); IOUtilities.waitUntilIOWorkerComplete();
            var reopened = storage(directory, registries).get(factory(), FILE);
            helper.assertTrue(Files.isRegularFile(directory.resolve(FILE + ".dat")) && reopened != null && reopened.healthy(seed)
                    && reopened.state().equals(expected), "Original native SavedData writes and reopens the exact country preferences and revision");
            var next = reopened.state().withOffset(expected.revision(), 0, -300); reopened.replace(reopened.state(), next);
            var writer = storage(directory, registries); writer.set(FILE, reopened); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(storage(directory, registries).get(factory(), FILE).state().equals(next),
                    "One acknowledged owner preference update survives a second ordinary native disk reopen");
        } finally { clean(directory); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void unknownCalendarPreferencesRemainVerbatimThroughNativeStorage(GameTestHelper helper) throws Exception {
        Path directory = Files.createTempDirectory("hg-calendar-preferences-future-");
        try {
            var registries = helper.getLevel().registryAccess();
            var payload = CalendarPreferencesSavedData.create(CalendarPreferences.defaults(helper.getLevel().getSeed())).save(new CompoundTag(), registries);
            payload.putInt("schema", 99); payload.putString("future_calendar_rule", "retain original bytes of this payload");
            var writer = storage(directory, registries);
            SavedData unknown = new SavedData() {
                @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider lookup) { return payload.copy(); }
            };
            unknown.setDirty(); writer.set(FILE, unknown); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var reader = storage(directory, registries); var saved = reader.get(factory(), FILE);
            helper.assertTrue(saved != null && !saved.healthy(), "Unknown preferences cannot become a new default policy");
            saved.setDirty(); reader.save(); IOUtilities.waitUntilIOWorkerComplete();
            var disk = storage(directory, registries).readTagFromDisk(FILE, null,
                    SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            helper.assertTrue(payload.equals(disk.getCompound("data")), "An ordinary native save preserves the whole unknown preference payload");
        } finally { clean(directory); }
        helper.succeed();
    }

    private static DimensionDataStorage storage(Path path, HolderLookup.Provider registries) {
        return new DimensionDataStorage(path.toFile(), DataFixers.getDataFixer(), registries);
    }
    private static SavedData.Factory<CalendarPreferencesSavedData> factory() {
        return new SavedData.Factory<>(CalendarPreferencesSavedData::unreadableFile, CalendarPreferencesSavedData::load, null);
    }
    private static void clean(Path directory) throws Exception {
        IOUtilities.waitUntilIOWorkerComplete();
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }
}
