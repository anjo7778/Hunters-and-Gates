package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;

/** Advisory only for live players; never an admission or combat-power gate. */
public final class MonarchTrialPreparationRules {
    private MonarchTrialPreparationRules() {}
    /** Budget a separate paid source for each authored lesson, including Divine renewal.
     * This is a packing recommendation. Misses and extra assists can cost more. */
    public static int creationIron(Kind stage) {
        int cost=0;
        for(var goal:MonarchAuthorityRules.goals("creation",stage)) {
            if(goal.ability().equals(MonarchTechniques.CREATION_CONSTRUCT))cost+=MonarchMaterials.CONSTRUCT_IRON;
            if(goal.ability().equals(MonarchTechniques.CREATION_WORKSHOP))cost+=MonarchMaterials.WORKSHOP_IRON;
        }
        return cost;
    }
    public static boolean spareConstructAfter(Kind cleared, int iron) {
        int reserve=0;
        for(var stage:Kind.values())if(stage.compareTo(cleared)>0)reserve+=creationIron(stage);
        return iron>=reserve+MonarchMaterials.CONSTRUCT_IRON;
    }
    public static boolean injured(double health, double maximum) {
        return Double.isFinite(health) && Double.isFinite(maximum) && maximum > 0
                && health > 0 && health < maximum * .8;
    }
    public static boolean foodSupportsRecovery(int food, boolean naturalRegeneration) {
        return naturalRegeneration && food >= 18 && food <= 20;
    }
    public static boolean lowMana(double mana, double maximum) {
        return Double.isFinite(mana) && Double.isFinite(maximum) && maximum > 0
                && mana >= 0 && mana < maximum * .5;
    }
    static String stamina(float current,float maximum) {
        if(!Float.isFinite(current)||!Float.isFinite(maximum)||current<0||maximum<=0)
            return " Stamina unavailable.";
        return String.format(java.util.Locale.ROOT," Stamina %.1f/%.1f.",current,maximum)
                +(current==0?" Let stamina recover before dodging.":"");
    }
    public static boolean needsRepair(int damage, int maximum) {
        return maximum > 0 && damage >= 0 && damage >= maximum * .8;
    }
}
