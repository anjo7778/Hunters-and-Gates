package com.huntersandgates.society.civic;

import com.huntersandgates.society.civic.CivicState.*;
import com.huntersandgates.society.raid.RaidDebriefLedger;
import com.huntersandgates.society.raid.RaidDebriefLedger.*;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CivicRaidObservationTest {
    private static final UUID HUNTER = new UUID(27, 1);
    private static final Counters START = new Counters(0, 0, 0);
    private static final Counters WIN = new Counters(1, 1, 0);
    private static final Counters LOSS = new Counters(1, 0, 1);

    private static CivicState city() {
        var city = new CivicState();
        city.observe(HUNTER, false, "Independent", 0, "E", LicenseStatus.ACTIVE, 7);
        return city;
    }

    private static boolean report(CivicState city, CivicRaidObservation observation, long cycle,
                                  Counters after, boolean success) {
        var event = observation.verifiedEvent(HUNTER, cycle, after.raids(), after.wins(), after.losses(), success);
        return event != null && city.achievement(event, HUNTER, 0,
                success ? Topic.RAID_SUCCESS : Topic.RAID_FAILURE, cycle, true);
    }

    @Test void theSameObservationProtectsFameAndRelationshipsFromFalseOrReplayedReports() {
        var city = city();
        city.conceal(HUNTER, true);
        var other = new UUID(27, 77);
        city.observe(other, false, "Bystander", 0, "C", LicenseStatus.ACTIVE, 7);
        var observed = CivicRaidObservation.capture(HUNTER, 7, 0, 0, 0);
        assertFalse(observed.verifies(other, 7, 1, 1, 0, true));
        assertFalse(observed.verifies(HUNTER, 8, 1, 1, 0, true));
        assertFalse(observed.verifies(HUNTER, 7, 0, 0, 0, false));
        assertFalse(observed.verifies(HUNTER, 7, 2, 2, 0, true));
        assertFalse(observed.verifies(HUNTER, 7, 1, 0, 1, true));
        assertFalse(report(city, observed, 7, LOSS, true));
        assertTrue(observed.verifies(HUNTER, 7, 1, 0, 1, false));
        assertTrue(report(city, observed, 7, LOSS, false));
        assertEquals(0, city.registration(HUNTER).raids());
        var next = CivicRaidObservation.capture(HUNTER, 8, 1, 0, 1);
        var result = new Counters(2, 1, 1);
        assertTrue(next.verifies(HUNTER, 8, 2, 1, 1, true));
        assertTrue(report(city, next, 8, result, true));
        city = CivicState.fromJson(city.toJson());
        String saved = city.toJson();
        assertFalse(report(city, next, 8, result, true));
        assertFalse(report(city, observed, 7, LOSS, false));
        assertEquals(saved, city.toJson());
        assertEquals(1, city.registration(HUNTER).raids());
        assertEquals(0, city.registration(other).raids());
        assertEquals(2, city.news().size());
        assertTrue(city.news().stream().allMatch(n -> n.anonymous() && "Anonymous Hunter".equals(n.name())));
    }

    @Test void savedClearCannotBeRedatedAfterReceiptEviction() {
        var city = city();
        var observation = CivicRaidObservation.capture(HUNTER, 7, 0, 0, 0);
        assertTrue(report(city, observation, 7, WIN, true));
        assertEquals(CivicState.derived(HUNTER, "native_raid", 1), city.news().getFirst().id());
        // Fill the real bounded receipt list with undisclosed events and retire the original day.
        for (int i = 0; i < CivicState.MAX_EVENTS; i++)
            assertTrue(city.achievement(new UUID(99, i), HUNTER, 0, Topic.RESCUE, 8, false));
        city = CivicState.fromJson(city.toJson());
        var history = new ArrayList<HistoryFact>();
        city.bindHistoryFactPublisher(history::add);
        String checkpoint = city.toJson();
        assertFalse(report(city, observation, 7, WIN, true));
        assertFalse(report(city, observation, 9, WIN, true), "Retired raid was credited again on a new date");
        assertEquals(1, city.registration(HUNTER).raids());
        assertTrue(history.isEmpty());
        assertEquals(checkpoint, city.toJson());
        assertTrue(report(city, CivicRaidObservation.capture(HUNTER, 9, 1, 1, 0),
                9, new Counters(2, 2, 0), true));
        assertEquals(2, city.registration(HUNTER).raids());
        assertEquals(1, history.size());
    }

    @Test void mismatchedResultsAndSkippedCountersCannotPublishAWin() {
        var city = city();
        var observation = CivicRaidObservation.capture(HUNTER, 7, 0, 0, 0);
        String checkpoint = city.toJson();
        assertFalse(report(city, observation, 7, LOSS, true));
        assertFalse(report(city, observation, 7, WIN, false));
        assertFalse(report(city, observation, 7, new Counters(2, 2, 0), true));
        assertFalse(report(city, observation, 7, START, false));
        assertNull(observation.verifiedEvent(new UUID(27, 2), 7, 1, 1, 0, true));
        assertNull(observation.verifiedEvent(HUNTER, 7, 1, 1, -1, true));
        assertNull(observation.verifiedEvent(HUNTER, 6, 1, 1, 0, true));
        assertEquals(checkpoint, city.toJson());
        assertTrue(report(city, observation, 7, WIN, true));
    }

    @Test void savedLossPreservesInjuryAndNextGenuineClearCanEarnRecognition() {
        var city = city();
        var raids = new RaidDebriefLedger();
        var observation = CivicRaidObservation.capture(HUNTER, 7, 0, 0, 0);
        assertTrue(raids.record(HUNTER, null, 7, 9, Outcome.FAILURE, START, LOSS, Condition.INJURED, 91, 4));
        assertTrue(report(city, observation, 7, LOSS, false));
        city = CivicState.fromJson(city.toJson());
        var checkpoint = raids.encode();
        raids = RaidDebriefLedger.decode(checkpoint);
        assertFalse(report(city, observation, 7, LOSS, false));
        assertFalse(raids.record(HUNTER, null, 8, 9, Outcome.FAILURE, START, LOSS, Condition.ACTIVE, 0, 0));
        assertArrayEquals(checkpoint, raids.encode());
        assertEquals(4, raids.last(HUNTER).injuryDays());
        assertTrue(raids.last(HUNTER).needsRest(9));
        assertFalse(raids.last(HUNTER).needsRest(10));
        assertEquals(0, city.registration(HUNTER).raids());
        assertEquals(1, city.news().size());
        assertEquals(Topic.RAID_FAILURE, city.news().getFirst().topic());
        var next = CivicRaidObservation.capture(HUNTER, 12, 1, 0, 1);
        var recovered = new Counters(2, 1, 1);
        assertTrue(report(city, next, 12, recovered, true));
        city = CivicState.fromJson(city.toJson());
        assertFalse(report(city, next, 12, recovered, true));
        assertTrue(report(city, CivicRaidObservation.capture(HUNTER, 12, 2, 1, 1),
                12, new Counters(3, 2, 1), true));
        assertEquals(2, city.registration(HUNTER).raids());
    }

    @Test void independentGateFareAndGrowthRemainSettledWhenOutcomeIsReplayed() {
        var actor = new Actor(ActorKind.HUNTER, HUNTER);
        var ticket = new UUID(27, 3);
        var route = new Route("gate/express", "station/start", "station/gate", Mode.BUS, 0,
                128, 17, 10, 1, ServiceStatus.READY, "verified", List.of());
        for (var result : Outcome.values()) {
            boolean success = result == Outcome.SUCCESS;
            int threat = success ? 1 : 9;
            var after = success ? WIN : LOSS;
            var transit = new TransportState();
            transit.register(route);
            var outbound = transit.book(ticket, actor, Purpose.GATE, List.of(route), 0, "");
            assertEquals(17, outbound.refundable());
            assertEquals(0, transit.revenue(0));
            transit = TransportCodec.decode(TransportCodec.encode(transit));
            transit.advanceOffscreen(ticket, 12);
            assertEquals(Status.ARRIVED, transit.trip(ticket).status());
            assertEquals(0, transit.trip(ticket).refundable());
            assertEquals(17, transit.revenue(0));

            var city = city();
            var observed = CivicRaidObservation.capture(HUNTER, 7, 0, 0, 0);
            var growth = NativeGrowthState.enroll(HUNTER, HumanRank.E, 100, 1000, 50, 0, 0, 0, 6)
                    .observe(0, after.raids(), after.wins(), threat, true);
            var debrief = new RaidDebriefLedger();
            assertTrue(debrief.record(HUNTER, null, 7, threat, result, START, after,
                    success ? Condition.ACTIVE : Condition.INJURED, success ? 20 : 90, success ? 0 : 4));
            assertTrue(report(city, observed, 7, after, success));

            var restored = TransportCodec.decode(TransportCodec.encode(transit));
            var earned = NativeGrowthCodec.read(NativeGrowthCodec.write(growth));
            var saved = RaidDebriefLedger.decode(debrief.encode());
            city = CivicState.fromJson(city.toJson());
            assertEquals(1, earned.sequence());
            assertEquals(success ? 24 : 16, earned.growth().trainingProgress());
            for (int retry = 0; retry < 2; retry++) {
                restored.advanceOffscreen(ticket, 20 + retry);
                assertFalse(restored.cancel(actor, ticket, 20 + retry));
                assertThrows(IllegalStateException.class,
                        () -> restored.book(ticket, actor, Purpose.GATE, List.of(route), 20, ""));
                assertEquals(17, restored.revenue(0));
                assertEquals(outbound.paid(), restored.trip(ticket).paid());
                assertEquals(earned, earned.observe(0, after.raids(), after.wins(), threat, true));
                assertFalse(saved.record(HUNTER, null, 7, threat, result, START, after, Condition.ACTIVE, 0, 0));
                assertArrayEquals(debrief.encode(), saved.encode());
                assertEquals(!success, saved.last(HUNTER).needsRest(8));
                assertFalse(report(city, observed, 7 + retry, after, success));
                assertEquals(success ? 1 : 0, city.registration(HUNTER).raids());
                assertEquals(1, city.news().size());
            }
        }
    }
}
