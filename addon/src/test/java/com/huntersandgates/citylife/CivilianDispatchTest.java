package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.io.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CivilianDispatchTest {
    static final String HOME = "f/0/0/apartment/1";
    static final String POST = "f/0/0/hospital/0";
    private CivilianShifts clock = CivilianShifts.basic(CalendarPosition.fromNativeDayTime(7 * 24_000L + 6_000));
    private CityLifeState city = fixture();
    private TransportState transport = new TransportState();

    static CityLifeState fixture() {
        var city = new CityLifeState();
        assertTrue(city.bind("f".repeat(64)));
        city.registerFacility(HOME, "APARTMENT", 0, 0, "Home");
        city.registerFacility(POST, "HOSPITAL", 0, 0, "Hospital");
        return city;
    }

    static UUID employ(CityLifeState city, int watch) {
        var worker = city.civilians().stream().filter(c -> c.job == Job.CLERK
                && Math.floorMod(c.id.hashCode(), 3) == watch).findFirst().orElseThrow();
        assertTrue(city.employ(worker.id, POST));
        return worker.id;
    }

    static TransportState roundTrip(TransportState transport) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(TransportCodec.encode(transport), new DataOutputStream(bytes));
        return TransportCodec.decode(NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
    }

    private void reload() throws IOException {
        String saved = CityLifeCodec.encode(city);
        city = CityLifeCodec.decode(saved);
        assertEquals(saved, CityLifeCodec.encode(city));
        transport = roundTrip(transport);
        assertExclusive();
    }

    private void assertExclusive() {
        var assigned = new HashSet<UUID>();
        for (var trip : transport.trips()) {
            if (trip.terminal()) continue;
            if (trip.clinician() != null) assertTrue(assigned.add(trip.clinician()));
            if (trip.actor().kind() == ActorKind.CIVILIAN && trip.purpose() != Purpose.EMERGENCY)
                assertTrue(assigned.add(trip.actor().id()));
        }
        for (var call : city.incidents()) {
            if (call.status == IncidentStatus.CLOSED) continue;
            for (var id : call.workers) assertTrue(assigned.add(id), "Duplicate responder " + id);
            for (var id : call.affected) assertTrue(assigned.add(id), "Duplicate evacuation " + id);
        }
    }

    private Incident call() {
        return city.reportIncident(UUID.randomUUID(), IncidentKind.GATE_BREAK, 0, 0, "fixture",
                new Position(0, 66, 0), 7);
    }

    private void review(Incident event, int slot) {
        CivilianDispatch.review(city, event, 7, slot, clock, transport, c -> false);
        assertExclusive();
    }

    @Test void pendingEvacueesCannotStartAnotherDepartureWhileWaitingForTheirBatch() throws Exception {
        var pending = city.civilians().stream().skip(10).findFirst().orElseThrow();
        pending.routine = Routine.SHOPPING;
        pending.destination = POST;
        var event = call();
        review(event, 1);
        assertTrue(event.affected.size() > 8);
        assertTrue(event.affected.contains(pending.id));
        reload();
        var same = city.civilian(pending.id);
        assertEquals(Routine.EVACUATING, same.routine);
        assertTrue(same.destination.isEmpty());
        assertNull(same.trip);
        assertFalse(clock.settle(city, same, 7, false));
        var next = call();
        review(next, 2);
        assertFalse(next.affected.contains(same.id));
        assertFalse(next.workers.contains(same.id));
    }

    @Test void competingCallsWaitThroughRecoveryAndRetryOnceAfterReload() throws Exception {
        var doctor = employ(city, 0);
        var first = call();
        var second = call();
        review(first, 1);
        assertEquals(Set.of(doctor), first.workers);
        assertFalse(first.affected.isEmpty());
        // The durable roster must protect a booking even if a routine update is outstanding.
        city.civilian(doctor).routine = Routine.HOME;
        reload();
        first = city.incident(first.id);
        second = city.incident(second.id);
        review(second, 1);
        assertTrue(second.workers.isEmpty());
        assertTrue(second.affected.isEmpty());
        first.status = IncidentStatus.RECOVERY;
        CivilianDispatch.close(city, first, 7);
        assertEquals(IncidentStatus.RECOVERY, first.status);
        review(second, 2);
        assertTrue(second.workers.isEmpty());
        CivilianDispatch.close(city, first, 8);
        assertEquals(IncidentStatus.CLOSED, first.status);
        reload();
        second = city.incident(second.id);
        review(second, 2);
        assertTrue(second.workers.isEmpty());
        review(second, 3);
        assertEquals(Set.of(doctor), second.workers);
        assertEquals(Set.of(doctor), city.incident(first.id).workers);
        String before = CityLifeCodec.encode(city);
        review(second, 3);
        CivilianDispatch.close(city, city.incident(first.id), 9);
        assertEquals(before, CityLifeCodec.encode(city));
        assertEquals(Routine.RESPONDING, city.civilian(doctor).routine);
    }

    @Test void twoCallsDoNotStripOnePostTwiceOrPayTwoWages() throws Exception {
        var incumbent = employ(city, 0);
        var reserve = employ(city, 1);
        var onSite = city.civilian(incumbent);
        onSite.location = POST;
        onSite.routine = Routine.WORKING;
        var a = call();
        var b = call();
        review(a, 1);
        assertEquals(Set.of(reserve), a.workers);
        assertEquals(Routine.WORKING, onSite.routine);
        review(b, 1);
        assertEquals(Set.of(incumbent), b.workers);
        assertTrue(clock.settle(city, onSite, 7, true));
        b.status = IncidentStatus.RECOVERY;
        CivilianDispatch.close(city, b, 8);
        reload();
        var c = call();
        review(c, 2);
        assertEquals(Set.of(incumbent), c.workers);
        assertFalse(clock.settle(city, city.civilian(incumbent), 8, true));
        assertEquals(60, city.business(POST).totalWages);
        assertEquals(city.initialCapital(), city.totalGold());
    }

    @Test void fatigueHandsOffOnlyAfterTravelAndDoesNotRebookBeforeRest() throws Exception {
        clock = new CivilianShifts(7, 720); // Retain the archived detailed-model case.
        UUID first = employ(city, 0), next = employ(city, 1);
        city.civilian(next).fatigue = new CivilianDuty.Fatigue(7 * 1440 + 720, 100, false);
        var call = call();
        review(call, 1);
        assertEquals(Set.of(first), call.workers);
        var exhausted = city.civilian(first);
        CivilianDuty.observe(exhausted, clock, false);
        CivilianDuty.observe(exhausted, new CivilianShifts(7, 1170), false);
        assertTrue(CivilianDuty.resting(exhausted));
        var ambulance = new Route("rescue/clinic", HOME, POST, Mode.BUS, 0, 120, 0, 10, 1,
                ServiceStatus.READY, "verified", List.of());
        transport.register(ambulance);
        exhausted.trip = transport.book(UUID.randomUUID(), new Actor(ActorKind.CIVILIAN, first),
                Purpose.EMERGENCY, List.of(ambulance), 0, "").id();
        exhausted.destination = POST;
        reload();
        call = city.incident(call.id);
        exhausted = city.civilian(first);
        review(call, 2);
        assertEquals(Set.of(first), call.workers);
        transport.advanceOffscreen(exhausted.trip, 10);
        CivilianEmployment.reconcile(city, exhausted, transport.trip(exhausted.trip));
        assertNull(exhausted.trip);
        reload();
        call = city.incident(call.id);
        review(call, 3);
        assertEquals(Set.of(next), call.workers);
        assertEquals(Routine.HOME, city.civilian(first).routine);
        var waiting = call();
        review(waiting, 3);
        assertTrue(waiting.workers.isEmpty());
        assertFalse(waiting.affected.contains(first));
        // The responder was released at the hospital. An off-site rest recovers only one tenth per minute.
        CivilianDuty.observe(city.civilian(first), new CivilianShifts(8, 210), false);
        assertEquals(420, city.civilian(first).fatigue.tenths());
        assertTrue(CivilianDuty.resting(city.civilian(first)));
        review(waiting, 4);
        assertTrue(waiting.workers.isEmpty());
        reload();
        waiting = city.incident(waiting.id);
        CivilianDuty.observe(city.civilian(first), new CivilianShifts(8, 230), false);
        assertEquals(400, city.civilian(first).fatigue.tenths());
        assertFalse(CivilianDuty.resting(city.civilian(first)));
        review(waiting, 5);
        assertEquals(Set.of(first), waiting.workers);
    }

    @Test void overlappingFireAndRoadCallsKeepTheirOwnSpecialistsAndReleaseOnlyTheirPeople() throws Exception {
        String station = "f/0/0/fire_station/0", precinct = "f/0/0/police/0";
        city.registerFacility(station, "FIRE_STATION", 0, 0, "Fire");
        city.registerFacility(precinct, "POLICE", 0, 0, "Police");
        var doctor = employ(city, 0);
        var staff = city.civilians().stream().filter(c -> c.job == Job.CLERK).limit(2).toList();
        var fire = staff.get(0).id;
        var police = staff.get(1).id;
        assertTrue(city.employ(fire, station));
        assertTrue(city.employ(police, precinct));
        var a = city.reportIncident(UUID.randomUUID(), IncidentKind.FIRE, 0, 0, "fixture",
                new Position(0, 66, 1), 7);
        var b = city.reportIncident(UUID.randomUUID(), IncidentKind.ROAD_ACCIDENT, 0, 0, "fixture",
                new Position(1, 66, 0), 7);
        review(a, 3);
        assertEquals(Set.of(fire, doctor), a.workers);
        assertFalse(a.affected.contains(police));
        reload();
        a = city.incident(a.id);
        b = city.incident(b.id);
        review(b, 3);
        assertEquals(Set.of(police), b.workers);
        a.status = IncidentStatus.RECOVERY;
        CivilianDispatch.close(city, a, 8);
        assertEquals(Routine.RESPONDING, city.civilian(police).routine);
        assertEquals(Routine.HOME, city.civilian(fire).routine);
        review(b, 4);
        assertEquals(Set.of(police, doctor), b.workers);
        reload();
        assertEquals(Set.of(fire, doctor), city.incident(a.id).workers);
    }

    @Test void medicalReservationAndCivilianTripExcludeBothRolesEvenAcrossReload() throws Exception {
        var medic = employ(city, 0);
        var rider = employ(city, 1);
        var local = employ(city, 2);
        var out = new Route("road/out", POST, HOME, Mode.TAXI, 0, 128, 2, 16, 1,
                ServiceStatus.READY, "verified", List.of());
        var back = new Route("road/back", HOME, POST, Mode.TAXI, 0, 128, 2, 16, 1,
                ServiceStatus.READY, "verified", List.of());
        transport.register(out);
        transport.register(back);
        var patient = new Actor(ActorKind.PLAYER, UUID.randomUUID());
        var ambulance = transport.book(UUID.randomUUID(), patient, Purpose.EMERGENCY,
                List.of(out, back), 0, TransportState.medicalCrewManifest(medic));
        transport.book(UUID.randomUUID(), new Actor(ActorKind.CIVILIAN, rider), Purpose.COMMUTE, List.of(back), 0, "");
        reload();
        var incident = call();
        CivilianDispatch.review(city, incident, 7, 1, clock, transport, c -> c.id.equals(local));
        assertTrue(incident.workers.isEmpty());
        assertFalse(incident.affected.contains(local));
        assertExclusive();
        assertTrue(transport.cancel(patient, ambulance.id(), 1));
        reload();
        incident = city.incident(incident.id);
        CivilianDispatch.review(city, incident, 7, 2, clock, transport, c -> c.id.equals(local));
        assertEquals(Set.of(medic), incident.workers);
        assertExclusive();
    }
}
