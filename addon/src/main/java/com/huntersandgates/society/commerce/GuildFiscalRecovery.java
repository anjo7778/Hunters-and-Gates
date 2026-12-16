package com.huntersandgates.society.commerce;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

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

    record OpenOffer(UUID id, long expiresCycle, long signingBonus, long salary) {}

    /** Reconstruct commitments from the current office offers, without reserving money twice.
     * For acceptance, proposedSpend already includes the terms of the settling offer. */
    boolean permitsWithOffers(long balance, long payroll, long proposedSpend, long cycle,
                              List<OpenOffer> offers, UUID settling) {
        if (cycle < 0 || !permits(balance, payroll, proposedSpend)) return false;
        long free = balance - payroll - proposedSpend;
        var seen = new HashSet<UUID>();
        for (var offer : offers) {
            if (offer.expiresCycle < cycle) continue;
            if (offer.id == null || !seen.add(offer.id) || offer.signingBonus < 0 || offer.salary < 0) return false;
            if (offer.id.equals(settling)) {
                if (offer.signingBonus > proposedSpend || offer.salary != proposedSpend - offer.signingBonus) return false;
                continue;
            }
            if (offer.signingBonus > free || offer.salary > free - offer.signingBonus) return false;
            free -= offer.signingBonus + offer.salary;
        }
        return settling == null || seen.contains(settling);
    }

    /** Protect the next native payroll; never debit funds or cancel existing obligations. */
    public boolean permits(long balance, long dailyCommitment, long proposedSpend) {
        if (balance < 0 || dailyCommitment < 0 || proposedSpend < 0) return false;
        return !freezesDiscretionarySpending() && balance >= dailyCommitment && balance - dailyCommitment >= proposedSpend;
    }
}
