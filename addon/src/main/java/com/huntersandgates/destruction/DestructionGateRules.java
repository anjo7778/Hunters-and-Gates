package com.huntersandgates.destruction;

import com.huntersandgates.monster.MonsterSocietyState;
import java.util.UUID;

/** Pure incident eligibility rules shared by the runtime bridge and saved-state regression tests. */
public final class DestructionGateRules {
    public enum Clearance { UNKNOWN, ACTIVE, CLEARED }
    private DestructionGateRules() {}
    public static Clearance clearance(MonsterSocietyState state, UUID incident) {
        if (state == null || incident == null) return Clearance.UNKNOWN;
        var ledger = state.disasters();
        var record = ledger.incident(incident).orElse(null);
        if (record == null) return Clearance.UNKNOWN;
        return record.nativeResolved() && ledger.canResolve(state,incident) ? Clearance.CLEARED : Clearance.ACTIVE;
    }
}
