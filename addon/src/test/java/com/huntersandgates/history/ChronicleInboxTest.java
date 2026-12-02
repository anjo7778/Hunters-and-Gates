package com.huntersandgates.history;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

class ChronicleInboxTest {
    private static final UUID REGION = new UUID(317, 1);
    private static UUID id(long n) { return new UUID(318, n); }
    private static WorldChronicle history() {
        return WorldChronicle.newWorld(42, 10, Era.FIRST_AWAKENING, List.of(REGION));
    }
    private static Event event(long n, long cycle, Kind kind, List<UUID> causes) {
        return new Event(id(n), cycle, REGION, kind, Origin.COMMITTED,
                Visibility.PUBLIC, List.of(), causes);
    }

    @Test void queuedRecordsAndTheirOrderSurviveSave() {
        var h = history();
        var child = event(1, 12, Kind.CRISIS_RECOVERED, List.of(id(2)));
        var parent = event(2, 11, Kind.GATE_DISASTER, List.of());
        assertEquals(Offer.QUEUED, h.enqueue(child));
        assertEquals(Offer.ALREADY_QUEUED, h.enqueue(child));
        assertEquals(Offer.CONFLICT, h.enqueue(event(1, 13, Kind.CRISIS_RECOVERED, List.of(id(2)))));
        assertEquals(Offer.QUEUED, h.enqueue(parent));
        assertTrue(h.publicPage(0, 10).isEmpty());
        var restored = ChronicleCodec.decode(ChronicleCodec.encode(h));
        assertEquals(h.snapshot(), restored.snapshot());
        assertEquals(new Drain(1, 0, 1, 0, false), restored.drain(1));
        assertEquals(List.of(parent, child), restored.snapshot().pending());
        restored = ChronicleCodec.decode(ChronicleCodec.encode(restored));
        assertEquals(new Drain(2, 2, 0, 0, false), restored.drain(2));
        assertEquals(0, restored.pendingCount());
        assertEquals(List.of(parent, child), restored.publicPage(0, 10));
        assertEquals(Offer.ALREADY_RECORDED, restored.enqueue(parent));
    }

    @Test void invalidDependencyDoesNotStarveOtherPendingEvents() {
        var h = history();
        var future = event(1, 20, Kind.GATE_DISASTER, List.of());
        var impossible = event(2, 11, Kind.CRISIS_RECOVERED, List.of(id(1)));
        var valid = event(3, 21, Kind.AWAKENING, List.of());
        h.observe(future);
        h.enqueue(impossible);
        h.enqueue(valid);
        assertEquals(new Drain(2, 1, 0, 1, false), h.drain(2));
        assertEquals(List.of(impossible), h.snapshot().pending());
        assertEquals(List.of(impossible), ChronicleCodec.decode(ChronicleCodec.encode(h)).snapshot().pending());
    }

    @Test void inboxBackpressureIsExplicitAndNoRecordIsEvicted() {
        var h = history();
        for (int i = 1; i <= MAX_PENDING; i++)
            assertEquals(Offer.QUEUED, h.enqueue(event(i, 11, Kind.RAID_FAILED, List.of())));
        var overflow = event(MAX_PENDING + 1, 12, Kind.RAID_FAILED, List.of());
        assertEquals(Offer.FULL, h.enqueue(overflow));
        assertEquals(Offer.ALREADY_QUEUED, h.enqueue(event(1, 11, Kind.RAID_FAILED, List.of())));
        assertEquals(MAX_PENDING, h.pendingCount());
        assertThrows(IllegalArgumentException.class, () -> h.drain(MAX_DRAIN_BUDGET + 1));
        assertEquals(MAX_DRAIN_BUDGET, h.drain(MAX_DRAIN_BUDGET).recorded());
        assertEquals(Offer.QUEUED, h.enqueue(overflow));
    }

    @Test void fullArchiveRetainsPendingRecordsAndRejectsConflictingDirectImport() {
        var h = history();
        for (int i = 1; i <= MAX_EVENTS; i++)
            assertEquals(Result.ADDED, h.observe(event(i, 11, Kind.RAID_CLEARED, List.of())));
        var next = event(MAX_EVENTS + 1, 12, Kind.GUILD_FORMED, List.of());
        assertEquals(Offer.QUEUED, h.enqueue(next));
        assertEquals(Result.CONFLICT, h.observe(event(MAX_EVENTS + 1, 13, Kind.GUILD_FORMED, List.of())));
        assertEquals(new Drain(1, 0, 0, 0, true), h.drain(10));
        var saved = ChronicleCodec.decode(ChronicleCodec.encode(h));
        assertEquals(List.of(next), saved.snapshot().pending());
        assertEquals(MAX_EVENTS, saved.snapshot().events().size());
    }

    @Test void schemaOneUpgradesWithoutInventingPendingRecords() {
        var h = history();
        h.observe(event(1, 11, Kind.RAID_CLEARED, List.of()));
        var current = ChronicleCodec.encode(h);
        var legacy = legacyCheckpoint(h, 1);
        var restored = ChronicleCodec.decode(legacy);
        assertEquals(h.snapshot(), restored.snapshot());
        assertEquals(0, restored.pendingCount());
        assertArrayEquals(current, ChronicleCodec.encode(restored));
    }

    @Test void schemaTwoRetainsPendingRecordsAndMigratesGapStatus() {
        var h = history();
        h.enqueue(event(1, 11, Kind.RAID_CLEARED, List.of()));
        var legacy = legacyCheckpoint(h, 2);
        assertEquals(h.snapshot(), ChronicleCodec.decode(legacy).snapshot());
    }

    @Test void schemaThreePreservesCaptureGapWithoutInventingCountryRevision() {
        var h = history();
        h.noteCaptureFailure(id(42), 11);
        var legacy = legacyCheckpoint(h, 3);
        assertEquals(h.snapshot(), ChronicleCodec.decode(legacy).snapshot());
    }

    @Test void schemaFourRetainsExactMigrationRevision() {
        var h = WorldChronicle.existingWorld(42, 10, Era.ESTABLISHED, List.of(REGION), 17);
        h.enqueue(event(1, 11, Kind.RAID_CLEARED, List.of()));
        assertEquals(h.snapshot(), ChronicleCodec.decode(legacyCheckpoint(h, 4)).snapshot());
    }

    // Independent fixture for the historical flat schema, not a truncation of
    // the new compressed encoding. This writer is never used by runtime.
    private static byte[] legacyCheckpoint(WorldChronicle history, int schema) {
        var state = history.snapshot();
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(0x48474348);
                out.writeInt(schema);
                out.writeInt(state.generationVersion());
                out.writeLong(state.seed());
                out.writeLong(state.startCycle());
                out.writeUTF(state.initialEra().name());
                out.writeByte(state.migrated() ? 1 : 0);
                out.writeInt(state.regions().size());
                for (UUID region : state.regions()) writeUuid(out, region);
                legacyRecords(out, state.events());
                if (schema >= 2) legacyRecords(out, state.pending());
                if (schema >= 3) {
                    out.writeLong(state.captureGap().count());
                    if (state.captureGap().count() > 0) {
                        writeUuid(out, state.captureGap().firstSource());
                        out.writeLong(state.captureGap().firstCycle());
                    }
                }
                if (schema >= 4) out.writeLong(state.countryRevisionFloor());
            }
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new AssertionError(impossible); }
    }

    private static void legacyRecords(DataOutputStream out, List<Event> records) throws IOException {
        out.writeInt(records.size());
        for (Event event : records) {
            writeUuid(out, event.id()); out.writeLong(event.cycle()); writeUuid(out, event.region());
            out.writeUTF(event.kind().name()); out.writeUTF(event.origin().name()); out.writeUTF(event.visibility().name());
            out.writeByte(event.subjects().size()); for (UUID id : event.subjects()) writeUuid(out, id);
            out.writeByte(event.causes().size()); for (UUID id : event.causes()) writeUuid(out, id);
        }
    }

    private static void writeUuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
    }

    @Test void captureOverflowUsesArchiveSpaceBeforeReportingFailure() {
        var h = history();
        for (int i = 1; i <= MAX_PENDING; i++)
            h.enqueue(event(i, 11, Kind.RAID_FAILED, List.of()));
        var overflow = event(MAX_PENDING + 1, 12, Kind.RAID_FAILED, List.of());
        assertEquals(Offer.ALREADY_RECORDED, h.capture(overflow));
        assertEquals(1, h.archivedCount());
        assertEquals(MAX_PENDING, h.pendingCount());
        assertEquals(Offer.ALREADY_RECORDED, h.capture(overflow));
        assertEquals(1, h.archivedCount());
        for (int i = MAX_PENDING + 2; i <= MAX_PENDING + MAX_EVENTS; i++)
            assertEquals(Result.ADDED, h.observe(event(i, 12, Kind.RAID_CLEARED, List.of())));
        var failed = event(MAX_PENDING + MAX_EVENTS + 1, 13, Kind.RAID_FAILED, List.of());
        assertEquals(Offer.FULL, h.capture(failed));
        h.noteCaptureFailure(failed.id(), failed.cycle());
        h.noteCaptureFailure(id(99999), 14);
        var restored = ChronicleCodec.decode(ChronicleCodec.encode(h));
        assertEquals(new CaptureGap(2, failed.id(), 13), restored.captureGap());
        assertEquals(MAX_EVENTS, restored.archivedCount());
        assertEquals(MAX_PENDING, restored.pendingCount());
        assertThrows(IllegalArgumentException.class, () -> restored.noteCaptureFailure(id(10), 9));
    }

    @Test void rejectsDuplicatePendingRecordsInSnapshot() {
        var h = history();
        var e = event(1, 11, Kind.RAID_CLEARED, List.of());
        var s = h.snapshot();
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(new Snapshot(
                s.generationVersion(), s.seed(), s.startCycle(), s.initialEra(),
                s.migrated(), s.regions(), List.of(e), List.of(e))));
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(new Snapshot(
                s.generationVersion(), s.seed(), s.startCycle(), s.initialEra(),
                s.migrated(), s.regions(), List.of(), List.of(e, e))));
    }
}
