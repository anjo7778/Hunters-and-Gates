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
                ||com.huntersandgates.families.sans.ranged.RangedUtilityRules.mode(ability.id()).isPresent()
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
        if(ability==null)return false;
        // These are new adopted-only roots, never a legacy mastery/name or
        // trial-loan fallback. Original71 compatibility remains unchanged.
        if(com.huntersandgates.families.sans.ranged.RangedUtilityRules.mode(ability.id()).isPresent())
            return actor instanceof ServerPlayer player&&com.huntersandgates.families.sans.ranged.RangedUtilityPlanning.available(player,ability);
        if(actor instanceof ServerPlayer player&&(com.huntersandgates.families.sans.JudgmentHall.trialSkills(player).contains(ability.id())
                ||com.huntersandgates.families.sans.ranged.RangedJobTrial.trialSkills(player).contains(ability.id())))return true;
        if(com.huntersandgates.classes.HunterClassAccess.role(actor).filter(r->r.permits(ability.id())).isPresent())return true;
        if(!com.huntersandgates.classes.HunterAdvancements.permits(actor,ability))return false;
        if(actor instanceof ServerPlayer player&&com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(player)
                &&ability.id().equals(com.huntersandgates.families.sans.ranged.RangedManifestationRules.ROOT))
            return com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.available(player,ability);
        if(actor instanceof ServerPlayer player&&com.huntersandgates.families.sans.ranged.RangedLearningEligibility.available(player,ability))return true;
        if(actor instanceof ServerPlayer player&&com.huntersandgates.families.sans.ranged.RangedEvasionEligibility.available(player,ability))return true;
        if(ability.id().startsWith("monarch_"))return com.huntersandgates.monarch.MonarchTechniques.canUse(actor,ability);
        if(com.huntersandgates.families.sans.SansRoadmapRules.contains(ability.id()))return actor instanceof ServerPlayer player
                &&com.huntersandgates.families.sans.SansRoadmapRules.eligible(player,ability);
        if(ability.family().equals("sans")&&com.huntersandgates.families.sans.SansTechniqueRules.playerOnly(ability.id()))
            return actor instanceof ServerPlayer&&com.huntersandgates.families.sans.SansTechniqueRules.eligible(
                    ability.id(),true,NativeHunterAccess.level(actor),
                    com.huntersandgates.progression.PowerProgression.earned(actor,"sans").ordinal(),ability.requiredMastery().ordinal());
        if(playerOnly(ability))return actor instanceof ServerPlayer
                &&com.huntersandgates.families.sans.ColossusSkillRules.eligible(true,NativeHunterAccess.level(actor),
                com.huntersandgates.progression.PowerProgression.earned(actor,"sans").ordinal()
                        >=com.huntersandgates.policy.PowerMastery.ADVANCED.ordinal());
        if(!ability.tier().equals("authority"))return ability.tier().equals("awakening")
                ||com.huntersandgates.progression.PowerProgression.effective(actor,ability.family()).ordinal()>=ability.requiredMastery().ordinal()
                ||com.huntersandgates.progression.PowerProgression.legacyAbility(actor,ability.id());
        if(!(actor instanceof ServerPlayer player)||!NativeHunterAccess.isSystemPlayer(player))return false;
        // Additional legacy family Authority roots cannot open merely because
        // independent selection already requires a high System level. Ordinary
        // class skills and authenticated routes above retain their own owner.
        if(com.huntersandgates.monarch.NaturalMonarchChoice.independent(player)
                &&com.huntersandgates.monarch.MonarchEndgameQualification.earnedAuthority(player).isEmpty())return false;
        var state=player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        return state!=null&&state.isPresent()&&Double.isFinite(state.get().Level)&&state.get().Level>=AUTHORITY_NATIVE_LEVEL;
    }
}
