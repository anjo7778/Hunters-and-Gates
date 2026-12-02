package com.huntersandgates.phone;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Bounded view of existing auction escrow. No item stacks, bidder identities or raw NPC data on the wire. */
public final class PhoneMarket {
    public static final int MAX_ROWS = 48, MAX_TOTAL = 512, MAX_TITLE = 160, MAX_ITEM = 256, MAX_MESSAGE = 256;
    public static final long MAX_PRICE = 1_000_000_000_000L, LEASE_TICKS = 1200;
    public enum Action { NONE, BID_MINIMUM, CANCEL, CLAIM }
    public record Row(String title, String item, int quantity, int damage, int maxDamage,
                      String status, long reserve, long bid, long nextBid, long debit,
                      long endsCycle, boolean owned, boolean leading, Action action) {
        public Row {
            Objects.requireNonNull(action); text(title, MAX_TITLE); text(item, MAX_ITEM); text(status, 40);
            if (quantity < 1 || damage < 0 || maxDamage < 0 || (maxDamage > 0 && damage > maxDamage)
                    || reserve < 0 || reserve > MAX_PRICE || bid < 0 || bid > MAX_PRICE
                    || nextBid < 0 || nextBid > MAX_PRICE || debit < 0 || debit > nextBid || endsCycle < 0)
                throw new IllegalArgumentException("Invalid market row");
            if (action == Action.BID_MINIMUM && (owned || nextBid < 1 || debit < 1)
                    || ((action == Action.CANCEL || action == Action.CLAIM) && !owned))
                throw new IllegalArgumentException("Invalid market action");
        }
    }
    public record View(boolean available, int total, List<Row> rows, UUID token, String message) {
        public View {
            rows = List.copyOf(rows); text(message, MAX_MESSAGE);
            if (total < 0 || total > MAX_TOTAL || rows.size() > MAX_ROWS || rows.size() > total
                    || (!available && (total != 0 || token != null))
                    || (token != null && rows.stream().noneMatch(r -> r.action() != Action.NONE)))
                throw new IllegalArgumentException("Invalid marketplace view");
        }
    }
    private PhoneMarket() {}
    public static View unavailable(String message) {
        return new View(false, 0, List.of(), null, PhoneInbox.clean(message, MAX_MESSAGE));
    }
    static boolean withinLease(long issued, long now) {
        return issued >= 0 && now >= issued && now - issued <= LEASE_TICKS;
    }
    static boolean sameOffer(Row expected, Row actual, Action requested) {
        return expected != null && expected.equals(actual) && expected.action() == requested && requested != Action.NONE;
    }
    private static void text(String value, int max) {
        if (value == null || value.length() > max) throw new IllegalArgumentException("Invalid market text");
    }
}
