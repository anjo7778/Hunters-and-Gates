package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarJournalTest {
    private static final Instant STOP = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID JOURNAL = new UUID(5, 6), EPOCH = new UUID(7, 8);
    private static final LivingTimeSettings CLOCK = LivingTimeSettings.defaults().withEnabled(true);
    private static final CalendarPosition POINT = CalendarPosition.fromNativeDayTime(18_000).advance(1, CLOCK);
    private static final OfflineProgressionPolicy POLICY = new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, BigDecimal.ONE);

    private static OfflineCalendarJournal empty() { return OfflineCalendarJournal.empty(42, JOURNAL); }
    private static OfflineCalendarJournal begin(OfflineCalendarJournal journal, Instant stop) {
        return journal.begin(stop, EPOCH, 3, POINT, CLOCK, POLICY);
    }
    private static OfflineCalendarJournal stopped() { return begin(empty(), STOP); }
    private static OfflineCalendarJournal pending() {
        var state = stopped(); return state.observe(state.departure().operationId(), STOP.plusSeconds(86_400));
    }
    private static CompoundTag encode(OfflineCalendarJournal state) {
        return OfflineCalendarJournalSavedData.create(state).save(new CompoundTag(), null);
    }
    private static OfflineCalendarJournalSavedData reopen(OfflineCalendarJournal state) {
        return OfflineCalendarJournalSavedData.load(encode(state), null);
    }

    @Test void pendingReceiptSurvivesReloadWithExactFirstObservationAndFrozenPolicy() {
        var original = pending();
        var loaded = reopen(original);
        assertTrue(loaded.healthy(42)); assertFalse(loaded.healthy(43)); assertFalse(loaded.isDirty());
        assertEquals(original, loaded.state());
        assertEquals(original.proposal(), loaded.state().proposal());
        assertEquals(126_000, loaded.state().proposal().admittedNativeTicks());
        assertEquals(1_728_000 - 126_000, loaded.state().proposal().excludedNativeTicks());
        assertEquals(encode(original), loaded.save(new CompoundTag(), null));
        loaded.observe(loaded.state(), original.departure().operationId(), STOP.plusSeconds(999_999));
        assertEquals(original, loaded.state()); assertFalse(loaded.isDirty());
    }

    @Test void outstandingDepartureAndPendingIntervalCannotBeReplaced() {
        assertThrows(IllegalStateException.class, () -> begin(stopped(), STOP.plusSeconds(1)));
        assertThrows(IllegalStateException.class, () -> begin(pending(), STOP.plusSeconds(999_999)));
        assertThrows(IllegalArgumentException.class, () -> pending().observe(new UUID(1, 2), STOP));
    }

    @Test void discardSealsTheEntireObservedIntervalAndDoesNotClaimCompletion() {
        var original = pending();
        var dropped = original.discard(original.departure().operationId());
        assertEquals(OfflineCalendarJournal.Status.DISCARDED, dropped.status());
        assertEquals(original.firstReturn(), dropped.sealedThrough());
        assertEquals(original.proposal(), dropped.proposal());
        assertEquals(dropped, reopen(dropped).state());
        assertSame(dropped, dropped.discard(original.departure().operationId()));
        assertThrows(IllegalArgumentException.class, () -> begin(dropped, STOP.plusSeconds(3_600)));
        var next = begin(dropped, dropped.sealedThrough().plusSeconds(1));
        assertEquals(2, next.sequence()); assertNotEquals(original.departure().operationId(), next.departure().operationId());
        assertThrows(IllegalArgumentException.class, () -> next.observe(original.departure().operationId(), STOP.plusSeconds(90_000)));
    }

    @Test void defaultDisabledIntervalExcludesEverythingAndCannotBeBackfilled() {
        var state = empty().begin(STOP, null, 0, POINT, LivingTimeSettings.defaults(), OfflineProgressionPolicy.disabled());
        var returned = state.observe(state.departure().operationId(), STOP.plusSeconds(31_536_000));
        assertEquals(OfflineCalendarJournal.Status.EXCLUDED, returned.status());
        assertEquals(0, returned.proposal().admittedNativeTicks());
        assertEquals(returned, reopen(returned).state());
        assertThrows(IllegalArgumentException.class, () -> begin(returned, STOP.plusSeconds(1)));
    }

    @Test void backwardHostClockSealsWithoutReinterpretingLaterReturn() {
        var state = stopped();
        var result = state.observe(state.departure().operationId(), STOP.minusSeconds(1));
        assertEquals(OfflineCalendarJournal.Status.REJECTED_CLOCK, result.status());
        assertNull(result.proposal()); assertEquals(STOP, result.sealedThrough());
        assertSame(result, result.observe(state.departure().operationId(), STOP.plusSeconds(90_000)));
        assertEquals(result, reopen(result).state());
        assertThrows(IllegalArgumentException.class, () -> begin(result, STOP.minusSeconds(1)));
    }

    @Test void allUnobservedAndEmptyStatesRoundTripWithoutRunningSimulation() {
        for (var state : new OfflineCalendarJournal[]{empty(), stopped()}) {
            var loaded = reopen(state);
            assertTrue(loaded.healthy()); assertNull(loaded.state().proposal()); assertEquals(state, loaded.state());
        }
    }

    @Test void staleSnapshotsCannotModifyJournal() {
        var data = OfflineCalendarJournalSavedData.create(empty());
        var before = data.state(); data.begin(before, STOP, EPOCH, 3, POINT, CLOCK, POLICY);
        var stop = data.state();
        assertThrows(IllegalStateException.class, () -> data.begin(before, STOP, EPOCH, 3, POINT, CLOCK, POLICY));
        data.observe(stop, stop.departure().operationId(), STOP.plusSeconds(86_400));
        assertThrows(IllegalStateException.class, () -> data.observe(stop, stop.departure().operationId(), STOP));
        assertTrue(data.isDirty());
    }

    @Test void unknownAndTamperedSavedRecordsAreQuarantinedVerbatim() {
        for (int kind = 0; kind < 10; kind++) {
            var tag = encode(pending());
            switch (kind) {
                case 0 -> tag.putInt("schema", 2);
                case 1 -> tag.putString("future", "unknown");
                case 2 -> tag.getCompound("proposal").putLong("admitted_ticks", 999);
                case 3 -> tag.getCompound("departure").putString("operation", new UUID(1, 2).toString());
                case 4 -> tag.getCompound("departure").getCompound("position").putString("numerator", "0001");
                case 5 -> tag.putString("first_return", "not an instant");
                case 6 -> tag.putString("status", "COMPLETED");
                case 7 -> tag.remove("departure");
                case 8 -> tag.remove("first_return");
                case 9 -> tag.getCompound("departure").putString("cap", "10000000000000");
                default -> throw new AssertionError();
            }
            var original = tag.copy(); var loaded = OfflineCalendarJournalSavedData.load(tag, null);
            assertFalse(loaded.healthy()); assertFalse(loaded.isDirty());
            assertThrows(IllegalStateException.class, loaded::state);
            tag.putString("external_mutation", "not part of the original");
            assertEquals(original, loaded.save(new CompoundTag(), null));
        }
        assertThrows(IllegalStateException.class, () -> OfflineCalendarJournalSavedData.unreadableFile().save(new CompoundTag(), null));
    }

    @Test void unsupportedRangeIsSealedRatherThanRetried() {
        var point = new CalendarPosition(CalendarPosition.MAX_SOLAR_DAY, CalendarPhase.SUNRISE,
                java.math.BigInteger.ZERO, java.math.BigInteger.ONE);
        var stop = empty().begin(STOP, EPOCH, 3, point, CLOCK, POLICY);
        var result = stop.observe(stop.departure().operationId(), STOP.plusSeconds(10_000));
        assertEquals(OfflineCalendarJournal.Status.REJECTED_RANGE, result.status());
        assertEquals(result.firstReturn(), result.sealedThrough());
        assertEquals(result, reopen(result).state());
    }
}
