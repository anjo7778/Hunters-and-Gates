package com.huntersandgates.citylife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalConstructionCanePolicyTest {
    @Test void repeatedShortagesRetainNineHardwareInputsAndOneSeed(){
        int held=10;
        for(int cycle=0;cycle<20;cycle++){
            for(int i=0;i<3;i++){
                assertTrue(MunicipalConstructionCanePolicy.needsHarvest(held,3));
                held++; // declared actual top-stalk receipt
            }
            assertFalse(MunicipalConstructionCanePolicy.needsHarvest(held,3));
            int shipped=MunicipalConstructionCanePolicy.offer(held,held,3);
            assertEquals(3,shipped);
            held-=shipped;
            assertEquals(10,held);
        }
    }
    @Test void actualSlotStockAndDemandBoundEveryCaneOffer(){
        for(int held=0;held<=10;held++)assertEquals(0,MunicipalConstructionCanePolicy.offer(held,held,16));
        assertEquals(1,MunicipalConstructionCanePolicy.offer(11,11,16));
        assertEquals(2,MunicipalConstructionCanePolicy.offer(64,2,16));
        assertEquals(16,MunicipalConstructionCanePolicy.offer(64,64,64));
        assertEquals(0,MunicipalConstructionCanePolicy.offer(64,64,0));
        assertFalse(MunicipalConstructionCanePolicy.needsHarvest(0,0));
        assertFalse(MunicipalConstructionCanePolicy.needsHarvest(0,17));
        assertTrue(MunicipalConstructionCanePolicy.needsHarvest(0,1));
    }
}
