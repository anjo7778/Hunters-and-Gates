package com.huntersandgates.citylife;

import java.util.Map;
import java.util.Set;

/** Bounded quotes for plain native original construction materials.
 * Prices are provisional game balance, not resource generation. */
final class RepairMaterialPolicy {
    private static final Map<String,Long> PRICES=Map.ofEntries(
            Map.entry("minecraft:redstone_block",18L),Map.entry("minecraft:copper_block",18L),
            // Preserve the actual recorded full-block variant and exact item.
            // Equal provisional quotes do not create an oxidation recipe or stock.
            Map.entry("minecraft:exposed_copper",18L),Map.entry("minecraft:weathered_copper",18L),
            Map.entry("minecraft:oxidized_copper",18L),Map.entry("minecraft:waxed_copper_block",18L),
            Map.entry("minecraft:waxed_exposed_copper",18L),Map.entry("minecraft:waxed_weathered_copper",18L),
            Map.entry("minecraft:waxed_oxidized_copper",18L),
            Map.entry("minecraft:iron_block",72L),Map.entry("minecraft:iron_bars",8L),Map.entry("minecraft:cauldron",56L),
            Map.entry("minecraft:white_concrete",8L),Map.entry("minecraft:gray_concrete",8L),
            Map.entry("minecraft:smooth_stone",6L),Map.entry("minecraft:smooth_quartz",12L),
            Map.entry("minecraft:light_blue_stained_glass",8L),Map.entry("minecraft:water_bucket",26L),
            // Original authored non-container materials. There is no default
            // quote for an arbitrary registry item or a replacement container.
            Map.entry("minecraft:smooth_quartz_slab",4L),Map.entry("minecraft:smooth_stone_slab",4L),
            Map.entry("minecraft:smooth_quartz_stairs",10L),Map.entry("minecraft:iron_door",64L),
            Map.entry("minecraft:sea_lantern",24L),Map.entry("minecraft:crafting_table",8L),
            Map.entry("minecraft:oak_fence",4L),Map.entry("minecraft:oak_stairs",4L),
            Map.entry("minecraft:oak_log",4L),Map.entry("minecraft:oak_pressure_plate",4L),
            Map.entry("minecraft:bookshelf",12L),Map.entry("minecraft:smithing_table",16L),
            Map.entry("minecraft:anvil",72L),Map.entry("minecraft:flower_pot",6L),
            Map.entry("minecraft:azalea_leaves",2L),Map.entry("minecraft:dandelion",2L),
            Map.entry("minecraft:dirt",2L),Map.entry("minecraft:grass_block",4L),
            Map.entry("minecraft:stone",4L),Map.entry("minecraft:polished_andesite",4L),
            Map.entry("minecraft:yellow_concrete",8L),Map.entry("minecraft:lodestone",32L),
            Map.entry("minecraft:target",8L),Map.entry("minecraft:redstone_lamp",16L),
            Map.entry("minecraft:reinforced_deepslate",32L));
    private static final Set<String> STRUCTURE=Set.of("minecraft:white_concrete","minecraft:gray_concrete",
            "minecraft:smooth_stone","minecraft:smooth_quartz","minecraft:light_blue_stained_glass");
    static boolean structural(String item){return item!=null&&STRUCTURE.contains(item);}
    /** A funded purchase of a genuine plain input or finished material.
     * These are provisional gameplay prices, not a new currency. */
    static long intakePrice(String item){
        if(item==null)return 0;
        if(price(item)>0)return Math.max(1,price(item)/2);
        return switch(item){
            case "minecraft:oak_planks"->1;
            case "minecraft:iron_ingot"->4;
            case "minecraft:raw_iron"->3;
            case "minecraft:copper_ingot"->2;
            case "minecraft:raw_copper","minecraft:redstone"->1;
            case "minecraft:coal"->2;
            // Provisional finished-tool intake: three ingots plus wood and
            // labor. Actual demand remains owned by the native ore planner.
            case "minecraft:iron_pickaxe"->14;
            default->0;
        };
    }
    /** Maximum standing input stock for one missing current work item.
     * No municipal purchase without an actual compatible pending demand. */
    static int intakeTarget(String product,String offered){
        if(product==null||offered==null||intakePrice(offered)<=0)return 0;
        if(product.equals(offered)&&price(product)>0)return 1;
        var recipe=RepairProductionPlan.Recipe.find(product).orElse(null);
        return recipe==null?0:recipeInputTarget(recipe,offered,recipe.inputCount);
    }
    /** Standing direct-input stock remains the original batch size. Raw ore
     * and coal are bounded by the actual missing ingots, not the full batch.
     * The caller must establish the current demand and an admitted ore supplier. */
    static int recipeInputTarget(RepairProductionPlan.Recipe recipe,String offered,int missing){
        if(recipe==null||offered==null||missing<0||missing>recipe.inputCount)return 0;
        if(recipe.input.equals(offered))return recipe.inputCount;
        if(missing==0)return 0;
        if(recipe.input.equals("minecraft:iron_ingot")||recipe.input.equals("minecraft:copper_ingot")){
            if(recipe.input.equals("minecraft:iron_ingot")&&offered.equals("minecraft:raw_iron")
                    ||recipe.input.equals("minecraft:copper_ingot")&&offered.equals("minecraft:raw_copper"))
                return missing;
            if(offered.equals("minecraft:coal"))return (missing+7)/8;
        }
        return 0;
    }
    /** Additional standing upstream stock after the observed native furnace
     * input, output and fuel are accounted for. Queued ore is not yet an
     * ingot and still needs fuel; unobserved burn time is never credited. */
    static int upstreamTarget(RepairProductionPlan.Recipe recipe,String offered,int missing,
                              int queuedRaw,int readyOutput,int loadedFuel){
        if(recipe==null||offered==null||offered.equals(recipe.input)
                ||missing<0||missing>recipe.inputCount||queuedRaw<0||queuedRaw>64
                ||readyOutput<0||readyOutput>64||loadedFuel<0||loadedFuel>64)return 0;
        int remaining=Math.max(0,missing-readyOutput);
        if(offered.equals("minecraft:coal"))
            return Math.max(0,recipeInputTarget(recipe,offered,remaining)-loadedFuel);
        return recipeInputTarget(recipe,offered,Math.max(0,remaining-queuedRaw));
    }
    private RepairMaterialPolicy(){}
    static long price(String item){return item==null?0:PRICES.getOrDefault(item,0L);}
    static String itemFor(String block){
        if(block==null)return null;
        String item=block.equals("minecraft:water_cauldron")?"minecraft:cauldron":block;
        return price(item)>0?item:null;
    }
    static boolean canPay(long treasury,long seller,long sales,String item){
        long price=price(item);
        return price>0&&treasury>=price+1&&seller>=0&&seller<=1_000_000_000_000_000L-price
                &&sales>=0&&sales<=Long.MAX_VALUE-price;
    }
}
