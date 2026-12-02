package com.huntersandgates.society.commerce;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CommerceRulesTest {
    @Test void resaleUsesActualAvailabilityAndNeverWrapsTheClock(){
        assertFalse(CommerceRules.mayRelist(0,1));
        assertFalse(CommerceRules.mayRelist(106,100));
        assertTrue(CommerceRules.mayRelist(107,100));
        assertFalse(CommerceRules.mayRelist(Long.MAX_VALUE,Long.MAX_VALUE-6));
        assertTrue(CommerceRules.mayRelist(Long.MAX_VALUE,Long.MAX_VALUE-7));
        assertFalse(CommerceRules.mayRelist(Long.MAX_VALUE,-1));
        assertFalse(CommerceRules.mayRelist(Long.MIN_VALUE,0));
        assertTrue(CommerceRules.mayRelist(Long.MAX_VALUE,0));
    }
    @Test void fundedAuctionIncrementCannotWrapAtMoneyLimit() {
        assertEquals(100,CommerceRules.nextBid(100,0));
        assertEquals(105,CommerceRules.nextBid(100,100));
        assertEquals(2,CommerceRules.nextBid(1,1));
        assertEquals(-1,CommerceRules.nextBid(1,CommerceRules.MAX_PRICE));
        assertThrows(IllegalArgumentException.class,()->CommerceRules.nextBid(0,0));
        assertThrows(IllegalArgumentException.class,()->CommerceRules.nextBid(1,Long.MAX_VALUE));
    }
    @Test void autonomousBuyerCannotSpendAWholePaycheckOrOverflowValuation() {
        assertEquals(0,CommerceRules.npcBidLimit(-1,100,50));
        assertTrue(CommerceRules.npcBidLimit(400,10000,0)<=100);
        assertTrue(CommerceRules.npcBidLimit(Long.MAX_VALUE,Long.MAX_VALUE,0)>0);
        assertTrue(CommerceRules.npcBidLimit(Long.MAX_VALUE,Long.MAX_VALUE,0)<=CommerceRules.MAX_PRICE);
    }
    @Test void workIsFiniteAndExperiencedArtisansStillNeedTimeAndPayment() {
        assertEquals(1,CommerceRules.workDays(10000,3));
        assertTrue(CommerceRules.workDays(0,3)>CommerceRules.workDays(100,3));
        assertTrue(CommerceRules.workFee(0,1)>0);
        assertTrue(CommerceRules.workFee(Long.MAX_VALUE,30)<=CommerceRules.MAX_PRICE);
        assertThrows(IllegalArgumentException.class,()->CommerceRules.workFee(100,0));
    }
}
