package com.huntersandgates.society.raid;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.raid.RaidRecruitment.*;
import static com.huntersandgates.transport.service.TransportState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Audit the independent route separately from generic planning and per-Hunter ticket storage. */
class IndependentRaidCapacityTest {
    private record RouteCase(Gate gate, int requested, int slots) {}
    private static final List<RouteCase> CASES = List.of(new RouteCase(Gate.E, 3, 3),
            new RouteCase(Gate.D, 5, 3), new RouteCase(Gate.C, 8, 4),
            new RouteCase(Gate.B, 10, 4), new RouteCase(Gate.A, 15, 6));

    @Test void previouslyAssumedSlotsCannotAuthorizeALargerParty() {
        for (var old : List.of(new RouteCase(Gate.D,5,4),new RouteCase(Gate.C,8,6),
                new RouteCase(Gate.B,10,8),new RouteCase(Gate.A,15,9))) {
            var all=roster(old);
            var reserved=all.subList(0,old.slots);
            var remaining=all.subList(old.slots,all.size());
            int supported=NativeRaidRecruitment.independentSlots(old.gate,old.slots);
            assertTrue(supported<old.slots);
            assertEquals(all,plan(old.gate,old.requested,reserved,remaining,p->READY).party());
            for (int slots:List.of(old.slots,supported)) {
                var blocked=plan(old.gate,slots,reserved,remaining,p->fail("No review before physical capacity"));
                assertEquals(RaidRecruitment.Status.UNSUPPORTED_CAPACITY,blocked.status());
                assertEquals(reserved,blocked.party());
                assertTrue(blocked.invitations().isEmpty());
                assertFalse(blocked.review().permitted());
                assertFalse(blocked.review().combat().ready());
            }
            assertFalse(sameMembers(all.stream().map(Hunter::id).toList(),
                    reserved.stream().map(Hunter::id).toList()));
        }
        assertEquals(0,NativeRaidRecruitment.independentSlots(Gate.S,50));
    }
    private static final Review READY = new Review(true, true, new Combat(0, Set.of()));

    private static List<Hunter> roster(RouteCase row) {
        var members = new ArrayList<Hunter>();
        for (int i = 0; i < row.requested; i++)
            members.add(new Hunter(new UUID(711, i), row.gate.quotaRank, true, true, true, false));
        return members;
    }

    @Test void distinguishPlanningSpaceFromVerifiedIndependentSlots() {
        for (var row : CASES) {
            var all = roster(row);
            var reserved = all.subList(0, row.slots);
            var extra = all.subList(row.slots, all.size());
            var model = plan(row.gate, row.requested, reserved, extra, group -> READY);
            assertEquals(RaidRecruitment.Status.PROPOSAL, model.status());
            assertEquals(all, model.party());
            assertEquals(extra, model.invitations());
            int slots = NativeRaidRecruitment.independentSlots(row.gate, 50);
            assertEquals(row.slots, slots);
            assertEquals(slots - 1, NativeRaidRecruitment.independentSlots(row.gate, slots - 1));
            if (slots == row.requested) continue;
            for (var base : List.of(reserved, all)) {
                var blocked = plan(row.gate, slots, base, extra, group -> fail("Unsupported route reviewed"));
                assertEquals(RaidRecruitment.Status.UNSUPPORTED_CAPACITY, blocked.status());
                assertEquals(base, blocked.party());
                assertTrue(blocked.invitations().isEmpty());
                assertFalse(blocked.review().permitted());
                assertFalse(blocked.review().combat().ready());
            }
        }
    }

    @Test void completeTravelSnapshotsSurviveReloadWithoutTreatingAFreeSeatAsAnArrival() {
        var route = new Route("gate/local", "city/station", "gate/entrance", Mode.BUS, 0,
                128, 17, 10, 1, ServiceStatus.READY, "verified", List.of());
        for (var row : CASES) {
            // Storage controls only. No dispatcher receives a roster over the native bound.
            var ids = roster(row).stream().map(Hunter::id).toList();
            var civic = new CivicState();
            var transit = new TransportState();
            transit.register(route);
            var tickets = new ArrayList<UUID>();
            for (var id : ids) {
                civic.observe(id, false, "Independent", 0, row.gate.quotaRank.name(), CivicState.LicenseStatus.ACTIVE, 1);
                var key = new UUID(712, id.getLeastSignificantBits());
                tickets.add(key);
                transit.book(key, new Actor(ActorKind.HUNTER, id), Purpose.GATE, List.of(route), 0, "");
                transit.advanceOffscreen(key, 4);
            }
            transit = TransportCodec.decode(TransportCodec.encode(transit));
            civic = CivicState.fromJson(civic.toJson());
            var reloaded = new ArrayList<UUID>();
            for (var ticket : tickets.reversed()) {
                var trip = transit.trip(ticket);
                assertEquals(Purpose.GATE, trip.purpose());
                assertEquals(TransportState.Status.TRAVELLING, trip.status());
                assertEquals(ActorKind.HUNTER, trip.actor().kind());
                assertFalse(transit.canBook(trip.actor(), List.of(route), 4));
                assertEquals(CivicState.LicenseStatus.ACTIVE, civic.registration(trip.actor().id()).status());
                reloaded.add(trip.actor().id());
            }
            assertTrue(sameMembers(ids, reloaded));
            var duplicate = new ArrayList<>(reloaded);
            duplicate.set(0, reloaded.getLast());
            assertFalse(sameMembers(ids, duplicate));
            var replacement = new ArrayList<>(reloaded);
            replacement.set(0, new UUID(714, row.requested));
            assertFalse(sameMembers(ids, replacement));
            assertEquals(0, transit.revenue(0));
            int cutoff = Math.min(ids.size() - 1, row.slots);
            for (int i = 0; i < cutoff; i++) transit.advanceOffscreen(tickets.get(i), 12);
            transit = TransportCodec.decode(TransportCodec.encode(transit));
            assertFalse(sameMembers(ids, arrivals(transit)));
            assertEquals(cutoff, arrivals(transit).size());
            for (var ticket : tickets) transit.advanceOffscreen(ticket, 13);
            transit = TransportCodec.decode(TransportCodec.encode(transit));
            assertTrue(sameMembers(ids, arrivals(transit)));
            assertEquals(17L * ids.size(), transit.revenue(0));
            assertTrue(civic.news().isEmpty());
        }
    }

    private static List<UUID> arrivals(TransportState transit) {
        return transit.trips().stream().filter(t -> t.status() == TransportState.Status.ARRIVED)
                .map(t -> t.actor().id()).toList();
    }

    @Test void sameSizeDoesNotProveContinuity() {
        for (var row : CASES) {
            var ids = roster(row).stream().map(Hunter::id).toList();
            assertTrue(sameMembers(ids, ids.reversed()));
            assertFalse(sameMembers(ids, ids.subList(1, ids.size())));
            for (int i = 0; i < ids.size(); i++) {
                var changed = new ArrayList<>(ids);
                changed.set(i, new UUID(713, i));
                assertFalse(sameMembers(ids, changed));
                changed.set(i, ids.get((i + 1) % ids.size()));
                assertFalse(sameMembers(ids, changed));
                assertFalse(sameMembers(changed, changed));
                changed.set(i, null);
                assertFalse(sameMembers(ids, changed));
                assertFalse(sameMembers(changed, ids));
            }
        }
        assertFalse(sameMembers(null, List.of()));
        assertFalse(sameMembers(List.of(), null));
        assertFalse(sameMembers(List.of(), List.of()));
    }
}
