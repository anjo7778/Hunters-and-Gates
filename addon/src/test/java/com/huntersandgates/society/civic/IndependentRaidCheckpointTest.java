package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.society.raid.RaidDebriefLedger;
import com.huntersandgates.society.raid.TacticalRaidReadiness;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.CivicState.*;
import static com.huntersandgates.society.raid.RaidDebriefLedger.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;
import static com.huntersandgates.transport.service.TransportState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cross-owner checkpoints only. The native runtime supplies the party and committed counters. */
class IndependentRaidCheckpointTest {
    private static final UUID FIRST = new UUID(31, 1), SECOND = new UUID(31, 2);
    private static final UUID A = new UUID(31, 3), B = new UUID(31, 4);
    private static final Actor LEAD = new Actor(ActorKind.HUNTER, FIRST);
    private static final Actor PARTNER = new Actor(ActorKind.HUNTER, SECOND);
    private static final Route ROUTE = new Route("gate/local", "station/start", "station/gate",
            Mode.BUS, 0, 128, 17, 10, 1, ServiceStatus.READY, "verified", List.of());
    private final CountryState region = new CountryState(56, new CountryConfig(1, 4096, 3));
    private CivicState civic = new CivicState();
    private TransportState transit = new TransportState();

    private void depart() {
        var site = region.country(0).cities().get(1);
        for (var id : List.of(FIRST, SECOND)) {
            var c = region.enroll(id, false, "Test", site.x(), site.z(), true, null, 7);
            civic.observe(id, false, "Independent", 0, "E", LicenseStatus.ACTIVE, 7);
            assertEquals(1, c.city());
            assertTrue(civic.authorize(id, c.residence(), region, false, 7).allowed());
        }
        assertTrue(TacticalRaidReadiness.approveSelected(List.of(
                new Member(FIRST, Role.FIGHTER, 60, 0, true),
                new Member(SECOND, Role.FIGHTER, 60, 0, true)), 100));
        transit.register(ROUTE);
        transit.book(A, LEAD, Purpose.GATE, List.of(ROUTE), 0, "");
        transit.book(B, PARTNER, Purpose.GATE, List.of(ROUTE), 0, "");
        transit.advanceOffscreen(A, 5);
        transit.advanceOffscreen(B, 5);
        reload();
        assertEquals(Status.TRAVELLING, transit.trip(A).status());
        assertEquals(Status.TRAVELLING, transit.trip(B).status());
        assertFalse(transit.canBook(new UUID(31, 5), PARTNER, Purpose.GATE, List.of(ROUTE), 5, ""));
        assertEquals(0, transit.revenue(0));
        assertEquals(34, transit.trip(A).refundable() + transit.trip(B).refundable());
    }

    private void reload() {
        transit = TransportCodec.decode(TransportCodec.encode(transit));
        civic = CivicState.fromJson(civic.toJson());
    }

    @Test void interruptedPartyCannotDuplicateTicketsOrCreditAnUncommittedClear() {
        depart();
        var gate = new GateRightsState.GateKey(new UUID(31, 9), "minecraft:overworld");
        civic.gateRights().configure(gate, 0, GateRightsState.Restriction.ASSOCIATION, 8);
        civic.observe(SECOND, false, "Independent", 0, "E", LicenseStatus.DECEASED, 8);
        reload();
        assertNotNull(civic.gateRights().rule(gate));
        assertFalse(civic.authorize(SECOND, 0, region, false, 8).allowed());
        assertFalse(transit.cancel(LEAD, B, 6));
        assertTrue(transit.cancel(PARTNER, B, 6));
        transit.advanceOffscreen(A, 12);
        reload();
        assertFalse(transit.cancel(PARTNER, B, 13));
        assertFalse(transit.cancel(LEAD, A, 13));
        transit.advanceOffscreen(B, 20);
        assertEquals(Status.CANCELLED, transit.trip(B).status());
        assertEquals(Status.ARRIVED, transit.trip(A).status());
        assertEquals(17, transit.refund(PARTNER));
        assertEquals(0, transit.refund(LEAD));
        assertEquals(17, transit.revenue(0));
        for (var id : List.of(FIRST, SECOND)) {
            var pending = CivicRaidObservation.capture(id, 8, 0, 0, 0);
            assertNull(pending.verifiedEvent(id, 8, 0, 0, 0, true));
            assertEquals(0, civic.registration(id).raids());
        }
    }

    @Test void twoOffscreenArrivalsAndOneMemberReportSurvivePartialPublication() {
        depart();
        for (var ticket : List.of(A, B)) {
            transit.advanceOffscreen(ticket, 12);
            reload();
            assertEquals(Status.ARRIVED, transit.trip(ticket).status());
        }
        var debriefs = new RaidDebriefLedger();
        for (var id : List.of(FIRST, SECOND)) {
            var observation = CivicRaidObservation.capture(id, 8, 0, 0, 0);
            assertNull(observation.verifiedEvent(id.equals(FIRST) ? SECOND : FIRST, 8, 1, 1, 0, true));
            var event = observation.verifiedEvent(id, 8, 1, 1, 0, true);
            var start = NativeGrowthState.enroll(id, HumanRank.E, 100, 1000, 50, 0, 0, 0, 7);
            var earned = start.observe(0, 1, 1, 1, true);
            assertTrue(earned.sequence() > start.sequence());
            var before = new Counters(0, 0, 0);
            var after = new Counters(1, 1, 0);
            assertTrue(debriefs.record(id, null, 8, 1, Outcome.SUCCESS, before, after, Condition.ACTIVE, 20, 0));
            assertTrue(civic.achievement(event, id, 0, Topic.RAID_SUCCESS, 8, true));
            reload();
            debriefs = RaidDebriefLedger.decode(debriefs.encode());
            var saved = NativeGrowthCodec.read(NativeGrowthCodec.write(earned));
            assertEquals(earned, saved.observe(0, 1, 1, 1, true));
            assertFalse(debriefs.record(id, null, 8, 1, Outcome.SUCCESS, before, after, Condition.ACTIVE, 20, 0));
            assertFalse(civic.achievement(event, id, 0, Topic.RAID_SUCCESS, 8, true));
            assertNull(observation.verifiedEvent(id, 8, 1, 1, 0, false));
            assertNull(observation.verifiedEvent(id, 9, 1, 1, 0, true));
            if (id.equals(FIRST)) assertEquals(0, civic.registration(SECOND).raids());
        }
        assertEquals(2, debriefs.size());
        assertEquals(1, civic.registration(FIRST).raids());
        assertEquals(1, civic.registration(SECOND).raids());
        assertEquals(2, civic.news().stream().filter(n -> n.topic() == Topic.RAID_SUCCESS).count());
        assertEquals(34, transit.revenue(0));
    }
}
