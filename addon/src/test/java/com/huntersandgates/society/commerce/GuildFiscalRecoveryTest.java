package com.huntersandgates.society.commerce;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.GuildFiscalRecovery.Stage.*;

class GuildFiscalRecoveryTest {
    @Test void exhaustiveObservedDaysNeverInventShortfallsOrRecovery() {
        for(int mask=0;mask<65536;mask++){
            var state=GuildFiscalRecovery.initial();
            int shortfall=0,recovery=0;boolean restricted=false;
            for(int day=0;day<16;day++){
                long balance=((mask>>>day)&1)==0?0:200;
                if(balance==0){shortfall++;recovery=0;if(shortfall>=3)restricted=true;}
                else{shortfall=0;if(restricted&&++recovery>=3){restricted=false;recovery=0;}}
                var next=state.observe(day,balance,100);
                assertEquals(restricted,next.freezesDiscretionarySpending());
                assertEquals(restricted?RESTRUCTURING:balance==0?WATCH:HEALTHY,next.stage());
                assertSame(next,next.observe(day,1000,100));
                assertFalse(next.permits(100,100,1));
                assertEquals(!restricted,next.permits(120,100,20));
                state=next;
            }
        }
    }
    @Test void officesShareOneFiniteBudgetAndAcceptanceDoesNotCountItselfTwice() {
        var policy = GuildFiscalRecovery.initial();
        var a = new GuildFiscalRecovery.OpenOffer(new UUID(0, 1), 7, 40, 10);
        var b = new GuildFiscalRecovery.OpenOffer(new UUID(0, 2), 9, 30, 20);
        var offers = List.of(a, b);
        assertTrue(policy.permitsWithOffers(200, 100, 50, 7, List.of(a), null));
        assertFalse(policy.permitsWithOffers(200, 100, 1, 7, offers, null));
        assertTrue(policy.permitsWithOffers(200, 100, 50, 7, offers, a.id()));
        assertFalse(policy.permitsWithOffers(199, 100, 50, 7, offers, a.id()));
        assertFalse(policy.permitsWithOffers(200, 100, 49, 7, offers, a.id()));
        assertTrue(policy.permitsWithOffers(200, 100, 50, 8, offers, null));
        assertFalse(policy.permitsWithOffers(200, 100, 50, 8, offers, a.id()));
        // After native acceptance the signing cost has left the treasury and salary joined payroll.
        assertTrue(policy.permitsWithOffers(160, 110, 50, 7, List.of(b), b.id()));
        assertFalse(policy.permitsWithOffers(160, 110, 1, 7, List.of(b), null));
    }

    @Test void malformedOffersAndOverflowNeverFreeBudget() {
        var policy = GuildFiscalRecovery.initial();
        var id = new UUID(0, 1);
        var offer = new GuildFiscalRecovery.OpenOffer(id, 4, Long.MAX_VALUE, 1);
        assertFalse(policy.permitsWithOffers(Long.MAX_VALUE, 0, 0, 1, List.of(offer), null));
        assertFalse(policy.permitsWithOffers(Long.MAX_VALUE, 0, Long.MAX_VALUE, 1, List.of(offer), id));
        var small = new GuildFiscalRecovery.OpenOffer(id, 4, 1, 1);
        assertFalse(policy.permitsWithOffers(100, 0, 2, 1, List.of(small, small), id));
        assertFalse(policy.permitsWithOffers(100, 0, 2, 1, List.of(), id));
        assertFalse(policy.permitsWithOffers(100, 0, 2, 1,
                List.of(new GuildFiscalRecovery.OpenOffer(id, 4, -1, 3)), null));
        var frozen = policy.observe(0, 0, 1).observe(1, 0, 1).observe(2, 0, 1);
        assertFalse(frozen.permitsWithOffers(100, 1, 2, 3, List.of(small), id));
    }

    @Test void gapsAndOverflowCannotManufactureRecovery() {
        var gap=GuildFiscalRecovery.initial().observe(0,0,1).observe(2,0,1).observe(3,0,1);
        assertEquals(WATCH,gap.stage());assertEquals(2,gap.shortfallDays());
        var restricted=gap.observe(4,0,1);
        assertEquals(RESTRUCTURING,restricted.stage());
        assertEquals(1,restricted.observe(200,100,1).recoveryDays());
        assertFalse(restricted.observe(200,Long.MAX_VALUE,Long.MAX_VALUE).permits(Long.MAX_VALUE,Long.MAX_VALUE,0));
        assertTrue(GuildFiscalRecovery.initial().permits(Long.MAX_VALUE,Long.MAX_VALUE-1,1));
        assertThrows(IllegalArgumentException.class,()->new GuildFiscalRecovery(WATCH,1,0,0));
    }
}
