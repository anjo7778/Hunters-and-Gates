package com.huntersandgates.equipment;

import java.util.Optional;

/** Bounded cost and native stat bonuses. No level or damage scaling from Hunter rank. */
public final class ReinforcementRules {
    public static final int MAX_LEVEL=3,MAX_ANVIL_COST=39;
    public record Upgrade(int nextLevel,int crystals,int experienceLevels){}
    public static boolean valid(int level){return level>=0&&level<=MAX_LEVEL;}
    public static Optional<Upgrade> next(int level,int available,long nativePriorCost){
        if(!valid(level)||level==MAX_LEVEL||nativePriorCost<0||nativePriorCost>MAX_ANVIL_COST)return Optional.empty();
        int next=level+1;long xp=nativePriorCost+6L*next;
        if(available<next||xp>MAX_ANVIL_COST)return Optional.empty();
        return Optional.of(new Upgrade(next,next,(int)xp));
    }
    public static double weaponBonus(int level){return valid(level)?level*.5:0;}
    public static double armorToughness(int level){return valid(level)?level*.25:0;}
    private ReinforcementRules(){}
}
