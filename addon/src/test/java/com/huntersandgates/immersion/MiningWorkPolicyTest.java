package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MiningWorkPolicyTest {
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
