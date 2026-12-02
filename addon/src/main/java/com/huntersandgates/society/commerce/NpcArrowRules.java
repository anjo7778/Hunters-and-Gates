package com.huntersandgates.society.commerce;

import java.util.*;
import static com.huntersandgates.society.commerce.NpcMaterialAllocation.*;

/** Ordinary arrows as finite owned warehouse stock, not a combat ammunition hook. */
public final class NpcArrowRules {
    public static final int BATCH=4, STOCK_TARGET=16;
    public enum Material {
        FLINT("minecraft:flint"), STICK("minecraft:stick"), FEATHER("minecraft:feather");
        public final String id;
        Material(String id){this.id=id;}
        public static Material byId(String id){for(var m:values())if(m.id.equals(id))return m;return null;}
    }
    public record Plan(Take flint,Take stick,Take feather){
        public Plan {
            Objects.requireNonNull(flint);Objects.requireNonNull(stick);Objects.requireNonNull(feather);
            var ids=new HashSet<UUID>();
            for(var take:List.of(flint,stick,feather))if(take.units()!=1||!ids.add(take.id()))
                throw new IllegalArgumentException("Invalid arrow material reservation");
        }
        public List<Take> all(){return List.of(flint,stick,feather);}
        public Take group(Material m){return switch(m){case FLINT->flint;case STICK->stick;case FEATHER->feather;};}
        public int freed(){return all().stream().mapToInt(t->t.left()==0?1:0).sum();}
    }
    private NpcArrowRules(){}
    public static boolean eligible(String role,String loadout){
        return NpcBowRules.rangedRole(role)&&("minecraft:bow".equals(loadout)||"minecraft:crossbow".equals(loadout));
    }
    public static boolean needsBatch(int owned){return owned>=0&&owned<=STOCK_TARGET-BATCH;}
    /** Every material contributes exactly one unit; choose the smallest sufficient real lot. */
    public static Plan select(Map<Material,List<Stock>> stocks,int lots,int capacity,int owned){
        Objects.requireNonNull(stocks);
        if(!needsBatch(owned)||capacity<3||capacity>MAX_STOCK_LOTS||lots<3||lots>capacity)return null;
        var seen=new HashSet<UUID>();var takes=new ArrayList<Take>();int count=0;
        var order=Comparator.comparingInt(Stock::count).thenComparing(Stock::id);
        for(var m:Material.values()){
            var group=stocks.getOrDefault(m,List.of());
            if(group.isEmpty()||group.size()>lots-count)return null;
            count+=group.size();Stock best=null;
            for(var s:group){
                if(!seen.add(Objects.requireNonNull(s).id()))throw new IllegalArgumentException("Duplicate arrow stock");
                if(best==null||order.compare(s,best)<0)best=s;
            }
            takes.add(new Take(best.id(),best.count(),1));
        }
        var plan=new Plan(takes.get(0),takes.get(1),takes.get(2));
        return lots-plan.freed()<capacity?plan:null;
    }
    public static boolean affordable(long wallet,List<Long> missingPrices,long labor){
        return missingPrices!=null&&missingPrices.size()<=Material.values().length
                &&NpcBowRules.affordable(wallet,missingPrices,labor);
    }
}
