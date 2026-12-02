package com.huntersandgates.equipment;

import java.util.Optional;

/** Separate paid evolution after ordinary +3 reinforcement. No rank or awakening grants. */
public final class EvolutionRules {
    public static final int MAX_STAGE=4;
    public enum Stage { DORMANT, AWAKENED, RESONANT, ASCENDED, TRANSCENDENT }
    public record Upgrade(int nextStage,int crystals,int experienceLevels){}
    public static boolean valid(int stage){return stage>=0&&stage<=MAX_STAGE;}
    public static Optional<Upgrade> next(int stage,int reinforcement,int available,long priorCost){
        if(!valid(stage)||stage==MAX_STAGE||reinforcement!=ReinforcementRules.MAX_LEVEL
                ||priorCost<0||priorCost>ReinforcementRules.MAX_ANVIL_COST)return Optional.empty();
        int next=stage+1,crystals=2*next;
        long xp=priorCost+6L+6L*next;
        if(available<crystals||xp>ReinforcementRules.MAX_ANVIL_COST)return Optional.empty();
        return Optional.of(new Upgrade(next,crystals,(int)xp));
    }
    public static double weaponBonus(int stage){return valid(stage)?stage*.5:0;}
    public static double armorToughness(int stage){return valid(stage)?stage*.25:0;}
    private EvolutionRules(){}
}
