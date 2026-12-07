package com.huntersandgates.citylife;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RepairMaterialPolicyTest {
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
        assertEquals(1,RepairMaterialPolicy.intakeTarget("minecraft:water_bucket","minecraft:water_bucket"));
        assertEquals(13,RepairMaterialPolicy.intakePrice("minecraft:water_bucket"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:water_bucket","minecraft:bucket"));
        assertEquals(0,RepairMaterialPolicy.intakeTarget("minecraft:water_bucket","minecraft:iron_ingot"));
    }
    @Test void upstreamRecipeQuotesRespectActualMissingIngotsAndOriginalDirectStock(){
        var bars=RepairProductionPlan.Recipe.BARS;
        var copper=RepairProductionPlan.Recipe.COPPER;
        var bucket=RepairProductionPlan.Recipe.BUCKET;
        assertEquals(6,RepairMaterialPolicy.recipeInputTarget(bars,"minecraft:iron_ingot",1));
        assertEquals(1,RepairMaterialPolicy.recipeInputTarget(bars,"minecraft:raw_iron",1));
        assertEquals(1,RepairMaterialPolicy.recipeInputTarget(bars,"minecraft:coal",1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bars,"minecraft:raw_copper",1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bars,"minecraft:raw_iron",0));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bars,"minecraft:coal",0));
        assertEquals(9,RepairMaterialPolicy.recipeInputTarget(copper,"minecraft:raw_copper",9));
        assertEquals(2,RepairMaterialPolicy.recipeInputTarget(copper,"minecraft:coal",9));
        assertEquals(1,RepairMaterialPolicy.recipeInputTarget(copper,"minecraft:coal",8));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(copper,"minecraft:raw_iron",9));
        assertEquals(3,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:iron_ingot",1));
        assertEquals(1,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:raw_iron",1));
        assertEquals(1,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:coal",1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:coal",0));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:raw_iron",4));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:raw_iron",-1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(null,"minecraft:raw_iron",1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bucket,null,1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(bucket,"minecraft:diamond",1));
        assertEquals(0,RepairMaterialPolicy.recipeInputTarget(RepairProductionPlan.Recipe.REDSTONE,"minecraft:coal",1));
    }
    @Test void nativeFurnaceReceiptsReduceOnlyMatchingUpstreamStock(){
        var bars=RepairProductionPlan.Recipe.BARS;
        var copper=RepairProductionPlan.Recipe.COPPER;
        assertEquals(1,RepairMaterialPolicy.upstreamTarget(bars,"minecraft:raw_iron",1,0,0,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(bars,"minecraft:raw_iron",1,1,0,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(bars,"minecraft:raw_iron",1,0,1,0));
        assertEquals(1,RepairMaterialPolicy.upstreamTarget(bars,"minecraft:coal",1,1,0,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(bars,"minecraft:coal",1,1,0,1));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(bars,"minecraft:coal",1,0,1,0));
        assertEquals(4,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:raw_copper",9,3,2,0));
        assertEquals(1,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:coal",9,3,2,0));
        assertEquals(1,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:coal",9,3,0,1));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:raw_iron",9,0,0,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:copper_ingot",9,0,0,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:coal",9,-1,0,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:coal",9,0,65,0));
        assertEquals(0,RepairMaterialPolicy.upstreamTarget(copper,"minecraft:coal",9,0,0,-1));
        for(var recipe:RepairProductionPlan.Recipe.values()){
            for(int missing=0;missing<=recipe.inputCount;missing++){
                for(int queued=0;queued<=recipe.inputCount;queued++){
                    for(int ready=0;ready<=recipe.inputCount;ready++){
                        int a=RepairMaterialPolicy.upstreamTarget(recipe,"minecraft:raw_iron",missing,queued,ready,0);
                        int b=RepairMaterialPolicy.upstreamTarget(recipe,"minecraft:raw_copper",missing,queued,ready,0);
                        int c=RepairMaterialPolicy.upstreamTarget(recipe,"minecraft:coal",missing,queued,ready,1);
                        assertTrue(a>=0&&a<=missing&&b>=0&&b<=missing&&c>=0&&c<=(missing+7)/8);
                        if(ready>=missing)assertEquals(0,a+b+c);
                    }
                }
            }
        }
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
