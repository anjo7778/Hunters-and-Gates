package com.huntersandgates.society.raid;

import com.huntersandgates.society.raid.TacticalRaidAssessment.Member;
import com.huntersandgates.society.raid.TacticalRaidAssessment.Role;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.RankOneParty.*;
import static org.junit.jupiter.api.Assertions.*;

class RankOnePartyTest {
    private static final long REQUIRED = 1100;

    private static Candidate candidate(int id, int score, int power) {
        return new Candidate(new UUID(15, id), score, power);
    }

    @Test void eligibleThirdClosesObservedGapWithoutReplacingEitherMember() {
        var fighter = candidate(1, 3, 602);
        var healer = candidate(2, 2, 289);
        var assassin = candidate(3, 2, 259);
        var later = candidate(4, 1, 164);
        var pair = List.of(fighter, healer);
        assertEquals(891, fighter.power() + healer.power());
        assertTrue(completes(pair, assassin, REQUIRED));
        assertEquals(1150, fighter.power() + healer.power() + assassin.power());
        var lead = new Member(fighter.id(), Role.FIGHTER, fighter.power(), 0, true);
        var support = new Member(healer.id(), Role.HEALER, healer.power(), 0, true);
        var third = new Member(assassin.id(), Role.ASSASSIN, assassin.power(), 0, true);
        assertTrue(TacticalRaidReadiness.approveSelected(List.of(lead, support), REQUIRED));
        assertTrue(TacticalRaidReadiness.approveSelected(List.of(lead, support, third), REQUIRED));
        assertFalse(completes(pair, later, REQUIRED));
        assertFalse(completes(pair, fighter, REQUIRED));
        assertFalse(completes(List.of(), assassin, REQUIRED));
        assertFalse(completes(List.of(fighter, healer, assassin), later, REQUIRED));
        assertFalse(fits(List.of(fighter, healer, assassin, later)));
        assertEquals(List.of(fighter, healer), pair);
    }

    @Test void emptyCityHasOnlyTwoEligibleHuntersEvenWithStrongerApplicants() {
        var assassin = candidate(1, 2, 338);
        var fighter = candidate(2, 2, 327);
        var pair = List.of(assassin, fighter);
        assertTrue(fits(pair));
        assertEquals(665, assassin.power() + fighter.power());
        assertTrue(404 + 395 < REQUIRED);
        for (var higher : List.of(candidate(3, 4, 1200), candidate(4, 4, 1595))) {
            assertFalse(fits(List.of(higher)));
            assertFalse(completes(pair, higher, REQUIRED));
        }
    }

    private static GateRaidRoster.Hunter licensed(Candidate candidate) {
        var rank = switch (candidate.rankScore()) {
            case 1 -> GateRaidRoster.Rank.E;
            case 2 -> GateRaidRoster.Rank.D;
            case 3 -> GateRaidRoster.Rank.C;
            case 4 -> GateRaidRoster.Rank.B;
            default -> throw new AssertionError("Unexpected joint-15 rank");
        };
        return new GateRaidRoster.Hunter(candidate.id(), rank, true, true, true, false);
    }

    private static Shortage supply(List<Candidate> observed) {
        var stats = observed.stream().collect(Collectors.toMap(Candidate::id, c -> c));
        return shortage(observed.stream().map(RankOnePartyTest::licensed).toList(), stats::get, REQUIRED);
    }

    @Test void localRecoveryStillNeedsOneEligibleHunterAfterAllFourVacanciesFill() {
        var local = List.of(candidate(1, 2, 338), candidate(2, 4, 1200),
                candidate(3, 2, 327), candidate(4, 4, 1595));
        for (int day = 1; day <= 7; day++) {
            var pool = local.subList(0, Math.min(day, local.size()));
            assertEquals(day < 3 ? new Shortage(1, 2, 762) : new Shortage(2, 1, 435), supply(pool));
        }
    }

    @Test void renewedWorldShortlistUsesOnlyThreeSlotsAndNeverCommitsTheThirdMember() {
        var a = candidate(1, 2, 259);
        var h = candidate(2, 2, 289);
        var f = candidate(3, 3, 602);
        var e = candidate(4, 1, 164);
        assertEquals(new Shortage(2, 1, 552), supply(List.of(a, h)));
        assertEquals(new Shortage(3, 0, 0), supply(List.of(a, h, f)));
        assertEquals(new Shortage(3, 0, 45), supply(List.of(e, h, f)));
        assertEquals(new Shortage(4, 0, 0), supply(List.of(e, a, h, f)));
        assertEquals(new Shortage(4, 0, 50), shortage(List.of(e, a, h, f).stream()
                .map(RankOnePartyTest::licensed).toList(),
                Map.of(e.id(), e, a.id(), a, h.id(), h, f.id(), f)::get, 1200));
    }

    @Test void onlyARenewedOfferFromTheRecordedThirdHunterCanCloseTheGap() {
        var a = candidate(1, 2, 259);
        var h = candidate(2, 2, 289);
        var f = candidate(3, 3, 602);
        var e = candidate(4, 1, 164);
        var stats = Map.of(e.id(), e, a.id(), a, h.id(), h, f.id(), f);
        var fixed = List.of(licensed(f), licensed(h));
        var reserved = new GateRaidRoster.Hunter(a.id(), GateRaidRoster.Rank.D, true, true, true, true);
        var unavailable = List.of(licensed(e), reserved);
        var renewed = List.of(licensed(e), licensed(a));
        Function<List<GateRaidRoster.Hunter>, RaidRecruitment.Review> review = party -> {
            long power = party.stream().mapToLong(member -> stats.get(member.id()).power()).sum();
            var combat = new RaidRecruitment.Combat(Math.max(0, REQUIRED - power), Set.of());
            return new RaidRecruitment.Review(true, true, combat);
        };
        var gate = GateRaidRoster.Gate.E;
        var waiting = RaidRecruitment.plan(gate, SLOTS, fixed, unavailable, review);
        assertEquals(RaidRecruitment.Status.RECRUIT, waiting.status());
        assertTrue(waiting.invitations().isEmpty());
        assertEquals(209, waiting.review().combat().missingPower(), "Only the fixed pair is committed");
        var plan = RaidRecruitment.plan(gate, SLOTS, fixed, renewed, review);
        assertEquals(RaidRecruitment.Status.PROPOSAL, plan.status());
        assertEquals(List.of(licensed(a)), plan.invitations());
        assertEquals(waiting, RaidRecruitment.plan(gate, SLOTS, fixed, unavailable, review));
    }

    @Test void duplicateConflictingAndDeadRecordsCannotFillVacancies() {
        var a = candidate(1, 2, 259);
        var h = candidate(2, 2, 289);
        var f = candidate(3, 3, 602);
        var reserved = new GateRaidRoster.Hunter(h.id(), GateRaidRoster.Rank.D, true, true, true, true);
        var dead = new GateRaidRoster.Hunter(f.id(), GateRaidRoster.Rank.C, false, true, true, false);
        var pool = List.of(licensed(a), licensed(a), licensed(h), reserved, dead);
        assertEquals(new Shortage(1, 2, 841), shortage(pool, id -> a, REQUIRED));
        assertThrows(IllegalArgumentException.class, () -> shortage(pool, id -> f, REQUIRED));
        assertEquals(new Shortage(0, 3, REQUIRED), shortage(List.of(), id -> fail(), REQUIRED));
    }

    @Test void aPowerfulPairStillNeedsALegalThirdHunter() {
        // The two C profiles from the successful control already exceed this requirement.
        var pair = List.of(candidate(1, 3, 1901), candidate(2, 3, 1901));
        assertTrue(completes(pair, candidate(3, 1, 164), REQUIRED));
        assertFalse(fits(List.of(candidate(4, 0, 289))));
    }
}
