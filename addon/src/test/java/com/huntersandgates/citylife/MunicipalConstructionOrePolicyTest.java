package com.huntersandgates.citylife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalConstructionOrePolicyTest {
    @Test void constructionOreCannotExportHardwareInputs(){
        for(boolean coal:new boolean[]{false,true}){
            int reserve=coal?1:3;
            for(int held=0;held<=reserve;held++)assertEquals(0,MunicipalConstructionOrePolicy.offer(coal,held,held,16));
            assertEquals(1,MunicipalConstructionOrePolicy.offer(coal,reserve+1,reserve+1,16));
            assertEquals(2,MunicipalConstructionOrePolicy.offer(coal,64,2,16));
            assertEquals(16,MunicipalConstructionOrePolicy.offer(coal,64,64,64));
            assertFalse(MunicipalConstructionOrePolicy.needsExtraction(coal,0,0));
            assertFalse(MunicipalConstructionOrePolicy.needsExtraction(coal,0,17));
            assertTrue(MunicipalConstructionOrePolicy.needsExtraction(coal,reserve,1));
            assertFalse(MunicipalConstructionOrePolicy.needsExtraction(coal,reserve+1,1));
        }
    }
    @Test void remainingToolUsesProtectExistingRecoveryWithoutGrantingOre(){
        assertEquals(12,MunicipalConstructionOrePolicy.toolReserve(0,0,0));
        assertEquals(9,MunicipalConstructionOrePolicy.toolReserve(0,3,0));
        assertEquals(1,MunicipalConstructionOrePolicy.toolReserve(8,2,1));
        assertEquals(0,MunicipalConstructionOrePolicy.toolReserve(8,3,1));
        assertEquals(0,MunicipalConstructionOrePolicy.toolReserve(64,64,64));
        // Declared mined stock is only an arithmetic fixture, not a receipt.
        int held=3, remainingNativeCells=5;
        while(remainingNativeCells>0&&MunicipalConstructionOrePolicy.needsExtraction(false,held,6)){
            held++;remainingNativeCells--;
        }
        assertEquals(5,MunicipalConstructionOrePolicy.offer(false,held,held,6));
        assertEquals(0,remainingNativeCells);
    }
}
