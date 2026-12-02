package com.huntersandgates.society.commerce;

import java.util.*;
import static com.huntersandgates.society.commerce.NpcMaterialAllocation.*;

/** Ordinary bow commissions reserve exactly three sticks and three string in native lot custody. */
public final class NpcBowRules {
    public static final int UNITS=3, MAX_LOTS=6;
    public static final String STRING="minecraft:string", STICK="minecraft:stick";
    public record Plan(List<Take> sticks,List<Take> string) {
        public Plan {
            sticks=List.copyOf(sticks);string=List.copyOf(string);
            validate(sticks,UNITS);validate(string,UNITS);
            var seen=new HashSet<UUID>();
            for(var t:sticks)seen.add(t.id());
            for(var t:string)if(!seen.add(t.id()))throw new IllegalArgumentException("Duplicate bow lot");
        }
        public int freed(){return all().stream().mapToInt(t->t.left()==0?1:0).sum();}
        public List<Take> all(){var result=new ArrayList<>(sticks);result.addAll(string);return List.copyOf(result);}
    }
    private NpcBowRules(){}
    public static boolean eligible(String role,String loadout){
        if(role==null||!(role.equalsIgnoreCase("ranger")||role.equalsIgnoreCase("archer")))return false;
        return loadout==null||loadout.isBlank()||loadout.equals("minecraft:wooden_sword")||loadout.equals("minecraft:stone_sword");
    }
    public static boolean ingredient(String id){return STICK.equals(id)||STRING.equals(id);}
    public static int missing(int owned){if(owned<0||owned>MAX_STOCK_LOTS*NpcCraftRules.MAX_STACK)throw new IllegalArgumentException("Invalid stock");return Math.max(0,UNITS-owned);}
    private static List<Take> take(List<Stock> sorted){
        int left=UNITS;var result=new ArrayList<Take>();
        for(var s:sorted){if(left==0)break;int units=Math.min(left,s.count());result.add(new Take(s.id(),s.count(),units));left-=units;}
        return left==0?List.copyOf(result):List.of();
    }
    public static Plan select(List<Stock> sticks,List<Stock> string,int lots,int capacity){
        Objects.requireNonNull(sticks);Objects.requireNonNull(string);
        if(capacity<2||capacity>MAX_STOCK_LOTS||lots<0||lots>capacity||sticks.size()>lots||string.size()>lots-sticks.size())return null;
        var seen=new HashSet<UUID>();var a=new ArrayList<>(sticks);var b=new ArrayList<>(string);
        for(var s:a)if(!seen.add(Objects.requireNonNull(s).id()))throw new IllegalArgumentException("Duplicate stock identity");
        for(var s:b)if(!seen.add(Objects.requireNonNull(s).id()))throw new IllegalArgumentException("Duplicate stock identity");
        var order=Comparator.comparingInt(Stock::count).thenComparing(Stock::id);
        a.sort(order);b.sort(order);
        var x=take(a);var y=take(b);if(x.isEmpty()||y.isEmpty())return null;
        var plan=new Plan(x,y);return lots-plan.freed()<capacity?plan:null;
    }
    /** Quote both still-missing material purchases and labor; zero means already owned, never free stock. */
    public static boolean affordable(long wallet,long stickPrice,long stringPrice,long labor){
        return wallet>=0&&stickPrice>=0&&stickPrice<=CommerceRules.MAX_PRICE
                &&stringPrice>=0&&stringPrice<=CommerceRules.MAX_PRICE&&labor>0&&labor<=CommerceRules.MAX_PRICE
                &&stickPrice+stringPrice+labor<=wallet/4;
    }
}
