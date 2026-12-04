package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarGameplayStoreTest {
    @TempDir Path directory;
    private static final long SEED = 42;
    private static final UUID JOURNAL = new UUID(1, 2), EPOCH = new UUID(3, 4);
    private static final Instant STOP = Instant.parse("2026-01-01T00:00:00Z");
    private static final LivingTimeSettings CLOCK = LivingTimeSettings.defaults().withEnabled(true);
    private static final CalendarPosition POSITION = CalendarPosition.fromNativeDayTime(18_000).advance(1, CLOCK);
    private static final OfflineCalendarGameplayStore.Configuration LIMITED = OfflineCalendarGameplayStore.Configuration.limited(BigDecimal.ONE);
    private static final String ECOLOGY_DIGEST = "a".repeat(64), CLOCK_DIGEST = "b".repeat(64), SOLAR_DIGEST = "c".repeat(64),
            PROTECTION_DIGEST = "d".repeat(64);
    private Path path() { return directory.resolve("data").resolve(OfflineCalendarGameplayStore.FILE_NAME); }
    private OfflineCalendarGameplayStore store() { return new OfflineCalendarGameplayStore(path(), SEED); }
    private static OfflineCalendarGameplayStore.Checkpoint create() { return OfflineCalendarGameplayStore.Checkpoint.create(SEED, JOURNAL, LIMITED); }
    private static OfflineCalendarGameplayStore.Checkpoint stop(OfflineCalendarGameplayStore.Checkpoint state, Instant instant) {
        return state.stopped(instant, EPOCH, 5, POSITION, CLOCK, true, 9, 12, 24_000,
                ECOLOGY_DIGEST, CLOCK_DIGEST, SOLAR_DIGEST, PROTECTION_DIGEST);
    }
    private OfflineCalendarGameplayStore.Checkpoint pending() throws IOException {
        var store = store(); var initial = create(); store.commit(null, initial);
        var stopped = stop(initial, STOP); store.commit(initial, stopped);
        var returned = stopped.opened(STOP.plusSeconds(9_000).plusNanos(17)); store.commit(stopped, returned);
        return returned;
    }
    private OfflineCalendarBatchCoordinator coordinator(OfflineCalendarBatchStore batches) {
        return new OfflineCalendarBatchCoordinator(batches, List.of(new Owner("calendar"), new Owner("monster_ecology")),
                new OfflineCalendarBatchCoordinator.Protection() {
                    @Override public String exclusiveLeaseBlocker() { return ""; }
                    @Override public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) { return ""; }
                });
    }
    private final class Owner implements OfflineCalendarBatchCoordinator.Owner {
        private final String id;
        Owner(String id) { this.id = id; }
        private Path file() { return directory.resolve(id + ".nbt"); }
        @Override public String id() { return id; }
        @Override public CompoundTag readDurable() throws IOException {
            if (Files.exists(file())) return NbtIo.readCompressed(file(), NbtAccounter.create(1024));
            var tag = new CompoundTag(); tag.putLong("observed_ticks", 0); return tag;
        }
        @Override public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice, CompoundTag before, int budget) {
            var after = before.copy(); after.putLong("observed_ticks", Math.addExact(before.getLong("observed_ticks"), slice.throughTicks() - slice.fromTicks()));
            return new OfflineCalendarBatchCoordinator.Work(after, 1, true, "");
        }
        @Override public void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException {
            if (!readDurable().equals(expected)) throw new IOException("Original fixture owner changed");
            NbtIo.writeCompressed(next, file());
            if (!readDurable().equals(next)) throw new IOException("Original fixture owner write differs");
        }
    }
    private OfflineCalendarBatch finish(OfflineCalendarGameplayStore.Checkpoint checkpoint) throws IOException {
        var batches = store().batches();
        if (batches.read() == null) batches.commit(null, OfflineCalendarBatch.start(checkpoint.journal(), List.of("calendar", "monster_ecology")));
        var coordinator = coordinator(batches);
        for (int attempt = 0; attempt < 32; attempt++) {
            var state = coordinator.step(2, 126_000).state();
            if (state.disposition() == OfflineCalendarBatch.Disposition.COMPLETED) return state;
        }
        throw new AssertionError("Fixture batch did not complete within its finite budget");
    }

    @Test void untouchedAndNewlyEnabledWorldsHaveNoInventedDeparture() throws IOException {
        assertNull(store().read()); assertFalse(Files.exists(path()));
        var initial = create(); store().commit(null, initial);
        var loaded = store().read(); assertEquals(initial, loaded);
        assertSame(loaded, loaded.opened(STOP.plusSeconds(31_536_000)));
        assertNull(loaded.departure()); assertNull(store().batches().read());
        var disabled = loaded.configure(OfflineCalendarGameplayStore.Configuration.disabled());
        store().commit(loaded, disabled);
        assertSame(disabled, stop(disabled, STOP));
        assertEquals(OfflineCalendarJournal.Status.EMPTY, store().read().journal().status());
    }

    @Test void frozenSettingsSurviveFirstReturnAndCannotBeEditedWhilePending() throws IOException {
        var pending = pending(); var loaded = store().read();
        assertEquals(pending, loaded); assertEquals(List.of("calendar", "monster_ecology"), loaded.departure().domains());
        assertTrue(loaded.departure().monsterGrowthEnabled()); assertEquals(9, loaded.departure().growthSettingsRevision());
        assertEquals(12, loaded.departure().departureEcologyDay()); assertEquals(24_000, loaded.departure().nativeGameTime());
        assertEquals(ECOLOGY_DIGEST, loaded.departure().ecologySnapshotSha256());
        assertEquals(CLOCK_DIGEST, loaded.departure().livingTimeSnapshotSha256()); assertEquals(SOLAR_DIGEST, loaded.departure().nativeSolarSnapshotSha256());
        assertEquals(PROTECTION_DIGEST, loaded.departure().protectionSnapshotSha256());
        assertEquals(126_000, loaded.journal().proposal().admittedNativeTicks());
        assertEquals(54_000, loaded.journal().proposal().excludedNativeTicks()); assertEquals(17, loaded.journal().proposal().excludedSubTickNanos());
        assertSame(loaded, loaded.opened(STOP.plusSeconds(99_999)));
        assertThrows(IllegalStateException.class, () -> loaded.configure(OfflineCalendarGameplayStore.Configuration.disabled()));
        assertThrows(IllegalStateException.class, () -> stop(loaded, STOP.plusSeconds(10_000)));
        var changedFrozen = new OfflineCalendarGameplayStore.Frozen(0, loaded.departure().domains(), false, 9, 12, 24_000,
                ECOLOGY_DIGEST, CLOCK_DIGEST, SOLAR_DIGEST, PROTECTION_DIGEST);
        var forged = new OfflineCalendarGameplayStore.Checkpoint(loaded.revision() + 1, loaded.configurationRevision(), loaded.configuration(),
                loaded.journal(), changedFrozen);
        byte[] bytes = Files.readAllBytes(path());
        assertThrows(IOException.class, () -> store().commit(loaded, forged)); assertArrayEquals(bytes, Files.readAllBytes(path()));
    }

    @Test void completionSealsAppliedPrefixThenRetiresAndAllowsOnlyANewGenuineStop() throws IOException {
        var pending = pending(); var terminal = finish(pending); var applied = pending.resolved(terminal);
        assertEquals(OfflineCalendarJournal.Status.APPLIED, applied.journal().status());
        assertEquals(126_000, applied.journal().resolution().committedNativeTicks());
        assertEquals(0, applied.journal().resolution().cancelledNativeTicks());
        assertEquals(54_000, applied.journal().resolution().excludedNativeTicks());
        assertEquals(17, applied.journal().resolution().excludedSubTickNanos());
        assertEquals(terminal, applied.journal().resolution().batch(pending.journal()));
        assertThrows(IOException.class, () -> store().retireTerminal(pending));
        store().commit(pending, applied);
        var reopened = store().read(); assertEquals(applied, reopened); assertSame(reopened, reopened.resolved(terminal));
        assertSame(reopened, reopened.opened(STOP.plusSeconds(999_999)));
        var nextStop = stop(reopened, STOP.plusSeconds(9_001));
        assertThrows(IOException.class, () -> store().commit(reopened, nextStop)); // old batch is not silently replaced
        store().retireTerminal(reopened); store().retireTerminal(reopened);
        assertNull(store().batches().read()); store().commit(reopened, nextStop);
        var next = store().read(); assertEquals(2, next.journal().sequence());
        assertNotEquals(pending.journal().departure().operationId(), next.journal().departure().operationId());
        assertEquals(pending.journal().firstReturn(), next.journal().priorSealedThrough());
        assertThrows(IllegalArgumentException.class, () -> next.journal().observe(pending.journal().departure().operationId(), STOP.plusSeconds(9_002)));
    }

    @Test void cancellationRetainsRealCommittedPrefixAndDoesNotLabelItAsComplete() throws IOException {
        var pending = pending(); var batches = store().batches();
        batches.commit(null, OfflineCalendarBatch.start(pending.journal(), List.of("calendar", "monster_ecology")));
        var coordinator = coordinator(batches); OfflineCalendarBatch state = batches.read();
        for (int attempt = 0; attempt < 16 && state.committedNativeTicks() == 0; attempt++) state = coordinator.step(2, 100).state();
        assertEquals(100, state.committedNativeTicks()); assertNull(state.intent());
        var cancelled = state.cancel(); batches.commit(state, cancelled);
        var consumed = pending.resolved(cancelled); store().commit(pending, consumed);
        var loaded = store().read(); assertEquals(OfflineCalendarJournal.Status.CANCELLED, loaded.journal().status());
        var receipt = loaded.journal().resolution(); assertEquals(100, receipt.committedNativeTicks());
        assertEquals(125_900, receipt.cancelledNativeTicks()); assertEquals(54_000, receipt.excludedNativeTicks());
        assertEquals(17, receipt.excludedSubTickNanos());
        assertEquals(180_000, receipt.committedNativeTicks() + receipt.cancelledNativeTicks() + receipt.excludedNativeTicks());
        assertEquals(100, new Owner("calendar").readDurable().getLong("observed_ticks"));
        assertEquals(100, new Owner("monster_ecology").readDurable().getLong("observed_ticks"));
        store().retireTerminal(loaded);
    }

    @Test void partiallyInstalledIntentAndForgedTerminalCannotBeConsumed() throws IOException {
        var pending = pending(); var batches = store().batches();
        var initial = OfflineCalendarBatch.start(pending.journal(), List.of("calendar", "monster_ecology")); batches.commit(null, initial);
        var coordinator = coordinator(batches); coordinator.step(2, 126_000); coordinator.step(2, 126_000);
        var applying = coordinator.step(1, 126_000).state();
        assertTrue(applying.intent().applying()); assertTrue(applying.intent().owners().getFirst().installed());
        assertFalse(applying.intent().owners().getLast().installed());
        assertThrows(IllegalStateException.class, applying::cancel);
        assertThrows(IllegalArgumentException.class, () -> pending.resolved(applying));
        var forgedTerminal = new OfflineCalendarBatch(pending.journal(), initial.requiredOwners(), 99, 126_000,
                OfflineCalendarBatch.Disposition.COMPLETED, "", null, Map.of("calendar", CLOCK_DIGEST, "monster_ecology", ECOLOGY_DIGEST));
        var forged = pending.resolved(forgedTerminal); byte[] bytes = Files.readAllBytes(path());
        assertThrows(IOException.class, () -> store().commit(pending, forged)); assertArrayEquals(bytes, Files.readAllBytes(path()));
        var complete = coordinator.step(2, 126_000).state();
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, complete.disposition());
        store().commit(pending, pending.resolved(complete));
    }

    @Test void changedTerminalProofOrForeignAdmissionCannotRetireOriginalBytes() throws IOException {
        var pending = pending(); var terminal = finish(pending); var resolved = pending.resolved(terminal); store().commit(pending, resolved);
        var stale = new OfflineCalendarBatch(terminal.journal(), terminal.requiredOwners(), terminal.revision() + 1,
                terminal.committedNativeTicks(), terminal.disposition(), terminal.reason(), null, terminal.committedOwnerDigests());
        assertThrows(IllegalStateException.class, () -> resolved.resolved(stale));
        byte[] batchBytes = Files.readAllBytes(store().batchPath());
        assertThrows(IOException.class, () -> store().batches().retire(stale, resolved.journal()));
        var unrelatedStop = OfflineCalendarJournal.empty(SEED, new UUID(9, 9)).begin(STOP, EPOCH, 5, POSITION, CLOCK, LIMITED.policy());
        var unrelated = unrelatedStop.observe(unrelatedStop.departure().operationId(), STOP.plusSeconds(9_000).plusNanos(17));
        assertThrows(IllegalArgumentException.class, () -> unrelated.resolve(terminal));
        assertArrayEquals(batchBytes, Files.readAllBytes(store().batchPath()));
    }

    @Test void disabledFutureCapturePreservesConsumedReceiptWithoutBackfill() throws IOException {
        var pending = pending(); var terminal = finish(pending); var consumed = pending.resolved(terminal);
        store().commit(pending, consumed); store().retireTerminal(consumed);
        var disabled = consumed.configure(OfflineCalendarGameplayStore.Configuration.disabled()); store().commit(consumed, disabled);
        var reopened = store().read(); assertEquals(consumed.journal(), reopened.journal());
        assertSame(reopened, stop(reopened, STOP.plusSeconds(12_000)));
        assertSame(reopened, reopened.opened(STOP.plusSeconds(31_536_000)));
        var reenabled = reopened.configure(OfflineCalendarGameplayStore.Configuration.limited(new BigDecimal("0.25")));
        store().commit(reopened, reenabled);
        assertSame(reenabled, reenabled.opened(STOP.plusSeconds(31_536_001)));
        var next = stop(reenabled, STOP.plusSeconds(31_536_002)); store().commit(reenabled, next);
        assertEquals(2, next.journal().sequence()); assertEquals(new BigDecimal("0.25"), next.journal().departure().policy().maximumCalendarDays());
    }

    @Test void noncanonicalOrTamperedTerminalRecordsRemainReadOnly() throws IOException {
        var pending = pending(); var terminal = finish(pending); var consumed = pending.resolved(terminal);
        store().commit(pending, consumed); byte[] original = Files.readAllBytes(path());
        for (int kind = 0; kind < 10; kind++) {
            Files.write(path(), original); var tag = NbtIo.readCompressed(path(), NbtAccounter.create(65_536));
            switch (kind) {
                case 0 -> tag.putInt("schema", 2);
                case 1 -> tag.putString("future", "unknown");
                case 2 -> tag.getCompound("journal").getCompound("resolution").putLong("committed_ticks", 126_001);
                case 3 -> tag.getCompound("journal").getCompound("resolution").putLong("excluded_ticks", 54_001);
                case 4 -> tag.getCompound("journal").getCompound("resolution").putLong("excluded_subtick_ns", 18);
                case 5 -> tag.getCompound("journal").putString("status", "DISCARDED");
                case 6 -> tag.getCompound("journal").putInt("schema", 1);
                case 7 -> tag.getCompound("departure").putByte("monster_growth", (byte) 2);
                case 8 -> tag.getCompound("configuration").putString("cap", "1.0");
                case 9 -> tag.getCompound("journal").remove("resolution");
                default -> throw new AssertionError();
            }
            NbtIo.writeCompressed(tag, path()); byte[] corrupted = Files.readAllBytes(path());
            assertThrows(IOException.class, () -> store().read(), "Mutation " + kind);
            assertThrows(IOException.class, () -> store().commit(consumed, consumed));
            assertArrayEquals(corrupted, Files.readAllBytes(path()));
        }
    }

    @Test void strictInitialStoreRejectsInventedHistoryAndUnsupportedModes() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> OfflineCalendarGameplayStore.Configuration.limited(null));
        for (var mode : List.of(OfflineProgressionPolicy.Mode.FULL, OfflineProgressionPolicy.Mode.PASSIVE))
            assertThrows(IllegalArgumentException.class, () -> new OfflineCalendarGameplayStore.Configuration(
                    new OfflineProgressionPolicy(mode, BigDecimal.ONE), List.of("calendar", "monster_ecology")));
        assertThrows(IllegalArgumentException.class, () -> new OfflineCalendarGameplayStore.Configuration(LIMITED.policy(), List.of("monster_ecology")));
        assertThrows(IOException.class, () -> store().commit(null, stop(create(), STOP)));
        assertFalse(Files.exists(path()));
        store().commit(null, create()); byte[] bytes = Files.readAllBytes(path());
        assertThrows(IOException.class, () -> new OfflineCalendarGameplayStore(path(), SEED + 1).read());
        assertThrows(IOException.class, () -> store().commit(null, create())); assertArrayEquals(bytes, Files.readAllBytes(path()));
    }

    @Test void rejectedClockAndZeroAdmittedTimeAreSealedWithoutAnyBatch() throws IOException {
        var initial = create(); store().commit(null, initial); var stopped = stop(initial, STOP); store().commit(initial, stopped);
        var rejected = stopped.opened(STOP.minusSeconds(1)); store().commit(stopped, rejected);
        assertEquals(OfflineCalendarJournal.Status.REJECTED_CLOCK, store().read().journal().status());
        assertSame(rejected, rejected.opened(STOP.plusSeconds(9_000))); assertNull(store().batches().read());
        var stoppedAgain = stop(rejected, STOP.plusSeconds(1)); store().commit(rejected, stoppedAgain);
        var excluded = stoppedAgain.opened(STOP.plusSeconds(1).plusNanos(1)); store().commit(stoppedAgain, excluded);
        assertEquals(OfflineCalendarJournal.Status.EXCLUDED, store().read().journal().status());
        assertEquals(0, excluded.journal().proposal().admittedNativeTicks());
        assertEquals(1, excluded.journal().proposal().excludedSubTickNanos()); assertNull(store().batches().read());
    }
}
