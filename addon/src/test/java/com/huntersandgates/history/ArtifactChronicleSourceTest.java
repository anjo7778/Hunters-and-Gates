package com.huntersandgates.history;

import com.huntersandgates.equipment.UniqueAegisHistory;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.equipment.UniqueAegisHistory.*;
import static org.junit.jupiter.api.Assertions.*;

class ArtifactChronicleSourceTest {
    private static UUID id(long n) { return new UUID(0x1234, n); }
    private static final UUID ITEM = id(1), INSTANCE = id(2), ADOPTION = id(3);
    private static final Actor A = new Actor(ActorKind.PLAYER, id(4)), B = new Actor(ActorKind.PLAYER, id(5));
    private static Mark mark(Actor actor, long revision) { return new Mark(ITEM, actor.id(), id(100 + revision), revision, 0); }
    private static State source(int rows) {
        var state = State.adopt(ADOPTION, 42, 10, 20, 200, new Baseline(Stage.RELIC, ITEM, A.id(), id(100), 0, 0, INSTANCE));
        for (int i = 1; i <= rows; i++) {
            var a = i % 2 == 1 ? A : B; var b = i % 2 == 1 ? B : A;
            assertEquals(Append.ADDED, state.append(new Observation(Kind.PLAYER_HANDOFF, ITEM, a, b, mark(a, i - 1), mark(b, i),
                    List.of(), 0, INSTANCE, 20 + i, 200 + i, 0)));
        }
        return state;
    }
    private static WorldChronicle archive() {
        return WorldChronicle.existingWorld(42, 10, WorldChronicle.Era.ESTABLISHED,
                List.of(CivicChronicleSource.countryRegion(42, 0)), 0);
    }
    @Test void atMostFourRowsAndDuplicateEarlyRowsCannotStarveLaterReceipts() {
        var source = source(10); var history = archive();
        var first = ArtifactChronicleSource.advance(history, source, 100, 1000, 0, 4);
        assertEquals(4, first.examined()); assertEquals(4, first.next()); assertEquals(4, first.accepted());
        history.drain(8);
        var replay = ArtifactChronicleSource.advance(history, source, 100, 1000, 0, 4);
        assertFalse(replay.changed()); assertEquals(4, replay.next());
        var later = ArtifactChronicleSource.advance(history, source, 100, 1000, replay.next(), 4);
        assertEquals(4, later.accepted()); assertEquals(8, later.next()); assertTrue(later.changed());
        var wrap = ArtifactChronicleSource.advance(history, source, 100, 1000, later.next(), 4);
        assertEquals(2, wrap.next()); assertEquals(4, wrap.examined()); history.drain(8);
        assertEquals(10, history.archivedCount()); assertEquals(10, source.receipts().size());
    }
    @Test void conflictAtTheFrontDoesNotBlockLaterOriginalReceipts() {
        var source = source(6); var history = archive(); var original = ArtifactChronicleSource.project(source, source.receipts().getFirst());
        history.observe(new WorldChronicle.Event(original.id(), original.cycle(), original.region(), WorldChronicle.Kind.RAID_FAILED,
                WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PRIVATE, List.of(), List.of()));
        var result = ArtifactChronicleSource.advance(history, source, 100, 1000, 0, 4);
        assertEquals(1, result.blocked()); assertEquals(3, result.accepted()); assertEquals(4, result.next());
        assertEquals(GapKind.ARCHIVE_CONFLICT, result.reason());
        var next = ArtifactChronicleSource.advance(history, source, 100, 1000, result.next(), 4);
        assertEquals(1, next.blocked()); assertEquals(3, next.accepted()); history.drain(8);
        assertEquals(6, history.archivedCount()); assertEquals(6, source.receipts().size());
    }
    @Test void privateFactsNeverAppearInPublicPaginationOrMaturityAndReplayIsStable() {
        var source = source(5); var history = archive();
        ArtifactChronicleSource.advance(history, source, 100, 1000, 0, 4);
        ArtifactChronicleSource.advance(history, source, 100, 1000, 4, 4); history.drain(8);
        assertEquals(5, history.archivedCount()); assertTrue(history.publicPage(0, 8).isEmpty());
        assertEquals(WorldChronicle.Era.ESTABLISHED, history.recognizedEra(history.regions().getFirst()));
        for (var receipt : source.receipts()) {
            var event = history.archivedEvent(receipt.event()).orElseThrow();
            assertEquals(WorldChronicle.Visibility.PRIVATE, event.visibility()); assertTrue(event.causes().isEmpty());
            assertEquals(WorldChronicle.Origin.COMMITTED, event.origin());
        }
        byte[] bytes = ChronicleCodec.encode(history); var reopened = ChronicleCodec.decode(bytes);
        assertArrayEquals(bytes, ChronicleCodec.encode(reopened));
        assertFalse(ArtifactChronicleSource.advance(reopened, source, 100, 1000, 0, 4).changed());
        assertEquals(5, reopened.archivedCount()); assertTrue(reopened.publicPage(0, 8).isEmpty());
    }
    @Test void futureObservationCannotEnterArchiveAndRetryStillAdvances() {
        var source = source(6); var history = archive();
        var result = ArtifactChronicleSource.advance(history, source, 20, 200, 0, 4);
        assertEquals(4, result.blocked()); assertEquals(4, result.next()); assertEquals(0, history.pendingCount());
        var actual = ArtifactChronicleSource.advance(history, source, 26, 206, result.next(), 4);
        assertEquals(4, actual.accepted()); assertEquals(2, actual.next());
    }
    @Test void foreignSeedOrHistoryAdoptionNeverRebasesAReceipt() {
        var source = source(2);
        for (var foreign : List.of(WorldChronicle.existingWorld(43, 10, WorldChronicle.Era.ESTABLISHED,
                List.of(CivicChronicleSource.countryRegion(43, 0)), 0),
                WorldChronicle.existingWorld(42, 11, WorldChronicle.Era.ESTABLISHED,
                        List.of(CivicChronicleSource.countryRegion(42, 0)), 0))) {
            var pass = ArtifactChronicleSource.advance(foreign, source, 100, 1000, 0, 4);
            assertEquals(2, pass.blocked()); assertFalse(pass.changed()); assertEquals(0, foreign.pendingCount());
        }
        assertEquals(2, source.receipts().size()); assertTrue(source.gaps().isEmpty(), "Read-only importer does not acknowledge or rewrite its source");
    }
    @Test void completedPrivateKindsRejectPublicRumorMissingRolesAndCausalClaims() {
        var source = source(1); var row = ArtifactChronicleSource.project(source, source.receipts().getFirst());
        assertThrows(IllegalArgumentException.class, () -> new WorldChronicle.Event(row.id(), row.cycle(), row.region(), row.kind(),
                row.origin(), WorldChronicle.Visibility.PUBLIC, row.subjects(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new WorldChronicle.Event(row.id(), row.cycle(), row.region(), row.kind(),
                WorldChronicle.Origin.RUMOR, row.visibility(), row.subjects(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new WorldChronicle.Event(row.id(), row.cycle(), row.region(), row.kind(),
                row.origin(), row.visibility(), List.of(ITEM), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new WorldChronicle.Event(row.id(), row.cycle(), row.region(), row.kind(),
                row.origin(), row.visibility(), row.subjects(), List.of(id(999))));
    }
    @Test void pausedJournalCanImportAlreadyCompletedFactsWithoutCapturingPausedWork() {
        var source = source(1); var last = source.receipts().getLast().observation().after();
        source.configure(false, 22, 220, new Baseline(Stage.RELIC, ITEM, last.owner(), last.token(), last.revision(), 0, INSTANCE));
        var saved = UniqueAegisHistory.write(new Snapshot(source, null)); var history = archive();
        assertEquals(1, ArtifactChronicleSource.advance(history, source, 22, 220, 0, 4).accepted()); history.drain(8);
        assertEquals(1, history.archivedCount()); assertEquals(saved, UniqueAegisHistory.write(new Snapshot(source, null)));
    }
    @Test void budgetAndCursorAreStrictlyBounded() {
        var source = source(1); var history = archive();
        assertThrows(IllegalArgumentException.class, () -> ArtifactChronicleSource.advance(history, source, 100, 1000, -1, 4));
        assertThrows(IllegalArgumentException.class, () -> ArtifactChronicleSource.advance(history, source, 100, 1000, 2, 4));
        assertThrows(IllegalArgumentException.class, () -> ArtifactChronicleSource.advance(history, source, 100, 1000, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> ArtifactChronicleSource.advance(history, source, 100, 1000, 0, 0));
    }
}
