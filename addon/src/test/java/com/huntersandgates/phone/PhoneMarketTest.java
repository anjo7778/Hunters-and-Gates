package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneMarketTest {
    private static PhoneMarket.Row bid(long funded, long next, long debit) {
        return new PhoneMarket.Row("Sword","minecraft:iron_sword",1,2,250,"AUCTION",100,funded,next,debit,9,false,false,
                PhoneMarket.Action.BID_MINIMUM);
    }
    @Test void displayedQuoteCannotAuthorizeDifferentBidOrAction() {
        var original = bid(100,105,105);
        assertTrue(PhoneMarket.sameOffer(original, original, PhoneMarket.Action.BID_MINIMUM));
        assertFalse(PhoneMarket.sameOffer(original,bid(105,110,110),PhoneMarket.Action.BID_MINIMUM));
        assertFalse(PhoneMarket.sameOffer(original, original, PhoneMarket.Action.CLAIM));
        assertFalse(PhoneMarket.sameOffer(original, null, PhoneMarket.Action.BID_MINIMUM));
    }
    @Test void expiryAndPreviewBounds() {
        assertTrue(PhoneMarket.withinLease(100,1300));
        assertFalse(PhoneMarket.withinLease(100,1301));
        assertFalse(PhoneMarket.withinLease(100,99));
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.View(true,49,
                java.util.Collections.nCopies(49,bid(100,105,105)),UUID.randomUUID(),""));
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.View(false,1,List.of(bid(100,105,105)),null,""));
    }
    @Test void customBidAndListingArgumentsAreBounded(){
        var original=bid(100,105,105);
        assertTrue(PhoneMarket.sameOffer(original,original,PhoneMarket.Action.BID_CUSTOM));
        assertFalse(PhoneMarket.sameOffer(original,original,PhoneMarket.Action.OPEN_AUCTION));
        assertFalse(PhoneMarket.validBid(original,104));
        assertEquals(110,PhoneMarket.bidDebit(original,110));
        assertTrue(PhoneMarket.validRequest(PhoneMarket.Action.OPEN_AUCTION,1,7));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.OPEN_AUCTION,1,8));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.BID_CUSTOM,Long.MAX_VALUE,0));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.CANCEL,10,0));
    }
    @Test void rejectOwnedBidAndForeignClaim() {
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.Row("Sword","minecraft:iron_sword",1,0,250,
                "AUCTION",100,0,100,100,9,true,false,PhoneMarket.Action.BID_MINIMUM));
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.Row("Sword","minecraft:iron_sword",1,0,250,
                "STORED",100,0,0,0,9,false,false,PhoneMarket.Action.CLAIM));
    }
}
