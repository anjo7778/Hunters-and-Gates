package com.huntersandgates.citylife;

import java.util.Map;

/** Bounded shop development costs. These are material purchase quotes and
 * existing-currency labor commitments, never item or money generation. */
final class DevelopmentPolicy {
    static final long SALES_THRESHOLD=128, BUSINESS_CAPITAL=5000;
    static final int MAX_STEPS=2048, MAX_CARGO=64;
    private static final Map<String,Long> PRICES=Map.ofEntries(
            Map.entry("minecraft:white_concrete",2L),Map.entry("minecraft:gray_concrete",2L),
            Map.entry("minecraft:light_blue_stained_glass",2L),Map.entry("minecraft:smooth_quartz",4L),
            Map.entry("minecraft:smooth_quartz_slab",2L),Map.entry("minecraft:smooth_quartz_stairs",5L),
            Map.entry("minecraft:smooth_stone",2L),Map.entry("minecraft:smooth_stone_slab",2L),Map.entry("minecraft:iron_door",32L),
            Map.entry("minecraft:iron_bars",3L),Map.entry("minecraft:sea_lantern",12L),
            Map.entry("minecraft:copper_block",36L),Map.entry("minecraft:iron_block",72L),
            Map.entry("minecraft:barrel",8L),Map.entry("minecraft:smoker",16L),
            Map.entry("minecraft:crafting_table",4L),Map.entry("minecraft:lectern",12L),
            Map.entry("minecraft:light_blue_bed",18L),Map.entry("minecraft:cauldron",56L),
            Map.entry("minecraft:oak_fence",3L),Map.entry("minecraft:oak_pressure_plate",2L),
            Map.entry("minecraft:furnace",16L));
    private DevelopmentPolicy(){}
    static Map<String,Long> prices(){return PRICES;}
    static long price(String item){return item==null?0:PRICES.getOrDefault(item,0L);}
    static long commitment(int steps){return commitment(steps,false);}
    static long commitment(int steps,boolean housing){
        if(steps<1||steps>MAX_STEPS)throw new IllegalArgumentException("Invalid development budget");
        return (housing?0:BUSINESS_CAPITAL)+steps;
    }
}
