package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import static com.huntersandgates.equipment.EquipmentPriceRules.*;

/** Only exact inputs of the reviewed Forgeworks catalogue enter this supply lane.
 * The original donor fuel and pattern are never replaced by addon items. */
public final class WorkshopSupplyCatalog {
    public static final String FUEL="sololeveling:mana_crystal_s";
    private static final Set<String> PATTERNS=patterns();
    private static final Map<String,List<NativeStationWorkPlan.Stage>> USES=uses();
    private static Set<String> patterns(){
        var ids=new HashSet<String>();
        for(var stage:NativeStationWorkPlan.stages())if(stage.pattern()!=null)ids.add(stage.pattern());
        return Set.copyOf(ids);
    }
    private static Map<String,List<NativeStationWorkPlan.Stage>> uses(){
        var result=new HashMap<String,List<NativeStationWorkPlan.Stage>>();
        for(var stage:NativeStationWorkPlan.stages()){
            var ids=new HashSet<>(stage.inputs());
            if(stage.pattern()!=null)ids.add(stage.pattern());
            for(var id:ids)result.computeIfAbsent(id,ignored->new ArrayList<>()).add(stage);
        }
        result.replaceAll((id,stages)->List.copyOf(stages));return Map.copyOf(result);
    }
    public static boolean pattern(String id){return PATTERNS.contains(id);}
    public static boolean input(String id){return USES.containsKey(id);}
    public static List<NativeStationWorkPlan.Stage> uses(String id){return USES.getOrDefault(id,List.of());}
    public static boolean supply(String id){return input(id)||FUEL.equals(id);}
    public static String id(ItemStack item){return BuiltInRegistries.ITEM.getKey(item.getItem()).toString();}
    public static boolean plain(ItemStack item){
        return item!=null&&!item.isEmpty()&&item.getCount()>=1&&item.getCount()<=item.getMaxStackSize()
            &&supply(id(item))&&(!pattern(id(item))||item.getCount()==1)
            &&ItemStack.matches(item.copyWithCount(1),new ItemStack(item.getItem()));
    }
    /** Explicit provisional donor prices anchored to the existing native mana-crystal market.
     * Other native items retain their original valuation. No price or resource mint. */
    private static final Map<String,Profile> DONOR=Map.ofEntries(
        Map.entry("slrforge:handle_d",new Profile(Grade.D,Rarity.COMMON,Kind.COMPONENT)),
        Map.entry("slrforge:handle_c",new Profile(Grade.C,Rarity.COMMON,Kind.COMPONENT)),
        Map.entry("slrforge:handle_b",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:handle_a",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:handle_s",new Profile(Grade.S,Rarity.RARE,Kind.COMPONENT)),
        Map.entry("slrforge:armor_lining_c",new Profile(Grade.C,Rarity.COMMON,Kind.COMPONENT)),
        Map.entry("slrforge:armor_lining_b",new Profile(Grade.B,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:armor_lining_a",new Profile(Grade.A,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:sword_blade_pattern",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:dagger_blade_pattern",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:helmet_plate_pattern",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:chestplate_plate_pattern",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:leggings_plate_pattern",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT)),
        Map.entry("slrforge:boots_plate_pattern",new Profile(Grade.D,Rarity.UNCOMMON,Kind.COMPONENT))
    );
    public static Optional<Profile> donorProfile(String id){
        return input(id)?Optional.ofNullable(DONOR.get(id)):Optional.empty();
    }
    private WorkshopSupplyCatalog(){}
}
