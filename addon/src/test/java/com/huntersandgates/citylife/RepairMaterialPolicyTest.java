package com.huntersandgates.citylife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RepairMaterialPolicyTest {
    @Test void operatingConsumableQuotesDoNotExpandConstructionAdmission(){
        var prices=java.util.Map.of("coal",4L,"charcoal",4L,"cobblestone",2L,"raw_iron",6L,"raw_copper",2L,"sand",2L);
        for(var entry:prices.entrySet()){
            String id="minecraft:"+entry.getKey();
            assertEquals(entry.getValue().longValue(),RepairMaterialPolicy.price(id));
            assertEquals(entry.getValue()/2,RepairMaterialPolicy.intakePrice(id));
            assertNull(RepairMaterialPolicy.itemFor(id));
            assertFalse(RepairMaterialPolicy.structural(id));
        }
    }
    @Test void emptyOperatingEquipmentRequiresOneFinishedItemAndLeavesItsWorkFee(){
        for(String item:java.util.List.of("minecraft:furnace","minecraft:barrel")){
            assertEquals(item,RepairMaterialPolicy.itemFor(item));
            assertEquals(8,RepairMaterialPolicy.price(item));
            assertEquals(4,RepairMaterialPolicy.intakePrice(item));
            assertEquals(1,RepairMaterialPolicy.intakeTarget(item,item));
            assertFalse(RepairMaterialPolicy.canPay(8,0,0,item));
            assertTrue(RepairMaterialPolicy.canPay(9,0,0,item));
            assertFalse(RepairMaterialPolicy.structural(item));
            assertEquals(0,RepairMaterialPolicy.intakeTarget(item,"minecraft:diamond"));
        }
        assertNull(RepairMaterialPolicy.itemFor("minecraft:chest"));
        assertNull(RepairMaterialPolicy.itemFor("minecraft:shulker_box"));
    }
    @Test void standingIntakeDemandIsBoundedByTheExactCurrentRecipeOrFinishedBlock(){
        assertTrue(RepairMaterialPolicy.structural("minecraft:white_concrete"));
        assertTrue(RepairMaterialPolicy.structural("minecraft:light_blue_stained_glass"));
        assertFalse(RepairMaterialPolicy.structural("minecraft:redstone_block"));
        assertEquals(1,RepairMaterialPolicy.intakeTarget("minecraft:white_concrete","minecraft:white_concrete"));
        assertEquals(4,RepairMaterialPolicy.intakePrice("minecraft:white_concrete"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:white_concrete","minecraft:raw_iron"));
        assertEquals(9,RepairMaterialPolicy.intakeTarget("minecraft:copper_block","minecraft:raw_copper"));
        assertEquals(9,RepairMaterialPolicy.intakeTarget("minecraft:copper_block","minecraft:copper_ingot"));
        assertEquals(2,RepairMaterialPolicy.intakeTarget("minecraft:copper_block","minecraft:coal"));
        assertEquals(7,RepairMaterialPolicy.intakeTarget("minecraft:cauldron","minecraft:iron_ingot"));
        assertEquals(6,RepairMaterialPolicy.intakeTarget("minecraft:iron_bars","minecraft:raw_iron"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:redstone_block","minecraft:coal"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:diamond_block","minecraft:diamond_block"));
        assertEquals(0,RepairMaterialPolicy.intakePrice("minecraft:diamond"));
        assertEquals(16,RepairMaterialPolicy.intakePrice("minecraft:iron_pickaxe"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:iron_door","minecraft:iron_pickaxe"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:iron_pickaxe","minecraft:iron_pickaxe"));
        assertEquals(1,RepairMaterialPolicy.intakeTarget("minecraft:water_bucket","minecraft:water_bucket"));
        assertEquals(13,RepairMaterialPolicy.intakePrice("minecraft:water_bucket"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:water_bucket","minecraft:bucket"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:water_bucket","minecraft:iron_ingot"));
    }
    @Test void fullCopperSurfaceRepairsRequireTheRecordedExactVariant(){
        for(String id:java.util.List.of("copper_block","exposed_copper","weathered_copper","oxidized_copper",
                "waxed_copper_block","waxed_exposed_copper","waxed_weathered_copper","waxed_oxidized_copper")){
            String item="minecraft:"+id;
            assertEquals(item,RepairMaterialPolicy.itemFor(item));
            assertEquals(18L,RepairMaterialPolicy.price(item));
            assertEquals(9L,RepairMaterialPolicy.intakePrice(item));
            assertEquals(1,RepairMaterialPolicy.intakeTarget(item,item));
            if(!id.equals("copper_block")){
                assertEquals(0,RepairMaterialPolicy.intakeTarget(item,"minecraft:copper_block"));
                assertEquals(0,RepairMaterialPolicy.intakeTarget(item,"minecraft:copper_ingot"));
            }
            assertFalse(RepairMaterialPolicy.canPay(18,0,0,item));
            assertTrue(RepairMaterialPolicy.canPay(19,0,0,item));
        }
        assertNull(RepairMaterialPolicy.itemFor("minecraft:cut_copper"));
        assertNull(RepairMaterialPolicy.itemFor("minecraft:copper_grate"));
    }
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
