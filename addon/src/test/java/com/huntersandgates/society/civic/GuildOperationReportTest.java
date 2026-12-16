package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState.News;
import com.huntersandgates.society.civic.CivicState.Topic;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GuildOperationReportTest {
    private static final UUID GUILD = new UUID(15, 1);
    private static final UUID GATE = new UUID(15, 2);
    private static final UUID OPERATION = new UUID(15, 3);
    private static final UUID OTHER = new UUID(15, 4);

    private static GuildOperationReport clear(UUID id) {
        return new GuildOperationReport(id, GUILD, GATE, 3, 7, "RAID", "SUCCESS", "Orchard");
    }

    @Test void futureOperationCannotSpendReceiptAndAnExactCycleRetrySurvivesReload() {
        var civic = new CivicState();
        var rescue = new GuildOperationReport(OTHER, GUILD, GATE, 3, 7, "EMERGENCY", "SUCCESS", "Orchard");
        for (var row : List.of(clear(OPERATION), rescue)) {
            String before = civic.toJson();
            assertFalse(row.publish(civic, 0, 6, List.of(row)));
            assertEquals(before, civic.toJson());
            civic = CivicState.fromJson(civic.toJson());
            assertTrue(row.publish(civic, 0, 7, List.of(row)));
            civic = CivicState.fromJson(civic.toJson());
            assertFalse(row.publish(civic, 0, 9, List.of(row)));
        }
        assertEquals(List.of(Topic.RAID_SUCCESS, Topic.RESCUE), civic.news().stream().map(News::topic).toList());
    }

    @Test void delayedReportUsesCommittedGuildAndCycleAfterEntryGrantExpires() {
        var key = new GateRightsState.GateKey(GATE, "minecraft:overworld");
        var master = new UUID(17, 1);
        var member = new UUID(17, 2);
        var owner = new GateRightsState.Ownership(GUILD, master, 21);
        var grant = new GateRightsState.Grant(key, member, GateRightsState.Mode.PARTY,
                GateRightsState.Authority.GUILD, master, owner, -1, null, 5, 8);
        var civic = new CivicState();
        assertTrue(civic.gateRights().grant(grant, 5));
        assertTrue(civic.gateRights().hasGuildGrant(key, member, GateRightsState.Mode.PARTY, owner, 7));
        var actual = clear(OPERATION);
        var stale = new GuildOperationReport(OPERATION, OTHER, GATE, 3, 7, "RAID", "SUCCESS", "River");
        civic = CivicState.fromJson(civic.toJson());
        // Entry permission expiring does not establish a break or erase a committed result.
        assertFalse(civic.gateRights().hasGuildGrant(key, member, GateRightsState.Mode.PARTY, owner, 8));
        assertTrue(civic.news().isEmpty());
        assertFalse(stale.publish(civic, 0, 10, List.of(actual)));
        assertTrue(actual.publish(civic, 0, 10, List.of(actual)));
        civic = CivicState.fromJson(civic.toJson());
        assertFalse(actual.publish(civic, 0, 11, List.of(actual)));
        assertFalse(stale.publish(civic, 0, 11, List.of(actual)));
        assertEquals(1, civic.news().size());
        var report = civic.news().getFirst();
        assertEquals(GUILD, report.subject());
        assertEquals(OPERATION, report.id());
        assertEquals(7, report.cycle());
    }

    @Test void leadershipChangeBlocksRenewedPermissionWithoutRedirectingACommittedRaid() {
        var master = new UUID(16, 1);
        var deputy = new UUID(16, 2);
        var successor = new UUID(16, 3);
        var gate = new GateRightsState.GateKey(GATE, "minecraft:overworld");
        var before = new GateRightsState.Ownership(GUILD, master, 21);
        var after = new GateRightsState.Ownership(GUILD, successor, 21);
        var civic = new CivicState();
        for (var id : List.of(master, deputy, successor))
            civic.observe(id, false, "Member " + id.getLeastSignificantBits(), 0, "E", CivicState.LicenseStatus.ACTIVE, 5);
        // The Gate permit authorizes party entry only. It cannot issue a guild order or award income.
        var grant = new GateRightsState.Grant(gate, deputy, GateRightsState.Mode.PARTY,
                GateRightsState.Authority.GUILD, master, before, -1, null, 5, 10);
        assertTrue(civic.gateRights().grant(grant, 5));
        assertTrue(civic.gateRights().hasGuildGrant(gate, deputy, GateRightsState.Mode.PARTY, before, 5));
        var ticket = new UUID(16, 4);
        var actor = new Actor(ActorKind.HUNTER, deputy);
        var route = new Route("guild/local", "station/hall", "station/gate", Mode.BUS, 0,
                128, 9, 10, 1, ServiceStatus.READY, "verified", List.of());
        var transit = new TransportState();
        transit.register(route);
        transit.book(ticket, actor, Purpose.GATE, List.of(route), 0, "");
        transit.advanceOffscreen(ticket, 4);
        transit = TransportCodec.decode(TransportCodec.encode(transit));
        civic = CivicState.fromJson(civic.toJson());
        civic.observe(master, false, "Member 1", 0, "E", CivicState.LicenseStatus.DECEASED, 6);
        var change = CivicState.derived(GUILD, "native_leadership:" + successor, 6);
        assertTrue(civic.publishOrganization(change, Topic.GUILD_LEADERSHIP, GUILD, "Orchard", 0, 6, "Succession"));
        civic = CivicState.fromJson(civic.toJson());
        assertFalse(civic.gateRights().hasGuildGrant(gate, deputy, GateRightsState.Mode.PARTY, after, 6));
        assertFalse(transit.canBook(actor, List.of(route), 5));
        assertFalse(clear(OPERATION).publish(civic, 0, 8, List.of()));
        assertEquals(0, transit.revenue(0));
        // An already committed result is credited by operation ID regardless of the current leader.
        transit.advanceOffscreen(ticket, 12);
        var actual = clear(OPERATION);
        assertTrue(actual.publish(civic, 0, 8, List.of(actual)));
        var personal = CivicRaidObservation.capture(deputy, 7, 0, 0, 0).verifiedEvent(deputy, 7, 1, 1, 0, true);
        assertTrue(civic.achievement(personal, deputy, 0, Topic.RAID_SUCCESS, 7, true));
        civic = CivicState.fromJson(civic.toJson());
        transit = TransportCodec.decode(TransportCodec.encode(transit));
        var saved = civic.toJson();
        assertFalse(actual.publish(civic, 0, 8, List.of(actual)));
        assertFalse(civic.publishOrganization(change, Topic.GUILD_LEADERSHIP, GUILD, "Orchard", 0, 6, "Succession"));
        assertFalse(civic.achievement(personal, deputy, 0, Topic.RAID_SUCCESS, 7, true));
        assertFalse(civic.gateRights().hasGuildGrant(gate, deputy, GateRightsState.Mode.PARTY, after, 7));
        assertNotNull(civic.memorial(master));
        assertEquals(0, civic.registration(master).raids());
        assertEquals(0, civic.registration(successor).raids());
        assertEquals(1, civic.registration(deputy).raids());
        assertEquals(1, civic.news().stream().filter(n -> n.subject().equals(GUILD) && n.id().equals(OPERATION)).count());
        assertEquals(saved, civic.toJson());
        transit.advanceOffscreen(ticket, 20);
        assertFalse(transit.cancel(actor, ticket, 20));
        assertEquals(9, transit.revenue(0));
        assertEquals(0, transit.refund(actor));
    }

    @Test void copiedCompletionWithFreshIdCannotCreateAnotherReportAfterReload() {
        var civic = new CivicState();
        assertTrue(clear(OPERATION).publish(civic, 0, 8, List.of(clear(OPERATION))));
        civic = CivicState.fromJson(civic.toJson());
        var history = new ArrayList<News>();
        civic.bindHistoryPublisher(history::add);
        String saved = civic.toJson();
        assertFalse(clear(OPERATION).publish(civic, 0, 8, List.of(clear(OPERATION))));
        assertFalse(clear(OTHER).publish(civic, 0, 8, List.of(clear(OPERATION))), "No native operation owns the copied ID");
        assertEquals(saved, civic.toJson());
        assertTrue(history.isEmpty());
        assertEquals(1, civic.news().size());
        assertEquals(GUILD, civic.news().getFirst().subject());
        assertEquals(OPERATION, civic.news().getFirst().id());
    }

    @Test void alteredOrAmbiguousCallbackCannotConsumeTheRealReceipt() {
        var civic = new CivicState();
        var reported = new ArrayList<News>();
        civic.bindHistoryPublisher(reported::add);
        var actual = clear(OPERATION);
        String saved = civic.toJson();
        for (var other : List.of(
                new GuildOperationReport(OPERATION, OTHER, GATE, 3, 7, "RAID", "SUCCESS", "Orchard"),
                new GuildOperationReport(OPERATION, GUILD, OTHER, 3, 7, "RAID", "SUCCESS", "Orchard"),
                new GuildOperationReport(OPERATION, GUILD, GATE, 5, 7, "RAID", "SUCCESS", "Orchard"),
                new GuildOperationReport(OPERATION, GUILD, GATE, 3, 8, "RAID", "SUCCESS", "Orchard"),
                new GuildOperationReport(OPERATION, GUILD, GATE, 3, 7, "RAID", "FAILED", "Orchard"),
                new GuildOperationReport(OPERATION, GUILD, GATE, 3, 7, "EMERGENCY", "SUCCESS", "Orchard"),
                new GuildOperationReport(OPERATION, GUILD, GATE, 3, 7, "RAID", "SUCCESS", "Other guild"))) {
            assertFalse(other.publish(civic, 0, 8, List.of(actual)));
            assertFalse(actual.publish(civic, 0, 8, List.of(other, actual)));
        }
        assertFalse(actual.publish(civic, 0, 8, List.of()));
        assertEquals(saved, civic.toJson());
        assertTrue(reported.isEmpty());
        assertTrue(actual.publish(civic, 0, 8, List.of(actual)));
        assertEquals(1, reported.size());
        assertEquals(Topic.RAID_SUCCESS, reported.getFirst().topic());
    }

    @Test void onlyTheCommittedFallbackGuildGetsTheEmergencyReportAndRegionalAid() {
        var countries = new CountryState(56, new CountryConfig(2, 4096, 0));
        var civic = new CivicState();
        var backup = new UUID(15, 5);
        var stale = new GuildOperationReport(OTHER, GUILD, GATE, 3, 7, "EMERGENCY", "SUCCESS", "Orchard");
        var committed = new GuildOperationReport(OTHER, backup, GATE, 3, 7, "EMERGENCY", "SUCCESS", "River");
        var history = List.of(committed);
        assertFalse(stale.publish(civic, 1, 8, history));
        assertFalse(committed.publish(civic, 1, 8, List.of()));
        assertTrue(civic.news().isEmpty());
        assertTrue(countries.recordResponse(OTHER, 1, 0, 7, true));
        assertTrue(committed.publish(civic, 1, 8, history));
        countries = CountryState.restore(countries.save());
        civic = CivicState.fromJson(civic.toJson());
        String before = civic.toJson();
        assertFalse(committed.publish(civic, 1, 8, history));
        assertFalse(stale.publish(civic, 1, 8, history));
        assertFalse(countries.recordResponse(OTHER, 1, 0, 7, true));
        assertEquals(1, countries.aidSent(1));
        assertEquals(1, countries.aidReceived(0));
        assertEquals(before, civic.toJson());
        assertEquals(1, civic.news().size());
        assertEquals(Topic.RESCUE, civic.news().getFirst().topic());
        assertEquals(backup, civic.news().getFirst().subject());
        assertTrue(civic.registrations().isEmpty());
    }

    @Test void failedRaidAndRescueOnOneGateRemainDistinctCommittedOperations() {
        var civic = new CivicState();
        var loss = new GuildOperationReport(OPERATION, GUILD, GATE, 3, 7, "RAID", "FAILED", "Orchard");
        var rescue = new GuildOperationReport(OTHER, GUILD, GATE, 3, 7, "EMERGENCY", "SUCCESS", "Orchard");
        var history = List.of(loss, rescue);
        assertTrue(loss.publish(civic, 0, 8, history));
        civic = CivicState.fromJson(civic.toJson());
        assertTrue(rescue.publish(civic, 0, 8, history));
        civic = CivicState.fromJson(civic.toJson());
        assertFalse(loss.publish(civic, 0, 8, history));
        assertFalse(rescue.publish(civic, 0, 8, history));
        assertEquals(List.of(Topic.RAID_FAILURE, Topic.RESCUE), civic.news().stream().map(News::topic).toList());
        assertTrue(civic.registrations().isEmpty());
    }

    @Test void replayKeepsEachDeployedHuntersFareAndProgressSeparateFromGuildRecognition() {
        UUID master = new UUID(52, 1), deputy = new UUID(52, 2);
        var squad = List.of(deputy, new UUID(52, 3), new UUID(52, 4));
        var civic = new CivicState();
        var transit = new TransportState();
        var route = new Route("guild/express", "station/hall", "station/gate", Mode.BUS, 0,
                128, 9, 10, 1, ServiceStatus.READY, "verified", List.of());
        transit.register(route);
        var tickets = new LinkedHashMap<UUID, UUID>();
        var progression = new LinkedHashMap<UUID, NativeGrowthState>();
        for (UUID id : List.of(master, deputy, squad.get(1), squad.get(2))) {
            civic.observe(id, false, "Member " + id.getLeastSignificantBits(), 0, "E", CivicState.LicenseStatus.ACTIVE, 6);
            progression.put(id, NativeGrowthState.enroll(id, HumanRank.E, 100, 1000, 50, 0, 0, 0, 6));
            if (!squad.contains(id)) continue;
            var actor = new Actor(ActorKind.HUNTER, id);
            var ticket = new UUID(53, id.getLeastSignificantBits());
            tickets.put(id, ticket);
            transit.book(ticket, actor, Purpose.GATE, List.of(route), 0, "");
            assertFalse(transit.canBook(actor, List.of(route), 1));
        }
        var arrivals = TransportCodec.decode(TransportCodec.encode(transit));
        for (var id : squad) {
            arrivals.advanceOffscreen(tickets.get(id), 12);
            assertEquals(Status.ARRIVED, arrivals.trip(tickets.get(id)).status());
            progression.put(id, progression.get(id).observe(0, 1, 1, 3, true));
            var event = CivicRaidObservation.capture(id, 7, 0, 0, 0).verifiedEvent(id, 7, 1, 1, 0, true);
            assertTrue(civic.achievement(event, id, 0, Topic.RAID_SUCCESS, 7, true));
        }
        var history = List.of(clear(OPERATION));
        assertTrue(clear(OPERATION).publish(civic, 0, 8, history));
        var saved = CivicState.fromJson(civic.toJson());
        var paid = TransportCodec.decode(TransportCodec.encode(arrivals));
        String checkpoint = saved.toJson();
        assertEquals(27, paid.revenue(0));
        assertEquals(4, saved.news().size());
        assertFalse(clear(OPERATION).publish(saved, 0, 8, history));
        assertFalse(clear(OTHER).publish(saved, 0, 8, history));
        for (var entry : progression.entrySet()) {
            UUID id = entry.getKey();
            var growth = NativeGrowthCodec.read(NativeGrowthCodec.write(entry.getValue()));
            assertEquals(id, growth.hunterId());
            if (master.equals(id)) {
                assertEquals(0, growth.sequence());
                assertEquals(0, saved.registration(id).raids());
                continue;
            }
            UUID ticket = tickets.get(id);
            var actor = new Actor(ActorKind.HUNTER, id);
            assertEquals(actor, paid.trip(ticket).actor());
            paid.advanceOffscreen(ticket, 30);
            assertThrows(IllegalStateException.class,
                    () -> paid.book(ticket, actor, Purpose.GATE, List.of(route), 30, ""));
            assertEquals(1, growth.sequence());
            assertEquals(growth, growth.observe(0, 1, 1, 3, true));
            assertFalse(saved.achievement(CivicState.derived(id, "native_raid", 1), id, 0, Topic.RAID_SUCCESS, 7, true));
            assertEquals(1, saved.registration(id).raids());
        }
        assertEquals(27, paid.revenue(0));
        assertEquals(checkpoint, saved.toJson());
    }
}
