package com.huntersandgates.platform;

import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.network.SololevelingModVariables;

/** Individual mastery unlocks techniques; legacy Authority retains its native System/level gate. */
public final class PowerEvolution {
    public static final int AUTHORITY_NATIVE_LEVEL=100;
    private PowerEvolution() {}
    public static boolean playerOnly(PowerCatalog.Ability ability){
        return ability!=null&&(com.huntersandgates.families.sans.SansRoadmapRules.contains(ability.id())
                ||com.huntersandgates.families.sans.ColossusSkillRules.ID.equals(ability.id())
                ||ability.family().equals("sans")&&com.huntersandgates.families.sans.SansTechniqueRules.playerOnly(ability.id()));
    }
    public static int minimumLevel(PowerCatalog.Ability ability){
        if(ability==null)return 1;
        if(com.huntersandgates.monarch.MonarchTechniques.requiredIdentity(ability.id()).isPresent())return com.huntersandgates.monarch.MonarchTechniques.PLAYER_LEVEL;
        if(com.huntersandgates.families.sans.SansRoadmapRules.contains(ability.id()))return com.huntersandgates.families.sans.SansRoadmapRules.level(ability.id());
        if(ability.tier().equals("authority"))return AUTHORITY_NATIVE_LEVEL;
        if(com.huntersandgates.families.sans.ColossusSkillRules.ID.equals(ability.id()))return 50;
        return com.huntersandgates.families.sans.SansTechniqueRules.minimumLevel(ability.id());
    }
    public static boolean canUse(LivingEntity actor,PowerCatalog.Ability ability){
        // Ordinary class techniques have no independent family mastery/Authority track.
        // The native class, learned skills, payment and cooldown owners still gate casts.
        return ability!=null&&com.huntersandgates.classes.HunterClassAccess.permits(actor,ability.id());
    }


}
