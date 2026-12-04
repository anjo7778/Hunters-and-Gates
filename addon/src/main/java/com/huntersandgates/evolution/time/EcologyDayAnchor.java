package com.huntersandgates.evolution.time;

/**
 * Monotonic migration of the existing ecology day counter. Old incident days
 * stay in their original numeric domain. Activation retains today's value;
 * subsequent civil midnights advance that counter. This is not a civil date.
 */
public record EcologyDayAnchor(long dayAtAnchor, long gameTimeAnchor,
                               long civilDayAnchor, boolean calendarDriven) {
    public EcologyDayAnchor {
        if (dayAtAnchor < 0 || dayAtAnchor > CalendarPosition.MAX_SOLAR_DAY
                || gameTimeAnchor < 0 || civilDayAnchor < 0)
            throw new IllegalArgumentException("Unsupported ecology day anchor");
    }

    public static EcologyDayAnchor legacy(long gameTime, long civilDay) {
        if (gameTime < 0) throw new IllegalArgumentException("Negative native game time");
        // Preserve the current legacy partial-day position until opt-in.
        return new EcologyDayAnchor(gameTime / 24_000, gameTime - gameTime % 24_000, civilDay, false);
    }

    public long day(long currentGameTime, long currentCivilDay) {
        if (currentGameTime < 0 || currentCivilDay < 0)
            throw new IllegalArgumentException("Negative ecology sample");
        long delta;
        if (calendarDriven) {
            if (currentCivilDay < civilDayAnchor) throw new IllegalStateException("Calendar moved behind ecology anchor");
            delta = currentCivilDay - civilDayAnchor;
        } else {
            if (currentGameTime < gameTimeAnchor) throw new IllegalStateException("Native time moved behind ecology anchor");
            delta = (currentGameTime - gameTimeAnchor) / 24_000;
        }
        long result = Math.addExact(dayAtAnchor, delta);
        if (result > CalendarPosition.MAX_SOLAR_DAY) throw new IllegalStateException("Ecology day range exhausted");
        return result;
    }

    public EcologyDayAnchor switchMode(boolean calendar, long nativeGameTime,
                                       long oldCivilDay, long newCivilDay) {
        return new EcologyDayAnchor(day(nativeGameTime, oldCivilDay), nativeGameTime, newCivilDay, calendar);
    }
}
