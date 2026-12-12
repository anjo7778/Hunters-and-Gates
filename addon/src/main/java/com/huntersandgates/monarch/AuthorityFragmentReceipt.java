package com.huntersandgates.monarch;

import java.util.Objects;
import java.util.UUID;

/** Native inventory/lot evidence for one prepared operation; never an Authority grant. */
public record AuthorityFragmentReceipt(UUID transaction, UUID fragment, UUID receipt, long revision, Role role) {
    public enum Role { ISSUED, RECEIVED, REMOVED, CONSUMED }
    private static final UUID NIL = new UUID(0, 0);
    public AuthorityFragmentReceipt {
        Objects.requireNonNull(transaction); Objects.requireNonNull(fragment);
        Objects.requireNonNull(receipt); Objects.requireNonNull(role);
        if (NIL.equals(transaction) || NIL.equals(fragment) || NIL.equals(receipt) || revision < 1)
            throw new IllegalArgumentException("Invalid native Authority custody receipt");
    }
}
