package com.huntersandgates.society.commerce;

import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.GuildPolitics;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.commerce.OrganizationsState.Branch;
import com.huntersandgates.society.commerce.OrganizationsState.Organization;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompetingRegionalOffersTest {
    private static final UUID FIRST = new UUID(22, 1), SECOND = new UUID(22, 2);
    private static final UUID APPLICANT = new UUID(22, 3), REGION = new UUID(22, 4);
    private static final GuildPolitics.Pair PAIR = new GuildPolitics.Pair(REGION, FIRST, SECOND);

    private static RegionalOffer issue(OrganizationsState state, UUID guild) {
        var org = new Organization(guild);
        var branch = new Branch(1, 6);
        branch.offer = new UUID(23, guild.getLeastSignificantBits());
        branch.lastWorkCycle = branch.lastOfferCycle = org.lastCycle = 7;
        org.branches.put(1, branch);
        state.organizations.put(guild, org);
        state.ownedOffers.add(branch.offerId());
        return new RegionalOffer(branch.offerId(), guild, APPLICANT, 7, 16, true);
    }

    @Test void restoredUnfundedQuoteCannotCreateAContest() {
        verifyLostFunding(false);
    }

    @Test void restoredUnfundedQuoteCannotBlockAnAlliedOffice() {
        verifyLostFunding(true);
    }

    private static void verifyLostFunding(boolean allies) {
        var state = new OrganizationsState();
        var quote = issue(state, FIRST);
        var terms = new AgentRecruitmentTerms(40, 10);
        var history = WorldChronicle.existingWorld(56, 1, WorldChronicle.Era.ESTABLISHED, List.of(REGION));
        if (allies) {
            for (long day = 1; day <= 3; day++)
                GuildPolitics.observe(history, PAIR, day, GuildPolitics.Signal.COOPERATION, true);
        }
        var restored = OrganizationsState.fromTag(state.toTag());
        var chronicle = ChronicleCodec.decode(ChronicleCodec.encode(history));
        var issuer = restored.organization(FIRST);
        var office = issuer.branches().getFirst();
        assertTrue(office.funded() && quote.canConsider(FIRST, office, APPLICANT, null, false, 8, 8));
        var held = quote.commitment(FIRST, office, APPLICANT, null, false, 8, terms.signingBonus(), terms.salaryOffer());
        java.util.function.Predicate<UUID> allied = id -> GuildPolitics.current(chronicle,
                new GuildPolitics.Pair(REGION, SECOND, id)) == GuildPolitics.Relation.ALLIED;
        var before = chronicle.snapshot();
        // 100 in existing payroll, 40 for the bonus, 10 for the new salary. The office
        // still has enough for upkeep even after its treasury falls one gold short.
        for (long balance : List.of(150L, 149L, 149L, 150L)) {
            var decision = RegionalOffer.competition(List.of(quote), q ->
                    issuer.fiscal().permitsWithOffers(balance, 100, terms.firstPayrollCommitment(),
                            8, List.of(held), q.id()), allied);
            boolean funded = balance == 150;
            if (!funded) {
                for (var rival : decision.rivals())
                    GuildPolitics.observe(chronicle, new GuildPolitics.Pair(REGION, SECOND, rival),
                            8, GuildPolitics.Signal.CONTEST, true);
                assertEquals(before, chronicle.snapshot());
            }
            assertEquals(allies && funded, decision.blockedByAlly());
            assertEquals(!allies && funded ? List.of(FIRST) : List.of(), decision.rivals());
            assertFalse(issuer.fiscal().permitsWithOffers(balance, 100, 1, 8, List.of(held), null));
        }
        assertEquals(state.toTag(), restored.toTag());
    }

    @Test void reviewingCompetitorsStillProtectsTheIssuersOtherPayrollCommitments() {
        var state = new OrganizationsState();
        var quote = issue(state, FIRST);
        var issuer = OrganizationsState.fromTag(state.toTag()).organization(FIRST);
        var office = issuer.branches().getFirst();
        var held = quote.commitment(FIRST, office, APPLICANT, null, false, 8, 40, 10);
        var other = new GuildFiscalRecovery.OpenOffer(new UUID(24, 2), 16, 15, 5);
        var both = List.of(held, other);
        for (long balance : List.of(169L, 170L, 170L, 169L)) {
            var peers = RegionalOffer.competition(List.of(quote, quote), q ->
                    issuer.fiscal().permitsWithOffers(balance, 100, 50, 8, both, q.id()), id -> false);
            assertEquals(balance == 170 ? List.of(FIRST) : List.of(), peers.rivals());
            assertFalse(issuer.fiscal().permitsWithOffers(balance, 100, 1, 8, both, null));
        }
        var denied = RegionalOffer.competition(List.of(quote), q -> false,
                id -> fail("A revoked quote cannot consult the issuer's alliance"));
        assertFalse(denied.blockedByAlly());
        assertTrue(denied.rivals().isEmpty());
    }

    @Test void staleOffersCannotHideLivePeersOrSpendThePublicationLimit() {
        var state = new OrganizationsState();
        var quotes = java.util.stream.LongStream.rangeClosed(1, 9)
                .mapToObj(i -> issue(state, new UUID(25, i))).toList();
        var valid = quotes.subList(4, 9);
        var peers = RegionalOffer.competition(quotes, valid::contains, id -> false);
        assertEquals(valid.stream().limit(4).map(RegionalOffer::guild).toList(), peers.rivals());
        var pact = RegionalOffer.competition(quotes, valid::contains, valid.get(1).guild()::equals);
        assertTrue(pact.blockedByAlly());
        assertTrue(pact.rivals().isEmpty());
    }

    @Test void confirmedSigningReleasesOnlyTheLosingReservationBeforeAnotherOfficeDay() {
        for (UUID winner : List.of(FIRST, SECOND)) {
            var organizations = new OrganizationsState();
            var offers = List.of(issue(organizations, FIRST), issue(organizations, SECOND));
            for (var offer : offers) {
                var org = organizations.organization(offer.guild());
                var office = org.branches().getFirst();
                assertTrue(offer.canConsider(offer.guild(), office, APPLICANT, null, false, 9, 9));
                var held = offer.commitment(offer.guild(), office, APPLICANT, null, false, 9, 40, 10);
                assertTrue(org.fiscal().permitsWithOffers(150, 100, 50, 9, List.of(held), offer.id()));
                assertFalse(org.fiscal().permitsWithOffers(150, 100, 1, 9, List.of(held), null));
                org.lastCycle = office.lastWorkCycle = 9;
            }

            // Native owner has paid 40 and added a salary of 10 to the winner. The rival can
            // still have an open native offer until its next review. Neither office owes a new day.
            var restored = OrganizationsState.fromTag(organizations.toTag());
            for (var offer : offers) {
                var org = restored.organization(offer.guild());
                var office = org.branches().getFirst();
                boolean signed = winner.equals(offer.guild());
                var current = new RegionalOffer(offer.id(), offer.guild(), APPLICANT, 7, 16, !signed);
                var competing = new GuildFiscalRecovery.OpenOffer(new UUID(24, 1), 17, 15, 5);
                for (int replay = 0; replay < 2; replay++) {
                    assertFalse(current.canConsider(offer.guild(), office, APPLICANT, winner, signed, 9, 9));
                    assertEquals(!signed, current.shouldWithdraw(offer.guild(), office, APPLICANT, winner, signed, 9));
                    assertNull(current.commitment(offer.guild(), office, APPLICANT, winner, signed, 9, 40, 10),
                            "An already signed Hunter must not reserve a second bonus and salary");
                    if (signed) {
                        assertFalse(org.fiscal().permitsWithOffers(110, 110, 1, 9, List.of(), null));
                    } else {
                        assertTrue(org.fiscal().permitsWithOffers(150, 100, 30, 9, List.of(competing), null));
                        assertFalse(org.fiscal().permitsWithOffers(150, 100, 31, 9, List.of(competing), null));
                    }
                    assertFalse(org.fiscal().permitsWithOffers(150, 100, 50, 9, List.of(), offer.id()));
                    assertEquals(9, office.lastWorkCycle());
                }
            }
            assertEquals(organizations.toTag(), restored.toTag());
        }
    }

    @Test void confirmedDeathReleasesOnlyItsOwnUnacceptedQuoteEvenAfterProfileUnload() {
        var state = new OrganizationsState();
        var quote = issue(state, FIRST);
        var office = OrganizationsState.fromTag(state.toTag()).organization(FIRST).branches().getFirst();
        var terminal = new RegionalOffer(quote.id(), FIRST, APPLICANT, 7, 16, true, true);
        assertFalse(terminal.canConsider(FIRST, office, APPLICANT, null, false, 8, 8));
        assertFalse(terminal.shouldWithdraw(SECOND, office, null, null, false, 8));
        assertTrue(terminal.shouldWithdraw(FIRST, office, null, null, false, 8));
        assertNull(terminal.commitment(FIRST, office, null, null, false, 8, 40, 10));
        assertNotNull(quote.commitment(FIRST, office, null, null, false, 8, 40, 10));
        assertFalse(new RegionalOffer(quote.id(), FIRST, APPLICANT, 7, 16, false, true)
                .shouldWithdraw(FIRST, office, null, null, false, 8));
    }

    @Test void uncertainIdentityCannotFreeAnotherApplicantsReservedTerms() {
        var state = new OrganizationsState();
        var offer = issue(state, FIRST);
        var office = OrganizationsState.fromTag(state.toTag()).organization(FIRST).branches().getFirst();
        var held = new GuildFiscalRecovery.OpenOffer(offer.id(), 16, 40, 10);
        assertEquals(held, offer.commitment(FIRST, office, null, null, false, 9, 40, 10));
        assertEquals(held, offer.commitment(FIRST, office, new UUID(22, 5), SECOND, true, 9, 40, 10));
        assertEquals(held, offer.commitment(FIRST, office, APPLICANT, SECOND, false, 6, 40, 10));
        assertEquals(held, offer.commitment(FIRST, office, APPLICANT, null, false, 16, 40, 10));
        assertNull(offer.commitment(FIRST, office, APPLICANT, null, false, 17, 40, 10));
        assertNull(offer.commitment(FIRST, office, APPLICANT, null, true, 9, 40, 10));
    }

    @Test void oneContestSurvivesReloadAndOnlyDistinctCyclesCanEstablishRivalry() {
        var history = WorldChronicle.existingWorld(56, 6, WorldChronicle.Era.ESTABLISHED, List.of(REGION));
        var reverse = new GuildPolitics.Pair(REGION, SECOND, FIRST);
        for (long day : List.of(7L, 15L, 23L)) {
            assertTrue(GuildPolitics.observe(history, PAIR, day, GuildPolitics.Signal.CONTEST, true).changed());
            var checkpoint = history.snapshot();
            history = ChronicleCodec.decode(ChronicleCodec.encode(history));
            var retry = GuildPolitics.observe(history, reverse, day, GuildPolitics.Signal.CONTEST, true);
            assertFalse(retry.changed() || retry.conflict() || retry.full());
            assertEquals(checkpoint, history.snapshot());
            assertEquals(day < 23 ? GuildPolitics.Relation.NEUTRAL : GuildPolitics.Relation.RIVALS,
                    GuildPolitics.current(history, PAIR));
        }
        var events = history.snapshot().events();
        var contests = events.stream().filter(e -> e.kind() == WorldChronicle.Kind.GUILD_CONTEST_OBSERVED).toList();
        var decisions = events.stream().filter(e -> e.kind() == WorldChronicle.Kind.RIVALRY).toList();
        assertEquals(3, contests.size());
        assertEquals(1, decisions.size());
        var rivalry = decisions.getFirst();
        assertEquals(23, rivalry.cycle());
        assertEquals(WorldChronicle.Visibility.PUBLIC, rivalry.visibility());
        assertEquals(List.of(FIRST, SECOND), rivalry.subjects());
        assertEquals(3, rivalry.causes().size());
        assertTrue(contests.stream().allMatch(c -> rivalry.causes().contains(c.id())));
        assertTrue(events.stream().noneMatch(e -> e.subjects().contains(APPLICANT)));
    }
}
