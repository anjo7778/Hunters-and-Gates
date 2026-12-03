package com.huntersandgates.phone;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A projection and an expiring collection quote, never a second wallet or escrow ledger. */
public final class PhoneBank {
    public static final int MAX_PAYMENTS = 1024, MAX_VISIBLE = 24, MAX_REASON = 96, MAX_MESSAGE = 256;
    public static final long LEASE_TICKS = 1200, MAX_PAYMENT = 1_000_000_000_000L;
    record Receipt(UUID owner, UUID id, long amount, String reason) {
        Receipt {
            Objects.requireNonNull(owner); Objects.requireNonNull(id); Objects.requireNonNull(reason);
            if (amount < 1 || amount > MAX_PAYMENT || reason.length() > MAX_REASON)
                throw new IllegalArgumentException("Invalid payable");
        }
    }
    record Quote(long wallet, List<Receipt> receipts) {
        Quote {
            receipts = List.copyOf(receipts);
            if (wallet < 0 || receipts.size() > MAX_PAYMENTS
                    || receipts.stream().map(Receipt::id).distinct().count() != receipts.size())
                throw new IllegalArgumentException("Invalid native bank quote");
        }
        long pending() { return receipts.stream().mapToLong(Receipt::amount).sum(); }
    }
    public record Payment(long amount, String reason) {
        public Payment {
            if (amount < 1 || amount > MAX_PAYMENT || reason == null || reason.length() > MAX_REASON)
                throw new IllegalArgumentException("Invalid payment preview");
        }
    }
    public record View(boolean available, long wallet, long pending, int count, List<Payment> payments,
                       UUID token, String message) {
        public View {
            payments = List.copyOf(payments);
            if (wallet < 0 || pending < 0 || pending > MAX_PAYMENTS * MAX_PAYMENT || count < 0 || count > MAX_PAYMENTS
                    || payments.size() != Math.min(count, MAX_VISIBLE) || message == null || message.length() > MAX_MESSAGE
                    || (count == 0) != (pending == 0) || payments.stream().mapToLong(Payment::amount).sum() > pending
                    || (count <= MAX_VISIBLE && payments.stream().mapToLong(Payment::amount).sum() != pending)
                    || (!available && (wallet != 0 || pending != 0 || token != null))
                    || (token != null && count == 0)) throw new IllegalArgumentException("Invalid wallet view");
        }
    }
    record Lease(UUID actor, UUID token, long issued, Quote quote) {
        Lease {
            Objects.requireNonNull(actor); Objects.requireNonNull(token); Objects.requireNonNull(quote);
            if (issued < 0 || quote.receipts().isEmpty()) throw new IllegalArgumentException("Invalid bank lease");
        }
        boolean permits(UUID player, UUID supplied, long now, Quote current) {
            return actor.equals(player) && token.equals(supplied) && now >= issued
                    && now - issued <= LEASE_TICKS && quote.equals(current);
        }
    }
    private PhoneBank() {}
    static Quote quote(UUID owner, long wallet, List<Receipt> receipts) {
        return new Quote(wallet, receipts.stream().filter(r -> owner.equals(r.owner()))
                .sorted(Comparator.comparing(Receipt::id)).toList());
    }
    static View view(Quote quote, UUID token, String message) {
        return new View(true, quote.wallet(), quote.pending(), quote.receipts().size(),
                quote.receipts().stream().limit(MAX_VISIBLE).map(r -> new Payment(r.amount(),
                        PhoneInbox.clean(r.reason(), MAX_REASON))).toList(),
                quote.receipts().isEmpty() ? null : token, PhoneInbox.clean(message, MAX_MESSAGE));
    }
    public static View unavailable(String message) {
        return new View(false, 0, 0, 0, List.of(), null, PhoneInbox.clean(message, MAX_MESSAGE));
    }
}
