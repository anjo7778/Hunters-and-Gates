package com.huntersandgates.society.raid;

import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.EmergencyResponderPolicy.*;

class EmergencyResponderPolicyTest {
    @Test void exhaustiveOrderedCandidateSelectionRetainsNativeFallbackAndUnknowns(){
        for(int n=0;n<=8;n++)for(int mask=0;mask<(1<<(2*n));mask++){
            var candidates=new ArrayList<Candidate>();boolean ready=false;
            for(int i=0;i<n;i++){
                var r=Readiness.values()[(mask>>(2*i))&3];ready|=r==Readiness.READY;
                candidates.add(new Candidate(new UUID(316,i),r));
            }
            var expected=new ArrayList<UUID>();
            for(var candidate:candidates)
                if(!ready||candidate.readiness()==Readiness.READY||candidate.readiness()==Readiness.UNKNOWN)
                    expected.add(candidate.guild());
            var actual=prefer(candidates);
            assertEquals(expected,actual);
            if(!candidates.isEmpty())assertFalse(actual.isEmpty());
        }
    }
    @Test void finalProposalRequiresExactlyOneCompleteSnapshotWithoutSubstitutions() {
        var a = new UUID(318, 1);
        var b = new UUID(318, 2);
        var c = new UUID(318, 3);
        var team = new ArrayList<>(List.of(a, b, c));
        var selected = List.copyOf(team);
        java.util.function.Function<UUID, Reservation> free = id -> Reservation.FREE;
        assertTrue(exactRoster(team, selected, free));
        Collections.reverse(team);
        assertTrue(exactRoster(team, selected, free));
        assertFalse(exactRoster(team, team, free));
        assertFalse(exactRoster(team, List.of(a, b), free));
        assertFalse(exactRoster(team, List.of(c, c, a), free));
        assertFalse(exactRoster(team, Arrays.asList(a, null, c), free));
        assertFalse(exactRoster(team, null, free));
        assertFalse(exactRoster(null, selected, free));
        assertFalse(exactRoster(new ArrayList<>(), List.of(), free));
        team.set(1, new UUID(318, 4));
        assertFalse(exactRoster(team, selected, free));
        team.set(1, c);
        assertFalse(exactRoster(team, selected, free));
        var large = new ArrayList<UUID>();
        for (int i = 0; i < 51; i++) large.add(new UUID(319, i));
        assertFalse(exactRoster(large, List.copyOf(large), free));
        large.removeLast();
        assertTrue(exactRoster(large, List.copyOf(large), free));
    }

    @Test void finalProposalRechecksEveryReservationWithoutBorrowingFromAnotherSquad() {
        var team = new ArrayList<>(List.of(new UUID(320, 1), new UUID(320, 2), new UUID(320, 3)));
        var alternate = new ArrayList<>(List.of(new UUID(320, 4), new UUID(320, 5), new UUID(320, 6)));
        var selected = List.copyOf(team);
        var backup = List.copyOf(alternate);
        var answers = new HashMap<UUID, Reservation>();
        team.forEach(id -> answers.put(id, Reservation.FREE));
        alternate.forEach(id -> answers.put(id, Reservation.FREE));
        assertFalse(exactRoster(team, selected, null));
        assertTrue(exactRoster(team, selected, answers::get));
        for (var id : selected) {
            answers.remove(id);
            assertFalse(exactRoster(team, selected, answers::get));
            answers.put(id, Reservation.UNKNOWN);
            assertFalse(exactRoster(team, selected, answers::get));
            answers.put(id, Reservation.HELD);
            assertFalse(exactRoster(team, selected, answers::get));
            assertTrue(exactRoster(alternate, backup, answers::get));
            assertFalse(exactRoster(team, backup, answers::get));
            answers.put(id, Reservation.FREE);
            assertTrue(exactRoster(team, selected, answers::get));
        }
    }

    @Test void confirmedConflictNeverReturnsAsAnEmergencyFallback() {
        var busy = new Candidate(new UUID(316, 10), Readiness.BLOCKED);
        var ready = new Candidate(new UUID(316, 11), Readiness.READY);
        var tired = new Candidate(new UUID(316, 12), Readiness.UNAVAILABLE);
        var unknown = new Candidate(new UUID(316, 13), Readiness.UNKNOWN);
        assertTrue(prefer(List.of(busy)).isEmpty());
        assertEquals(List.of(tired.guild()), prefer(List.of(busy, tired)));
        assertEquals(List.of(unknown.guild(), ready.guild()), prefer(List.of(busy, unknown, tired, ready)));
        assertEquals(List.of(ready.guild()), prefer(List.of(ready, busy)));
    }

    @Test void transportReservationSurvivesReloadAndEndsOnlyWhenTheRealTripEnds() {
        var transport = new TransportState();
        var id = new UUID(316, 20);
        var actor = new Actor(ActorKind.HUNTER, id);
        var ticket = new UUID(316, 21);
        var route = new Route("aid/local", "station/hall", "station/hospital", Mode.BUS, 0,
                128, 0, 10, 1, ServiceStatus.READY, "verified", List.of());
        transport.register(route);
        transport.book(ticket, actor, Purpose.EMERGENCY, List.of(route), 0, "");
        transport.advanceOffscreen(ticket, 4);
        transport = TransportCodec.decode(TransportCodec.encode(transport));
        assertEquals(Set.of(id), travelling(transport));
        assertFalse(transport.canBook(actor, List.of(route), 4));
        transport.advanceOffscreen(ticket, 12);
        assertEquals(Status.ARRIVED, transport.trip(ticket).status());
        assertTrue(travelling(transport).isEmpty());
        assertEquals(0, transport.revenue(0));
        assertEquals(0, transport.refund(actor));
    }

    @Test void maximumCandidateCountAndDuplicateGuard(){
        var candidates=new ArrayList<Candidate>();
        for(int i=0;i<MAX_CANDIDATES;i++)candidates.add(new Candidate(new UUID(1,i),Readiness.UNAVAILABLE));
        assertEquals(MAX_CANDIDATES,prefer(candidates).size());
        candidates.add(candidates.getFirst());
        assertThrows(IllegalArgumentException.class,()->prefer(candidates));
        assertThrows(IllegalArgumentException.class,()->prefer(List.of(candidates.getFirst(),candidates.getFirst())));
    }
}
