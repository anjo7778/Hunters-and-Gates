package com.huntersandgates.society.commerce;

import java.util.Objects;

/** Reviewed autonomous sword recipes. Exact stock and native recipe assembly remain authoritative. */
public final class NpcCraftRules {
    public static final String RECIPE="minecraft:iron_sword", IRON="minecraft:iron_ingot", STICK="minecraft:stick";
    public static final int IRON_UNITS=2, STICK_UNITS=1, MAX_STACK=64;
    /** Stable recipe IDs, explicit material and conservative upgrade order. */
    public enum Recipe {
        STONE("minecraft:stone_sword","minecraft:cobblestone"),
        IRON_SWORD(RECIPE,IRON),
        DIAMOND("minecraft:diamond_sword","minecraft:diamond");
        public final String id,material;
        Recipe(String id,String material){this.id=id;this.material=material;}
        public static Recipe fromId(String id){
            for(var recipe:values())if(recipe.id.equals(id))return recipe;
            throw new IllegalArgumentException("Unsupported NPC recipe");
        }
        /** Only known inferior ordinary sword loadouts qualify. Unknown modded gear is not replaced. */
        public boolean upgrades(String current){
            if(current==null||current.isBlank()||current.equals("minecraft:wooden_sword"))return true;
            for(var recipe:values())if(recipe.id.equals(current))return ordinal()>recipe.ordinal();
            return false;
        }
    }
    public enum Quality {
        ORDINARY(0,0), MASTERWORK(MasterworkRules.EXTRA_MATERIALS,MasterworkRules.EXTRA_WORK_DAYS),
        SIGNATURE(MasterworkDesigns.SIGNATURE_MATERIALS,MasterworkDesigns.SIGNATURE_WORK_DAYS);
        public final int extraIron,extraDays;
        Quality(int extraIron,int extraDays){this.extraIron=extraIron;this.extraDays=extraDays;}
        public int ironUnits(){return IRON_UNITS+extraIron;}
        public boolean authorized(boolean master,boolean learned){return this==ORDINARY||master&&(this!=SIGNATURE||learned);}
        public int durability(int base){return switch(this){
            case ORDINARY -> Math.max(0,base);
            case MASTERWORK -> MasterworkRules.improvedDurability(base);
            case SIGNATURE -> MasterworkDesigns.signatureDurability(base);
        };}
    }
    public record Plan(int ironLeft,int sticksLeft,int freedLots) {}
    public record Quote(Quality quality,Plan plan,int days,long fee) {}
    private NpcCraftRules() {}
    public static boolean ingredient(String id){
        if(STICK.equals(id))return true;
        for(var recipe:Recipe.values())if(recipe.material.equals(id))return true;
        return false;
    }
    public static boolean validStock(int iron,int sticks){return validStock(iron,sticks,Quality.ORDINARY);}
    public static boolean validStock(int iron,int sticks,Quality quality){
        Objects.requireNonNull(quality);
        return iron>=quality.ironUnits()&&iron<=MAX_STACK&&sticks>=STICK_UNITS&&sticks<=MAX_STACK;
    }
    public static Plan plan(int iron,int sticks,int lotCount,int capacity){return plan(iron,sticks,lotCount,capacity,Quality.ORDINARY);}
    /** The consumed lots may free capacity, but a nonempty remainder always retains its own lot. */
    public static Plan plan(int iron,int sticks,int lotCount,int capacity,Quality quality){
        if(!validStock(iron,sticks,quality)||capacity<2||lotCount<2||lotCount>capacity)return null;
        int i=iron-quality.ironUnits(),s=sticks-STICK_UNITS;
        int freed=(i==0?1:0)+(s==0?1:0);
        if(lotCount-freed>=capacity)return null;
        return new Plan(i,s,freed);
    }
    /** Fixed quote from the ordinary native value and normal labor days, not a rarity multiplier. */
    public static Quote quote(Quality quality,boolean master,boolean learned,int base,int iron,int sticks,
                              int lotCount,int capacity,int ordinaryDays,long nativeValue,long wallet){
        if(quality==null||!quality.authorized(master,learned)||quality.durability(base)<=0
                ||ordinaryDays<1||ordinaryDays>8||nativeValue<1||nativeValue>CommerceRules.MAX_PRICE)return null;
        var plan=plan(iron,sticks,lotCount,capacity,quality);if(plan==null)return null;
        int days=ordinaryDays+quality.extraDays;
        long fee=CommerceRules.workFee(nativeValue,days);
        return NpcRepairRules.affordable(wallet,fee)?new Quote(quality,plan,days,fee):null;
    }
    public static Quote preferred(boolean master,boolean learned,int base,int iron,int sticks,
                                  int lotCount,int capacity,int ordinaryDays,long nativeValue,long wallet){
        for(Quality quality:new Quality[]{Quality.SIGNATURE,Quality.MASTERWORK,Quality.ORDINARY}){
            var quote=quote(quality,master,learned,base,iron,sticks,lotCount,capacity,ordinaryDays,nativeValue,wallet);
            if(quote!=null)return quote;
        }
        return null;
    }
}
