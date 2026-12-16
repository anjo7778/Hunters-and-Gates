package com.huntersandgates.society.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.raid.GateRaidRosterTest.*;
import static com.huntersandgates.society.raid.RaidRecruitment.*;
import static org.junit.jupiter.api.Assertions.*;

class RaidRecruitmentTest {
    private static final Combat READY = new Combat(0, Set.of());
    private static final Review ELIGIBLE = new Review(true, true, READY);

    @Test void fillEveryThresholdAndRespectReportedCapacity() {
        for (var gate : Gate.values()) {
            int total = Math.max(gate.minimum, gate.quota);
            var all = team(total, gate.quota, gate.quotaRank);
            var required = all.removeFirst();
            var pool = List.of(hunter(44, Rank.UNKNOWN), hunter(45, Rank.E), required);
            var fixed = List.copyOf(all);
            var plan = plan(gate, total, fixed, pool, party -> ELIGIBLE);
            assertEquals(Status.PROPOSAL, plan.status(), gate.name());
            assertTrue(plan.roster().rosterMet());
            assertEquals(List.of(gate == Gate.E ? pool.get(1) : required), plan.invitations());
            assertEquals(all, plan.party().subList(0, all.size()));
            assertEquals(Status.UNSUPPORTED_CAPACITY, plan(gate, total - 1, fixed, pool, p -> ELIGIBLE).status());
            assertEquals(Status.RECRUIT, plan(gate, total, fixed, List.of(), p -> ELIGIBLE).status());
            assertEquals(Status.PROPOSAL, plan(gate, total, List.of(), plan.party(), p -> ELIGIBLE).status());
            assertTrue(plan(gate, total, plan.party(), pool, p -> ELIGIBLE).invitations().isEmpty());
        }
    }

    @Test void rankDeficitCanRequireReassemblyEvenWithEnoughPower() {
        var fixed = team(15, 3, Rank.A);
        var s = hunter(30, Rank.S);
        var blocked = plan(Gate.A, 15, fixed, List.of(s), p -> ELIGIBLE);
        assertEquals(Status.AT_CAPACITY, blocked.status());
        assertTrue(blocked.roster().oneSInstead());
        assertEquals(7, blocked.roster().missingRank());
        assertTrue(blocked.review().combat().ready());
        var possible = plan(Gate.A, 16, fixed, List.of(s), p -> ELIGIBLE);
        assertEquals(List.of(s), possible.invitations());
        assertEquals(16, possible.party().size());
        assertEquals(Status.RECRUIT, plan(Gate.B, 10, team(9, 2, Rank.A), List.of(s), p -> ELIGIBLE).status());
    }

    @Test void shortOnCombatNeedsEvenWithACompleteRoster() {
        var fixed = team(3, 3, Rank.E);
        var extra = hunter(20, Rank.D);
        for (var need : Need.values()) {
            var plan = plan(Gate.E, 4, fixed, List.of(hunter(21,Rank.A), extra), group ->
                    new Review(true, true, group.contains(extra) ? READY : new Combat(0, Set.of(need))));
            assertEquals(List.of(extra), plan.invitations());
            var wait = plan(Gate.E, 3, fixed, List.of(extra), group ->
                    new Review(true, true, new Combat(0, Set.of(need))));
            assertTrue(wait.roster().rosterMet());
            assertEquals(Status.AT_CAPACITY, wait.status());
            assertEquals(Set.of(need), wait.review().combat().needs());
        }
    }

    @Test void joint15UsesActualEligiblePowerAndRetainsBothOriginalHunters() {
        var fighter = hunter(0, Rank.C);
        var healer = hunter(1, Rank.D);
        var assassin = hunter(2, Rank.D);
        var later = hunter(3, Rank.E);
        var power = Map.of(fighter,602, healer,289, assassin,259, later,164);
        var pair = List.of(fighter, healer);
        var plan = plan(Gate.E, 3, pair, List.of(later, assassin), group -> new Review(true, true,
                new Combat(Math.max(0, 1100 - group.stream().mapToInt(power::get).sum()), Set.of())));
        assertEquals(List.of(fighter, healer, assassin), plan.party());
        assertEquals(1150, plan.party().stream().mapToInt(power::get).sum());
        var two = team(2, 2, Rank.D);
        var emptyCity = plan(Gate.E, 3, two, List.of(hunter(9,Rank.B), hunter(10,Rank.B)), group ->
                new Review(group.stream().noneMatch(h -> h.rank() == Rank.B), true,
                        new Combat(1100 - 338 - 327, Set.of())));
        assertEquals(Status.RECRUIT, emptyCity.status());
        assertEquals(1, emptyCity.roster().missingHunters());
        assertEquals(435, emptyCity.review().combat().missingPower());
        assertTrue(emptyCity.invitations().isEmpty());
    }

    @Test void skipDuplicatesDeadBusyUnlicensedAndIncompatibleMembersOnEveryRow() {
        for (var gate : Gate.values()) {
            int total = Math.max(gate.minimum, gate.quota);
            var fixed = team(total - 1, gate.quota - 1, gate.quotaRank);
            var rank = gate.quotaRank;
            var spare = hunter(41, rank);
            var candidates = new ArrayList<Hunter>();
            candidates.add(fixed.getFirst());
            candidates.add(new Hunter(hunter(20,rank).id(), rank, false,true,true,false));
            candidates.add(new Hunter(hunter(21,rank).id(), rank, true,true,false,false));
            candidates.add(new Hunter(hunter(22,rank).id(), rank, true,false,true,false));
            candidates.add(new Hunter(hunter(23,rank).id(), rank, true,true,true,true));
            candidates.add(hunter(20,rank)); // a fresh-looking duplicate of a casualty
            var rival = hunter(30, rank);
            var denied = hunter(31, rank);
            candidates.addAll(List.of(rival, denied, spare, spare));
            var result = plan(gate, total, fixed, candidates, group -> new Review(
                    !group.contains(denied), !group.contains(rival), READY));
            assertEquals(List.of(spare), result.invitations(), gate.name());
            assertThrows(UnsupportedOperationException.class, () -> result.party().clear());
            fixed.add(candidates.get(1));
            assertEquals(Status.RECHECK, plan(gate, total, fixed, candidates, group -> fail()).status());
        }
    }

    @Test void aProposalIsNotReusableAfterPermissionOrReadinessChanges() {
        var fixed = team(3, 3, Rank.E);
        assertEquals(Status.PROPOSAL, plan(Gate.E, 3, fixed, List.of(), group -> ELIGIBLE).status());
        assertEquals(Status.RECHECK, plan(Gate.E, 3, fixed, List.of(), group -> new Review(false,true,READY)).status());
        assertEquals(Status.RECHECK, plan(Gate.E, 3, fixed, List.of(), group -> new Review(true,false,READY)).status());
        var changed = new Combat(1, Set.of(Need.CONDITION));
        assertEquals(Status.AT_CAPACITY, plan(Gate.E, 3, fixed, List.of(), group -> new Review(true,true,changed)).status());
    }

    @Test void boundedSearchDoesNotDeclareAnUnreviewedRosterImpossible() {
        var calls = new AtomicInteger();
        var plan = plan(Gate.C, 8, List.of(), team(30, 30, Rank.C), group -> {
            calls.incrementAndGet();
            return new Review(true, true, new Combat(0, Set.of(Need.UNVERIFIED)));
        });
        assertTrue(calls.get() <= 513);
        assertEquals(Status.SEARCH_LIMIT, plan.status());
        assertTrue(plan.invitations().isEmpty());
    }
}
