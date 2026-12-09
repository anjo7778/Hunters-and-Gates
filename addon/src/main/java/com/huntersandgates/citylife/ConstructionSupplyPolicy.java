package com.huntersandgates.citylife;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Quotes for a closed native construction recipe graph. A price permits no
 * purchase on its own: a current funded project and an actual recipe shortage
 * must still authorize every intake or internal public-stock shipment. */
final class ConstructionSupplyPolicy {
    private static final Map<String,Long> PRICES;
    static {
        var prices=new LinkedHashMap<String,Long>(DevelopmentPolicy.prices());
        add(prices,1,"sand","red_sand","gravel","white_dye","gray_dye","yellow_dye","light_blue_dye",
                "blue_dye","black_dye","bone_meal","ink_sac","lapis_lazuli","azure_bluet","blue_orchid",
                "cornflower","lily_of_the_valley","oxeye_daisy","dandelion","sunflower","coal","charcoal",
                "quartz","cobblestone","stone","blackstone","string","sugar_cane","wither_rose");
        add(prices,2,"bone","glass","smooth_stone","stone_bricks","polished_blackstone",
                "polished_blackstone_slab","prismarine_shard","prismarine_crystals","white_concrete_powder",
                "gray_concrete_powder","yellow_concrete_powder","yellow_concrete","stick","oak_planks","oak_slab","paper");
        add(prices,3,"white_wool","light_blue_wool","black_wool","gray_wool","leather");
        add(prices,4,"oak_log","stripped_oak_log","quartz_block","raw_iron","raw_copper");
        add(prices,5,"book");add(prices,6,"bucket");add(prices,8,"iron_ingot","copper_ingot","water_bucket");
        add(prices,12,"bookshelf");add(prices,16,"white_bed");add(prices,28,"iron_pickaxe");
        PRICES=Map.copyOf(prices);
    }
    private ConstructionSupplyPolicy(){}
    private static void add(Map<String,Long> target,long price,String...items){
        for(String item:items)target.putIfAbsent("minecraft:"+item,price);
    }
    static long price(String item){return item==null?0:PRICES.getOrDefault(item,0L);}
    static List<String> items(){return PRICES.keySet().stream().sorted().toList();}
    static boolean freight(String item,int count){return price(item)>0&&count>0&&count<=16;}
}
