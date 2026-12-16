package com.huntersandgates.immersion;

import com.huntersandgates.immersion.MiningWorkPolicy.PorterHandoff;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MiningWorkPolicyTest {
    @Test void freightQuoteRequiresTheSameAvailableWorkerClaimAndStock(){
        var worker=new UUID(1,1);var guild=new UUID(2,2);var gate=new UUID(3,3);var other=new UUID(4,4);
        var quote=new PorterHandoff(worker,guild,gate,17,2,4,1,9);
        assertTrue(quote.permits(new PorterHandoff(worker,guild,gate,17,2,4,1,9),9));
        assertFalse(quote.permits(null,9));
        assertFalse(quote.permits(new PorterHandoff(other,guild,gate,17,2,4,1,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,other,gate,17,2,4,1,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,guild,other,17,2,4,1,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,guild,gate,18,2,4,1,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,guild,gate,17,3,4,1,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,guild,gate,17,2,5,1,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,guild,gate,17,2,4,2,9),9));
        assertFalse(quote.permits(new PorterHandoff(worker,guild,gate,17,2,4,1,6),6));
        assertFalse(quote.permits(quote,10));
        assertFalse(quote.permits(quote,0));
    }

    @Test void actualCapacityAndNativeStackSizeBoundEveryTransfer(){
        for(int stock=0;stock<=200;stock++)for(int capacity:new int[]{1,16,64,99}){
            int offered=MiningWorkPolicy.offer(stock,capacity);
            assertEquals(Math.min(stock,Math.min(64,capacity)),offered);
            for(int received=0;received<=offered;received++)
                assertEquals(received,MiningWorkPolicy.delivered(offered,100,100+received));
        }
        assertThrows(IllegalStateException.class,()->MiningWorkPolicy.delivered(4,100,105));
        assertThrows(IllegalStateException.class,()->MiningWorkPolicy.delivered(4,100,99));
    }
    @Test void guildFreightCannotConsumeReserveOrOverspend(){
        assertEquals(0,MiningWorkPolicy.freightBudget(-1));
        assertEquals(0,MiningWorkPolicy.freightBudget(100));
        assertEquals(1,MiningWorkPolicy.freightBudget(101));
        assertEquals(11,MiningWorkPolicy.freightBudget(111));
        assertEquals(20,MiningWorkPolicy.freightBudget(200));
        assertEquals(500,MiningWorkPolicy.freightBudget(5_000));
        assertEquals(500,MiningWorkPolicy.freightBudget(Long.MAX_VALUE));
        for(long balance=101;balance<6_000;balance++){
            long fare=MiningWorkPolicy.freightBudget(balance);
            assertTrue(fare<=balance/10&&fare<=balance-100&&fare<=500);
        }
    }
    @Test void onlyActualNewNativeOutputCountsAsWork(){
        assertTrue(MiningWorkPolicy.extracted(100,98,10,12,1,2));
        assertFalse(MiningWorkPolicy.extracted(100,100,10,12,1,2));
        assertFalse(MiningWorkPolicy.extracted(100,98,10,10,1,2));
        assertFalse(MiningWorkPolicy.extracted(100,98,10,12,2,2));
    }
}
