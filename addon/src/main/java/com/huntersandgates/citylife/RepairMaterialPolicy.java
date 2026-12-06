package com.huntersandgates.citylife;

import java.util.Map;

/** Bounded quotes for exactly one plain native utility replacement item.
 * Prices are provisional game balance, not resource generation. */
final class RepairMaterialPolicy {
    private static final Map<String,Long> PRICES=Map.of(
            "minecraft:redstone_block",18L,"minecraft:copper_block",18L,
            "minecraft:iron_block",72L,"minecraft:iron_bars",8L,"minecraft:cauldron",56L);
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
