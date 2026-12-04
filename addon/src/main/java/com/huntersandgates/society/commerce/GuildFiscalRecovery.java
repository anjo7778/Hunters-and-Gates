package com.huntersandgates.society.commerce;

import java.util.Objects;

/** Observed liquidity recovery, never a second ledger or a legal bankruptcy settlement. */
public record GuildFiscalRecovery(Stage stage, long observedCycle, int shortfallDays, int recoveryDays) {
    public enum Stage { HEALTHY, WATCH, RESTRUCTURING }
    public static final int CONFIRM_DAYS = 3;
    public GuildFiscalRecovery {
        Objects.requireNonNull(stage);
        if (observedCycle < -1 || shortfallDays < 0 || shortfallDays > CONFIRM_DAYS
                || recoveryDays < 0 || recoveryDays >= CONFIRM_DAYS
                || shortfallDays > 0 && recoveryDays > 0
                || stage == Stage.HEALTHY && (shortfallDays != 0 || recoveryDays != 0)
                || stage == Stage.WATCH && (shortfallDays == 0 || shortfallDays >= CONFIRM_DAYS || recoveryDays != 0)
                || stage != Stage.RESTRUCTURING && recoveryDays != 0
                || observedCycle == -1 && stage != Stage.HEALTHY)
            throw new IllegalArgumentException("Invalid guild recovery checkpoint");
    }
    public static GuildFiscalRecovery initial() { return new GuildFiscalRecovery(Stage.HEALTHY, -1, 0, 0); }
    public boolean freezesDiscretionarySpending() { return stage == Stage.RESTRUCTURING; }

    /** Only actual consecutive observations count; missing days never manufacture insolvency or recovery. */
    public GuildFiscalRecovery observe(long cycle, long balance, long dailyCommitment) {
        if (cycle < 0 || balance < 0 || dailyCommitment < 0) throw new IllegalArgumentException("Invalid guild liquidity observation");
        if (cycle <= observedCycle) return this;
        boolean consecutive = observedCycle >= 0 && cycle - observedCycle == 1;
        int shortfall = consecutive ? shortfallDays : 0;
        int recovered = consecutive ? recoveryDays : 0;
        if (balance < dailyCommitment) {
            shortfall = Math.min(CONFIRM_DAYS, shortfall + 1);
            return new GuildFiscalRecovery(stage == Stage.RESTRUCTURING || shortfall == CONFIRM_DAYS
                    ? Stage.RESTRUCTURING : Stage.WATCH, cycle, shortfall, 0);
        }
        if (stage == Stage.RESTRUCTURING) {
            // Compare without overflowing the two-day reserve.
            boolean enough = balance - dailyCommitment >= dailyCommitment;
            recovered = enough ? recovered + 1 : 0;
            if (recovered < CONFIRM_DAYS) return new GuildFiscalRecovery(Stage.RESTRUCTURING, cycle, 0, recovered);
        }
        return new GuildFiscalRecovery(Stage.HEALTHY, cycle, 0, 0);
    }

    /** Protect the next native payroll; never debit funds or cancel existing obligations. */
    public boolean permits(long balance, long dailyCommitment, long proposedSpend) {
        if (balance < 0 || dailyCommitment < 0 || proposedSpend < 0) return false;
        return !freezesDiscretionarySpending() && balance >= dailyCommitment && balance - dailyCommitment >= proposedSpend;
    }
}
