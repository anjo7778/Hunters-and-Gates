package com.huntersandgates.society.commerce;

/** First reviewed autonomous recipe. Exact stock and native recipe assembly remain authoritative. */
public final class NpcCraftRules {
    public static final String RECIPE="minecraft:iron_sword", IRON="minecraft:iron_ingot", STICK="minecraft:stick";
    public static final int IRON_UNITS=2, STICK_UNITS=1, MAX_STACK=64;
    public record Plan(int ironLeft,int sticksLeft,int freedLots) {}
    private NpcCraftRules() {}
    public static boolean ingredient(String id){return IRON.equals(id)||STICK.equals(id);}
    public static boolean validStock(int iron,int sticks){
        return iron>=IRON_UNITS&&iron<=MAX_STACK&&sticks>=STICK_UNITS&&sticks<=MAX_STACK;
    }
    /** The consumed lots may free capacity, but a nonempty remainder always retains its own lot. */
    public static Plan plan(int iron,int sticks,int lotCount,int capacity){
        if(!validStock(iron,sticks)||capacity<2||lotCount<2||lotCount>capacity)return null;
        int i=iron-IRON_UNITS,s=sticks-STICK_UNITS;
        int freed=(i==0?1:0)+(s==0?1:0);
        if(lotCount-freed>=capacity)return null;
        return new Plan(i,s,freed);
    }
}
