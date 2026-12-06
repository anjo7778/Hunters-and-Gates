package com.huntersandgates.citylife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RepairMaterialPolicyTest {
    @Test void knownExactMaterialsRequireRealFundsAndLeaveSeparateRepairFee(){
        assertEquals("minecraft:cauldron",RepairMaterialPolicy.itemFor("minecraft:water_cauldron"));
        assertEquals("minecraft:copper_block",RepairMaterialPolicy.itemFor("minecraft:copper_block"));
        assertNull(RepairMaterialPolicy.itemFor("minecraft:diamond_block"));
        assertNull(RepairMaterialPolicy.itemFor(null));
        long price=RepairMaterialPolicy.price("minecraft:redstone_block");
        assertEquals(18L,price);
        assertFalse(RepairMaterialPolicy.canPay(price,0,0,"minecraft:redstone_block"));
        assertTrue(RepairMaterialPolicy.canPay(price+1,0,0,"minecraft:redstone_block"));
        assertFalse(RepairMaterialPolicy.canPay(price+1,1_000_000_000_000_000L-price+1,0,"minecraft:redstone_block"));
        assertFalse(RepairMaterialPolicy.canPay(price+1,0,Long.MAX_VALUE-price+1,"minecraft:redstone_block"));
        assertFalse(RepairMaterialPolicy.canPay(Long.MAX_VALUE,0,0,"minecraft:diamond"));
    }
}
