package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthLedger.Curve;
import com.huntersandgates.society.NpcGrowthLedger.Event;
import com.huntersandgates.society.NpcGrowthLedger.EventKind;
import com.huntersandgates.society.NpcGrowthLedger.Result;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;
import static org.junit.jupiter.api.Assertions.*;

final class NpcGrowthLedgerTest {
    private final UUID id = UUID.randomUUID();

    private static Curve curve(long threshold, long maxAward) {
        var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
        for (var rank : HumanRank.values()) if (rank != X) thresholds.put(rank, threshold);
        return new Curve("fixture-v1", thresholds, maxAward);
    }

    private NpcGrowthLedger registered() {
        var ledger = new NpcGrowthLedger();
        assertTrue(ledger.register(id, E, C, X, curve(10, 100)));
        return ledger;
    }

    @Test void repeatedRegistrationCannotRerollTheHunter() {
        var ledger = registered();
        assertFalse(ledger.register(id, A, X, X, curve(1, 1)));
        assertEquals(E, ledger.privateEntry(id).orElseThrow().growth().awakeningRank());
        assertEquals(C, ledger.privateEntry(id).orElseThrow().growth().unlockedCeiling());
        assertEquals(10L, ledger.privateEntry(id).orElseThrow().curve().threshold(E));
    }

    @Test void gapsAndDuplicateRewardsAreNotAppliedEvenAfterRestore() {
        var ledger = registered();
        assertEquals(Result.GAP, ledger.apply(id, new Event(2, EventKind.TRAINING, 10)));
        assertEquals(Result.APPLIED, ledger.apply(id, new Event(1, EventKind.TRAINING, 10)));
        var restored = NpcGrowthLedger.restore(ledger.snapshot());
        assertEquals(Result.STALE, restored.apply(id, new Event(1, EventKind.TRAINING, 100)));
        assertEquals(D, restored.privateEntry(id).orElseThrow().growth().currentRank());
        assertEquals(Result.APPLIED, restored.apply(id, new Event(2, EventKind.TRAINING, 10)));
        assertEquals(C, restored.privateEntry(id).orElseThrow().growth().currentRank());
        assertEquals(E, restored.publicStatus(id).orElseThrow().registeredRank());
        assertEquals(Result.APPLIED, restored.apply(id, new Event(3, EventKind.REASSESSMENT, 0)));
        assertEquals(C, restored.publicStatus(id).orElseThrow().registeredRank());
    }

    @Test void noEffectAtCapStillConsumesSequenceAndReawakeningCannotReplay() {
        var ledger = registered();
        assertEquals(Result.APPLIED, ledger.apply(id, new Event(1, EventKind.TRAINING, 100)));
        assertEquals(Result.APPLIED, ledger.apply(id, new Event(2, EventKind.TRAINING, 100)));
        assertEquals(Result.APPLIED, ledger.apply(id, new Event(3, EventKind.REAWAKENING, 0)));
        assertEquals(Result.STALE, ledger.apply(id, new Event(3, EventKind.REAWAKENING, 0)));
        var growth = ledger.privateEntry(id).orElseThrow().growth();
        assertEquals(C, growth.currentRank());
        assertEquals(B, growth.unlockedCeiling());
        assertEquals(X, growth.potentialCeiling());
        assertEquals(0, growth.trainingProgress());
    }

    @Test void rejectedEventsDoNotConsumeSequenceOrCreateHunters() {
        var ledger = registered();
        assertEquals(Result.UNKNOWN_HUNTER, ledger.apply(UUID.randomUUID(), new Event(1, EventKind.TRAINING, 10)));
        assertEquals(Result.AWARD_LIMIT_EXCEEDED, ledger.apply(id, new Event(1, EventKind.TRAINING, 101)));
        assertEquals(0, ledger.privateEntry(id).orElseThrow().lastSequence());
        assertEquals(Result.APPLIED, ledger.apply(id, new Event(1, EventKind.TRAINING, 10)));
        assertEquals(1, ledger.snapshot().size());
        assertThrows(IllegalArgumentException.class, () -> new Event(1, EventKind.REAWAKENING, 1));
        assertThrows(IllegalArgumentException.class, () -> new Event(0, EventKind.TRAINING, 10));
    }

    @Test void curveCopiesInputAndRestoredSnapshotIsImmutable() {
        var thresholds = new EnumMap<HumanRank, Long>(HumanRank.class);
        for (var rank : HumanRank.values()) if (rank != X) thresholds.put(rank, 10L);
        var curve = new Curve("custom", thresholds, 100);
        thresholds.put(E, 1L);
        assertEquals(10L, curve.threshold(E));
        assertThrows(UnsupportedOperationException.class, () -> curve.thresholds().put(E, 1L));
        var ledger = registered();
        assertThrows(UnsupportedOperationException.class, () -> ledger.snapshot().clear());
        assertThrows(IllegalArgumentException.class, () -> NpcGrowthLedger.restore(List.of(ledger.snapshot().getFirst(), ledger.snapshot().getFirst())));
        assertThrows(IllegalArgumentException.class, () -> new Curve("bad", java.util.Map.of(E, 10L), 100));
    }

    @Test void sequenceCannotWrapAtLongMaximum() {
        var e = registered().privateEntry(id).orElseThrow();
        var ledger = NpcGrowthLedger.restore(List.of(new NpcGrowthLedger.Entry(id, e.growth(), e.curve(), Long.MAX_VALUE - 1)));
        assertEquals(Result.APPLIED, ledger.apply(id, new Event(Long.MAX_VALUE, EventKind.TRAINING, 1)));
        assertEquals(Result.STALE, ledger.apply(id, new Event(Long.MAX_VALUE, EventKind.TRAINING, 1)));
        assertThrows(IllegalArgumentException.class, () -> new Event(Long.MIN_VALUE, EventKind.TRAINING, 1));
    }
}
