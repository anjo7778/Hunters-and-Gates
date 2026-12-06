package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.Actor;
import java.util.function.BooleanSupplier;

/** Whole-price server-thread settlement. A rejecting recipient must leave its account unchanged.
 * Failed settlement retains the already debited money under the original payer's native refund.
 * This is in-process accounting; independent mod save files are not a crash-atomic transaction. */
final class TransportPaymentSettlement {
    private TransportPaymentSettlement() {}

    static boolean settle(TransportState state, Actor payer, long amount,
                          BooleanSupplier debit, BooleanSupplier credit, Runnable retryRefund) {
        if (state == null || !state.canRetainRefund(payer, amount) || !debit.getAsBoolean()) return false;
        boolean paid;
        try { paid = credit.getAsBoolean(); }
        catch (RuntimeException rejected) {
            System.getLogger(TransportPaymentSettlement.class.getName()).log(System.Logger.Level.WARNING,
                    "Vehicle settlement rejected; retaining the funded native refund", rejected);
            paid = false;
        }
        if (paid) return true;
        if (!state.retainRefund(payer, amount))
            throw new IllegalStateException("Preflighted funded transport refund changed on the server thread");
        // The persisted claim exists before an immediate retry. Rejection leaves it claimable later.
        try { retryRefund.run(); }
        catch (RuntimeException unavailable) {
            System.getLogger(TransportPaymentSettlement.class.getName()).log(System.Logger.Level.WARNING,
                    "Vehicle settlement refund remains pending", unavailable);
        }
        return false;
    }
}
