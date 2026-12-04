package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarBatchTest {
    @TempDir Path folder;
    static final long SEED = 606;
    static final OfflineCalendarBatchCoordinator.Protection SAFE = new OfflineCalendarBatchCoordinator.Protection() {
        public String exclusiveLeaseBlocker() { return ""; }
        public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) { return ""; }
    };

    static OfflineCalendarJournal admitted(long seconds) {
        var at = Instant.parse("2026-01-01T00:00:00Z");
        var stopped = OfflineCalendarJournal.empty(SEED, new UUID(1, 2)).begin(at, new UUID(3, 4), 1,
                CalendarPosition.fromNativeDayTime(18_000), LivingTimeSettings.defaults().withEnabled(true),
                new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, BigDecimal.ONE));
        return stopped.observe(stopped.departure().operationId(), at.plusSeconds(seconds));
    }

    static CompoundTag value(int items) { var tag = new CompoundTag(); tag.putInt("items", items); return tag; }

    /** Real forced atomic filesystem owner; deliberately not described as a native gameplay adapter. */
    static final class FileOwner implements OfflineCalendarBatchCoordinator.Owner {
        final Path file; final String id; final int delta; int installs; boolean crashAfterWrite;
        FileOwner(Path directory, String id, int delta) { this.file = directory.resolve(id + ".nbt"); this.id = id; this.delta = delta; }
        public String id() { return id; }
        public CompoundTag readDurable() throws IOException { return NbtIo.readCompressed(file, NbtAccounter.create(64 * 1024)); }
        public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice, CompoundTag staged, int budget) {
            staged.putInt("items", Math.addExact(staged.getInt("items"), delta));
            if (staged.getInt("items") < 0) return new OfflineCalendarBatchCoordinator.Work(staged, 1, false, "Finite supplies exhausted");
            return new OfflineCalendarBatchCoordinator.Work(staged, 1, true, "");
        }
        public void install(UUID batch, CompoundTag expected, CompoundTag next) throws IOException {
            if (!readDurable().equals(expected)) throw new IOException("Fixture owner changed");
            put(next); installs++;
            if (crashAfterWrite) { crashAfterWrite = false; throw new IOException("Interrupted after actual owner persistence"); }
        }
        void put(CompoundTag tag) throws IOException {
            Files.createDirectories(file.getParent()); var temp = Files.createTempFile(file.getParent(), "owner-", ".tmp");
            try {
                NbtIo.writeCompressed(tag, temp);
                try (var channel = FileChannel.open(temp, StandardOpenOption.WRITE)) { channel.force(true); }
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
        }
    }

    private record Fixture(OfflineCalendarBatchStore store, FileOwner source, FileOwner target,
                           OfflineCalendarBatchCoordinator coordinator) {}
    private Fixture fixture() throws IOException { return fixture(1); }
    private Fixture fixture(long absentSeconds) throws IOException {
        var store = new OfflineCalendarBatchStore(folder.resolve("work.nbt"), SEED);
        var source = new FileOwner(folder, "source", -1); var target = new FileOwner(folder, "target", 1);
        source.put(value(8)); target.put(value(0));
        store.commit(null, OfflineCalendarBatch.start(admitted(absentSeconds), List.of("source", "target")));
        return new Fixture(store, source, target, new OfflineCalendarBatchCoordinator(store, List.of(target, source), SAFE));
    }
    private static void untilApplying(Fixture f) throws IOException {
        for (int i = 0; i < 8 && (f.store.read().intent() == null || !f.store.read().intent().applying()); i++) f.coordinator.step(1, 20);
        assertTrue(f.store.read().intent().applying());
    }

    @Test void boundedPlanPreservesOriginalsUntilIntentAndCommitsOnlyAfterAllOwners() throws IOException {
        var f = fixture();
        assertEquals(0, f.coordinator.step(1, 20).workUsed());
        assertEquals(1, f.coordinator.step(1, 20).workUsed());
        assertFalse(f.store.read().intent().applying()); assertEquals(value(8), f.source.readDurable());
        assertEquals(1, f.coordinator.step(1, 20).workUsed());
        assertTrue(f.store.read().intent().applying()); assertEquals(value(0), f.target.readDurable());
        f.coordinator.step(1, 20);
        assertEquals(0, f.store.read().committedNativeTicks());
        assertEquals(value(7), f.source.readDurable()); assertEquals(value(0), f.target.readDurable());
        f.coordinator.step(1, 20);
        assertEquals(20, f.store.read().committedNativeTicks());
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, f.store.read().disposition());
        assertEquals(value(1), f.target.readDurable());
        assertEquals(8, f.source.readDurable().getInt("items") + f.target.readDurable().getInt("items"));
        assertEquals(f.store.read().journal().proposal().proposedEnd(), f.store.read().committedPosition());
        assertEquals(0, f.coordinator.step(32, 20).workUsed());
        assertEquals(1, f.source.installs); assertEquals(1, f.target.installs);
    }

    @Test void reopeningAfterOwnerWriteBeforeAcknowledgementDoesNotDebitTwice() throws IOException {
        var f = fixture(); untilApplying(f); f.source.crashAfterWrite = true;
        assertThrows(IOException.class, () -> f.coordinator.step(1, 20));
        assertFalse(f.store.read().intent().owners().getFirst().installed()); assertEquals(value(7), f.source.readDurable());
        var reopened = new OfflineCalendarBatchCoordinator(new OfflineCalendarBatchStore(folder.resolve("work.nbt"), SEED),
                List.of(f.source, f.target), SAFE);
        reopened.step(2, 20);
        assertEquals(OfflineCalendarBatch.Disposition.COMPLETED, f.store.read().disposition());
        assertEquals(1, f.source.installs); assertEquals(value(1), f.target.readDurable());
    }

    @Test void divergentOwnerBlocksBeforeAnyNewWriteAndPreservesRecoveryIntent() throws IOException {
        var f = fixture(); untilApplying(f); f.target.put(value(9));
        var result = f.coordinator.step(2, 20).state();
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, result.disposition());
        assertTrue(result.intent().applying()); assertEquals(0, result.committedNativeTicks());
        assertEquals(value(8), f.source.readDurable()); assertEquals(value(9), f.target.readDurable());
        assertThrows(IllegalStateException.class, result::cancel);
    }

    @Test void pauseResumeAndCancelKeepCommittedPrefixAndExcludedTail() throws IOException {
        var f = fixture(86_400); f.coordinator.step(1, 10);
        var before = f.store.read(); var paused = before.pause(); f.store.commit(before, paused);
        assertEquals(0, f.coordinator.step(32, 10).workUsed());
        f.store.commit(paused, paused.resume());
        for (int i = 0; i < 8 && f.store.read().committedNativeTicks() == 0; i++) f.coordinator.step(2, 10);
        assertEquals(10, f.store.read().committedNativeTicks());
        before = f.store.read(); var cancelled = before.cancel(); f.store.commit(before, cancelled);
        assertEquals(OfflineCalendarBatch.Disposition.CANCELLED, f.store.read().disposition());
        assertEquals(10, f.store.read().committedNativeTicks());
        assertEquals(before.journal().firstReturn(), f.store.read().journal().firstReturn());
        assertEquals(1_602_000, f.store.read().journal().proposal().excludedNativeTicks());
        assertEquals(value(7), f.source.readDurable()); assertEquals(value(1), f.target.readDurable());
    }

    @Test void campaignOrMissingAdapterCannotBecomeSuccessfulEmptySimulation() throws IOException {
        var f = fixture();
        var missing = new OfflineCalendarBatchCoordinator(f.store, List.of(f.source), SAFE);
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, missing.step(1, 20).state().disposition());
        var before = f.store.read(); f.store.commit(before, before.resume());
        var denied = new OfflineCalendarBatchCoordinator(f.store, List.of(f.source, f.target), new OfflineCalendarBatchCoordinator.Protection() {
            public String exclusiveLeaseBlocker() { return ""; }
            public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) { return "Protected campaign dependency"; }
        });
        assertTrue(denied.step(1, 20).state().reason().contains("campaign"));
        assertEquals(0, f.source.installs); assertEquals(0, f.target.installs);
    }

    @Test void unknownSchemaCorruptionAndForeignSeedPreserveOriginalFile() throws IOException {
        var f = fixture(); byte[] original = Files.readAllBytes(folder.resolve("work.nbt"));
        assertThrows(IOException.class, () -> new OfflineCalendarBatchStore(folder.resolve("work.nbt"), SEED + 1).read());
        assertArrayEquals(original, Files.readAllBytes(folder.resolve("work.nbt")));
        var corrupt = OfflineCalendarBatchStore.encode(f.store.read()); corrupt.putString("future", "unknown");
        NbtIo.writeCompressed(corrupt, folder.resolve("work.nbt")); byte[] malformed = Files.readAllBytes(folder.resolve("work.nbt"));
        assertThrows(IOException.class, f.store::read);
        assertThrows(IOException.class, () -> f.store.commit(null, OfflineCalendarBatch.start(admitted(1), List.of("source", "target"))));
        assertArrayEquals(malformed, Files.readAllBytes(folder.resolve("work.nbt")));
    }

    @Test void invalidBudgetsFrozenPolicyAndStaleCheckpointsAreRejected() throws IOException {
        var f = fixture(); var before = f.store.read(); f.coordinator.step(1, 20);
        assertThrows(IOException.class, () -> f.store.commit(before, before.pause()));
        assertThrows(IllegalArgumentException.class, () -> f.coordinator.step(33, 20));
        assertThrows(IllegalArgumentException.class, () -> f.coordinator.step(1, Long.MAX_VALUE));
        var current = f.store.read();
        var changed = new OfflineCalendarBatch(admitted(2), current.requiredOwners(), current.revision() + 1,
                0, OfflineCalendarBatch.Disposition.RUNNING, "", current.intent());
        assertThrows(IOException.class, () -> f.store.commit(current, changed));
    }

    @Test void ownerImagesAndWorkCannotBeMutatedThroughOutsideReferences() {
        var original = value(3); var image = new OfflineCalendarBatch.OwnerImage("owner", original, original, false, false);
        original.putInt("items", 99); image.before().putInt("items", 98); image.after().putInt("items", 97);
        assertEquals(value(3), image.before()); assertEquals(value(3), image.after());
    }

    @Test void cursorAndPreparedAfterImagesCannotBeForgedByCheckpointTransitions() throws IOException {
        var f = fixture(); untilApplying(f); var original = f.store.read();
        var jumped = original.next(20, OfflineCalendarBatch.Disposition.COMPLETED, "", null);
        assertThrows(IOException.class, () -> f.store.commit(original, jumped));
        var prior = original.intent(); var rows = new java.util.ArrayList<>(prior.owners()); var source = rows.getFirst();
        rows.set(0, new OfflineCalendarBatch.OwnerImage(source.owner(), source.before(), value(1_000), true, false));
        var rewritten = original.next(0, OfflineCalendarBatch.Disposition.RUNNING, "",
                new OfflineCalendarBatch.Intent(prior.fromTicks(), prior.throughTicks(), true, rows));
        assertThrows(IOException.class, () -> f.store.commit(original, rewritten));
        assertEquals(original, f.store.read()); assertEquals(value(8), f.source.readDurable());
    }

    @Test void aggregateSnapshotCapacityBlocksBeforeNativeOwnersAreTouched() throws IOException {
        var store = new OfflineCalendarBatchStore(folder.resolve("large.nbt"), SEED);
        var originals = new java.util.ArrayList<FileOwner>();
        var adapters = new java.util.ArrayList<OfflineCalendarBatchCoordinator.Owner>();
        for (String id : List.of("first", "second", "third")) {
            var original = new FileOwner(folder, id, 0); original.put(value(1)); originals.add(original);
            adapters.add(new OfflineCalendarBatchCoordinator.Owner() {
                public String id() { return id; }
                public CompoundTag readDurable() throws IOException { return original.readDurable(); }
                public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice, CompoundTag staged, int budget) {
                    staged.putByteArray("archive", new byte[11 * 1024 * 1024]);
                    return new OfflineCalendarBatchCoordinator.Work(staged, 1, true, "");
                }
                public void install(UUID batch, CompoundTag before, CompoundTag after) { fail("Over-capacity intent cannot touch a native owner"); }
            });
        }
        store.commit(null, OfflineCalendarBatch.start(admitted(1), List.of("first", "second", "third")));
        var coordinator = new OfflineCalendarBatchCoordinator(store, adapters, SAFE);
        coordinator.step(3, 20); var result = coordinator.step(3, 20);
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, result.state().disposition());
        assertTrue(result.state().reason().contains("aggregate")); assertEquals(0, result.state().committedNativeTicks());
        for (var owner : originals) assertEquals(value(1), owner.readDurable());
    }

    @Test void committedOwnerDigestsSurviveBetweenSlicesAndBlockEditedOriginals() throws IOException {
        var f = fixture(2);
        for (int step = 0; step < 8 && f.store.read().committedNativeTicks() == 0; step++) f.coordinator.step(2, 20);
        var committed = f.store.read(); assertEquals(20, committed.committedNativeTicks()); assertNull(committed.intent());
        assertEquals(OfflineCalendarNativeFile.digest(value(7)), committed.committedOwnerDigests().get("source"));
        assertEquals(OfflineCalendarNativeFile.digest(value(1)), committed.committedOwnerDigests().get("target"));
        assertEquals(2, OfflineCalendarBatchStore.encode(committed).getInt("schema"));
        assertEquals(committed, new OfflineCalendarBatchStore(folder.resolve("work.nbt"), SEED).read());
        f.target.put(value(9));
        var blocked = f.coordinator.step(2, 20).state();
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, blocked.disposition());
        assertTrue(blocked.reason().contains("last offline cursor")); assertEquals(20, blocked.committedNativeTicks());
        assertNull(blocked.intent()); assertEquals(committed.committedOwnerDigests(), blocked.committedOwnerDigests());
        assertEquals(value(7), f.source.readDurable()); assertEquals(value(9), f.target.readDurable());
    }

    @Test void terminalConsumptionRequiresUnchangedVerifiedOwnersAndFrozenHashesCannotBeEdited() throws IOException {
        var f = fixture();
        for (int step = 0; step < 8 && f.store.read().disposition() != OfflineCalendarBatch.Disposition.COMPLETED; step++) f.coordinator.step(2, 20);
        var terminal = f.coordinator.verifyTerminal(); assertEquals(20, terminal.committedNativeTicks());
        f.target.put(value(9)); byte[] bytes = Files.readAllBytes(folder.resolve("work.nbt"));
        assertThrows(IOException.class, f.coordinator::verifyTerminal);
        assertArrayEquals(bytes, Files.readAllBytes(folder.resolve("work.nbt")));

        var freshDirectory = folder.resolve("other");
        var store = new OfflineCalendarBatchStore(freshDirectory.resolve("work.nbt"), SEED);
        var source = new FileOwner(freshDirectory, "source", -1); var target = new FileOwner(freshDirectory, "target", 1);
        source.put(value(8)); target.put(value(0)); store.commit(null, OfflineCalendarBatch.start(admitted(2), List.of("source", "target")));
        var coordinator = new OfflineCalendarBatchCoordinator(store, List.of(source, target), SAFE);
        for (int step = 0; step < 8 && store.read().committedNativeTicks() == 0; step++) coordinator.step(2, 20);
        var prior = store.read(); var changed = new java.util.HashMap<>(prior.committedOwnerDigests());
        changed.put("source", "a".repeat(64));
        var forged = prior.next(prior.committedNativeTicks(), OfflineCalendarBatch.Disposition.PAUSED, "Paused", null, changed);
        assertThrows(IOException.class, () -> store.commit(prior, forged)); assertEquals(prior, store.read());
    }

    @Test void oldCommittedCursorWithoutOriginalDigestsFailsClosedInsteadOfReadmittingEditedFiles() throws IOException {
        var f = fixture(2);
        for (int step = 0; step < 8 && f.store.read().committedNativeTicks() == 0; step++) f.coordinator.step(2, 20);
        var committed = f.store.read();
        var legacy = new OfflineCalendarBatch(committed.journal(), committed.requiredOwners(), committed.revision(),
                committed.committedNativeTicks(), committed.disposition(), committed.reason(), committed.intent());
        NbtIo.writeCompressed(OfflineCalendarBatchStore.encode(legacy), folder.resolve("work.nbt"));
        assertEquals(legacy, f.store.read());
        var blocked = f.coordinator.step(2, 20).state();
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, blocked.disposition()); assertTrue(blocked.reason().contains("legacy"));
        assertEquals(20, blocked.committedNativeTicks()); assertNull(blocked.intent());
        assertEquals(value(7), f.source.readDurable()); assertEquals(value(1), f.target.readDurable());
    }

    @Test void candidateCampaignProtectionBlocksPreparedChangesBeforeAnyInstallation() throws IOException {
        var f = fixture(); var inspected = new java.util.ArrayList<String>();
        var protectedCoordinator = new OfflineCalendarBatchCoordinator(f.store, List.of(f.source, f.target),
                new OfflineCalendarBatchCoordinator.Protection() {
                    @Override public String exclusiveLeaseBlocker() { return ""; }
                    @Override public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) { return ""; }
                    @Override public String ownerCandidateBlocker(String owner, CompoundTag after) {
                        inspected.add(owner);
                        // Inspect the proposed future, not the still-safe original owner.
                        if (owner.equals("target") && after.getInt("items") == 1) return "Candidate changes a protected campaign dependency";
                        after.putInt("items", 99); // The callback receives an isolated copy.
                        return "";
                    }
                });
        protectedCoordinator.step(2, 20); var blocked = protectedCoordinator.step(2, 20).state();
        assertEquals(List.of("source", "target"), inspected);
        assertEquals(OfflineCalendarBatch.Disposition.BLOCKED, blocked.disposition()); assertFalse(blocked.intent().applying());
        assertEquals(0, blocked.committedNativeTicks()); assertTrue(blocked.reason().contains("protected campaign"));
        assertEquals(0, f.source.installs); assertEquals(0, f.target.installs);
        assertEquals(value(8), f.source.readDurable()); assertEquals(value(0), f.target.readDurable());
        assertEquals(value(8), blocked.intent().owners().getFirst().before());
    }
}
