package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IndustrialMaterialPolicyTest {
    @Test void entireBatchesAndNativeStackLimits(){
        assertEquals(2,IndustrialMaterialWork.batches(8,4,1,64));
        assertEquals(2,IndustrialMaterialWork.batches(18,9,1,64));
        assertEquals(0,IndustrialMaterialWork.batches(7,4,1,64));
        assertEquals(0,IndustrialMaterialWork.batches(64,4,5,64));
        assertEquals(0,IndustrialMaterialWork.batches(65,1,1,64));
        assertEquals(0,IndustrialMaterialWork.batches(4,0,1,64));
        assertEquals(21,IndustrialMaterialWork.batches(21,1,3,64));
        assertEquals(0,IndustrialMaterialWork.batches(22,1,3,64));
    }
    @Test void nativeWalletKeepsReserve(){
        assertEquals(0,IndustrialMaterialWork.budget(100));
        assertEquals(1,IndustrialMaterialWork.budget(101));
        assertEquals(20,IndustrialMaterialWork.budget(200));
        assertEquals(500,IndustrialMaterialWork.budget(10_000));
    }
}
