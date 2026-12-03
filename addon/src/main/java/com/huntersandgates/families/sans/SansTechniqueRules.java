package com.huntersandgates.families.sans;

import java.util.Map;

/** Player-only additions; legacy skills retain their existing gates. */
public final class SansTechniqueRules {
    private static final Map<String,Integer> LEVELS=Map.of(
            "sans_bone_lance",15,
            "sans_soul_impact",35,
            "sans_soul_restoration",38,
            "sans_soul_grip",41,
            "sans_bone_vortex",55,
            "sans_soul_crush",55,
            SansAdvancedTechniqueRules.RECONSTRUCTION,80,
            SansAdvancedTechniqueRules.DOMINION,84,
            BlasterminationRules.ID,BlasterminationRules.LEVEL,
            SkeletalCataclysmRules.ID,SkeletalCataclysmRules.LEVEL);
    private SansTechniqueRules(){}
    public static boolean playerOnly(String id){return id!=null&&LEVELS.containsKey(id);}
    public static int minimumLevel(String id){return id==null?1:LEVELS.getOrDefault(id,1);}
    public static boolean eligible(String id,boolean player,int level,int earned,int required){
        return playerOnly(id)&&player&&level>=minimumLevel(id)&&earned>=required;
    }
    public static float restoration(float current,float maximum){
        if(!Float.isFinite(current)||!Float.isFinite(maximum)||current<=0||maximum<=0||current>=maximum)return 0;
        return Math.min(maximum-current,maximum*.15f);
    }
}
