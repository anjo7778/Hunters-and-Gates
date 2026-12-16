package com.huntersandgates.society.raid;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.raid.GateRaidRoster.Hunter;
import com.huntersandgates.society.raid.GateRaidRoster.Rank;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.RaidRecruitment.*;
import static org.junit.jupiter.api.Assertions.*;

class RegionalERequestTest {
    private final CountryState region = new CountryState(56, new CountryConfig(1, 4096, 3));
    private final CivicState civic = new CivicState();
    private final RegionalERequest request = new RegionalERequest(new UUID(46, 10), 0, 1, 2);

    private Hunter register(int index, Rank rank, int city) {
        var id = new UUID(46, index);
        var site = region.country(0).cities().get(city);
        region.enroll(id, false, "Independent", site.x(), site.z(), true, null, 1);
        civic.observe(id, false, "Hunter", 0, rank.name(), CivicState.LicenseStatus.ACTIVE, 1);
        return new Hunter(id, rank, true, true, true, false);
    }

    @Test void localLossCannotRecruitEitherIneligibleResidentOrAnUnknownNeighbor() {
        var a = register(1, Rank.D, 1);
        var b = register(2, Rank.B, 1);
        var f = register(3, Rank.D, 1);
        var m = register(4, Rank.B, 1);
        var stats = Map.of(a.id(), new RankOneParty.Candidate(a.id(), 2, 338),
                b.id(), new RankOneParty.Candidate(b.id(), 4, 1200),
                f.id(), new RankOneParty.Candidate(f.id(), 2, 327),
                m.id(), new RankOneParty.Candidate(m.id(), 4, 1595));
        var result = request.plan(region, civic, 2, List.of(a, b, f, m), stats::get, 1100,
                id -> true, party -> {
                    assertEquals(List.of(a, f), party);
                    return new Review(true, true, new Combat(435, Set.of()));
                }).orElseThrow();
        assertEquals(Status.RECRUIT, result.status());
        assertEquals(1, result.roster().missingHunters());
        assertEquals(435, result.review().combat().missingPower());
        assertTrue(result.invitations().isEmpty());
    }

    // The two-city layout is a controlled invitation fixture, not evidence of travel.
    private Plan retry(CivicState state, List<Hunter> roster, long cycle) {
        var stats = Map.of(roster.get(0).id(), new RankOneParty.Candidate(roster.get(0).id(), 3, 602),
                roster.get(1).id(), new RankOneParty.Candidate(roster.get(1).id(), 2, 289),
                roster.get(2).id(), new RankOneParty.Candidate(roster.get(2).id(), 2, 259));
        return request.plan(CountryState.restore(region.save()), CivicState.fromJson(state.toJson()), cycle,
                roster, stats::get, 1100, id -> true, party -> {
                    long power = party.stream().mapToLong(p -> stats.get(p.id()).power()).sum();
                    return new Review(true, true, new Combat(Math.max(0, 1100 - power), Set.of()));
                }).orElseThrow();
    }

    @Test void missingProfileAndStaleObservationCannotReopenADeadSeekersSlot() {
        var roster = List.of(register(1, Rank.C, 1), register(2, Rank.D, 1), register(3, Rank.D, 2));
        var visitor = roster.getLast();
        assertEquals(Status.PROPOSAL, retry(civic, roster, 2).status());
        civic.observe(visitor.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.DECEASED, 3);
        var memorial = civic.memorial(visitor.id());
        var copy = CivicState.fromJson(civic.toJson());
        // The native observation pass suspends a missing profile. It cannot erase confirmed death.
        copy.observe(visitor.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.SUSPENDED, 4);
        copy = CivicState.fromJson(copy.toJson());
        copy.observe(visitor.id(), false, "Stale", 0, "C", CivicState.LicenseStatus.ACTIVE, 5);
        copy = CivicState.fromJson(copy.toJson());
        assertEquals(Status.RECRUIT, retry(copy, roster, 6).status());
        assertFalse(copy.authorize(visitor.id(), 0, region, false, 6).allowed());
        assertEquals(civic.registration(visitor.id()), copy.registration(visitor.id()));
        copy.observe(visitor.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.DECEASED, 7);
        assertEquals(memorial, copy.memorial(visitor.id()));
        assertEquals(civic.news(), copy.news());
        assertEquals(3, copy.registrations().size());
    }

    @Test void temporaryLossOfAVolunteerCanRecoverWithoutChangingTheRoster() {
        var roster = List.of(register(1, Rank.C, 1), register(2, Rank.D, 1), register(3, Rank.D, 2));
        var visitor = roster.getLast();
        var proposal = retry(civic, roster, 2);
        assertEquals(Status.PROPOSAL, proposal.status());
        region.observe(visitor.id(), null, true, false, 50, 0);
        assertEquals(Status.RECRUIT, retry(civic, roster, 3).status());
        region.observe(visitor.id(), null, true, true, 50, 0);
        civic.observe(visitor.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.SUSPENDED, 4);
        assertEquals(Status.RECRUIT, retry(civic, roster, 4).status());
        civic.observe(visitor.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.ACTIVE, 5);
        assertEquals(proposal, retry(civic, roster, 5));
        assertEquals(2, region.citizen(visitor.id()).city());
        assertTrue(civic.memorials().isEmpty());
    }

    // Separate positive control using the measured strong trio with a controlled two-city layout.
    // No extra Hunter is introduced into either seven-day recovery case.
    @Test void willingnessAndCurrentRecordsAreRequiredOnEveryAttempt() {
        var f = register(1, Rank.C, 1);
        var h = register(2, Rank.D, 1);
        var a = register(3, Rank.D, 2);
        var stats = Map.of(f.id(), new RankOneParty.Candidate(f.id(), 3, 602),
                h.id(), new RankOneParty.Candidate(h.id(), 2, 289),
                a.id(), new RankOneParty.Candidate(a.id(), 2, 259));
        var roster = List.of(a, f, h);
        var home = region.citizen(a.id());
        var changes = region.changes();
        java.util.function.Function<Predicate<UUID>, Plan> cycle = willing -> request.plan(
                CountryState.restore(region.save()), CivicState.fromJson(civic.toJson()), 2,
                roster, stats::get, 1100, willing, party -> {
                    long sum = party.stream().mapToLong(p -> stats.get(p.id()).power()).sum();
                    return new Review(true, true, new Combat(Math.max(0, 1100 - sum), Set.of()));
                }).orElseThrow();
        assertEquals(Status.RECRUIT, cycle.apply(id -> !id.equals(a.id())).status());
        var invitation = cycle.apply(id -> true);
        assertEquals(Status.PROPOSAL, invitation.status());
        assertEquals(List.of(f, h, a), invitation.party());
        assertEquals(List.of(a), invitation.invitations());
        assertEquals(invitation, cycle.apply(id -> true));
        assertEquals(changes, region.changes());
        assertEquals(home, region.citizen(a.id()));
        assertTrue(request.plan(region, civic, 2, roster, stats::get, 1100, id -> {
            assertNotEquals(a.id(), id, "No regional approach without a local pair");
            return !h.id().equals(id);
        }, party -> fail()).isEmpty());
        var conflict = new Hunter(a.id(), Rank.D, true, true, true, true);
        assertEquals(Status.RECRUIT, request.plan(region, civic, 2, List.of(a, conflict, f, h),
                stats::get, 1100, id -> true, party -> new Review(true, true, new Combat(209, Set.of())))
                .orElseThrow().status());
        civic.observe(a.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.SUSPENDED, 2);
        assertEquals(Status.RECRUIT, cycle.apply(id -> true).status());
    }
}
