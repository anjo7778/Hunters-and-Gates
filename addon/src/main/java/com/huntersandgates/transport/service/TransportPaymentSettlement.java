package com.huntersandgates.transport.service;

import com.huntersandgates.transport.service.TransportState.Actor;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Whole-price settlement using the existing transport refund owner.
 *
 * Both wallet callbacks must be synchronous and must return false only after
 * leaving their authoritative account unchanged. They must not mutate the
 * transport ledger. An exception has an indeterminate outcome: propagate it,
 * without inventing a rejection, retrying a payment or creating a refund.
 * In particular, a failed external-bank rollback is not a refundable refusal.
 *
 * A known recipient refusal retains every debited unit in the original saved
 * refund ledger before the caller attempts its ordinary refund. This does not
 * make separate native wallet and Society save files crash-atomic.
 */
final class TransportPaymentSettlement {
    private TransportPaymentSettlement() {}

    static boolean settle(TransportState state, Actor payer, long amount,
                          BooleanSupplier debit, BooleanSupplier credit, Runnable changed) {
        Objects.requireNonNull(debit, "debit");
        Objects.requireNonNull(credit, "credit");
        Objects.requireNonNull(changed, "changed");
        // Reserve capacity for retention and a later claim before moving money.
        // This is a same-thread preflight, not a reservation for callbacks that
        // re-enter this ledger or invoke arbitrary external transaction code.
        if (state == null || !state.canRetainRefund(payer, amount)) return false;
        if (!apply(debit, "debit", payer, amount)) return false;
        if (apply(credit, "recipient credit", payer, amount)) return true;
        if (!state.retainRefund(payer, amount))
            throw new IllegalStateException("Funded transport refund changed during same-thread settlement");
        changed.run();
        return false;
    }

    private static boolean apply(BooleanSupplier operation, String stage, Actor payer, long amount) {
        try { return operation.getAsBoolean(); }
        catch (RuntimeException uncertain) {
            throw new IllegalStateException("Indeterminate transport " + stage + " for " + payer
                    + ", amount=" + amount + "; no automatic retry or compensating refund", uncertain);
        }
    }
}
