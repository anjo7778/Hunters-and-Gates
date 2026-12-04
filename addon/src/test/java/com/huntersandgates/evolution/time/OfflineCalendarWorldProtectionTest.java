package com.huntersandgates.evolution.time;

import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.StoryDefense;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterDisasters;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static com.huntersandgates.evolution.time.OfflineCalendarWorldProtection.Code.*;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarWorldProtectionTest {
    private static final long SEED = 107;
    private static final UUID REGION = new UUID(11, 12), PLAYER = new UUID(13, 14), INCIDENT = new UUID(15, 16);
    @TempDir Path world;

    private Path societyFile() { return world.resolve("data/hunter_society.dat"); }
    private void fixture() throws Exception {
        Files.createDirectories(world.resolve("data"));
        var data = new CompoundTag(); data.putLong("Time", 100); data.putLong("DayTime", 18_000);
        data.putLong("LastPlayed", 1_700_000_000_000L);
        data.putFloat("neoDayTimeFraction", 0); data.putFloat("neoDayTimePerTick", .5F);
        var generation = new CompoundTag(); generation.putLong("seed", SEED); data.put("WorldGenSettings", generation);
        data.putString("unrelated", "preserve this owner");
        var level = new CompoundTag(); level.put("Data", data); NbtIo.writeCompressed(level, world.resolve("level.dat"));
        var ecology = new MonsterSocietySavedData(new MonsterSocietyState(SEED, 10)).save(new CompoundTag(), null);
        putNative(world.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"), ecology);
        putNative(societyFile(), nativeSociety());
    }
    private CompoundTag nativeSociety() throws Exception {
        // The optional provider intentionally is not on the general unit test
        // classpath. Exercise its exact original serializer through a scoped
        // loader, as the pinned-bytecode controls do, instead of inventing a
        // successful Society payload or adding every mod to all unit tests.
        Path society = Path.of(".runtime-libs", "SLHS-1.0.11.jar");
        Path leveling = Path.of(".runtime-libs", "SLR1.3.3.jar");
        assertTrue(Files.isRegularFile(society)); assertTrue(Files.isRegularFile(leveling));
        try (var loader = new URLClassLoader(new URL[]{society.toUri().toURL(), leveling.toUri().toURL()}, getClass().getClassLoader())) {
            var type = Class.forName("com.nexshey.huntersociety.data.HunterSocietySavedData", true, loader);
            var original = type.getConstructor().newInstance();
            int revision = type.getField("CURRENT_DATA_VERSION").getInt(null); assertEquals(40, revision);
            type.getMethod("setDataVersion", int.class).invoke(original, revision);
            type.getMethod("completeWorldAgeInitialization", long.class, long.class).invoke(original, 10L, 100L);
            return (CompoundTag) type.getMethod("save", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class)
                    .invoke(original, new CompoundTag(), null);
        }
    }
    private void putNative(Path path, CompoundTag data) throws Exception {
        var root = new CompoundTag(); root.putInt("DataVersion", 3955); root.put("data", data.copy());
        NbtIo.writeCompressed(root, path);
    }
    private CompoundTag level() throws Exception { return NbtIo.readCompressed(world.resolve("level.dat"), NbtAccounter.create(1_000_000)); }
    private void level(CompoundTag root) throws Exception { NbtIo.writeCompressed(root, world.resolve("level.dat")); }
    private WorldChronicle history() { return WorldChronicle.existingWorld(SEED, 0, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION)); }
    private void history(WorldChronicle history) throws Exception {
        var data = nativeSociety(); ChronicleStorage.write(ChronicleStorage.Snapshot.configured(history), data);
        putNative(societyFile(), data);
    }
    private static WorldChronicle.Event incident() {
        return new WorldChronicle.Event(INCIDENT, 1, REGION, WorldChronicle.Kind.MONSTER_INCIDENT_OBSERVED,
                WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PUBLIC, List.of(), List.of());
    }

    @Test void actualNativeSocietySerializationAndUnconfiguredChronicleRemainUntouched() throws Exception {
        fixture(); byte[] original = Files.readAllBytes(societyFile());
        var result = OfflineCalendarWorldProtection.inspect(world, SEED, true);
        assertTrue(result.check().safe(), result.check().reason()); assertTrue(result.audit().unchanged());
        assertArrayEquals(original, Files.readAllBytes(societyFile()));
    }

    @Test void readOnlySocietyAllocationBudgetDoesNotExpandWritableClockBudget() throws Exception {
        fixture();
        var nativeData = nativeSociety();
        var records = new ListTag(); var originalRecord = new CompoundTag();
        originalRecord.putString("name", "x".repeat(100));
        // Compressed bytes and native tag allocations are different budgets.
        // This native extension exceeds 16 MiB accounted memory while its
        // compressed original file stays far below the unchanged byte cap.
        for (int i = 0; i < 80_000; i++) records.add(originalRecord);
        nativeData.put("native_extension_records", records); putNative(societyFile(), nativeData);
        byte[] original = Files.readAllBytes(societyFile());
        assertTrue(original.length < OfflineCalendarNativeFile.MAX_BYTES);
        assertThrows(java.io.IOException.class, () -> OfflineCalendarNativeFile.read(societyFile()));
        var result = OfflineCalendarWorldProtection.inspect(world, SEED, true);
        assertTrue(result.check().safe(), result.check().reason());
        assertArrayEquals(original, Files.readAllBytes(societyFile()));
        assertThrows(IllegalArgumentException.class, () -> OfflineCalendarNativeFile.read(societyFile(), Long.MAX_VALUE));
    }

    @Test void optionalAbsentProviderDiffersFromMissingRequiredSaveAndUncertainBackup() throws Exception {
        fixture(); Files.delete(societyFile());
        assertEquals(SOCIETY_REQUIRED, OfflineCalendarWorldProtection.inspect(world, SEED, true).check().code());
        assertTrue(OfflineCalendarWorldProtection.inspect(world, SEED, false).check().safe());
        assertFalse(Files.exists(societyFile()));
        putNative(societyFile().resolveSibling("hunter_society.dat_old"), nativeSociety());
        assertEquals(SOCIETY_REQUIRED, OfflineCalendarWorldProtection.inspect(world, SEED, false).check().code());
    }

    @Test void nativeAgeInitializationCannotCatchUpFromAnOfflineShiftedDate() throws Exception {
        fixture(); var data = nativeSociety(); data.putBoolean("worldAgeInitialized", false);
        data.putBoolean("worldAgeCatchUpPrepared", true); data.putLong("initialWorldDay", 50); putNative(societyFile(), data);
        byte[] original = Files.readAllBytes(societyFile());
        assertEquals(SOCIETY_INITIALIZATION, OfflineCalendarWorldProtection.inspect(world, SEED).check().code());
        assertArrayEquals(original, Files.readAllBytes(societyFile()));
    }

    @Test void malformedAndForeignChroniclesNeverBecomeEmptySafeHistory() throws Exception {
        fixture(); var data = nativeSociety(); data.putString(ChronicleStorage.TAG_KEY, "corrupt"); putNative(societyFile(), data);
        byte[] malformed = Files.readAllBytes(societyFile());
        assertEquals(HISTORY_UNAVAILABLE, OfflineCalendarWorldProtection.inspect(world, SEED).check().code());
        assertArrayEquals(malformed, Files.readAllBytes(societyFile()));
        history(WorldChronicle.existingWorld(SEED + 1, 0, WorldChronicle.Era.FIRST_AWAKENING, List.of(REGION)));
        assertEquals(HISTORY_UNAVAILABLE, OfflineCalendarWorldProtection.inspect(world, SEED).check().code());
    }

    @Test void activePrivateStoryAndUnresolvedPublicCompletionPathsBlockSeparately() throws Exception {
        fixture(); var history = history(); assertEquals(WorldChronicle.Result.ADDED, history.observe(incident()));
        history(history);
        assertEquals(CAMPAIGN_AVAILABILITY, OfflineCalendarWorldProtection.inspect(world, SEED).check().code());
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.accept(history, PLAYER, INCIDENT, 2)); history(history);
        assertEquals(ACTIVE_STORY, OfflineCalendarWorldProtection.inspect(world, SEED).check().code());
    }

    @Test void completedNativeResolutionPreservesAnArchivedPublicIncidentWithoutInventingANewRoute() throws Exception {
        fixture(); var history = history(); history.observe(incident());
        assertEquals(WorldChronicle.Result.ADDED, history.observe(new WorldChronicle.Event(new UUID(21, 22), 2, REGION,
                WorldChronicle.Kind.MONSTER_RESOLUTION_OBSERVED, WorldChronicle.Origin.COMMITTED,
                WorldChronicle.Visibility.PUBLIC, List.of(), List.of(INCIDENT))));
        history(history); byte[] original = Files.readAllBytes(societyFile());
        var result = OfflineCalendarWorldProtection.inspect(world, SEED);
        assertTrue(result.check().safe(), result.check().reason()); assertTrue(result.audit().unchanged());
        assertArrayEquals(original, Files.readAllBytes(societyFile()));
    }

    @Test void rawOwnerHashesDetectRestoredSizeAndTimestampEditsAdditionsAndRemovals() throws Exception {
        fixture(); Path frozen = world.resolve("data/another_native_owner.dat");
        Files.write(frozen, new byte[]{1, 2, 3, 4});
        var result = OfflineCalendarWorldProtection.inspect(world, SEED);
        assertTrue(result.check().safe(), result.check().reason());
        FileTime timestamp = Files.getLastModifiedTime(frozen); Files.write(frozen, new byte[]{4, 3, 2, 1});
        Files.setLastModifiedTime(frozen, timestamp); assertFalse(result.audit().unchanged());
        Files.write(frozen, new byte[]{1, 2, 3, 4}); Files.setLastModifiedTime(frozen, timestamp);
        assertTrue(result.audit().unchanged());
        Path added = world.resolve("data/new_native_owner.dat"); Files.write(added, new byte[]{1});
        assertFalse(result.audit().unchanged()); Files.delete(added); Files.delete(frozen);
        assertFalse(result.audit().unchanged());
    }

    @Test void onlyPrimarySolarFieldsCanChangeAcrossTheCalendarTransaction() throws Exception {
        fixture(); var strict = OfflineCalendarPlayerProtection.inspect(world); var allowed = OfflineCalendarPlayerProtection.inspectForCalendar(world);
        var worldAudit = OfflineCalendarWorldProtection.inspect(world, SEED);
        assertTrue(strict.check().safe()); assertTrue(allowed.check().safe()); assertTrue(worldAudit.check().safe());
        var changed = level(); changed.getCompound("Data").putLong("DayTime", 45_000);
        changed.getCompound("Data").putFloat("neoDayTimeFraction", .25F); changed.getCompound("Data").putFloat("neoDayTimePerTick", .125F);
        Path replacement = world.resolve("replacement.tmp"); NbtIo.writeCompressed(changed, replacement);
        Files.move(replacement, world.resolve("level.dat"), StandardCopyOption.REPLACE_EXISTING);
        assertFalse(strict.audit().unchanged()); assertTrue(allowed.audit().unchanged()); assertTrue(worldAudit.audit().unchanged());
        changed.getCompound("Data").putLong("Time", 101); level(changed);
        assertFalse(allowed.audit().unchanged()); assertFalse(worldAudit.audit().unchanged());
    }

    @Test void calendarNormalizationDoesNotIgnorePlayerUnrelatedMetadataOrMalformedSolarTypes() throws Exception {
        fixture(); var audit = OfflineCalendarPlayerProtection.inspectForCalendar(world).audit();
        var original = level(); var changed = original.copy(); changed.getCompound("Data").putString("unrelated", "changed"); level(changed);
        assertFalse(audit.unchanged()); level(original);
        var player = new CompoundTag(); player.putUUID("UUID", PLAYER); player.putString("Dimension", "minecraft:overworld");
        changed = original.copy(); changed.getCompound("Data").put("Player", player); level(changed);
        assertFalse(audit.unchanged());
        changed = original.copy(); changed.getCompound("Data").putDouble("neoDayTimeFraction", .25); level(changed);
        assertEquals(OfflineCalendarPlayerProtection.Code.INVALID_LEVEL_DATA, audit.recheck().code());
        level(original); changed = original.copy(); changed.getCompound("Data").remove("neoDayTimePerTick"); level(changed);
        assertEquals(OfflineCalendarPlayerProtection.Code.INVALID_LEVEL_DATA,
                OfflineCalendarPlayerProtection.inspectForCalendar(world).check().code());
    }

    @Test void backupSolarAndSeparatePlayerRecordsRetainExactByteProtection() throws Exception {
        fixture(); Files.copy(world.resolve("level.dat"), world.resolve("level.dat_old"));
        var player = new CompoundTag(); player.putUUID("UUID", PLAYER); player.putString("Dimension", "minecraft:overworld");
        Files.createDirectory(world.resolve("playerdata")); Path playerFile = world.resolve("playerdata").resolve(PLAYER + ".dat");
        NbtIo.writeCompressed(player, playerFile);
        var result = OfflineCalendarPlayerProtection.inspectForCalendar(world); assertTrue(result.check().safe());
        var backup = level(); backup.getCompound("Data").putLong("DayTime", 20_000); NbtIo.writeCompressed(backup, world.resolve("level.dat_old"));
        assertFalse(result.audit().unchanged());
        Files.copy(world.resolve("level.dat"), world.resolve("level.dat_old"), StandardCopyOption.REPLACE_EXISTING);
        result = OfflineCalendarPlayerProtection.inspectForCalendar(world); assertTrue(result.check().safe());
        player.putFloat("Health", 19F); NbtIo.writeCompressed(player, playerFile); assertFalse(result.audit().unchanged());
    }

    @Test void persistentProtectionAllowsOnlyThePinnedLauncherLastPlayedAndBackupRotation() throws Exception {
        fixture(); var previousBackup = level(); previousBackup.getCompound("Data").putLong("LastPlayed", 1_600_000_000_000L);
        NbtIo.writeCompressed(previousBackup, world.resolve("level.dat_old"));
        var before = OfflineCalendarWorldProtection.inspect(world, SEED); assertTrue(before.check().safe());
        String fingerprint = before.audit().fingerprint();
        Files.copy(world.resolve("level.dat"), world.resolve("level.dat_old"), StandardCopyOption.REPLACE_EXISTING);
        var reopened = level(); reopened.getCompound("Data").putLong("LastPlayed", 1_800_000_000_000L); level(reopened);
        var after = OfflineCalendarWorldProtection.inspect(world, SEED); assertTrue(after.check().safe(), after.check().reason());
        assertEquals(fingerprint, after.audit().fingerprint());
        assertFalse(before.audit().unchanged(), "The same changes are forbidden while an exclusive audit is already held");
        reopened.getCompound("Data").putLong("Time", 101); level(reopened);
        assertNotEquals(fingerprint, OfflineCalendarWorldProtection.inspect(world, SEED).audit().fingerprint());
    }

    @Test void persistentProtectionBindsValidPlayerAndNativeCampaignEditsAcrossRestarts() throws Exception {
        fixture(); String before = OfflineCalendarWorldProtection.inspect(world, SEED).audit().fingerprint();
        var originalLevel = level(); var editedLevel = originalLevel.copy();
        var player = new CompoundTag(); player.putUUID("UUID", PLAYER); player.putString("Dimension", "minecraft:overworld");
        editedLevel.getCompound("Data").put("Player", player); level(editedLevel);
        assertNotEquals(before, OfflineCalendarWorldProtection.inspect(world, SEED).audit().fingerprint());
        level(originalLevel); assertEquals(before, OfflineCalendarWorldProtection.inspect(world, SEED).audit().fingerprint());
        history(history());
        assertNotEquals(before, OfflineCalendarWorldProtection.inspect(world, SEED).audit().fingerprint());
    }

    @Test void readyCandidateAllowsOrdinaryEcologyPracticeButCannotChangeRetainedIncidentSources() throws Exception {
        fixture(); var state = new MonsterSocietyState(SEED, 0); var creature = new UUID(31, 32);
        var ledger = state.disasters();
        assertTrue(ledger.observeEscape(INCIDENT, creature, MonsterSocietyState.Species.GOBLIN, 5, "Original gate",
                new MonsterDisasters.BlockAnchor(8, 64, 8), 0));
        assertTrue(ledger.witness(INCIDENT, 0)); assertTrue(ledger.confirmDeath(INCIDENT, creature, 1));
        ledger.refresh(state, 1); assertTrue(ledger.response(INCIDENT, List.of(new UUID(33, 34)), true, 1));
        while (state.completedDay() < 4) state.advance(4, 32, false);
        assertEquals(MonsterDisasters.Phase.RESOLVED, ledger.incident(INCIDENT).orElseThrow().phase());
        state.found(new MonsterSocietyState.Region(1, 0), MonsterSocietyState.Species.UNDEAD, 4);
        Path ecology = world.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat");
        putNative(ecology, new MonsterSocietySavedData(state).save(new CompoundTag(), null));
        var result = OfflineCalendarWorldProtection.inspect(world, SEED); assertTrue(result.check().safe(), result.check().reason());
        String fingerprint = result.audit().fingerprint(); byte[] original = Files.readAllBytes(ecology);
        var next = MonsterSocietyState.decode(state.encode()); while (next.completedDay() < 5) next.advance(5, 32, true);
        var candidate = new MonsterSocietySavedData(next).save(new CompoundTag(), null);
        assertTrue(result.audit().ecologyCandidate(candidate).safe());
        assertTrue(next.disasters().response(INCIDENT, List.of(new UUID(35, 36)), true, 5));
        var changedSources = new MonsterSocietySavedData(next).save(new CompoundTag(), null);
        assertEquals(CAMPAIGN_AVAILABILITY, result.audit().ecologyCandidate(changedSources).code());
        assertArrayEquals(original, Files.readAllBytes(ecology), "Candidate validation must not install or rewrite anything");
        putNative(ecology, candidate);
        assertTrue(result.audit().unchanged()); assertEquals(fingerprint, OfflineCalendarWorldProtection.inspect(world, SEED).audit().fingerprint());
    }
}
