package com.huntersandgates.monster;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.evolution.time.OfflineCalendarBatch;
import com.huntersandgates.evolution.time.OfflineCalendarBatchCoordinator;
import com.huntersandgates.evolution.time.OfflineCalendarBatchStore;
import com.huntersandgates.evolution.time.OfflineCalendarJournal;
import com.huntersandgates.evolution.time.OfflineCalendarMonsterBatchOwner;
import com.huntersandgates.evolution.time.OfflineCalendarMonsterPlanner;
import com.huntersandgates.evolution.time.OfflineProgressionPolicy;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarMonsterBatchOwnerTest {
    private static final long SEED = 107;
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0, 0);
    private static final OfflineCalendarBatchCoordinator.Protection SAFE = new OfflineCalendarBatchCoordinator.Protection() {
        public String exclusiveLeaseBlocker() { return ""; }
        public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) { return ""; }
    };
    @TempDir Path folder;

    private static CompoundTag owner(MonsterSocietyState state) {
        return new MonsterSocietySavedData(state).save(new CompoundTag(), null);
    }
    private static MonsterSocietyState decode(CompoundTag tag) {
        return MonsterSocietySavedData.load(tag, null).state();
    }
    private static OfflineCalendarJournal admitted(long nativeTime, long seconds) {
        var stop = Instant.parse("2026-01-01T00:00:00Z");
        var journal = OfflineCalendarJournal.empty(SEED, new UUID(1, 2)).begin(stop, new UUID(3, 4), 1,
                CalendarPosition.fromNativeDayTime(nativeTime), new LivingTimeSettings(true, 1, 1, 1, 1),
                new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, BigDecimal.valueOf(4)));
        return journal.observe(journal.departure().operationId(), stop.plusSeconds(seconds));
    }

    /** Filesystem test backend for the real native payload; no claim of a production SavedData save adapter. */
    private static final class NativeFile implements OfflineCalendarMonsterBatchOwner.NativeSnapshotOwner {
        final Path file; int installs; boolean interruptAfterWrite;
        NativeFile(Path file) { this.file = file; }
        public CompoundTag readDurable() throws IOException {
            return NbtIo.readCompressed(file, NbtAccounter.create(MonsterSocietyState.MAX_BYTES + 4_096L));
        }
        public void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException {
            if (!readDurable().equals(expected)) throw new IOException("Native test owner changed");
            put(next); installs++;
            if (interruptAfterWrite) { interruptAfterWrite = false; throw new IOException("Interrupted after native replacement"); }
        }
        void put(CompoundTag tag) throws IOException {
            var temp = Files.createTempFile(file.getParent(), "ecology-", ".tmp");
            try {
                NbtIo.writeCompressed(tag, temp);
                try (var channel = FileChannel.open(temp, StandardOpenOption.WRITE)) { channel.force(true); }
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
        }
    }
    private OfflineCalendarMonsterBatchOwner bridge(NativeFile file, OfflineCalendarJournal journal, long base, boolean growth) {
        return new OfflineCalendarMonsterBatchOwner(file, SEED, journal, base, true, growth);
    }
    private static OfflineCalendarBatchCoordinator coordinator(OfflineCalendarBatchStore store,
            OfflineCalendarMonsterBatchOwner bridge) {
        return new OfflineCalendarBatchCoordinator(store, List.of(bridge), SAFE);
    }

    @Test void nativeKernelAndPreparedOwnerRecoveryInteroperateWithoutDuplicatePractice() throws IOException {
        var nativeState = ExceptionalObjectiveFixture.mature(SEED, HOME);
        var lease = nativeState.reservePresence(HOME).orElseThrow();
        var id = nativeState.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(nativeState.evolution().observe(nativeState, lease, id, true));
        assertTrue(nativeState.settlePresence(HOME, lease.id(), true));
        var original = owner(nativeState); var backend = new NativeFile(folder.resolve("native.nbt")); backend.put(original);
        var journal = admitted(18_000, 480); var bridge = bridge(backend, journal, 63, true);
        var store = new OfflineCalendarBatchStore(folder.resolve("batch.nbt"), SEED);
        store.commit(null, OfflineCalendarBatch.start(journal, List.of(bridge.id())));
        var coordinator = coordinator(store, bridge);
        coordinator.step(1, 4_800); // Capture original owner.
        coordinator.step(1, 4_800); // One native colony visit, still a partial day.
        assertFalse(store.read().intent().applying()); assertEquals(original, backend.readDurable());
        var partial = store.read().intent().owners().getFirst().after();
        assertEquals(1, OfflineCalendarMonsterPlanner.Snapshot.fromTag(partial).totalWorkUnits());
        assertTrue(decode(OfflineCalendarMonsterPlanner.Snapshot.fromTag(partial).nativeOwner()).summary().pending());

        var reopened = bridge(backend, store.read().journal(), 63, true);
        assertEquals(bridge.id(), reopened.id()); coordinator = coordinator(store, reopened);
        coordinator.step(1, 4_800);
        assertTrue(store.read().intent().applying());
        assertEquals(Set.of("schema", "state"), store.read().intent().owners().getFirst().after().getAllKeys());
        backend.interruptAfterWrite = true;
        var interrupted = coordinator;
        assertThrows(IOException.class, () -> interrupted.step(1, 4_800));
        assertEquals(0, store.read().committedNativeTicks());
        assertEquals(1, decode(backend.readDurable()).evolution().individual(id).orElseThrow().practices());
        assertFalse(store.read().intent().owners().getFirst().installed());

        var recoveredStore = new OfflineCalendarBatchStore(folder.resolve("batch.nbt"), SEED);
        coordinator = coordinator(recoveredStore, bridge(backend, recoveredStore.read().journal(), 63, true));
        for (int n = 0; n < 20 && recoveredStore.read().disposition() != OfflineCalendarBatch.Disposition.COMPLETED; n++)
            coordinator.step(1, 4_800);
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, recoveredStore.read().disposition());
        assertEquals(9_600, recoveredStore.read().committedNativeTicks()); assertEquals(2, backend.installs);
        while (nativeState.completedDay() < 65) nativeState.advance(65, 32, true);
        assertEquals(owner(nativeState), backend.readDurable());
        assertEquals(BigInteger.valueOf(60), decode(backend.readDurable()).evolution().individual(id).orElseThrow().progress().xp());
        assertEquals(0, coordinator.step(32, 4_800).workUsed()); assertEquals(2, backend.installs);
    }

    @Test void civilMidnightRatherThanSolarWrapAdvancesTheEcologyDay() throws IOException {
        var state = new MonsterSocietyState(SEED, 10); var backend = new NativeFile(folder.resolve("native.nbt"));
        backend.put(owner(state)); var journal = admitted(17_999, 1); var bridge = bridge(backend, journal, 10, false);
        var slice = new OfflineCalendarBatchCoordinator.Slice(journal.departure(), new UUID(5, 6), 0, 20);
        assertEquals(slice.from().solarDay(), slice.through().solarDay());
        assertEquals(1, slice.through().civilDay() - slice.from().civilDay());
        var work = bridge.plan(slice, bridge.readDurable(), 1);
        assertTrue(work.ready()); assertEquals(11, decode(work.staged()).completedDay());
        assertEquals(10, decode(backend.readDurable()).completedDay());
    }

    @Test void admittedFractionsWithNoCivilBoundaryCommitAnUnchangedNativeOwner() throws IOException {
        var state = new MonsterSocietyState(SEED, 10); state.found(HOME, MonsterSocietyState.Species.GOBLIN, 10);
        var original = owner(state); var backend = new NativeFile(folder.resolve("native.nbt")); backend.put(original);
        var journal = admitted(0, 1); var bridge = bridge(backend, journal, 10, true);
        var store = new OfflineCalendarBatchStore(folder.resolve("batch.nbt"), SEED);
        store.commit(null, OfflineCalendarBatch.start(journal, List.of(bridge.id())));
        var coordinator = coordinator(store, bridge); coordinator.step(1, 20);
        assertEquals(0, coordinator.step(1, 20).workUsed()); assertTrue(store.read().intent().applying());
        coordinator.step(1, 20);
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, store.read().disposition());
        assertEquals(20, store.read().committedNativeTicks()); assertEquals(0, backend.installs);
        assertEquals(original, backend.readDurable());
    }

    @Test void changingGrowthSelectionOrDepartureAnchorCannotResumeTheFrozenRoster() throws IOException {
        var state = new MonsterSocietyState(SEED, 10); var backend = new NativeFile(folder.resolve("native.nbt"));
        backend.put(owner(state)); var journal = admitted(18_000, 240); var correct = bridge(backend, journal, 10, true);
        var store = new OfflineCalendarBatchStore(folder.resolve("batch.nbt"), SEED);
        store.commit(null, OfflineCalendarBatch.start(journal, List.of(correct.id())));
        var changed = bridge(backend, journal, 10, false);
        assertNotEquals(correct.id(), changed.id());
        assertNotEquals(correct.id(), bridge(backend, journal, 11, true).id());
        assertNotEquals(correct.id(), new OfflineCalendarMonsterBatchOwner(backend, SEED, journal, 10, false, true).id());
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, coordinator(store, changed).step(1, 4_800).state().disposition());
        assertNull(store.read().intent()); assertEquals(0, backend.installs);
    }

    @Test void adoptedNativePolicyRecoversTheRealPreparedAfterImageAndRejectsChangedModeRevisionOrBoundary() throws IOException {
        adoptedRecovery(MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC);
    }

    @Test void versionedCataclysmicPolicyRecoversOnlyItsOwnPreparedPaidWork() throws IOException {
        adoptedRecovery(MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1);
    }

    private void adoptedRecovery(MonsterDifficultyPolicy.Mode mode) throws IOException {
        var state = ExceptionalObjectiveFixture.mature(SEED, HOME); var lease = state.reservePresence(HOME).orElseThrow();
        var individual = state.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(state.evolution().observe(state, lease, individual, true));
        assertTrue(state.settlePresence(HOME, lease.id(), true));
        assertTrue(state.selectDifficulty(0, mode, 63));
        var selected = state.difficulty(); var original = owner(state);
        var backend = new NativeFile(folder.resolve("adopted.nbt")); backend.put(original);
        var journal = admitted(18_000, 240);
        var bridge = new OfflineCalendarMonsterBatchOwner(backend, SEED, journal, 63, true, true, selected);
        assertNotEquals(bridge(backend, journal, 63, true).id(), bridge.id());
        for (var wrong : List.of(new MonsterDifficultyPolicy(2, selected.mode(), 63),
                new MonsterDifficultyPolicy(1, MonsterDifficultyPolicy.Mode.STATIC, 63),
                new MonsterDifficultyPolicy(1, mode == MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1
                        ? MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC : MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1, 63),
                new MonsterDifficultyPolicy(1, selected.mode(), 62))) {
            var changed = new OfflineCalendarMonsterBatchOwner(backend, SEED, journal, 63, true, true, wrong);
            assertNotEquals(bridge.id(), changed.id()); assertThrows(IOException.class, changed::readDurable);
        }
        var store = new OfflineCalendarBatchStore(folder.resolve("adopted-batch.nbt"), SEED);
        store.commit(null, OfflineCalendarBatch.start(journal, List.of(bridge.id())));
        var coordinator = coordinator(store, bridge); coordinator.step(1, 4_800); coordinator.step(1, 4_800);
        var partial = store.read().intent().owners().getFirst().after();
        assertEquals(2, partial.getInt("version")); assertEquals(selected, OfflineCalendarMonsterPlanner.Snapshot.fromTag(partial).request().difficulty());
        coordinator.step(1, 4_800); backend.interruptAfterWrite = true;
        assertThrows(IOException.class, () -> coordinator.step(1, 4_800));
        assertEquals(0, store.read().committedNativeTicks()); assertEquals(1, backend.installs);
        var reopened = new OfflineCalendarMonsterBatchOwner(backend, SEED, store.read().journal(), 63, true, true, selected);
        var recovered = coordinator(store, reopened);
        for (int n = 0; n < 8 && store.read().disposition() != OfflineCalendarBatch.Disposition.COMPLETED; n++) recovered.step(1, 4_800);
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, store.read().disposition());
        assertEquals(4_800, store.read().committedNativeTicks()); assertEquals(1, backend.installs);
        assertEquals(selected, decode(backend.readDurable()).difficulty());
        assertEquals(BigInteger.valueOf(30), decode(backend.readDurable()).evolution().individual(individual).orElseThrow().progress().xp());
        recovered.verifyTerminal(); assertEquals(0, recovered.step(1, 4_800).workUsed());
        assertEquals(1, backend.installs);
    }

    @Test void legacyAndAdoptedBindingsMatchIndependentPythonReferenceWithoutReinterpretingTheJournal() {
        var stop = Instant.parse("2026-12-04T23:21:06.580208800Z");
        var journal = OfflineCalendarJournal.empty(606, UUID.fromString("e474ef91-e947-4edf-9cab-1af7062a0878"))
                .begin(stop, UUID.fromString("1fedcad9-d86d-4071-bfab-323dab1d6ff9"), 1,
                        CalendarPosition.fromNativeDayTime(17_999), LivingTimeSettings.defaults().withEnabled(true),
                        new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, new BigDecimal("0.001")));
        journal = journal.observe(journal.departure().operationId(), Instant.parse("2026-12-04T23:21:25.246908100Z"));
        var backend = new NativeFile(folder.resolve("not-read-by-binding.nbt"));
        assertEquals("monster_ecology_2e76cda6d5c47101197b95b8f0c37604",
                new OfflineCalendarMonsterBatchOwner(backend, 606, journal, 63, true, true).id());
        var selected = new MonsterDifficultyPolicy(1, MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC, 63);
        assertEquals("monster_ecology_1c3d3a7b53d2522e1a4b7be686fffd08",
                new OfflineCalendarMonsterBatchOwner(backend, 606, journal, 63, true, true, selected).id());
        var cataclysmic = new MonsterDifficultyPolicy(1, MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1, 63);
        assertEquals("monster_ecology_21ac42ca815c5ed9571b865af2249d98",
                new OfflineCalendarMonsterBatchOwner(backend, 606, journal, 63, true, true, cataclysmic).id());
    }

    @Test void essencePreparedReplacementRecoversOnceAndBindsItsExactIndependentPolicy() throws IOException {
        var state = ExceptionalObjectiveFixture.mature(SEED, HOME);
        assertTrue(state.surveyHabitat(HOME, MonsterSocietyState.Habitat.BLIGHTED, 100, 63));
        var lease = state.reservePresence(HOME).orElseThrow(); var id = state.presenceVitals(HOME).orElseThrow().individualId();
        assertTrue(state.evolution().observe(state, lease, id, true)); assertTrue(state.settlePresence(HOME, lease.id(), true));
        assertTrue(state.selectEssenceGrowth(0, true, 63)); var selected = state.essenceGrowth().policy();
        var original = owner(state); var backend = new NativeFile(folder.resolve("essence.nbt")); backend.put(original);
        var journal = admitted(18_000, 240);
        var bridge = new OfflineCalendarMonsterBatchOwner(backend, SEED, journal, 63, true, true, state.difficulty(), selected);
        assertNotEquals(bridge(backend, journal, 63, true).id(), bridge.id());
        for (var wrong : List.of(MonsterEssenceGrowth.Policy.absent(), new MonsterEssenceGrowth.Policy(3, true, 63, 63),
                new MonsterEssenceGrowth.Policy(2, false, 63, 63), new MonsterEssenceGrowth.Policy(1, true, 62, 63),
                new MonsterEssenceGrowth.Policy(1, true, 62, 62))) {
            var changed = new OfflineCalendarMonsterBatchOwner(backend, SEED, journal, 63, true, true, state.difficulty(), wrong);
            assertNotEquals(bridge.id(), changed.id()); assertThrows(IOException.class, changed::readDurable);
        }
        var store = new OfflineCalendarBatchStore(folder.resolve("essence-batch.nbt"), SEED);
        store.commit(null, OfflineCalendarBatch.start(journal, List.of(bridge.id())));
        var coordinator = coordinator(store, bridge); coordinator.step(1, 4_800); coordinator.step(1, 4_800);
        var partial = store.read().intent().owners().getFirst().after();
        assertEquals(3, partial.getInt("version"));
        assertEquals(selected, OfflineCalendarMonsterPlanner.Snapshot.fromTag(partial).request().essence());
        assertEquals(original, backend.readDurable()); coordinator.step(1, 4_800); backend.interruptAfterWrite = true;
        assertThrows(IOException.class, () -> coordinator.step(1, 4_800));
        assertEquals(0, store.read().committedNativeTicks()); assertEquals(1, backend.installs);
        var originalPaid = decode(backend.readDurable()).essenceGrowth().receipt(id).orElseThrow();
        assertEquals(1, originalPaid.sessions()); assertEquals(2, originalPaid.essenceSpent());
        var reopened = new OfflineCalendarMonsterBatchOwner(backend, SEED, store.read().journal(), 63, true, true,
                state.difficulty(), selected);
        assertEquals(bridge.id(), reopened.id()); var recovered = coordinator(store, reopened);
        for (int n = 0; n < 8 && store.read().disposition() != OfflineCalendarBatch.Disposition.COMPLETED; n++) recovered.step(1, 4_800);
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, store.read().disposition());
        assertEquals(4_800, store.read().committedNativeTicks()); assertEquals(1, backend.installs);
        while (state.completedDay() < 64) state.advance(64, 32, true);
        assertEquals(owner(state), backend.readDurable());
        assertEquals(originalPaid, decode(backend.readDurable()).essenceGrowth().receipt(id).orElseThrow());
        assertEquals(BigInteger.valueOf(45), decode(backend.readDurable()).evolution().individual(id).orElseThrow().progress().xp());
        recovered.verifyTerminal(); assertEquals(0, recovered.step(1, 4_800).workUsed()); assertEquals(1, backend.installs);
    }

    @Test void foreignSeedsSlicesAndTamperedPlanningRequestsCannotReachNativeInstallation() throws IOException {
        var state = ExceptionalObjectiveFixture.mature(SEED, HOME); var backend = new NativeFile(folder.resolve("native.nbt"));
        backend.put(owner(state)); var journal = admitted(18_000, 240); var bridge = bridge(backend, journal, 63, true);
        assertThrows(IllegalArgumentException.class,
                () -> new OfflineCalendarMonsterBatchOwner(backend, SEED + 1, journal, 63, true, true));
        var slice = new OfflineCalendarBatchCoordinator.Slice(journal.departure(), new UUID(5, 6), 0, 4_800);
        var partial = bridge.plan(slice, bridge.readDurable(), 1); assertFalse(partial.ready());
        var altered = partial.staged(); altered.putBoolean("growthEnabled", false);
        assertFalse(bridge.plan(slice, altered, 1).blockedReason().isEmpty());
        var foreignDeparture = admitted(17_999, 240).departure();
        assertFalse(bridge.plan(new OfflineCalendarBatchCoordinator.Slice(foreignDeparture, new UUID(5, 6), 0, 4_800),
                bridge.readDurable(), 1).blockedReason().isEmpty());
        assertFalse(bridge.plan(new OfflineCalendarBatchCoordinator.Slice(journal.departure(), new UUID(5, 6), 0, 4_801),
                bridge.readDurable(), 1).blockedReason().isEmpty());
        assertThrows(IOException.class, () -> bridge.install(new UUID(5, 6), owner(state), partial.staged()));
        backend.put(owner(new MonsterSocietyState(SEED + 1, 63)));
        assertThrows(IOException.class, bridge::readDurable); assertEquals(0, backend.installs);
    }

    @Test void nativeDependencyBlockerPreservesOriginalOwnerAndCalendarCursor() throws IOException {
        var state = ExceptionalObjectiveFixture.mature(SEED, HOME); state.reservePresence(HOME).orElseThrow();
        var original = owner(state); var backend = new NativeFile(folder.resolve("native.nbt")); backend.put(original);
        var journal = admitted(18_000, 240); var bridge = bridge(backend, journal, 63, true);
        var store = new OfflineCalendarBatchStore(folder.resolve("batch.nbt"), SEED);
        store.commit(null, OfflineCalendarBatch.start(journal, List.of(bridge.id())));
        var coordinator = coordinator(store, bridge); coordinator.step(32, 4_800);
        var result = coordinator.step(32, 4_800).state();
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, result.disposition());
        assertTrue(result.reason().contains("PHYSICAL_LEASE")); assertEquals(0, result.committedNativeTicks());
        assertEquals(original, backend.readDurable()); assertEquals(0, backend.installs);
    }
}
