package com.huntersandgates.society.civic;

import com.huntersandgates.monster.EmergencyDispatchQueue;
import com.huntersandgates.monster.MonsterDisasters.BlockAnchor;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterSocietyState.Species;
import com.huntersandgates.monster.WorldClassThreats;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.society.raid.GateRaidRoster;
import com.huntersandgates.society.raid.RaidDebriefLedger;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.RaidDebriefLedger.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;
import static com.huntersandgates.society.raid.TacticalRaidReadiness.*;
import static org.junit.jupiter.api.Assertions.*;

class ThreatResponseTest {
    private static UUID id(long n) { return new UUID(42, n); }
    private static final UUID FIRST = id(1), SECOND = id(2), THIRD = id(3), INCIDENT = id(4);
    private static final List<UUID> TEAM = List.of(FIRST, SECOND, THIRD);

    private static Member fighter(UUID id, long power, boolean ready) {
        return new Member(id, Role.FIGHTER, power, 0, ready);
    }

    // Same requirement table as TacticalDecisionRulesTest. The server provides gateTeamPower.
    private static long responsePower(MonsterSocietyState world) {
        return switch (WorldClassThreats.responseRank(world, INCIDENT, 8)) {
            case 8 -> 55_000L;
            case 9 -> 90_000L;
            default -> throw new AssertionError("Unexpected response rank");
        };
    }

    @Test void unavailableMemberCannotMakeAnIncompleteSquadAReadyFallback() {
        var incomplete = List.of(fighter(FIRST, 602, true), fighter(SECOND, 289, true), fighter(THIRD, 259, false));
        assertFalse(approveSelected(incomplete, 1100));
        var risk = bestRisk(List.of(incomplete), 1100);
        assertEquals(Risk.UNAVAILABLE, risk);
        assertEquals(0.0, startChance(0.7, risk));
        var complete = List.of(fighter(id(11), 602, true), fighter(id(12), 289, true), fighter(id(13), 259, true));
        assertEquals(Risk.GUARDED, bestRisk(List.of(incomplete, complete), 1100));
        assertEquals(Response.SEEK_AID, reassess(TEAM, incomplete, 1100));
    }

    @Test void lossIsFinalEvenWhenAStaleProfileLaterReportsAnotherWin() {
        var ledger = new RaidDebriefLedger();
        var before = new Counters(0, 0, 0);
        var loss = new Counters(1, 0, 1);
        assertTrue(ledger.record(THIRD, null, 7, 2, Outcome.FAILURE, before, loss, Condition.DECEASED, 0, 0));
        var saved = ledger.encode();
        ledger = RaidDebriefLedger.decode(saved);
        assertFalse(ledger.record(THIRD, null, 8, 2, Outcome.SUCCESS, loss, new Counters(2, 1, 1),
                Condition.ACTIVE, 0, 0));
        assertArrayEquals(saved, ledger.encode());
        assertEquals(Condition.DECEASED, ledger.last(THIRD).condition());
        assertTrue(ledger.record(FIRST, null, 7, 2, Outcome.FAILURE, before, loss, Condition.INJURED, 30, 1));
        ledger = RaidDebriefLedger.decode(ledger.encode());
        assertTrue(ledger.record(FIRST, null, 12, 2, Outcome.SUCCESS, loss, new Counters(2, 1, 1),
                Condition.ACTIVE, 0, 0));
    }

    @Test void correctedEAssessmentChangesAdviceWithoutChangingClearanceOrAwardingAClear() {
        var selected = List.of(fighter(FIRST, 602, true), fighter(SECOND, 289, true), fighter(THIRD, 259, true));
        var roster = TEAM.stream().map(id -> new GateRaidRoster.Hunter(id, id.equals(FIRST)
                ? GateRaidRoster.Rank.C : GateRaidRoster.Rank.D, true, true, true, false)).toList();
        assertTrue(GateRaidRoster.inspect(GateRaidRoster.Gate.E, roster).rosterMet());
        assertTrue(approveSelected(selected, 1100));
        assertEquals(Response.MAINTAIN, reassess(TEAM, selected, 1100));
        assertEquals(Response.WITHDRAW, reassess(TEAM, selected, 2100));
        assertEquals(Response.WITHDRAW, reassess(TEAM, selected.reversed(), 2100));
        assertFalse(GateRaidRoster.inspect(GateRaidRoster.Gate.D, roster).rosterMet());
        assertEquals(Response.RECHECK, reassess(TEAM, selected.subList(0, 2), 2100));
        assertEquals(Response.RECHECK, reassess(TEAM, List.of(selected.getFirst(), selected.getFirst(), selected.getLast()), 2100));
        assertEquals(Response.RECHECK, reassess(TEAM, List.of(selected.getFirst(), selected.get(1), fighter(id(8), 259, true)), 2100));
        assertEquals(Response.UNAVAILABLE, reassess(TEAM, TEAM.stream().map(id -> fighter(id, 600, false)).toList(), 2100));
        var before = new Counters(0, 0, 0);
        var debrief = new RaidDebriefLedger();
        for (var member : TEAM) {
            var observation = CivicRaidObservation.capture(member, 7, 0, 0, 0);
            var progress = NativeGrowthState.enroll(member, HumanRank.D, 100, 1000, 50, 0, 0, 0, 7);
            var loaded = NativeGrowthCodec.read(NativeGrowthCodec.write(progress));
            assertEquals(progress, loaded.observe(0, 0, 0, 2, true));
            assertNull(observation.verifiedEvent(member, 7, 0, 0, 0, true));
            assertNull(observation.verifiedEvent(member, 7, 0, 0, 0, false));
            assertFalse(debrief.record(member, null, 7, 2, Outcome.SUCCESS, before, before, Condition.ACTIVE, 0, 0));
        }
        assertEquals(0, RaidDebriefLedger.decode(debrief.encode()).size());
    }

    @Test void witnessedSpreadAndLossChangeTheResponseButNeverSettleTheIncident() {
        var world = new MonsterSocietyState(0, 0);
        var site = new BlockAnchor(8, 64, 8);
        for (int n = 0; n < 32; n++)
            assertTrue(world.disasters().observeEscape(INCIDENT, id(100 + n), Species.DRAGON, 8, "Observed", site, 0));
        var party = TEAM.stream().map(id -> fighter(id, 20_000, true)).toList();
        assertEquals(8, WorldClassThreats.responseRank(world, INCIDENT, 8));
        assertEquals(Response.MAINTAIN, reassess(TEAM, party, responsePower(world)));
        assertTrue(world.disasters().response(INCIDENT, TEAM, false, 1));
        var queue = new EmergencyDispatchQueue();
        queue.observe(INCIDENT, 100, false, TEAM);
        assertEquals(9, WorldClassThreats.responseRank(world, INCIDENT, 8));
        assertEquals(Response.SEEK_AID, reassess(queue.view(INCIDENT, 100).roster(), party, responsePower(world)));
        assertTrue(queue.request(INCIDENT, 100));
        assertFalse(queue.request(INCIDENT, 100));
        assertTrue(queue.complete(INCIDENT, 101, 0));
        assertFalse(queue.complete(INCIDENT, 101, 0));

        // No additional team arrived. The active roster loses a member but keeps participation history.
        var living = TEAM.subList(0, 2);
        queue.observe(INCIDENT, 102, false, living);
        assertEquals(Response.RECHECK, reassess(queue.view(INCIDENT, 102).roster(), party, responsePower(world)));
        assertEquals(Response.WITHDRAW, reassess(queue.view(INCIDENT, 102).roster(), party.subList(0, 2), responsePower(world)));
        assertFalse(queue.requestRecall(INCIDENT, 102, TEAM));
        assertTrue(queue.requestRecall(INCIDENT, 102, living));
        assertEquals(living, queue.recallTargets(INCIDENT, 103));
        assertFalse(queue.complete(INCIDENT, 103, 2));
        assertTrue(queue.completeRecall(INCIDENT, 103, 2));
        assertFalse(queue.completeRecall(INCIDENT, 104, 2));

        world = MonsterSocietyState.decode(world.encode());
        assertEquals(9, WorldClassThreats.responseRank(world, INCIDENT, 8));
        assertEquals(Response.WITHDRAW, reassess(living, party.subList(0, 2), responsePower(world)));
        assertFalse(world.disasters().incident(INCIDENT).orElseThrow().nativeResolved());
        assertFalse(world.disasters().canResolve(world, INCIDENT));
        assertTrue(world.disasters().incident(INCIDENT).orElseThrow().responders().containsAll(TEAM));
        assertFalse(new EmergencyDispatchQueue().requestRecall(INCIDENT, 104, living));
    }

    @Test void realFailureAfterWithdrawalIsRecordedOnceWithoutSuccessCredit() {
        var civic = new CivicState();
        var debrief = new RaidDebriefLedger();
        var start = new Counters(0, 0, 0);
        var end = new Counters(1, 0, 1);
        for (var id : TEAM) {
            civic.observe(id, false, "Hunter", 0, "D", CivicState.LicenseStatus.ACTIVE, 1);
            var actual = CivicRaidObservation.capture(id, 7, 0, 0, 0);
            assertNull(actual.verifiedEvent(id, 7, 1, 0, 1, true));
            var event = actual.verifiedEvent(id, 7, 1, 0, 1, false);
            assertNotNull(event);
            var condition = id.equals(THIRD) ? Condition.DECEASED : Condition.ACTIVE;
            assertTrue(debrief.record(id, null, 7, 2, Outcome.FAILURE, start, end, condition, 20, 0));
            assertTrue(civic.achievement(event, id, 0, CivicState.Topic.RAID_FAILURE, 7, true));
            if (condition == Condition.DECEASED)
                civic.observe(id, false, "Hunter", 0, "D", CivicState.LicenseStatus.DECEASED, 7);
            debrief = RaidDebriefLedger.decode(debrief.encode());
            civic = CivicState.fromJson(civic.toJson());
            assertFalse(debrief.record(id, null, 7, 2, Outcome.FAILURE, start, end, condition, 20, 0));
            assertFalse(civic.achievement(event, id, 0, CivicState.Topic.RAID_FAILURE, 7, true));
            assertEquals(0, civic.registration(id).raids());
            // Keep legitimate participation growth separate from a win and reject repeated counters.
            var progress = NativeGrowthState.enroll(id, HumanRank.D, 100, 1000, 50, 0, 0, 0, 6);
            var settled = progress.observe(0, 1, 0, 2, condition == Condition.ACTIVE);
            assertEquals(0, settled.wins());
            var loaded = NativeGrowthCodec.read(NativeGrowthCodec.write(settled));
            assertEquals(settled, loaded.observe(0, 1, 0, 2, condition == Condition.ACTIVE));
        }
        assertEquals(3, civic.news().stream().filter(n -> n.topic() == CivicState.Topic.RAID_FAILURE).count());
        assertFalse(civic.authorize(THIRD, 0, null, false, 8).allowed());
        assertEquals(1, civic.memorials().size());
    }
}
