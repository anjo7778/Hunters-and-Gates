package com.huntersandgates.tournament;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.tournament.TournamentState.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AnnualTournamentScheduleTest {
    private static final UUID VENUE = new UUID(7, 1), EPOCH = new UUID(8, 1);
    private static final Arena ARENA = new Arena("minecraft:overworld", 100, 70, 100, 12);
    private static final Rules RULES = new Rules(Kind.NATIONAL, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL, Rank.B, 0, 8, 2400, 400);
    private static final long MAY_31 = 150, JUNE_1 = 151;

    @Test void untouchedTournamentSerializationRemainsSchemaOneWithoutAnnualAdoption() {
        var state = venue(); String original = TournamentCodec.write(state);
        assertEquals(1, JsonParser.parseString(original).getAsJsonObject().get("schema").getAsInt());
        assertFalse(original.contains("annualSchedules")); assertTrue(state.annualSchedules().isEmpty());
        assertEquals(original, TournamentCodec.write(TournamentCodec.read(original)));
    }

    @Test void liveAnnualDateRetainsItsWholeAdmissionWindowWithoutInventingAnEvent() {
        var state = configured(MAY_31);
        assertNull(state.createAnnual(VENUE, 713, 1));
        assertTrue(state.observeAnnual(VENUE, EPOCH, JUNE_1, 0, null));
        assertEquals(1, state.annualSchedule(VENUE).eligibleYear());
        for (var blocker : new AnnualTournamentSchedule.Notice[]{AnnualTournamentSchedule.Notice.VENUE_UNAVAILABLE,
                AnnualTournamentSchedule.Notice.NO_OBSERVER, AnnualTournamentSchedule.Notice.NO_ELIGIBLE_ENTRANTS}) {
            assertTrue(state.blockAnnual(VENUE, blocker));
            String before = TournamentCodec.write(state);
            assertFalse(state.observeAnnual(VENUE, EPOCH, JUNE_1, 0, null));
            assertFalse(state.blockAnnual(VENUE, blocker));
            assertEquals(before, TournamentCodec.write(state));
            assertEquals(1, state.annualSchedule(VENUE).eligibleYear());
            assertTrue(state.events().isEmpty()); assertTrue(state.standings().isEmpty());
        }
    }

    @Test void originalEventAndConsumedOccurrenceShareOneSavedRevision() {
        var state = due(); long revision = state.revision();
        Event event = state.createAnnual(VENUE, 713, 17);
        assertNotNull(event); assertEquals(revision + 1, state.revision());
        assertEquals(AnnualTournamentSchedule.occurrenceId(EPOCH, VENUE, 1), event.id());
        assertEquals(713, event.createdCycle()); assertEquals(713 / 90, event.season(), "Existing native standings seasons are unchanged");
        assertEquals(Status.ENROLLMENT, event.status()); assertEquals(0, event.prizePool()); assertNull(event.sponsor());
        assertTrue(event.entrants().isEmpty()); assertTrue(event.matches().isEmpty()); assertNull(event.champion());
        assertTrue(state.standings().isEmpty()); assertTrue(state.guildStandings().isEmpty());
        var receipt = state.annualSchedule(VENUE).receipt();
        assertEquals(event.id(), receipt.event()); assertEquals(event.createdCycle(), receipt.nativeCycle());
        assertEquals(EPOCH, receipt.epoch()); assertEquals(JUNE_1, receipt.civilDay()); assertEquals(1, receipt.year());
        var restored = TournamentCodec.read(TournamentCodec.write(state));
        assertEquals(receipt, restored.annualSchedule(VENUE).receipt()); assertEquals(event, restored.event(event.id()));
        String original = TournamentCodec.write(restored);
        assertNull(restored.createAnnual(VENUE, 713, 18)); assertFalse(restored.observeAnnual(VENUE, EPOCH, JUNE_1, 0, null));
        assertEquals(original, TournamentCodec.write(restored));
    }

    @Test void originalVenueOccupancyCanClearLaterOnTheSameDate() {
        var state = due(); UUID occupying = new UUID(9, 1);
        assertNotNull(state.create(occupying, "Existing real event", RULES, ARENA, 30, 3, 0));
        assertNull(state.createAnnual(VENUE, 30, 4));
        assertEquals(1, state.annualSchedule(VENUE).eligibleYear()); assertNull(state.annualSchedule(VENUE).receipt());
        assertTrue(state.cancel(occupying, 1));
        assertNotNull(state.createAnnual(VENUE, 30, 4));
        assertEquals(2, state.events().size());
    }

    @Test void dateExpiryConsumesOnlyTheMissedWindowAndNeverBackfillsOnRewind() {
        var state = due(); state.blockAnnual(VENUE, AnnualTournamentSchedule.Notice.VENUE_UNAVAILABLE);
        state.observeAnnual(VENUE, EPOCH, JUNE_1 + 1, 0, null);
        var annual = state.annualSchedule(VENUE);
        assertEquals(0, annual.eligibleYear()); assertEquals(1, annual.throughYear());
        assertEquals(AnnualTournamentSchedule.Notice.MISSED_DATE, annual.notice()); assertNull(annual.receipt());
        state.observeAnnual(VENUE, EPOCH, JUNE_1, 0, null);
        assertEquals(AnnualTournamentSchedule.Notice.CLOCK_CHANGED, state.annualSchedule(VENUE).notice());
        assertNull(state.createAnnual(VENUE, 60, 1)); assertTrue(state.events().isEmpty());
    }

    @Test void initialConfigurationAndGenuineReloadDoNotOpenTheCurrentOrPastOccurrence() {
        for (long date : new long[]{JUNE_1, JUNE_1 + 90, JUNE_1 + 365}) {
            var state = configured(date); assertNull(state.createAnnual(VENUE, 30, 1));
            assertEquals(date / 365 + 1, state.annualSchedule(VENUE).throughYear());
        }
        var pending = TournamentCodec.read(TournamentCodec.write(due()));
        assertEquals(1, pending.annualSchedule(VENUE).eligibleYear(), "Serialized pending admission is not a fake event");
        pending.observeAnnual(VENUE, EPOCH, JUNE_1, 0, AnnualTournamentSchedule.Notice.RELOADED);
        assertEquals(AnnualTournamentSchedule.Notice.RELOADED, pending.annualSchedule(VENUE).notice());
        assertEquals(1, pending.annualSchedule(VENUE).throughYear()); assertNull(pending.createAnnual(VENUE, 30, 1));
    }

    @Test void offlineJumpClockDiscontinuityAndCountryOffsetChangeSetExplicitProspectiveBaselines() {
        var state = configured(MAY_31);
        state.observeAnnual(VENUE, EPOCH, JUNE_1, 0, AnnualTournamentSchedule.Notice.CLOCK_CHANGED);
        assertNull(state.createAnnual(VENUE, 30, 1));
        assertEquals(AnnualTournamentSchedule.Notice.CLOCK_CHANGED, state.annualSchedule(VENUE).notice());
        state = configured(MAY_31); state.observeAnnual(VENUE, EPOCH, JUNE_1 + 365 * 5, 0, null);
        assertEquals(6, state.annualSchedule(VENUE).throughYear()); assertTrue(state.events().isEmpty());
        state = configured(MAY_31); state.observeAnnual(VENUE, EPOCH, JUNE_1, 60, null);
        assertEquals(AnnualTournamentSchedule.Notice.OFFSET_CHANGED, state.annualSchedule(VENUE).notice());
        assertNull(state.createAnnual(VENUE, 30, 1));
        state = due(); state.observeAnnual(VENUE, new UUID(8, 2), JUNE_1, 0, null);
        assertEquals(EPOCH, state.annualSchedule(VENUE).epoch()); assertNull(state.createAnnual(VENUE, 30, 1));
    }

    @Test void aFutureAnnualDateCreatesADistinctOriginalOccurrenceWithoutRewritingNativeHistory() {
        var state = due(); var first = state.createAnnual(VENUE, 713, 17);
        state.cancel(first.id(), 1);
        state.observeAnnual(VENUE, EPOCH, MAY_31 + 365, 0, AnnualTournamentSchedule.Notice.RELOADED);
        state.observeAnnual(VENUE, EPOCH, JUNE_1 + 365, 0, null);
        var second = state.createAnnual(VENUE, 715, 19);
        assertNotNull(second); assertNotEquals(first.id(), second.id()); assertEquals(715, second.createdCycle());
        assertEquals(713, state.event(first.id()).createdCycle()); assertEquals(713 / 90, state.event(first.id()).season());
        assertEquals(2, state.annualSchedule(VENUE).receipt().year());
        assertEquals(TournamentCodec.write(state), TournamentCodec.write(TournamentCodec.read(TournamentCodec.write(state))));
    }

    @Test void disableAndReconfigureRetainOccurrenceHistoryWithoutDuplicatingTheCurrentYear() {
        var state = due(); var event = state.createAnnual(VENUE, 40, 1); var receipt = state.annualSchedule(VENUE).receipt();
        assertTrue(state.disableAnnual(VENUE)); assertEquals(receipt, state.annualSchedule(VENUE).receipt());
        state.cancel(event.id(), 1);
        state.configureAnnual(VENUE, 6, 2, RULES, EPOCH, 0, JUNE_1);
        state.observeAnnual(VENUE, EPOCH, JUNE_1 + 1, 0, null);
        assertNull(state.createAnnual(VENUE, 41, 2)); assertEquals(receipt, state.annualSchedule(VENUE).receipt());
        assertEquals(1, state.events().size());
    }

    @Test void annualRegistrationRetainsOriginalFiniteSponsorEscrowAndRefundRules() {
        var state = due(); var event = state.createAnnual(VENUE, 40, 1); UUID sponsor = new UUID(9, 4);
        assertEquals(0, state.prizeEntitlement(event.id(), sponsor));
        assertTrue(state.fund(event.id(), sponsor, 125), "The caller still owes the real native wallet debit");
        assertFalse(state.fund(event.id(), new UUID(9, 5), 100));
        state.cancel(event.id(), 1); state = TournamentCodec.read(TournamentCodec.write(state));
        assertEquals(125, state.claimRefund(event.id(), sponsor));
        assertEquals(0, TournamentCodec.read(TournamentCodec.write(state)).claimRefund(event.id(), sponsor));
        assertEquals(event.id(), state.annualSchedule(VENUE).receipt().event());
    }

    @Test void invalidDatesUnsupportedCalendarAndForgedReceiptLinksFailClosed() {
        var state = venue();
        for (int[] date : new int[][]{{2, 29}, {4, 31}, {0, 1}, {13, 1}})
            assertThrows(IllegalArgumentException.class, () -> state.configureAnnual(VENUE, date[0], date[1], RULES, EPOCH, 0, 0));
        var configured = due(); configured.createAnnual(VENUE, 50, 1);
        for (String field : new String[]{"calendarVersion", "throughYear", "extra"}) {
            var root = json(configured); var annual = root.getAsJsonArray("annualSchedules").get(0).getAsJsonObject();
            if (field.equals("calendarVersion")) annual.addProperty(field, 2);
            else if (field.equals("throughYear")) annual.addProperty(field, 0);
            else annual.addProperty(field, true);
            assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(root.toString()));
        }
        var root = json(configured); root.getAsJsonArray("annualSchedules").get(0).getAsJsonObject().getAsJsonObject("receipt").addProperty("nativeCycle", 51);
        String badCycle = root.toString(); assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(badCycle));
        root = json(configured); root.getAsJsonArray("annualSchedules").get(0).getAsJsonObject().addProperty("eligibleYear", "0");
        String badType = root.toString(); assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(badType));
    }

    @Test void exhaustedNativeRevisionCannotPartiallyCreateAnOccurrence() {
        var root = json(due()); root.addProperty("revision", Long.MAX_VALUE);
        var state = TournamentCodec.read(root.toString()); String original = TournamentCodec.write(state);
        assertNull(state.createAnnual(VENUE, 30, 1)); assertFalse(state.blockAnnual(VENUE, AnnualTournamentSchedule.Notice.NO_OBSERVER));
        assertEquals(original, TournamentCodec.write(state));
    }

    private static TournamentState venue() {
        var state = new TournamentState(); assertTrue(state.registerArena(new ArenaSite(VENUE, "Original venue", ARENA))); return state;
    }
    private static TournamentState configured(long localDay) {
        var state = venue(); assertTrue(state.configureAnnual(VENUE, 6, 1, RULES, EPOCH, 0, localDay)); return state;
    }
    private static TournamentState due() {
        var state = configured(MAY_31); state.observeAnnual(VENUE, EPOCH, JUNE_1, 0, null); return state;
    }
    private static JsonObject json(TournamentState state) { return JsonParser.parseString(TournamentCodec.write(state)).getAsJsonObject(); }
}
