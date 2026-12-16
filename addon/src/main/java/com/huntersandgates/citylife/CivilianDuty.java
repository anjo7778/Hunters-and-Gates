package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.citylife.CityLifeState.Routine;

/** Civilian workload only. Uses observed calendar minutes, never elapsed ticks or combat stamina. */
final class CivilianDuty {
    private CivilianDuty() {}

    // Tenths keep frequent reviews equivalent to a single review of the same activity.
    record Fatigue(long minute, int tenths, boolean resting) {
        Fatigue {
            if (minute < 0 || minute > Long.MAX_VALUE / 24000 * 1440 + 1439
                    || tenths < 0 || tenths > 1000 || (resting ? tenths <= 400 : tenths >= 900))
                throw new IllegalArgumentException("Invalid civilian fatigue");
        }
    }

    static boolean resting(Civilian c) {
        return c.fatigue != null && c.fatigue.resting();
    }

    static boolean availableForExtraDuty(Civilian c) {
        return !resting(c) && (c.fatigue == null || c.fatigue.tenths() < 750);
    }

    static void observe(Civilian c, CivilianShifts clock, boolean dispatched) {
        if (clock.day() < 0) return;
        long now = clock.day() * 1440 + clock.minute();
        var previous = c.fatigue;
        if (previous == null) {
            c.fatigue = new Fatigue(now, 0, false);
            return;
        }
        if (now <= previous.minute()) return;
        // Do not extrapolate the last activity across multiple skipped watches.
        int minutes = (int) Math.min(CivilianShifts.SHIFT, now - previous.minute());
        int rate;
        if (dispatched || c.routine == Routine.RESPONDING || c.routine == Routine.EVACUATING) rate = 2;
        else if (c.trip != null || c.routine == Routine.COMMUTING) rate = 1;
        else rate = switch (c.routine) {
            case WORKING, STUDYING, SHOPPING -> 1;
            case HOME -> c.location.equals(c.home) ? -2 : -1;
            case RECOVERING, SHELTERED -> -2;
            default -> -1;
        };
        if (rate > 0 && c.health < 16) rate++;
        int load = Math.clamp(previous.tenths() + minutes * rate, 0, 1000);
        c.fatigue = new Fatigue(now, load, load >= 900 || previous.resting() && load > 400);
    }

    /** Cover a short gap only at the original post. An arriving colleague must actually be on duty.
     * The incumbent remains WORKING without starting a new paid shift. */
    static boolean holdForRelief(CityLifeState state, Civilian c, CivilianShifts clock,
                                 java.util.function.Predicate<Civilian> reserved) {
        if (clock.day() < 0 || !atPost(c) || !availableForExtraDuty(c) || clock.dutyDay(c) >= 0) return false;
        switch (c.job) {
            case DOCTOR, NURSE, FIREFIGHTER, POLICE -> {}
            default -> { return false; }
        }
        var employer = state.business(c.workplace);
        if (employer == null || !employer.employees.contains(c.id)) return false;
        long startDay = clock.day();
        if (clock.minute() < CivilianShifts.start(c, startDay)) startDay--;
        if (!CivilianShifts.workday(c, startDay)) return false;
        int overtime = (int) (clock.day() - startDay) * 1440 + clock.minute()
                - CivilianShifts.start(c, startDay) - CivilianShifts.SHIFT;
        if (overtime < 0 || overtime >= 30) return false;
        for (var id : employer.employees) {
            var relief = state.civilian(id);
            if (relief != null && relief != c && relief.workplace.equals(c.workplace)
                    && atPost(relief) && clock.working(relief, 0) && !reserved.test(relief)) return false;
        }
        return true;
    }

    static boolean atPost(Civilian c) {
        return !resting(c) && settledAtPost(c);
    }

    static boolean settledAtPost(Civilian c) {
        return c.routine == Routine.WORKING && c.trip == null && c.destination.isEmpty()
                && c.health >= 16 && c.recoveryUntil < 0 && c.location.equals(c.workplace);
    }
}
