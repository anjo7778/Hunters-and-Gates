package com.huntersandgates.society.commerce;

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
