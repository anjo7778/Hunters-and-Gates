package com.huntersandgates.monster;

import com.huntersandgates.evolution.time.OfflineCalendarNativeMonsterOwner;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarNativeMonsterOwnerTest {
    private static final long SEED = 107;
    private static final UUID BATCH = new UUID(7, 8);
    @TempDir Path world;

    private Path nativeFile() { return world.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"); }
    private static CompoundTag owner(MonsterSocietyState state) {
        return new MonsterSocietySavedData(state).save(new CompoundTag(), null);
    }
    private static CompoundTag owner(long day) { return owner(new MonsterSocietyState(SEED, day)); }
    private void put(CompoundTag data) throws IOException {
        Files.createDirectories(nativeFile().getParent());
        var envelope = new CompoundTag(); envelope.putInt("DataVersion", 3955); envelope.put("data", data.copy());
        NbtIo.writeCompressed(envelope, nativeFile());
    }
    private CompoundTag envelope() throws IOException {
        return NbtIo.readCompressed(nativeFile(), NbtAccounter.create(5_000_000));
    }

    @Test void actualNativePayloadInstallsAtItsOriginalPathAndLoadsThroughItsOriginalOwner() throws Exception {
        var initial = new MonsterSocietyState(SEED, 10);
        initial.found(new MonsterSocietyState.Region(0, 0), MonsterSocietyState.Species.GOBLIN, 10);
        var before = owner(initial);
        var evolved = MonsterSocietyState.decode(initial.encode());
        while (evolved.completedDay() < 11) evolved.advance(11, 1, false);
        var after = owner(evolved); put(before);
        var backend = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true);
        backend.install(BATCH, before, after);
        assertEquals(after, backend.readDurable());
        assertEquals(3955, envelope().getInt("DataVersion"));
        var loaded = MonsterSocietySavedData.load(envelope().getCompound("data"), null);
        assertTrue(loaded.healthy(SEED)); assertFalse(loaded.isDirty());
        assertArrayEquals(evolved.encode(), loaded.state().encode());
        try (var files = Files.list(nativeFile().getParent())) {
            assertEquals(java.util.List.of(nativeFile()), files.toList());
        }
    }

    @Test void exactAfterImageRecoveryDoesNotRewriteTheOriginalFile() throws Exception {
        var before = owner(10); var after = owner(11); put(after);
        var timestamp = FileTime.fromMillis(1_700_000_000_000L); Files.setLastModifiedTime(nativeFile(), timestamp);
        byte[] exactBytes = Files.readAllBytes(nativeFile());
        var backend = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true);
        backend.install(BATCH, before, after); backend.install(BATCH, before, after);
        assertArrayEquals(exactBytes, Files.readAllBytes(nativeFile()));
        assertEquals(timestamp, Files.getLastModifiedTime(nativeFile()));
    }

    @Test void unexpectedNativeChangeCannotBeOverwrittenWithAValidCandidate() throws Exception {
        var before = owner(10); put(before);
        var backend = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true);
        put(owner(12)); byte[] changed = Files.readAllBytes(nativeFile());
        assertThrows(IOException.class, () -> backend.install(BATCH, before, owner(11)));
        assertArrayEquals(changed, Files.readAllBytes(nativeFile()));
    }

    @Test void nativeAtomicInstallationCannotReinterpretTheSelectedEssencePolicy() throws Exception {
        var initial = new MonsterSocietyState(SEED, 10);
        assertTrue(initial.selectEssenceGrowth(0, true, 10)); var before = owner(initial); put(before);
        var nativeOwner = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true);
        byte[] original = Files.readAllBytes(nativeFile());
        var changed = MonsterSocietyState.decode(initial.encode());
        assertTrue(changed.selectEssenceGrowth(1, false, 10));
        assertThrows(IOException.class, () -> nativeOwner.install(BATCH, before, owner(changed)));
        assertArrayEquals(original, Files.readAllBytes(nativeFile()));
        var next = MonsterSocietyState.decode(initial.encode()); next.advance(11, 1, true);
        nativeOwner.install(BATCH, before, owner(next));
        assertEquals(owner(next), nativeOwner.readDurable());
        assertEquals(initial.essenceGrowth().policy(), MonsterSocietyState.decode(nativeOwner.readDurable().getByteArray("state")).essenceGrowth().policy());
        byte[] completed = Files.readAllBytes(nativeFile()); nativeOwner.install(BATCH, before, owner(next));
        assertArrayEquals(completed, Files.readAllBytes(nativeFile()));
    }

    @Test void exclusiveBarrierMustStillHoldImmediatelyBeforeAtomicReplacement() throws Exception {
        var before = owner(10); put(before); byte[] original = Files.readAllBytes(nativeFile());
        var checks = new AtomicInteger();
        assertThrows(IOException.class, () -> MonsterSocietySavedData.installOfflineSnapshot(
                nativeFile(), SEED, BATCH, before, owner(11), () -> checks.incrementAndGet() == 1));
        assertEquals(2, checks.get()); assertArrayEquals(original, Files.readAllBytes(nativeFile()));
        try (var files = Files.list(nativeFile().getParent())) { assertEquals(1, files.count()); }
    }

    @Test void revokedLeaseBlocksObservationAndAnyFurtherInstallation() throws Exception {
        var before = owner(10); put(before); var lease = new AtomicBoolean(true);
        var backend = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, lease::get);
        byte[] original = Files.readAllBytes(nativeFile()); lease.set(false);
        assertThrows(IOException.class, backend::readDurable);
        assertThrows(IOException.class, () -> backend.install(BATCH, before, owner(11)));
        assertArrayEquals(original, Files.readAllBytes(nativeFile()));
    }

    @Test void missingForeignAndUnknownOwnersStayUntouchedInsteadOfCreatingAnEmptyEcology() throws Exception {
        Files.createDirectories(world.resolve("data"));
        assertThrows(IOException.class, () -> OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true));
        assertFalse(Files.exists(nativeFile()));
        put(owner(new MonsterSocietyState(SEED + 1, 10))); byte[] foreign = Files.readAllBytes(nativeFile());
        assertThrows(IOException.class, () -> OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true));
        assertArrayEquals(foreign, Files.readAllBytes(nativeFile()));
        put(owner(10)); var unknown = envelope(); unknown.putString("other_owner", "do not discard");
        NbtIo.writeCompressed(unknown, nativeFile()); byte[] exactUnknown = Files.readAllBytes(nativeFile());
        assertThrows(IOException.class, () -> OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true));
        assertArrayEquals(exactUnknown, Files.readAllBytes(nativeFile()));
    }

    @Test void legacyNativePayloadNeedsANormalNativeMigrationBeforeOfflineAdmission() throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) {
            output.writeInt(1); output.writeLong(SEED); output.writeLong(10); output.writeBoolean(false); output.writeInt(0);
        }
        var legacy = new CompoundTag(); legacy.putInt("schema", 1); legacy.putByteArray("state", bytes.toByteArray());
        assertTrue(MonsterSocietySavedData.load(legacy, null).healthy(SEED));
        put(legacy); byte[] original = Files.readAllBytes(nativeFile());
        assertThrows(IOException.class, () -> OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true));
        assertArrayEquals(original, Files.readAllBytes(nativeFile()));
    }

    @Test void physicalLeaseIsNeverRecoveredOrDiscardedByTheOfflineFileOwner() throws Exception {
        var home = new MonsterSocietyState.Region(0, 0);
        var state = ExceptionalObjectiveFixture.mature(SEED, home);
        state.reservePresence(home).orElseThrow(); var leased = owner(state); put(leased);
        var backend = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true);
        assertEquals(leased, backend.readDurable());
        assertEquals(1, MonsterSocietyState.decode(backend.readDurable().getByteArray("state")).physicalGuards());
        byte[] original = Files.readAllBytes(nativeFile());
        assertThrows(IOException.class, () -> backend.install(BATCH, leased, leased));
        assertArrayEquals(original, Files.readAllBytes(nativeFile()));
    }

    @Test void backwardsAndIncompleteNativeSnapshotsCannotBeInstalled() throws Exception {
        var before = owner(10); put(before); byte[] original = Files.readAllBytes(nativeFile());
        var backend = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(world, SEED, () -> true);
        assertThrows(IOException.class, () -> backend.install(BATCH, before, owner(9)));
        var partial = new MonsterSocietyState(SEED, 10);
        partial.found(new MonsterSocietyState.Region(0, 0), MonsterSocietyState.Species.GOBLIN, 10);
        partial.advance(11, 1, false); assertTrue(partial.summary().pending());
        assertThrows(IOException.class, () -> backend.install(BATCH, before, owner(partial)));
        assertArrayEquals(original, Files.readAllBytes(nativeFile()));
    }
}
