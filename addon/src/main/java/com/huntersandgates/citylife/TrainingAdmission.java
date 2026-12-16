package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Equipment;
import com.huntersandgates.citylife.CityLifeState.Grade;
import com.huntersandgates.citylife.CityLifeState.Outcome;
import com.huntersandgates.citylife.CityLifeState.Property;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;

/** Server-thread admission after the native room, access and encounter checks.
 * No fee, teleport or recovery mutation until the requested session can start. */
final class TrainingAdmission {
    private TrainingAdmission() {}

    static Outcome admit(CityLifeState state, Property property, UUID actor, Equipment scenario, Grade grade,
                         long cycle, boolean injured, long balance, BooleanSupplier placeTarget,
                         Runnable removeTarget, LongPredicate spend) {
        if (scenario == Equipment.RECOVERY) {
            var ledger = state.recoveryUsedCycle;
            if (!injured || ledger.getOrDefault(actor,-1L) >= cycle)
                return deny("Recovery requires an injury and is limited to once per society day.");
            if (!RecoveryRecords.hasRoom(state,actor,cycle))
                return deny("Recovery records are at capacity.");
        }
        long fee = property.mayManage(actor) ? 0 : 20 + grade.ordinal()*10L;
        if (!state.publicFunds.containsKey(property.country()) || state.publicBalance(property.country()) > CityLifeState.MAX_MONEY-fee
                || state.externalInflow > CityLifeState.MAX_MONEY-fee || balance < fee)
            return deny("This supervised session costs " + fee + " native gold.");

        boolean target = switch (scenario) {
            case DUMMY, REFLEX, PRECISION, SIMULATION, POWER_TEST, BARRIER, LABORATORY -> true;
            default -> false;
        };
        long version = property.version(), revision = state.changes();
        if (target && !placeTarget.getAsBoolean()) return deny("The arena target area is obstructed.");
        boolean paid = false;
        try {
            // Placement can run entity join callbacks before the wallet is debited.
            if (target && (property.version() != version || state.changes() != revision))
                return deny("Training conditions changed. Please try again.");
            paid = fee == 0 || spend.test(fee);
            if (!paid) return deny("The training payment was declined.");
        } finally {
            if (target && !paid) removeTarget.run();
        }
        if (fee > 0 && !state.creditPublic(property.country(),fee))
            throw new IllegalStateException("Training account changed after preflight");
        if (scenario == Equipment.RECOVERY) RecoveryRecords.record(state,actor,cycle);
        return new Outcome(true,"Training admission confirmed.",property.id());
    }

    private static Outcome deny(String message) { return new Outcome(false,message,null); }
}
