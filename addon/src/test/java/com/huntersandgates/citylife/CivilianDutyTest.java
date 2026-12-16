package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CivilianDutyTest {
    private static final String POST = "f/0/0/hospital/0";
    private final CityLifeState city = new CityLifeState();

    CivilianDutyTest() {
        assertTrue(city.bind("a".repeat(64)));
        city.registerFacility("f/0/0/apartment/1", "APARTMENT", 0, 0, "Home");
        city.registerFacility(POST, "HOSPITAL", 0, 0, "Hospital");
    }

    private Civilian employee(int watch) {
        var c = city.civilians().stream().filter(p -> p.job == Job.CLERK
                && Math.floorMod(p.id.hashCode(), 3) == watch).findFirst().orElseThrow();
        assertTrue(city.employ(c.id, POST));
        return c;
    }

    private static CivilianShifts at(long day, int minute) {
        return new CivilianShifts(day + minute / 1440, minute % 1440);
    }

    @Test void lateResponseCommuteAndRestUseCalendarMinutesAcrossReload() {
        var worker = employee(0);
        worker.routine = Routine.COMMUTING;
        CivilianDuty.observe(worker, at(1, 1140), false);
        CivilianDuty.observe(worker, at(1, 1200), false);
        assertEquals(60, worker.fatigue.tenths());
        worker.routine = Routine.RESPONDING;
        var end = at(2, 150); // 02:30
        CivilianDuty.observe(worker, end, false);
        assertEquals(840, worker.fatigue.tenths());
        assertFalse(CivilianDuty.availableForExtraDuty(worker));
        var copy = CityLifeCodec.decode(CityLifeCodec.encode(city)).civilian(worker.id);
        CivilianDuty.observe(copy, end, false);
        CivilianDuty.observe(copy, CivilianShifts.SUSPENDED, false);
        CivilianDuty.observe(copy, at(2, 50), false);
        assertEquals(worker.fatigue, copy.fatigue);
        CivilianDuty.observe(copy, at(2, 180), true);
        assertTrue(CivilianDuty.resting(copy));
        copy.routine = Routine.HOME;
        CivilianDuty.observe(copy, at(2, 429), false);
        assertTrue(CivilianDuty.resting(copy));
        CivilianDuty.observe(copy, at(2, 430), false);
        assertFalse(CivilianDuty.resting(copy));
        assertEquals(400, copy.fatigue.tenths());
    }

    @Test void exhaustionSurvivesCheckpointAndSleepCannotReviveMissedShift() {
        var worker = employee(1);
        long day = 1;
        while (!CivilianShifts.workday(worker, day)) day++;
        int start = CivilianShifts.start(worker, day);
        CivilianDuty.observe(worker, at(day, start - 480), true);
        var watch = at(day, start);
        CivilianDuty.observe(worker, watch, true);
        watch.reviewAttendance(worker);
        assertEquals(day, worker.missedShiftDay);
        assertFalse(watch.working(worker, 1));
        String saved = CityLifeCodec.encode(city);
        assertThrows(IllegalArgumentException.class, () -> CityLifeCodec.decode(
                saved.replace("\"tenths\":960", "\"tenths\":1001")));
        var loaded = CityLifeCodec.decode(saved);
        var copy = loaded.civilian(worker.id);
        assertTrue(CivilianDuty.resting(copy));
        var later = at(day, start + 300);
        CivilianDuty.observe(copy, later, false);
        assertFalse(CivilianDuty.resting(copy));
        assertFalse(later.working(copy, 1));
        copy.location = POST;
        copy.routine = Routine.COMMUTING;
        assertFalse(later.settle(loaded, copy, 1, false));
        assertEquals(0, loaded.business(POST).totalWages);
    }

    @Test void workloadIsIndependentOfPollFrequencyAndBoundsLongGaps() {
        var worker = employee(0);
        worker.routine = Routine.WORKING;
        CivilianDuty.observe(worker, at(1, 100), false);
        var copy = CityLifeCodec.decode(CityLifeCodec.encode(city)).civilian(worker.id);
        for (int i = 101; i <= 580; i++) CivilianDuty.observe(worker, at(1, i), false);
        CivilianDuty.observe(copy, at(1, 580), false);
        assertEquals(worker.fatigue, copy.fatigue);
        assertEquals(480, worker.fatigue.tenths());
        CivilianDuty.observe(copy, at(100, 580), false);
        assertEquals(960, copy.fatigue.tenths());
        worker.health = 14;
        CivilianDuty.observe(worker, at(1, 600), false);
        assertEquals(520, worker.fatigue.tenths());
    }

    @Test void overnightIncumbentWaitsForPresentUnreservedReliefWithoutExtraPay() {
        var night = employee(2);
        var morning = employee(0);
        long day = 1;
        while (!CivilianShifts.workday(night, day) || !CivilianShifts.workday(morning, day + 1)) day++;
        night.location = POST;
        var start = at(day, CivilianShifts.start(night, day));
        start.beginCommute(night);
        assertTrue(start.settle(city, night, 1, false));
        int end = start.minute() + 480;
        var change = at(day, end + 29);
        assertTrue(change.working(morning, 0));
        change.beginCommute(morning);
        morning.destination = POST;
        assertTrue(CivilianDuty.holdForRelief(city, night, change, c -> false));
        assertFalse(change.settle(city, night, 3, false));
        assertFalse(change.settle(city, morning, 3, false));
        assertEquals(60, city.business(POST).totalWages);
        var loaded = CityLifeCodec.decode(CityLifeCodec.encode(city));
        var incumbent = loaded.civilian(night.id);
        var replacement = loaded.civilian(morning.id);
        replacement.location = POST;
        replacement.destination = "";
        assertTrue(CivilianDuty.holdForRelief(loaded, incumbent, change, c -> false));
        assertTrue(change.settle(loaded, replacement, 4, false));
        assertTrue(CivilianDuty.holdForRelief(loaded, incumbent, change, c -> true));
        assertFalse(CivilianDuty.holdForRelief(loaded, incumbent, change, c -> false));
        assertTrue(change.transition(incumbent, false));
        assertFalse(change.settle(loaded, replacement, 5, false));
        assertEquals(120, loaded.business(POST).totalWages);
        assertEquals(loaded.initialCapital(), loaded.totalGold());
    }

    @Test void gapCannotForceEndlessOrExhaustedCoverage() {
        var worker = employee(0);
        long day = 1;
        while (!CivilianShifts.workday(worker, day)) day++;
        worker.location = POST;
        worker.routine = Routine.WORKING;
        int end = CivilianShifts.start(worker, day) + 480;
        assertTrue(CivilianDuty.holdForRelief(city, worker, at(day, end), c -> false));
        assertFalse(CivilianDuty.holdForRelief(city, worker, at(day, end + 30), c -> false));
        worker.fatigue = new CivilianDuty.Fatigue(day * 1440 + end, 750, false);
        assertFalse(CivilianDuty.holdForRelief(city, worker, at(day, end), c -> false));
    }
}
