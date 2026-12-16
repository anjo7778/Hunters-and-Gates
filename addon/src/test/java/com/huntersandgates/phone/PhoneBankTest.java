package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneBankTest {
    private static final UUID OWNER = new UUID(0, 1), OTHER = new UUID(0, 2), TOKEN = new UUID(0, 3);
    private static PhoneBank.Receipt payment(UUID owner, int id, long amount) {
        return new PhoneBank.Receipt(owner, new UUID(1,id), amount, "Auction refund");
    }
    @Test void nativeQuoteIsOwnerScopedAndDoesNotMergeEscrowIntoSpendableWallet() {
        var quote = PhoneBank.quote(OWNER, 50, List.of(payment(OTHER, 1, 100), payment(OWNER, 2, 20)));
        var v = PhoneBank.view(quote, TOKEN, "Ready");
        assertEquals(50, v.wallet()); assertEquals(20, v.pending()); assertEquals(1, v.count());
        assertEquals(List.of(new PhoneBank.Payment(20, "Auction refund")), v.payments());
        assertEquals(TOKEN, v.token());
    }
    @Test void authorizationRejectsDifferentActorTokenExpiredAndChangedReceiptsEvenWithSameTotal() {
        var quote = PhoneBank.quote(OWNER, 50, List.of(payment(OWNER, 2, 20)));
        var lease = new PhoneBank.Lease(OWNER, TOKEN, 100, quote);
        assertTrue(lease.permits(OWNER,TOKEN,120,quote));
        assertFalse(lease.permits(OTHER,TOKEN,120,quote));
        assertFalse(lease.permits(OWNER,OTHER,120,quote));
        assertFalse(lease.permits(OWNER,TOKEN,99,quote));
        assertFalse(lease.permits(OWNER,TOKEN,1301,quote));
        assertFalse(lease.permits(OWNER,TOKEN,120,PhoneBank.quote(OWNER, 51, quote.receipts())));
        assertFalse(lease.permits(OWNER,TOKEN,120,PhoneBank.quote(OWNER, 50,List.of(payment(OWNER,3,20)))));
    }
    @Test void boundedPreviewPreservesFullPendingTotal() {
        var rows = new ArrayList<PhoneBank.Receipt>();
        for(int i=0;i<PhoneBank.MAX_PAYMENTS;i++) rows.add(payment(OWNER,i,PhoneBank.MAX_PAYMENT));
        var v = PhoneBank.view(PhoneBank.quote(OWNER,0,rows), TOKEN, "Ready");
        assertEquals(24,v.payments().size()); assertEquals(1024,v.count());
        assertEquals(1024L * PhoneBank.MAX_PAYMENT,v.pending());
        assertNull(PhoneBank.view(PhoneBank.quote(OWNER,0,List.of()), TOKEN, "").token());
    }

    @Test void onlyTheOriginalConnectionCanConsumeTheCurrentQuoteOnce() {
        var quote = PhoneBank.quote(OWNER, 50, List.of(payment(OWNER, 2, 20)));
        var lease = new PhoneBank.Lease(OWNER, TOKEN, 100, quote);
        var sessions = new java.util.WeakHashMap<Object,PhoneBank.Lease>();
        var connection = new Object();
        sessions.put(connection,lease);
        assertNull(PhoneBankSessions.consume(sessions,new Object(),TOKEN));
        assertNull(PhoneBankSessions.consume(sessions,connection,OTHER));
        assertNull(PhoneBankSessions.consume(new java.util.WeakHashMap<>(),connection,TOKEN));
        assertSame(lease,PhoneBankSessions.consume(sessions,connection,TOKEN));
        assertNull(PhoneBankSessions.consume(sessions,connection,TOKEN));
        assertFalse(lease.permits(OWNER,TOKEN,101,PhoneBank.quote(OWNER,50,List.of())));
    }
}
