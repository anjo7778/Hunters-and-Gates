package com.huntersandgates.tournament;

import java.util.UUID;

/** Standalone Java 21 checks; no native tournament or game world is simulated. */
public final class AnnualTournamentScheduleCheck {
    private static final UUID A = new UUID(1, 2), B = new UUID(3, 4);
    private static int checks;
    private static void check(boolean ok) { checks++; if (!ok) throw new AssertionError("Check " + checks); }
    private static void rejects(Runnable r) {
        checks++;
        try { r.run(); } catch (IllegalArgumentException | IllegalStateException expected) { return; }
        throw new AssertionError("Expected rejection " + checks);
    }
    public static void main(String[] args) {
        var off = AnnualTournamentSchedule.disabled();
        check(!off.enabled() && off.dueYear(A, 365) == 0 && off.disable() == off);
        var schedule = off.enable(A, 0);
        check(schedule.firstYear() == 2 && schedule.dueYear(A, 0) == 0);
        check(schedule.enable(A, 365) == schedule);
        check(schedule.dueYear(B, 365) == 0);
        check(schedule.dueYear(A, 365) == 2 && schedule.dueYear(A, 394) == 2);
        check(schedule.dueYear(A, 395) == 0);
        check(schedule.dueYear(A, 730) == 3);
        rejects(() -> schedule.offered(B, 365, 2));
        rejects(() -> schedule.offered(A, 365, 3));
        rejects(() -> schedule.offered(A, 395, 2));
        var offered = schedule.offered(A, 365, 2);
        check(offered.lastOfferedYear() == 2 && offered.dueYear(A, 366) == 0);
        rejects(() -> offered.offered(A, 365, 2));
        check(offered.disable().enable(B, 0).firstYear() == 3);
        check(offered.enable(B, 365).dueYear(B, 366) == 0);
        check(offered.enable(B, 365).dueYear(B, 730) == 3);
        check(AnnualTournamentSchedule.eventId(5, 2).equals(AnnualTournamentSchedule.eventId(5, 2)));
        check(!AnnualTournamentSchedule.eventId(5, 2).equals(AnnualTournamentSchedule.eventId(5, 3)));
        check(!AnnualTournamentSchedule.eventId(5, 2).equals(AnnualTournamentSchedule.eventId(6, 2)));
        rejects(() -> off.enable(A, -1));
        rejects(() -> new AnnualTournamentSchedule(null, 2, 0));
        rejects(() -> new AnnualTournamentSchedule(A, 4, 4));
        rejects(() -> AnnualTournamentSchedule.eventId(5, 0));
        var far = off.enable(A, Long.MAX_VALUE);
        check(far.dueYear(A, Long.MAX_VALUE) == 0);
        // 200 consecutive 365-day years. Exercise missed, offered and reactivated windows.
        var rolling = off.enable(A, 0);
        for (long year = 2; year <= 201; year++) {
            long firstDay = (year - 1) * 365;
            for (int d = 0; d < 365; d++)
                check(rolling.dueYear(A, firstDay + d) == (d < 30 ? year : 0));
            if (year % 3 != 0) {
                rolling = rolling.offered(A, firstDay + 29, year);
                check(rolling.dueYear(A, firstDay + 29) == 0);
                check(rolling.disable().enable(B, firstDay).dueYear(B, firstDay) == 0);
            }
        }
        System.out.println("PASS: " + checks + " annual tournament schedule assertions");
    }
}
