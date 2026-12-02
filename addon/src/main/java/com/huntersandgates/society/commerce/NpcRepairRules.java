package com.huntersandgates.society.commerce;

import java.util.Set;

/** Bounded native-material repair policy for autonomous local workshop orders. */
public final class NpcRepairRules {
    private static final Set<String> SUPPLIES=Set.of("minecraft:iron_ingot","minecraft:gold_ingot",
            "minecraft:diamond","minecraft:netherite_ingot");
    public static final int MAX_DURABILITY=1_000_000, MAX_UNITS=4;
    public static final long MAX_FEE=1_000_000_000_000L;
    public record Plan(int units,int damageAfter) {}
    private NpcRepairRules() {}
    public static boolean supply(String id){return id!=null&&SUPPLIES.contains(id);}
    /** Only severely worn equipment merits discretionary autonomous spending. */
    public static boolean needsRepair(int max,int damage){
        return max>=4&&max<=MAX_DURABILITY&&damage>0&&damage<max&&2L*damage>=max;
    }
    /** Each real compatible material repairs at most a quarter of maximum durability. */
    public static Plan plan(int max,int damage,int available){
        if(!needsRepair(max,damage)||available<1)return null;
        int perUnit=Math.max(1,max/4);
        int units=Math.min(Math.min(MAX_UNITS,available),(damage+perUnit-1)/perUnit);
        return new Plan(units,Math.max(0,damage-units*perUnit));
    }
    /** No credit or borrowing; protect at least three quarters of the native wallet. */
    public static boolean affordable(long wallet,long fee){return wallet>=0&&fee>=1&&fee<=MAX_FEE&&fee<=wallet/4;}
}
