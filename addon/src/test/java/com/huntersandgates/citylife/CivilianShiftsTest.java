package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.evolution.time.CalendarPosition;
import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivilianShiftsTest {
    private static final String EMPLOYER = "f/0/1/hospital/0";

    private static CityLifeState city() {
        var state = new CityLifeState();
        assertTrue(state.bind("a".repeat(64)));
        state.registerFacility("f/0/0/apartment/1", "APARTMENT", 0, 0, "Cedar");
        state.registerFacility(EMPLOYER, "HOSPITAL", 0, 1, "River");
        return state;
    }

    private static Civilian nightWorker(CityLifeState state) {
        var worker = state.civilians().stream().filter(c -> c.job == Job.CLERK
                && Math.floorMod(c.id.hashCode(), 3) == 2).findFirst().orElseThrow();
        assertTrue(state.employ(worker.id, EMPLOYER));
        worker.routine = Routine.COMMUTING;
        return worker;
    }

    private static long lastWatch(Civilian worker) {
        for (long day = 1; day <= 7; day++)
            if (CivilianShifts.workday(worker, day) && !CivilianShifts.workday(worker, day + 1)) return day;
        throw new AssertionError();
    }

    @Test void individualStartsAndFiveDaysPerWeekPersist() {
        var state = city();
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(state));
        var starts = new HashSet<Integer>();
        var weekends = new HashSet<Integer>();
        for (var c : state.civilians()) {
            if (c.job != Job.CLERK) continue;
            int mask = 0;
            for (int day = 0; day < 7; day++) {
                assertEquals(CivilianShifts.start(c, day), CivilianShifts.start(loaded.civilian(c.id), day));
                if (CivilianShifts.workday(c, day)) mask |= 1 << day;
                assertEquals(CivilianShifts.workday(c, day), CivilianShifts.workday(c, day + 7));
            }
            assertEquals(5, Integer.bitCount(mask));
            starts.add(CivilianShifts.start(c, 0));
            weekends.add(mask);
        }
        assertTrue(starts.size() > 5);
        assertTrue(weekends.size() > 2);
    }

    @Test void crossCityNightWatchSurvivesMidnightAndReloadBeforeDayOff() {
        var state = city();
        var worker = nightWorker(state);
        long day = lastWatch(worker);
        long total = state.totalGold(), gold = worker.gold, cash = state.business(EMPLOYER).cash;
        var evening = CivilianShifts.at(CalendarPosition.fromNativeDayTime(day * 24000 + 17000));
        var morning = CivilianShifts.at(CalendarPosition.fromNativeDayTime(day * 24000 + 20500));
        assertEquals(150, morning.minute());
        assertEquals(day, morning.dutyDay(worker));
        assertFalse(evening.settle(state, worker, 1, false)); // still home
        worker.location = EMPLOYER;
        worker.trip = UUID.randomUUID();
        assertFalse(evening.settle(state, worker, 1, false));
        worker.trip = null;
        worker.destination = worker.home;
        assertFalse(evening.settle(state, worker, 1, false));
        worker.destination = "";
        worker.recoveryUntil = 2;
        assertFalse(evening.settle(state, worker, 1, false));
        worker.recoveryUntil = -1;
        assertTrue(evening.settle(state, worker, 2, false));
        var saved = CityLifeCodec.encode(state);
        var loaded = CityLifeCodec.decode(saved);
        assertEquals(saved, CityLifeCodec.encode(loaded));
        var same = loaded.civilian(worker.id);
        assertFalse(morning.settle(loaded, same, 12, false));
        same.routine = Routine.RESPONDING;
        assertFalse(morning.settle(loaded, same, 13, true));
        assertEquals(Routine.RESPONDING, same.routine);
        assertEquals(gold + 60, same.gold);
        assertEquals(cash - 60, loaded.business(EMPLOYER).cash);
        assertEquals(60, loaded.business(EMPLOYER).totalWages);
        assertEquals(total, loaded.totalGold());
        assertEquals(0, same.city);
        assertEquals(1, loaded.property(same.workplace).city);
        assertThrows(IllegalArgumentException.class, () -> CityLifeCodec.decode(
                saved.replace("\"lastPaidShiftDay\":" + day, "\"lastPaidShiftDay\":-1")));
    }

    @Test void lateArrivalDoesNotRecoverMissedShiftsOrInventMoney() {
        var state = city();
        var worker = nightWorker(state);
        worker.location = EMPLOYER;
        long day = lastWatch(worker);
        int start = CivilianShifts.start(worker, day);
        assertFalse(new CivilianShifts(day, start - 1).working(worker, 0));
        var end = new CivilianShifts(day + 1, start + 480 - 1440);
        assertTrue(end.transition(worker, false));
        assertFalse(end.settle(state, worker, 8, false));
        assertFalse(CivilianShifts.SUSPENDED.settle(state, worker, 9, false));
        var employer = state.business(EMPLOYER);
        worker.gold += employer.cash - 9;
        employer.cash = 9;
        long gold = worker.gold, total = state.totalGold();
        var arrived = new CivilianShifts(day + 14, 1400);
        assertTrue(arrived.settle(state, worker, 80, false));
        assertEquals(9, employer.totalWages);
        assertEquals(0, employer.cash);
        assertEquals(gold + 9, worker.gold);
        assertFalse(new CivilianShifts(day + 21, 1400).settle(state, worker, 90, false));
        assertEquals(total, state.totalGold());
    }


    @Test void twoWeeksAcrossFiveCityIdsMatchWithAndWithoutReloads() {
        assertEquals(simulate(false), simulate(true));
    }

    private static String simulate(boolean reload) {
        var state = new CityLifeState();
        assertTrue(state.bind("c".repeat(64)));
        var workers = new java.util.ArrayList<UUID>();
        for (int city = 0; city < 5; city++) {
            String prefix = "f/0/" + city;
            state.registerFacility(prefix + "/apartment/1", "APARTMENT", 0, city, "Home");
            state.registerFacility(prefix + "/bank/0", "BANK", 0, city, "Work");
            int home = city;
            workers.add(state.civilians().stream().filter(c -> c.city == home && c.job == Job.CLERK)
                    .findFirst().orElseThrow().id);
        }
        for (int i = 0; i < workers.size(); i++) {
            var worker = state.civilian(workers.get(i));
            assertTrue(state.employ(worker.id, "f/0/" + ((i + 1) % 5) + "/bank/0"));
            // Simulate a confirmed arrival, not physical transport.
            worker.location = worker.workplace;
        }
        long total = state.totalGold();
        for (int day = 0; day < 14; day++) {
            var noon = CivilianShifts.at(CalendarPosition.fromNativeDayTime(day * 24000L + 6000));
            for (UUID id : workers) {
                var worker = state.civilian(id);
                worker.routine = Routine.COMMUTING;
                assertEquals(CivilianShifts.workday(worker, day), noon.settle(state, worker, day * 9L, false));
            }
            if (reload) state = CityLifeCodec.decode(CityLifeCodec.encode(state));
            for (UUID id : workers) assertFalse(noon.settle(state, state.civilian(id), day * 9L + 1, false));
            assertEquals(total, state.totalGold());
        }
        for (UUID id : workers) {
            var worker = state.civilian(id);
            assertEquals(500, worker.gold);
            assertEquals(300, state.business(worker.workplace).totalWages);
        }
        return CityLifeCodec.encode(state);
    }

    @Test void calloutAndOrdinaryAttendanceShareOneReceiptAndOverflowIsAtomic() {
        var state = city();
        var worker = nightWorker(state);
        var watch = new CivilianShifts(lastWatch(worker), 1380);
        worker.routine = Routine.RESPONDING;
        var business = state.business(worker.workplace);
        business.totalWages = Long.MAX_VALUE - 59;
        String before = CityLifeCodec.encode(state);
        assertFalse(watch.settle(state, worker, 1, true));
        assertEquals(before, CityLifeCodec.encode(state));
        business.totalWages = 0;
        assertTrue(watch.settle(state, worker, 1, true));
        worker.location = EMPLOYER;
        worker.routine = Routine.COMMUTING;
        assertFalse(watch.settle(state, worker, 2, false));
        assertEquals(60, business.totalWages);
    }

    @Test void legacyCycleCannotBeReplayedWhenCalendarIsEnabled() {
        var state = city();
        var worker = nightWorker(state);
        worker.location = EMPLOYER;
        assertTrue(CivilianShifts.LEGACY.settle(state, worker, 6, false));
        String legacy = CityLifeCodec.encode(state);
        assertFalse(legacy.contains("lastPaidShiftDay"));
        var loaded = CityLifeCodec.decode(legacy);
        var same = loaded.civilian(worker.id);
        var shift = new CivilianShifts(lastWatch(same), 1400);
        assertFalse(shift.settle(loaded, same, 6, false));
        assertFalse(shift.settle(loaded, same, 7, false));
        assertEquals(60, loaded.business(EMPLOYER).totalWages);
    }

    @Test void generatedHospitalAttendanceAfterReloadNeedsCurrentSlotAndCivilDay() {
        var state = city();
        var doctor = nightWorker(state);
        assertEquals(Job.DOCTOR, doctor.job);
        var current = CivilianShifts.basic(CalendarPosition.fromNativeDayTime(24000L));
        doctor.location = EMPLOYER;
        doctor.lastRoutineSlot = 0;
        assertTrue(current.settle(state, doctor, 4, false));
        var saved = CityLifeCodec.encode(state);
        var restored = CityLifeCodec.decode(saved);
        var same = restored.civilian(doctor.id);
        assertTrue(current.attending(same, 0));
        assertFalse(current.attending(same, 1));
        assertFalse(CivilianShifts.SUSPENDED.attending(same, 0));
        assertFalse(CivilianShifts.basic(CalendarPosition.fromNativeDayTime(48000L)).attending(same, 0));
        assertEquals(saved, CityLifeCodec.encode(restored));
        same.lastRoutineSlot = 1;
        assertFalse(current.settle(restored, same, 4, false));
        assertTrue(current.attending(same, 1));
        assertEquals(doctor.gold, same.gold);
        assertEquals(state.business(EMPLOYER).totalWages, restored.business(EMPLOYER).totalWages);
    }
}
