package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class OfflineCalendarTimeOwnersTest {
    @TempDir Path world;
    private static final long SEED = 42, GAME_TIME = 1_512_000;
    private static final UUID EPOCH = new UUID(1, 2);
    private static final Instant STOP = Instant.parse("2026-01-01T00:00:00Z");
    private static final LivingTimeSettings SETTINGS = LivingTimeSettings.defaults().withEnabled(true);
    private final AtomicBoolean exclusive = new AtomicBoolean(true);

    private LivingTimeState initial() {
        var original = LivingTimeState.create(SEED, GAME_TIME, 17_999, new UUID(3, 4));
        return original.configure(0, SETTINGS, GAME_TIME, 17_999, EPOCH);
    }
    private OfflineCalendarJournal admission() {
        var state = initial();
        var stopped = OfflineCalendarJournal.empty(SEED, new UUID(5, 6)).begin(STOP, EPOCH, state.settingsRevision(), state.position(), SETTINGS,
                new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, new BigDecimal("0.001")));
        return stopped.observe(stopped.departure().operationId(), STOP.plusSeconds(60));
    }
    private void save() throws Exception {
        Files.createDirectories(world.resolve("data")); var state = initial();
        var root = new CompoundTag(); var data = new CompoundTag(); var generator = new CompoundTag();
        generator.putLong("seed", SEED); data.put("WorldGenSettings", generator);
        data.putLong("Time", GAME_TIME); data.putLong("DayTime", state.lastDayTime());
        data.putFloat("neoDayTimeFraction", state.position().nativeFraction());
        data.putFloat("neoDayTimePerTick", state.position().nativeRate(SETTINGS));
        data.putLong("LastPlayed", 123); data.putInt("rainTime", 500);
        var owner = new CompoundTag(); owner.putUUID("UUID", new UUID(7, 8)); owner.putString("Dimension", "minecraft:overworld");
        owner.putByteArray("InventoryProof", new byte[]{4, 2, 1}); data.put("Player", owner);
        root.put("Data", data); root.putString("provider_extension", "preserved");
        NbtIo.writeCompressed(root, world.resolve("level.dat"));
        var clock = new CompoundTag(); clock.putInt("DataVersion", 3955);
        clock.put("data", LivingTimeSavedData.create(state).save(new CompoundTag(), null));
        NbtIo.writeCompressed(clock, clockFile());
    }
    private Path clockFile() { return world.resolve("data").resolve(LivingTimeSavedData.NAME + ".dat"); }
    private OfflineCalendarNativeTimeOwner solar(OfflineCalendarJournal journal) {
        return new OfflineCalendarNativeTimeOwner(world, SEED, journal, GAME_TIME, exclusive::get);
    }
    private OfflineCalendarLivingTimeOwner clock(OfflineCalendarJournal journal) {
        return new OfflineCalendarLivingTimeOwner(world, SEED, journal, GAME_TIME, 63, exclusive::get);
    }
    private OfflineCalendarBatchCoordinator.Slice slice(OfflineCalendarJournal journal, long from, long through) {
        return new OfflineCalendarBatchCoordinator.Slice(journal.departure(), new UUID(9, 10), from, through);
    }

    @Test void originalSolarOwnerAdvancesOnlyThreeFieldsAndPreservesElapsedTimeAndPlayer() throws Exception {
        save(); var journal = admission(); var owner = solar(journal);
        var original = OfflineCalendarNativeFile.read(world.resolve("level.dat"));
        var before = owner.readDurable(); var work = owner.plan(slice(journal, 0, 100), before, 1);
        assertTrue(work.ready()); assertEquals(1, work.workUsed());
        owner.install(new UUID(9, 10), before, work.staged());
        var replacement = OfflineCalendarNativeFile.read(world.resolve("level.dat"));
        assertEquals(GAME_TIME, replacement.getCompound("Data").getLong("Time"));
        assertEquals(18_022, replacement.getCompound("Data").getLong("DayTime"));
        for (String field : List.of("DayTime", "neoDayTimeFraction", "neoDayTimePerTick")) {
            original.getCompound("Data").remove(field); replacement.getCompound("Data").remove(field);
        }
        assertEquals(original, replacement);
        byte[] installed = Files.readAllBytes(world.resolve("level.dat"));
        owner.install(new UUID(9, 10), before, work.staged());
        assertArrayEquals(installed, Files.readAllBytes(world.resolve("level.dat")));
    }

    @Test void prelaunchLastPlayedRewriteDoesNotChangeSolarIdentityOrEraseOtherData() throws Exception {
        save(); var journal = admission(); var owner = solar(journal); var before = owner.readDurable();
        var nativeRoot = OfflineCalendarNativeFile.read(world.resolve("level.dat"));
        nativeRoot.getCompound("Data").putLong("LastPlayed", 9_000); NbtIo.writeCompressed(nativeRoot, world.resolve("level.dat"));
        assertEquals(before, owner.readDurable());
        owner.install(new UUID(9, 10), before, owner.plan(slice(journal, 0, 100), before, 1).staged());
        assertEquals(9_000, OfflineCalendarNativeFile.read(world.resolve("level.dat")).getCompound("Data").getLong("LastPlayed"));
    }

    @Test void livingCalendarUsesSameEpochAndEcologyMappingWithoutElapsedTimeAdvancement() throws Exception {
        save(); var journal = admission(); var owner = clock(journal); var before = owner.readDurable();
        var work = owner.plan(slice(journal, 0, 100), before, 1);
        owner.install(new UUID(9, 10), before, work.staged());
        var loaded = LivingTimeSavedData.load(owner.readDurable(), null).state();
        assertEquals(GAME_TIME, loaded.lastGameTime()); assertEquals(EPOCH, loaded.epoch());
        assertEquals(initial().settingsRevision(), loaded.settingsRevision()); assertEquals(initial().ecology(), loaded.ecology());
        assertEquals(journal.proposal().proposedEnd(), loaded.position());
        assertEquals(64, loaded.ecology().day(GAME_TIME, loaded.position().civilDay()));
        assertEquals(3955, OfflineCalendarNativeFile.read(clockFile()).getInt("DataVersion"));
        byte[] installed = Files.readAllBytes(clockFile()); owner.install(new UUID(9, 10), before, work.staged());
        assertArrayEquals(installed, Files.readAllBytes(clockFile()));
    }

    @Test void realFilesAndCoordinatorRecoverAfterFirstOwnerWasWrittenBeforeAcknowledgement() throws Exception {
        save(); var journal = admission(); var solar = solar(journal); var clock = clock(journal);
        var batches = new OfflineCalendarBatchStore(world.resolve("data/batch.nbt"), SEED);
        batches.commit(null, OfflineCalendarBatch.start(journal, List.of(solar.id(), clock.id())));
        var protection = new OfflineCalendarBatchCoordinator.Protection() {
            @Override public String exclusiveLeaseBlocker() { return exclusive.get() ? "" : "Lost startup lease"; }
            @Override public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) { return ""; }
        };
        var coordinator = new OfflineCalendarBatchCoordinator(batches, List.of(solar, clock), protection);
        coordinator.step(2, 100); var prepared = coordinator.step(2, 100).state();
        assertTrue(prepared.intent().applying());
        var image = prepared.intent().owners().getFirst();
        solar.install(prepared.intent().id(prepared.operationId()), image.before(), image.after());
        byte[] once = Files.readAllBytes(world.resolve("level.dat"));
        var reopened = new OfflineCalendarBatchCoordinator(new OfflineCalendarBatchStore(world.resolve("data/batch.nbt"), SEED),
                List.of(solar(journal), clock(journal)), protection);
        var terminal = reopened.step(2, 100).state(); assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, terminal.disposition());
        assertEquals(100, terminal.committedNativeTicks()); assertArrayEquals(once, Files.readAllBytes(world.resolve("level.dat")));
        assertEquals(2, terminal.committedOwnerDigests().size()); assertEquals(terminal, reopened.verifyTerminal());
        assertEquals(18_022, LivingTimeSavedData.load(clock.readDurable(), null).state().lastDayTime());
        assertEquals(GAME_TIME, solar.readDurable().getLong("game_time"));
    }

    @Test void changedElapsedTimeOrForeignSeedStopsBeforeAnyReplacement() throws Exception {
        save(); var journal = admission(); var owner = solar(journal);
        var root = OfflineCalendarNativeFile.read(world.resolve("level.dat")); root.getCompound("Data").putLong("Time", GAME_TIME + 1);
        NbtIo.writeCompressed(root, world.resolve("level.dat")); byte[] changed = Files.readAllBytes(world.resolve("level.dat"));
        assertThrows(IOException.class, owner::readDurable); assertArrayEquals(changed, Files.readAllBytes(world.resolve("level.dat")));
        root.getCompound("Data").putLong("Time", GAME_TIME);
        root.getCompound("Data").getCompound("WorldGenSettings").putLong("seed", SEED + 1);
        NbtIo.writeCompressed(root, world.resolve("level.dat")); assertThrows(IOException.class, owner::readDurable);
    }

    @Test void staleClockSettingsAndForeignEpochRemainReadOnly() throws Exception {
        save(); var journal = admission(); var owner = clock(journal);
        var root = OfflineCalendarNativeFile.read(clockFile()); root.getCompound("data").putString("epoch", new UUID(20, 21).toString());
        NbtIo.writeCompressed(root, clockFile()); byte[] bytes = Files.readAllBytes(clockFile());
        assertThrows(IOException.class, owner::readDurable); assertArrayEquals(bytes, Files.readAllBytes(clockFile()));
        root.getCompound("data").putString("epoch", EPOCH.toString()); root.getCompound("data").putLong("settings_revision", 99);
        NbtIo.writeCompressed(root, clockFile()); assertThrows(IOException.class, owner::readDurable);
    }

    @Test void divergentPreparedSourceCannotOverwriteEitherNativeFile() throws Exception {
        save(); var journal = admission(); var solar = solar(journal); var clock = clock(journal);
        var solarBefore = solar.readDurable(); var solarNext = solar.plan(slice(journal, 0, 100), solarBefore, 1).staged();
        var nativeRoot = OfflineCalendarNativeFile.read(world.resolve("level.dat")); nativeRoot.getCompound("Data").putLong("DayTime", 17_998);
        NbtIo.writeCompressed(nativeRoot, world.resolve("level.dat")); byte[] original = Files.readAllBytes(world.resolve("level.dat"));
        assertThrows(IOException.class, () -> solar.install(UUID.randomUUID(), solarBefore, solarNext));
        assertArrayEquals(original, Files.readAllBytes(world.resolve("level.dat")));
        var clockBefore = clock.readDurable(); var clockNext = clock.plan(slice(journal, 0, 100), clockBefore, 1).staged();
        var savedRoot = OfflineCalendarNativeFile.read(clockFile()); savedRoot.getCompound("data").putString("pause_reason", "EXTERNAL_TIME_CHANGE");
        NbtIo.writeCompressed(savedRoot, clockFile()); original = Files.readAllBytes(clockFile());
        assertThrows(IOException.class, () -> clock.install(UUID.randomUUID(), clockBefore, clockNext));
        assertArrayEquals(original, Files.readAllBytes(clockFile()));
    }

    @Test void lostExclusiveLeaseCannotWriteEvenAValidPreparedImage() throws Exception {
        save(); var journal = admission(); var solar = solar(journal); var clock = clock(journal);
        var solarBefore = solar.readDurable(); var clockBefore = clock.readDurable();
        var solarNext = solar.plan(slice(journal, 0, 100), solarBefore, 1).staged();
        var clockNext = clock.plan(slice(journal, 0, 100), clockBefore, 1).staged();
        byte[] solarBytes = Files.readAllBytes(world.resolve("level.dat")), clockBytes = Files.readAllBytes(clockFile());
        exclusive.set(false);
        assertThrows(IOException.class, () -> solar.install(UUID.randomUUID(), solarBefore, solarNext));
        assertThrows(IOException.class, () -> clock.install(UUID.randomUUID(), clockBefore, clockNext));
        assertArrayEquals(solarBytes, Files.readAllBytes(world.resolve("level.dat"))); assertArrayEquals(clockBytes, Files.readAllBytes(clockFile()));
    }

    @Test void outOfOrderOrBeyondCapSlicesAreRejected() throws Exception {
        save(); var journal = admission(); var solar = solar(journal); var clock = clock(journal);
        assertEquals(100, journal.proposal().admittedNativeTicks());
        assertThrows(IOException.class, () -> solar.plan(slice(journal, 1, 100), solar.readDurable(), 1));
        assertThrows(IOException.class, () -> clock.plan(slice(journal, 1, 100), clock.readDurable(), 1));
        assertThrows(IOException.class, () -> solar.plan(slice(journal, 0, 101), solar.readDurable(), 1));
        assertThrows(IOException.class, () -> clock.plan(slice(journal, 0, 101), clock.readDurable(), 1));
    }

    @Test void malformedAndMissingNativeMetadataCannotBecomeDefaults() throws Exception {
        save(); var journal = admission(); var solar = solar(journal);
        var nativeRoot = OfflineCalendarNativeFile.read(world.resolve("level.dat")); nativeRoot.getCompound("Data").remove("neoDayTimeFraction");
        NbtIo.writeCompressed(nativeRoot, world.resolve("level.dat")); assertThrows(IOException.class, solar::readDurable);
        Files.writeString(clockFile(), "unreadable-original");
        assertThrows(IOException.class, () -> clock(journal).readDurable()); assertEquals("unreadable-original", Files.readString(clockFile()));
        Files.delete(world.resolve("level.dat")); assertThrows(IOException.class, solar::readDurable);
    }

    @Test void structuralDigestIsStableAcrossCompoundOrderAndSensitiveToPlayerContent() {
        var a = new CompoundTag(); var b = new CompoundTag();
        var one = new CompoundTag(); one.putInt("Aa", 1); one.putInt("BB", 2);
        var two = new CompoundTag(); two.putInt("BB", 2); two.putInt("Aa", 1);
        a.put("Player", one); a.putString("z", "same"); b.putString("z", "same"); b.put("Player", two);
        assertEquals(OfflineCalendarNativeFile.digest(a), OfflineCalendarNativeFile.digest(b));
        two.putInt("Aa", 2); assertNotEquals(OfflineCalendarNativeFile.digest(a), OfflineCalendarNativeFile.digest(b));
    }
}
