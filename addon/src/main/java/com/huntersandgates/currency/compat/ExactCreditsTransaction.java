package com.huntersandgates.currency.compat;

/** A whole-price operation against one authoritative account, with rollback on a short native operation. */
final class ExactCreditsTransaction {
    private ExactCreditsTransaction() {}
    static final long MAX_BALANCE = 1_000_000_000_000_000L;

    interface Account {
        long balance();
        boolean represents(long amount);
        boolean change(long amount, boolean credit, boolean simulate);
        Object checkpoint();
        void restore(Object checkpoint);
    }

    static boolean canApply(Account account, long amount, boolean credit) {
        if (account == null || amount < 0 || amount > MAX_BALANCE) return false;
        long before = account.balance();
        if (before < 0 || before > MAX_BALANCE || !account.represents(before)) return false;
        if (amount == 0) return true;
        if (credit ? amount > MAX_BALANCE - before : amount > before) return false;
        long after = credit ? before + amount : before - amount;
        return account.represents(amount) && account.represents(after) && account.change(amount, credit, true);
    }

    static boolean apply(Account account, long amount, boolean credit) {
        if (!canApply(account, amount, credit)) return false;
        if (amount == 0) return true;
        long before = account.balance();
        long expected = credit ? before + amount : before - amount;
        Object checkpoint = account.checkpoint();
        boolean committed = false;
        try {
            committed = account.change(amount, credit, false) && account.balance() == expected;
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) {
                account.restore(checkpoint);
                if (account.balance() != before)
                    throw new IllegalStateException("Currency rollback did not restore the authoritative account");
            }
        }
    }
}
