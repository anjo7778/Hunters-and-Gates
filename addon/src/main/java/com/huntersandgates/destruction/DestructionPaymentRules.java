package com.huntersandgates.destruction;

import java.util.function.BooleanSupplier;

/** Pure ordinary-operation settlement rules. Durable debit/receipt identity belongs to the saved journal. */
final class DestructionPaymentRules {
    record Result(boolean restored, long charged, boolean refundPending, String reason) {}
    private DestructionPaymentRules() {}
    static Result execute(long fee, BooleanSupplier reserve, BooleanSupplier refund, BooleanSupplier write) {
        if (fee < 1 || reserve == null || refund == null || write == null) throw new IllegalArgumentException("Invalid repair settlement");
        if (!reserve.getAsBoolean()) return new Result(false,0,false,"unfunded");
        boolean restored = false;
        String reason = "write_denied";
        try { restored = write.getAsBoolean(); }
        catch (RuntimeException failed) { reason = "write_failed"; }
        if (restored) return new Result(true,fee,false,"restored");
        boolean returned;
        try { returned = refund.getAsBoolean(); }
        catch (RuntimeException failed) { returned = false; }
        return new Result(false,returned ? 0 : fee,!returned,returned ? reason : "refund_pending");
    }
}
