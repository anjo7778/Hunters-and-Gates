package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.citylife.CityLifeState.Job;
import com.huntersandgates.citylife.CityLifeState.Routine;
import com.huntersandgates.evolution.time.CalendarPosition;

/** A read-only slice of the world calendar. No elapsed-time conversion or offline attendance. */
record CivilianShifts(long day, int minute, boolean detailed) {
    // The production calendar uses the same daylight window as routine parts 0 and 1.
    // Keep the old model isolated for archived compatibility cases.
    static CivilianShifts basic(CalendarPosition position) {
        return new CivilianShifts(position.civilDay(), position.civilMinute(), false);
    }

    CivilianShifts(long day, int minute) {
        this(day, minute, day >= 0);
    }

    boolean resting(Civilian person) {
        return detailed && CivilianDuty.resting(person);
    }

    static final CivilianShifts LEGACY = new CivilianShifts(-1, 0);
    static final CivilianShifts SUSPENDED = new CivilianShifts(-2, 0);
    private static final int DAY = 1440;
    static final int SHIFT = 480;

    static CivilianShifts at(CalendarPosition position) {
        return new CivilianShifts(position.civilDay(), position.civilMinute());
    }

    // Stable from the existing identity, including after a job change or reload.
    // Essential services rotate across three watches. Other jobs start between 07:00 and 10:59.
    static int start(Civilian person, long day) {
        int seed = person.id.hashCode();
        int variation = Math.floorMod(Long.hashCode(day * 0x9E3779B97F4A7C15L) ^ seed, 30);
        return switch (person.job) {
            case DOCTOR, NURSE, POLICE, FIREFIGHTER, SOLDIER ->
                    360 + SHIFT * Math.floorMod(seed, 3) + variation;
            case COOK -> 600 + Math.floorMod(seed, 240) + variation;
            default -> 420 + Math.floorMod(seed, 210) + variation;
        };
    }

    static boolean workday(Civilian person, long day) {
        if (day < 0 || person.job == Job.STUDENT || person.job == Job.RETIRED) return false;
        int offset = switch (person.job) {
            case TEACHER, RESEARCHER -> 0;
            default -> Math.floorMod(Integer.rotateLeft(person.id.hashCode(), 11), 7);
        };
        return (day + offset) % 7 < 5;
    }

    /** The start date owns both halves of an overnight shift, even before a day off. */
    long dutyDay(Civilian person) {
        if (day < 0) return -1;
        if (!detailed) return switch (person.job) {
            case STUDENT, RETIRED -> -1;
            // Essential posts remain on call. Arrival, health and reservations still gate service.
            case DOCTOR, NURSE, POLICE, FIREFIGHTER -> day;
            default -> minute >= 360 && minute < 1080 ? day : -1;
        };
        if (workday(person, day)) {
            int elapsed = minute - start(person, day);
            if (elapsed >= 0 && elapsed < SHIFT) return day;
        }
        if (workday(person, day - 1) && minute + DAY < start(person, day - 1) + SHIFT) return day - 1;
        return -1;
    }

    boolean working(Civilian person, int dayPart) {
        if (person.workplace.isEmpty()) return false;
        if (day == LEGACY.day) return dayPart < 2;
        long duty = dutyDay(person);
        return duty >= 0 && !resting(person) && (!detailed || person.missedShiftDay == null || duty > person.missedShiftDay);
    }

    void beginCommute(Civilian person) {
        person.routine = Routine.COMMUTING;
        long duty = dutyDay(person);
        if (detailed && duty >= 0) person.commuteShiftDay = duty;
    }

    static void missCommute(Civilian person) {
        Long date = person.commuteShiftDay;
        if (date == null) return;
        if ((person.lastPaidShiftDay == null || date > person.lastPaidShiftDay)
                && (person.missedShiftDay == null || date > person.missedShiftDay)) person.missedShiftDay = date;
        person.commuteShiftDay = null;
    }

    // Do not cancel an existing journey just because the scheduled watch ended.
    void reviewCommute(Civilian person) {
        if (day >= 0 && person.commuteShiftDay != null && person.commuteShiftDay <= day
                && person.commuteShiftDay != dutyDay(person)) missCommute(person);
    }

    void reviewAttendance(Civilian person) {
        reviewCommute(person);
        if (!detailed || person.workplace.isEmpty() || !CivilianDuty.resting(person) && person.recoveryUntil < 0) return;
        long duty = dutyDay(person);
        if (duty >= 0 && (person.lastPaidShiftDay == null || duty > person.lastPaidShiftDay)
                && (person.missedShiftDay == null || duty > person.missedShiftDay)) person.missedShiftDay = duty;
    }

    boolean transition(Civilian person, boolean due) {
        if (day < 0 || person.recoveryUntil >= 0 || person.workplace.isEmpty()) return false;
        if (resting(person) && person.routine != Routine.HOME) return true;
        boolean attending = person.routine == Routine.COMMUTING || person.routine == Routine.WORKING;
        return due != attending;
    }

    /** Check a settled shift without beginning a journey, advancing the clock or paying again. */
    boolean attending(Civilian person, long currentSlot) {
        if (person == null || day < 0 || currentSlot < 0 || person.lastRoutineSlot != currentSlot
                || person.routine != Routine.WORKING || person.workplace.isEmpty()
                || !person.workplace.equals(person.location) || person.trip != null || !person.destination.isEmpty()
                || person.health <= 0 || person.recoveryUntil >= 0 || person.commuteShiftDay != null) return false;
        long duty = dutyDay(person);
        // The dated settlement marker also exists for a zero wage. It cannot establish arrival by itself.
        return duty >= 0 && !resting(person) && person.lastPaidShiftDay != null && person.lastPaidShiftDay == duty
                && (!detailed || person.missedShiftDay == null || person.missedShiftDay < duty);
    }

    /** Ordinary work requires arrival. Responders use their incident destination instead. */
    boolean settle(CityLifeState state, Civilian person, long cycle, boolean response) {
        if (day == SUSPENDED.day || person.trip != null || !person.destination.isEmpty()
                || person.recoveryUntil >= 0 || person.health <= 0) return false;
        if (response) {
            if (person.routine != Routine.RESPONDING) return false;
        } else if (!person.location.equals(person.workplace) || person.workplace.isEmpty()
                || person.routine != Routine.COMMUTING && person.routine != Routine.WORKING) return false;
        long duty = dutyDay(person);
        if (!response && day >= 0 && (resting(person) || duty < 0
                || detailed && person.missedShiftDay != null && duty <= person.missedShiftDay
                || person.commuteShiftDay != null && person.commuteShiftDay != duty)) return false;
        if (!response) {
            person.commuteShiftDay = null;
            person.routine = Routine.WORKING;
        }
        // Outside a scheduled watch, an actual call-out counts towards that civil day's pay.
        return state.payWork(person.id, cycle, duty >= 0 ? duty : day, response);
    }
}
