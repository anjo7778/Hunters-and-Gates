package com.huntersandgates.society.commerce;

import java.util.*;
import static com.huntersandgates.society.commerce.NpcMaterialAllocation.*;

/** Reviewed ordinary ranged recipes; each material group reserves actual native lots. */
public final class NpcBowRules {
    public static final int UNITS=3, MAX_LOTS=7;
    public static final String STRING="minecraft:string", STICK="minecraft:stick";
    public enum Material {
        STICKS(STICK), STRING_UNITS(STRING), IRON("minecraft:iron_ingot"), HOOK("minecraft:tripwire_hook");
        public final String id;
        Material(String id){this.id=id;}
        public static Material byId(String id){for(var m:values())if(m.id.equals(id))return m;return null;}
    }
    public enum Recipe {
        BOW("minecraft:bow",3,3,0,0), CROSSBOW("minecraft:crossbow",3,2,1,1);
        public final String id;
        private final int[] units;
        Recipe(String id,int sticks,int string,int iron,int hook){this.id=id;units=new int[]{sticks,string,iron,hook};}
        public int units(Material material){return units[material.ordinal()];}
    }
    public record Plan(Recipe recipe,List<Take> sticks,List<Take> string,List<Take> iron,List<Take> hook) {
        public Plan {
            Objects.requireNonNull(recipe);sticks=List.copyOf(sticks);string=List.copyOf(string);iron=List.copyOf(iron);hook=List.copyOf(hook);
            var seen=new HashSet<UUID>();
            var groups=List.of(sticks,string,iron,hook);
            for(var material:Material.values()){
                var takes=groups.get(material.ordinal());int required=recipe.units(material);
                if(required==0){if(!takes.isEmpty())throw new IllegalArgumentException("Unexpected ranged ingredient");}
                else if(required==1){if(takes.size()!=1||takes.getFirst().units()!=1)throw new IllegalArgumentException("Incorrect singleton ingredient");}
                else validate(takes,required);
                for(var t:takes)if(!seen.add(t.id()))throw new IllegalArgumentException("Duplicate ranged lot");
            }
        }
        public Plan(List<Take> sticks,List<Take> string){this(Recipe.BOW,sticks,string,List.of(),List.of());}
        public List<Take> group(Material material){return switch(material){case STICKS->sticks;case STRING_UNITS->string;case IRON->iron;case HOOK->hook;};}
        public int freed(){return all().stream().mapToInt(t->t.left()==0?1:0).sum();}
        public List<Take> all(){var result=new ArrayList<Take>();for(var m:Material.values())result.addAll(group(m));return List.copyOf(result);}
    }
    private NpcBowRules(){}
    public static boolean rangedRole(String role){return role!=null&&(role.equalsIgnoreCase("ranger")||role.equalsIgnoreCase("archer"));}
    public static boolean eligible(String role,String loadout){
        return rangedRole(role)&&(loadout==null||loadout.isBlank()||loadout.equals("minecraft:wooden_sword")||loadout.equals("minecraft:stone_sword"));
    }
    public static boolean ingredient(String id){return Material.byId(id)!=null;}
    public static int missing(int owned){return missing(Recipe.BOW,Material.STICKS,owned);}
    public static int missing(Recipe recipe,Material material,int owned){
        if(owned<0||owned>MAX_STOCK_LOTS*NpcCraftRules.MAX_STACK)throw new IllegalArgumentException("Invalid stock");
        return Math.max(0,recipe.units(material)-owned);
    }
    private static List<Take> take(List<Stock> sorted,int required){
        int left=required;var result=new ArrayList<Take>();
        for(var s:sorted){if(left==0)break;int units=Math.min(left,s.count());result.add(new Take(s.id(),s.count(),units));left-=units;}
        return left==0?List.copyOf(result):null;
    }
    public static Plan select(List<Stock> sticks,List<Stock> string,int lots,int capacity){
        return select(Recipe.BOW,Map.of(Material.STICKS,sticks,Material.STRING_UNITS,string),lots,capacity);
    }
    public static Plan select(Recipe recipe,Map<Material,List<Stock>> stocks,int lots,int capacity){
        Objects.requireNonNull(recipe);Objects.requireNonNull(stocks);
        if(capacity<2||capacity>MAX_STOCK_LOTS||lots<0||lots>capacity)return null;
        var seen=new HashSet<UUID>();var groups=new ArrayList<List<Stock>>();int count=0;
        var order=Comparator.comparingInt(Stock::count).thenComparing(Stock::id);
        for(var m:Material.values()){
            var input=stocks.getOrDefault(m,List.of());
            if(input.size()>lots-count)return null;count+=input.size();
            var sorted=new ArrayList<>(input);
            for(var s:sorted)if(!seen.add(Objects.requireNonNull(s).id()))throw new IllegalArgumentException("Duplicate stock identity");
            sorted.sort(order);groups.add(sorted);
        }
        var takes=new ArrayList<List<Take>>();
        for(var m:Material.values()){
            var selected=take(groups.get(m.ordinal()),recipe.units(m));if(selected==null)return null;takes.add(selected);
        }
        var plan=new Plan(recipe,takes.get(0),takes.get(1),takes.get(2),takes.get(3));
        return lots-plan.freed()<capacity?plan:null;
    }
    /** Only missing offers are priced, and a complete quote must fit the native wallet. */
    public static boolean affordable(long wallet,long stickPrice,long stringPrice,long labor){
        return affordable(wallet,List.of(stickPrice,stringPrice),labor);
    }
    public static boolean affordable(long wallet,List<Long> prices,long labor){
        if(wallet<0||prices==null||prices.size()>Material.values().length||labor<1||labor>CommerceRules.MAX_PRICE)return false;
        long total=labor;
        for(Long price:prices){if(price==null||price<0||price>CommerceRules.MAX_PRICE)return false;total+=price;}
        return total<=wallet/4;
    }
}
