package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IndustrialMaterialPolicyTest {
    @Test void entireBatchesAndNativeStackLimits(){
        assertEquals(2,IndustrialMaterialPolicy.batches(8,4,1,64));
        assertEquals(2,IndustrialMaterialPolicy.batches(18,9,1,64));
        assertEquals(0,IndustrialMaterialPolicy.batches(7,4,1,64));
        assertEquals(0,IndustrialMaterialPolicy.batches(64,4,5,64));
        assertEquals(0,IndustrialMaterialPolicy.batches(65,1,1,64));
        assertEquals(0,IndustrialMaterialPolicy.batches(4,0,1,64));
        assertEquals(21,IndustrialMaterialPolicy.batches(21,1,3,64));
        assertEquals(0,IndustrialMaterialPolicy.batches(22,1,3,64));
    }
    @Test void nativeWalletKeepsReserve(){
        assertEquals(0,IndustrialMaterialPolicy.budget(100));
        assertEquals(1,IndustrialMaterialPolicy.budget(101));
        assertEquals(20,IndustrialMaterialPolicy.budget(200));
        assertEquals(500,IndustrialMaterialPolicy.budget(10_000));
    }
}
