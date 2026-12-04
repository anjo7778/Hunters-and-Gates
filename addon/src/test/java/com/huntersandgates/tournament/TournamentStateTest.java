package com.huntersandgates.tournament;

import com.google.gson.JsonParser;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.tournament.TournamentState.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TournamentStateTest {
    private static final UUID EVENT = id(100), SPONSOR = id(900);
    private static final Arena ARENA = new Arena("minecraft:overworld", 100, 70, 100, 12);

    @Test void genuineNewcomersAndStrongSuppressedEntrantsHaveDifferentAdmission() {
        var state = state(); var newcomer = create(state, EVENT, rules(Kind.NATIONAL, Division.NEWCOMER, Format.INDIVIDUAL), 0);
        assertNotNull(newcomer);
        assertFalse(state.enroll(EVENT, entrant(1, Rank.GOD, true, null)), "A suppressed God is not a genuine newcomer");
        assertFalse(state.enroll(EVENT, entrant(2, Rank.E, false, null)), "Being under the cap does not erase experience");
        assertFalse(state.enroll(EVENT, new Entrant(id(3), true, "Unlicensed", 0, null, Rank.E, Rank.E, true, false)));
        assertTrue(state.enroll(EVENT, entrant(4, Rank.E, true, null)), "Guild membership is not required");
        assertTrue(state.cancel(EVENT, 1));
        UUID open = id(101); assertNotNull(create(state, open, rules(Kind.NATIONAL, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL), 1));
        assertTrue(state.enroll(open, entrant(1, Rank.GOD, false, null)));
        assertThrows(IllegalArgumentException.class, () -> new Entrant(id(8), false, "Impossible NPC", 0, null, Rank.GOD, Rank.S, false, true));
    }

    @Test void nationalInternationalAndGuildEligibilityUseSnapshots() {
        var state = state(); create(state, EVENT, rules(Kind.NATIONAL, Division.OPEN_SUPPRESSED, Format.GUILD), 0);
        assertFalse(state.enroll(EVENT, entrant(1, Rank.E, false, null)));
        assertTrue(state.enroll(EVENT, entrant(1, Rank.E, false, id(500))));
        assertFalse(state.enroll(EVENT, entrant(2, Rank.E, false, id(500))), "Only one representative per guild");
        assertFalse(state.enroll(EVENT, new Entrant(id(3), true, "Foreign", 1, id(501), Rank.S, Rank.S, false, true)));
        state.cancel(EVENT, 1); UUID international = id(102);
        create(state, international, rules(Kind.INTERNATIONAL, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL), 1);
        assertTrue(state.enroll(international, new Entrant(id(3), true, "Foreign", 1, null, Rank.S, Rank.S, false, true)));
    }

    @Test void admissionPreviewDoesNotMutateOrReserveTheLastPlaces() {
        var state = state();
        create(state, EVENT, new Rules(Kind.NATIONAL, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL, Rank.E, 0, 2, 1200, 100), 0);
        var candidate = entrant(1, Rank.E, true, null);
        String before = TournamentCodec.write(state);
        for (int i = 0; i < 8; i++) assertTrue(state.canEnroll(EVENT, candidate));
        assertFalse(state.canEnroll(id(999), candidate)); assertFalse(state.canEnroll(EVENT, null));
        assertEquals(before, TournamentCodec.write(state), "Repeated previews cannot reserve a slot or advance the revision");
        assertTrue(state.enroll(EVENT, entrant(2, Rank.E, true, null)));
        assertTrue(state.enroll(EVENT, entrant(3, Rank.E, true, null)));
        before = TournamentCodec.write(state);
        assertFalse(state.canEnroll(EVENT, candidate)); assertFalse(state.enroll(EVENT, candidate));
        assertEquals(before, TournamentCodec.write(state), "An earlier preview never bypasses the current capacity");
        assertTrue(state.start(EVENT, 10)); assertFalse(state.canEnroll(EVENT, candidate));
        assertTrue(state.cancel(EVENT, 11)); assertFalse(state.canEnroll(EVENT, candidate));
    }

    @Test void admissionPreviewRetainsRealNewcomerCountryGuildAndCommitmentRules() {
        var state = state(); create(state, EVENT, rules(Kind.NATIONAL, Division.NEWCOMER, Format.GUILD), 0);
        var guild = id(500); var candidate = entrant(1, Rank.E, true, guild);
        String before = TournamentCodec.write(state);
        assertTrue(state.canEnroll(EVENT, candidate));
        assertFalse(state.canEnroll(EVENT, entrant(2, Rank.S, true, id(501))));
        assertFalse(state.canEnroll(EVENT, entrant(2, Rank.E, false, id(501))));
        assertFalse(state.canEnroll(EVENT, entrant(2, Rank.E, true, null)));
        assertFalse(state.canEnroll(EVENT, new Entrant(id(2), true, "Foreign", 1, id(501), Rank.E, Rank.E, true, true)));
        assertFalse(state.canEnroll(EVENT, new Entrant(id(2), true, "Unlicensed", 0, id(501), Rank.E, Rank.E, true, false)));
        assertFalse(state.canEnroll(EVENT, new Entrant(id(2), true, "Registered veteran", 0, id(501), Rank.E, Rank.S, true, true)));
        assertEquals(before, TournamentCodec.write(state));
        assertTrue(state.enroll(EVENT, candidate));
        assertFalse(state.canEnroll(EVENT, candidate));
        assertFalse(state.canEnroll(EVENT, entrant(2, Rank.E, true, guild)), "A guild cannot gain a second representative");
        var other = new Arena("minecraft:overworld", 400, 70, 100, 12);
        assertTrue(state.registerArena(new ArenaSite(id(701), "Other arena", other)));
        assertNotNull(state.create(id(101), "Other event", open(), other, 0, 33, 0));
        assertFalse(state.canEnroll(id(101), candidate), "A different event cannot take an already committed identity");
    }

    @Test void admissionPreviewAndEnrollmentRejectPausedOrExhaustedRecordsWithoutMutation() {
        var state = state(); create(state, EVENT, open(), 0); var candidate = entrant(1, Rank.E, true, null);
        state.configure(false, 7); String before = TournamentCodec.write(state);
        assertFalse(state.canEnroll(EVENT, candidate)); assertFalse(state.enroll(EVENT, candidate));
        assertEquals(before, TournamentCodec.write(state));
        state.configure(true, 7); assertTrue(state.canEnroll(EVENT, candidate));
        var json = JsonParser.parseString(TournamentCodec.write(state)).getAsJsonObject();
        json.addProperty("revision", Long.MAX_VALUE);
        var exhausted = TournamentCodec.read(json.toString()); before = TournamentCodec.write(exhausted);
        assertFalse(exhausted.canEnroll(EVENT, candidate)); assertFalse(exhausted.enroll(EVENT, candidate));
        assertEquals(before, TournamentCodec.write(exhausted));
    }

    @Test void bracketSeedIsIndependentOfEnrollmentOrderAndEverySizeCompletes() {
        for (int size = 2; size <= TournamentState.MAX_ENTRANTS; size++) {
            var first = state(); var second = state(); create(first, EVENT, open(), 0); create(second, EVENT, open(), 0);
            var entries = new ArrayList<Entrant>(); for (int i = 1; i <= size; i++) entries.add(entrant(i, Rank.E, true, null));
            for (var entry : entries) assertTrue(first.enroll(EVENT, entry)); Collections.reverse(entries);
            for (var entry : entries) assertTrue(second.enroll(EVENT, entry));
            assertTrue(first.start(EVENT, 10)); assertTrue(second.start(EVENT, 10)); assertEquals(first.event(EVENT).matches(), second.event(EVENT).matches());
            assertEquals(Integer.highestOneBit(size - 1) * 2 - size, first.event(EVENT).matches().stream().filter(m -> m.outcome() == Outcome.BYE).count());
            long tick = 11; int bouts = 0;
            while (first.activeMatch(EVENT) != null) {
                Match match = first.activeMatch(EVENT); assertTrue(first.resolve(EVENT, match.id(), match.first(), Outcome.KNOCKOUT, tick++)); bouts++;
                first = roundTrip(first);
            }
            assertEquals(size - 1, bouts); assertEquals(Status.FINISHED, first.event(EVENT).status());
            assertEquals(size - 1, first.standings().stream().mapToLong(Standing::wins).sum());
            assertEquals((size - 1) * 2L, first.standings().stream().mapToLong(Standing::matches).sum());
            assertEquals(1, first.standings().stream().mapToLong(Standing::titles).sum());
        }
    }

    @Test void singleActiveEntryArenaOccupancyAndRoundOrderAreEnforced() {
        var state = state(); create(state, EVENT, open(), 0);
        assertNull(create(state, id(101), open(), 0), "One physical arena cannot host simultaneous brackets");
        Arena alternate = new Arena("minecraft:overworld", 300, 70, 100, 12);
        assertTrue(state.registerArena(new ArenaSite(id(701), "Second arena", alternate)));
        assertNotNull(state.create(id(101), "Second Cup", open(), alternate, 0, 99, 0));
        assertTrue(state.enroll(EVENT, entrant(1, Rank.S, false, null)));
        assertFalse(state.enroll(id(101), entrant(1, Rank.S, false, null)));
        for (int i = 2; i <= 4; i++) state.enroll(EVENT, entrant(i, Rank.E, false, null));
        assertTrue(state.start(EVENT, 20)); Match later = state.event(EVENT).matches().getLast();
        assertFalse(state.resolve(EVENT, later.id(), later.first(), Outcome.SURRENDER, 21));
        Match first = state.activeMatch(EVENT); assertTrue(state.resolve(EVENT, first.id(), first.first(), Outcome.SURRENDER, 21));
        assertFalse(state.resolve(EVENT, first.id(), first.first(), Outcome.SURRENDER, 22), "A result cannot be counted twice");
        assertFalse(state.withdraw(EVENT, later.first()));
    }

    @Test void unplayedDisqualificationsAndByesCannotCreateChampionsRewardsOrStandings() {
        var state = funded(3); assertTrue(state.start(EVENT, 1));
        Match match = state.activeMatch(EVENT); assertTrue(state.resolve(EVENT, match.id(), null, Outcome.DISQUALIFICATION, 2, false));
        assertEquals(Status.FINISHED, state.event(EVENT).status());
        assertNotNull(state.event(EVENT).champion(), "The seed receiving the bye advances, but has not earned a title");
        assertTrue(state.standings().isEmpty()); assertEquals(0, state.prizeEntitlement(EVENT, state.event(EVENT).champion()));
        assertEquals(500, state.refundEntitlement(EVENT, SPONSOR)); assertEquals(500, state.claimRefund(EVENT, SPONSOR));
        assertEquals(0, roundTrip(state).claimRefund(EVENT, SPONSOR));
    }

    @Test void allDrawnBoutsFinishWithoutInventingAWinner() {
        var state = funded(4); state.start(EVENT, 1); long tick = 2;
        while (state.activeMatch(EVENT) != null) {
            var match = state.activeMatch(EVENT); state.resolve(EVENT, match.id(), null, Outcome.TIMEOUT, tick++);
        }
        assertNull(state.event(EVENT).champion()); assertEquals(Status.FINISHED, state.event(EVENT).status());
        assertEquals(0, state.standings().stream().mapToLong(Standing::wins).sum());
        assertEquals(4, state.standings().stream().mapToLong(Standing::matches).sum());
        assertEquals(500, state.claimRefund(EVENT, SPONSOR)); roundTrip(state);
    }

    @Test void surrenderAndRingoutBeforeEngagementConcludeWithoutInflatingCompetitionResults() {
        for (Outcome outcome : List.of(Outcome.SURRENDER, Outcome.RING_OUT)) {
            var state = funded(2); state.start(EVENT, 1); var match = state.activeMatch(EVENT);
            assertTrue(state.resolve(EVENT, match.id(), match.first(), outcome, 2, false));
            state = roundTrip(state); assertEquals(Status.FINISHED, state.event(EVENT).status());
            assertTrue(state.standings().isEmpty()); assertEquals(0, state.prizeEntitlement(EVENT, match.first()));
            assertEquals(500, state.refundEntitlement(EVENT, SPONSOR));
        }
    }

    @Test void sponsorEscrowHasExactlyOneLegitimatePayoutAndSurvivesReopening() {
        var state = funded(2); assertFalse(state.fund(EVENT, id(901), 50)); assertFalse(state.fund(EVENT, SPONSOR, Long.MAX_VALUE));
        assertFalse(state.fund(EVENT, SPONSOR, 0)); assertTrue(state.start(EVENT, 10)); assertFalse(state.fund(EVENT, SPONSOR, 1));
        var match = state.activeMatch(EVENT); assertTrue(state.resolve(EVENT, match.id(), match.first(), Outcome.RING_OUT, 11));
        UUID winner = state.event(EVENT).champion(), loser = match.second(); state = roundTrip(state);
        assertEquals(0, state.claimPrize(EVENT, loser)); assertEquals(0, state.claimRefund(EVENT, SPONSOR));
        assertEquals(500, state.claimPrize(EVENT, winner)); assertEquals(0, roundTrip(state).claimPrize(EVENT, winner));
        assertFalse(state.cancel(EVENT, 12)); assertEquals(1, state.standing(winner).titles());
    }

    @Test void cancellationKeepsObservedResultsAndRefundsSponsorWithoutReplayingWins() {
        var state = funded(4); state.start(EVENT, 20); var match = state.activeMatch(EVENT);
        state.resolve(EVENT, match.id(), match.first(), Outcome.KNOCKOUT, 25); long before = state.standing(match.first()).wins();
        assertFalse(state.cancel(EVENT, 24)); assertTrue(state.cancel(EVENT, 26)); assertFalse(state.cancel(EVENT, 27));
        state = roundTrip(state); assertEquals(before, state.standing(match.first()).wins());
        assertEquals(0, state.standings().stream().mapToLong(Standing::titles).sum()); assertEquals(500, state.claimRefund(EVENT, SPONSOR));
        assertNull(state.activeEvent(match.first()));
    }

    @Test void trainingNeverInflatesOfficialResultsPrizesOrNewcomerHistory() {
        var state = state(); create(state, EVENT, rules(Kind.TRAINING, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL), 0);
        assertFalse(state.canFund(EVENT, SPONSOR, 100));
        state.enroll(EVENT, entrant(1, Rank.E, true, null)); state.enroll(EVENT, entrant(2, Rank.E, true, null)); state.start(EVENT, 1);
        var match = state.activeMatch(EVENT); state.resolve(EVENT, match.id(), match.first(), Outcome.KNOCKOUT, 2);
        assertTrue(state.standings().isEmpty()); assertEquals(0, state.claimPrize(EVENT, match.first()));
        UUID novice = id(102); create(state, novice, rules(Kind.NATIONAL, Division.NEWCOMER, Format.INDIVIDUAL), 1);
        assertTrue(state.enroll(novice, entrant(1, Rank.E, true, null))); roundTrip(state);
    }

    @Test void seasonRollsOverWithoutErasingCareerAndGuildWinsComeFromActualRepresentatives() {
        var state = state(); UUID guildA = id(500), guildB = id(501), champion = null;
        for (int eventIndex = 0; eventIndex < 3; eventIndex++) {
            UUID event = id(100 + eventIndex); create(state, event, rules(Kind.INTERNATIONAL, Division.OPEN_SUPPRESSED, Format.GUILD), eventIndex * 90L);
            state.enroll(event, entrant(1, Rank.E, true, guildA)); state.enroll(event, entrant(2, Rank.E, true, guildB)); state.start(event, 1);
            var match = state.activeMatch(event); champion = id(1); state.resolve(event, match.id(), champion, Outcome.KNOCKOUT, 2);
            state = roundTrip(state);
        }
        assertEquals(3, state.standing(champion).wins()); assertEquals(3, state.standing(champion).titles());
        assertEquals(2, state.standing(champion).season()); assertEquals(1, state.standing(champion).seasonWins());
        assertTrue(state.standing(champion).sponsorshipEligible());
        assertEquals(3, state.guildStandings().stream().filter(g -> g.guild().equals(guildA)).findFirst().orElseThrow().wins());
        UUID novice = id(104); create(state, novice, rules(Kind.NATIONAL, Division.NEWCOMER, Format.INDIVIDUAL), 270);
        assertFalse(state.enroll(novice, entrant(1, Rank.E, true, guildA)), "Season reset cannot make a veteran a newcomer");
    }

    @Test void scheduleUsesNativeDaysAndNeverCatchesUpClosedWorldTime() {
        var state = state(); assertTrue(state.offerDue(0)); assertTrue(state.recordOffer(0)); assertFalse(state.recordOffer(0));
        assertEquals(7, state.nextOfferCycle()); assertFalse(state.offerDue(6)); assertTrue(state.offerDue(7));
        assertTrue(state.recordOffer(10_000)); assertEquals(10_007, state.nextOfferCycle());
        state = roundTrip(state); assertFalse(state.offerDue(10_006)); assertTrue(state.configure(false, 5)); assertFalse(state.offerDue(20_000));
        assertThrows(IllegalArgumentException.class, () -> new TournamentState().configure(true, 0));
    }

    @Test void boundedEventHistoryCannotReplayEvictedEventOrDiscardUnclaimedEscrow() {
        var state = state(); create(state, EVENT, open(), 0); state.cancel(EVENT, 0);
        for (int i = 1; i <= TournamentState.MAX_EVENTS; i++) {
            UUID event = id(100 + i); assertNotNull(create(state, event, open(), i)); assertTrue(state.cancel(event, i));
        }
        assertEquals(TournamentState.MAX_EVENTS, state.events().size()); assertNull(state.event(EVENT));
        state = roundTrip(state); assertNull(create(state, EVENT, open(), 999), "Even changing the cycle cannot resurrect an issued event ID");
        assertNull(create(state, id(9999), open(), 0), "Compacted old cycles cannot be replayed");
        var escrow = funded(2); escrow.cancel(EVENT, 1);
        for (int i = 1; i <= TournamentState.MAX_EVENTS; i++) { UUID event = id(100 + i); create(escrow, event, open(), i); escrow.cancel(event, i); }
        assertNotNull(escrow.event(EVENT)); assertEquals(500, escrow.claimRefund(EVENT, SPONSOR));
    }

    @Test void malformedTypedFieldsDuplicateKeysFutureSchemaAndUnknownFieldsFailClosed() {
        String source = TournamentCodec.write(funded(2));
        for (String value : List.of("1.5", "\"7\"", "9223372036854775808", "1e-9999")) {
            var json = JsonParser.parseString(source).getAsJsonObject(); json.add("revision", JsonParser.parseString(value));
            assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(json.toString()));
        }
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(source.replaceFirst("\\{", "{\"schema\":1,")));
        var future = JsonParser.parseString(source).getAsJsonObject(); future.addProperty("schema", 2);
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(future.toString()));
        var unknown = JsonParser.parseString(source).getAsJsonObject(); unknown.addProperty("award", true);
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(unknown.toString()));
        var coercion = JsonParser.parseString(source).getAsJsonObject(); coercion.addProperty("enabled", "true");
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(coercion.toString()));
        var missing = JsonParser.parseString(source).getAsJsonObject(); missing.remove("issued");
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(missing.toString()));
    }

    @Test void forgedBracketsAwardsStandingsAndDuplicateIdentityAreRejected() {
        var state = funded(4); state.start(EVENT, 1); var match = state.activeMatch(EVENT); state.resolve(EVENT, match.id(), match.first(), Outcome.KNOCKOUT, 2);
        String source = TournamentCodec.write(state);
        var bracket = JsonParser.parseString(source).getAsJsonObject(); bracket.getAsJsonArray("events").get(0).getAsJsonObject().getAsJsonArray("matches").get(0).getAsJsonObject().addProperty("first", id(999).toString());
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(bracket.toString()));
        var award = JsonParser.parseString(source).getAsJsonObject(); award.getAsJsonArray("events").get(0).getAsJsonObject().addProperty("prizeClaimed", true);
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(award.toString()));
        var totals = JsonParser.parseString(source).getAsJsonObject(); totals.getAsJsonArray("standings").remove(0);
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(totals.toString()));
        var duplicates = JsonParser.parseString(source).getAsJsonObject(); duplicates.getAsJsonArray("events").add(duplicates.getAsJsonArray("events").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(duplicates.toString()));
        var unknownOutcome = JsonParser.parseString(source).getAsJsonObject();
        unknownOutcome.getAsJsonArray("events").get(0).getAsJsonObject().getAsJsonArray("matches").get(1).getAsJsonObject().addProperty("outcome", "FUTURE_RESULT");
        assertThrows(IllegalArgumentException.class, () -> TournamentCodec.read(unknownOutcome.toString()), "Unknown enum text cannot coerce into an unresolved match");
    }

    @Test void activeCheckpointRestoresWithoutResolvingOrRewardingMissingPhysicalRuntime() {
        var state = funded(4); state.start(EVENT, 10); String before = TournamentCodec.write(state); var restored = TournamentCodec.read(before);
        assertEquals(before, TournamentCodec.write(restored)); assertEquals(Status.RUNNING, restored.event(EVENT).status());
        assertTrue(restored.standings().isEmpty()); assertEquals(0, restored.claimPrize(EVENT, id(1)));
        assertTrue(restored.cancel(EVENT, 11)); assertEquals(500, restored.claimRefund(EVENT, SPONSOR));
    }

    @Test void overflowRejectsBeforeTournamentMutation() {
        var state = funded(2); state.start(EVENT, 1);
        var source = JsonParser.parseString(TournamentCodec.write(state)).getAsJsonObject(); source.addProperty("revision", Long.MAX_VALUE);
        var saturated = TournamentCodec.read(source.toString()); String before = TournamentCodec.write(saturated); Match match = saturated.activeMatch(EVENT);
        assertThrows(ArithmeticException.class, () -> saturated.resolve(EVENT, match.id(), match.first(), Outcome.KNOCKOUT, 2));
        assertEquals(before, TournamentCodec.write(saturated));
        assertThrows(ArithmeticException.class, () -> saturated.cancel(EVENT, 2));
        assertEquals(before, TournamentCodec.write(saturated));
    }

    private static TournamentState state() {
        var state = new TournamentState(); assertTrue(state.registerArena(new ArenaSite(id(700), "Association arena", ARENA))); return state;
    }
    private static TournamentState funded(int size) {
        var state = state(); create(state, EVENT, open(), 0); assertTrue(state.canFund(EVENT, SPONSOR, 500)); assertTrue(state.fund(EVENT, SPONSOR, 500));
        for (int i = 1; i <= size; i++) assertTrue(state.enroll(EVENT, entrant(i, Rank.E, true, null))); return state;
    }
    private static Event create(TournamentState state, UUID id, Rules rules, long cycle) { return state.create(id, "Association Cup", rules, ARENA, cycle, 72, 0); }
    private static Rules open() { return rules(Kind.NATIONAL, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL); }
    private static Rules rules(Kind kind, Division division, Format format) { return new Rules(kind, division, format, Rank.D, 0, 32, 1200, 100); }
    private static Entrant entrant(long number, Rank rank, boolean newcomer, UUID guild) { return new Entrant(id(number), true, "Hunter " + number, 0, guild, rank, rank, newcomer, true); }
    private static TournamentState roundTrip(TournamentState state) { return TournamentCodec.read(TournamentCodec.write(state)); }
    private static UUID id(long number) { return new UUID(73, number); }
}
