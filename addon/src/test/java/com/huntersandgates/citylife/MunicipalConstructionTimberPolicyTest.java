package com.huntersandgates.citylife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalConstructionTimberPolicyTest {
    @Test void ongoingDemandCanHarvestAgainAfterEachActualShipment(){
        int held=4;
        for(int cycle=0;cycle<12;cycle++){
            assertTrue(MunicipalConstructionTimberPolicy.needsHarvest(held,2));
            held++;
            assertTrue(MunicipalConstructionTimberPolicy.needsHarvest(held,2));
            held++;
            assertFalse(MunicipalConstructionTimberPolicy.needsHarvest(held,2));
            int shipped=MunicipalConstructionTimberPolicy.offer(held,held,2);
            assertEquals(2,shipped);
            held-=shipped;
            assertEquals(4,held);
        }
    }
    @Test void demandAndRealStockBoundEveryOffer(){
        for(int held=0;held<=4;held++)assertEquals(0,MunicipalConstructionTimberPolicy.offer(held,held,16));
        assertEquals(1,MunicipalConstructionTimberPolicy.offer(5,5,16));
        assertEquals(2,MunicipalConstructionTimberPolicy.offer(20,2,16));
        assertEquals(16,MunicipalConstructionTimberPolicy.offer(64,64,64));
        assertEquals(0,MunicipalConstructionTimberPolicy.offer(64,64,0));
        assertFalse(MunicipalConstructionTimberPolicy.needsHarvest(0,0));
        assertFalse(MunicipalConstructionTimberPolicy.needsHarvest(0,17));
    }
}
