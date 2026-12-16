package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.evolution.time.CalendarPosition;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CivilianBasicRoutineTest {
    private static final String HOME = "f/0/0/apartment/1";
    private static final String SHOP = "f/0/0/shop/0";
    private static final String POST = "f/0/0/hospital/0";

    private static CivilianShifts at(long solarUnit) {
        return CivilianShifts.basic(CalendarPosition.fromNativeDayTime(6 * 24_000L + solarUnit));
    }

    private static CityLifeState city() {
        var state = new CityLifeState();
        assertTrue(state.bind("e".repeat(64)));
        state.registerFacility(HOME, "APARTMENT", 0, 0, "Home");
        state.registerFacility(SHOP, "SHOP", 0, 0, "Market");
        state.registerFacility(POST, "HOSPITAL", 0, 0, "Care");
        return state;
    }

    private static Civilian employ(CityLifeState state, String facility) {
        var person = state.civilians().stream().filter(c -> c.job == Job.CLERK && c.workplace.isEmpty())
                .findFirst().orElseThrow();
        assertTrue(state.employ(person.id, facility));
        return person;
    }

    private static CityLifeState reload(CityLifeState state) {
        String saved = CityLifeCodec.encode(state);
        var result = CityLifeCodec.decode(saved);
        assertEquals(saved, CityLifeCodec.encode(result));
        return result;
    }

    @Test void daylightUsesCalendarAndPreservesOldDataWithoutApplyingPersonalSchedules() {
        var state = city();
        var person = employ(state, SHOP);
        var oldLoad = new CivilianDuty.Fatigue(100, 920, true);
        person.fatigue = oldLoad;
        person.missedShiftDay = 6L;
        var dawn = at(0);
        assertFalse(dawn.detailed());
        assertTrue(dawn.working(person, 0));
        assertTrue(at(11999).working(person, 1));
        assertFalse(at(12000).working(person, 2));
        assertFalse(at(23999).working(person, 3));
        assertTrue(at(24000).working(person, 0));
        dawn.beginCommute(person);
        assertNull(person.commuteShiftDay);
        person.destination = SHOP;
        assertFalse(dawn.settle(state, person, 6, false));
        person.location = SHOP;
        assertFalse(dawn.settle(state, person, 6, false));
        person.destination = "";
        assertFalse(CivilianShifts.SUSPENDED.settle(state, person, 6, false));
        long total = person.gold + state.business(SHOP).cash;
        assertTrue(dawn.settle(state, person, 6, false));
        state = reload(state);
        person = state.civilian(person.id);
        assertEquals(oldLoad, person.fatigue);
        assertEquals(6L, person.missedShiftDay);
        assertFalse(at(6000).settle(state, person, 7, false));
        assertEquals(total, person.gold + state.business(SHOP).cash);
        assertTrue(at(12000).transition(person, false));
        assertFalse(at(12000).settle(state, person, 8, false));
    }

    private static Incident gate(CityLifeState state) {
        return state.reportIncident(UUID.randomUUID(), IncidentKind.GATE_BREAK, 0, 0, "fixture",
                new Position(0, 66, 0), 6);
    }

    @Test void nightGateUsesFreeSpecialistAndRetainsExclusiveReservationsAfterRestart() {
        var state = city();
        var night = at(15000);
        var onDuty = employ(state, POST);
        onDuty.routine = Routine.WORKING;
        onDuty.location = POST;
        var available = employ(state, POST);
        available.fatigue = new CivilianDuty.Fatigue(100, 930, true);
        var resident = employ(state, SHOP);
        assertTrue(night.working(onDuty, 2));
        assertFalse(night.working(resident, 2));
        var first = gate(state);
        CivilianDispatch.review(state, first, 6, 1, night, null, c -> false);
        assertEquals(Set.of(available.id), first.workers);
        assertEquals(Routine.EVACUATING, resident.routine);
        assertEquals(Routine.WORKING, onDuty.routine);
        state = reload(state);
        var second = gate(state);
        CivilianDispatch.review(state, second, 6, 2, night, null, c -> c.id.equals(onDuty.id));
        assertTrue(second.workers.isEmpty());
        assertFalse(second.affected.contains(resident.id));
        assertEquals(Set.of(available.id), state.incident(first.id).workers);
        CivilianDispatch.review(state, second, 6, 3, night, null, c -> false);
        assertEquals(Set.of(onDuty.id), second.workers);
        assertEquals(Routine.RESPONDING, state.civilian(onDuty.id).routine);
    }
}
