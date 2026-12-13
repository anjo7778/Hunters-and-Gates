package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.skill.HunterSkills;

/** Read-only input to the ORIGINAL periodic player learning owner and native
 * cast gate. No list/slot/SP write, learned grant, job or Authority certificate.
 * Natural utilities require the Association receipt and its completed milestones.
 * Legacy worlds keep the native Job requirement. */
public final class RangedLearningEligibility {
    private static final Set<RangedLegacyRoutes.Destination> BASELINE=Set.of(
            RangedLegacyRoutes.Destination.GASTER_DOMINION,RangedLegacyRoutes.Destination.BONE_DOMINION,
            RangedLegacyRoutes.Destination.SOUL_GRAVITY,RangedLegacyRoutes.Destination.AUTOMATIC_EVASION,
            RangedLegacyRoutes.Destination.SHORTCUT);
    private RangedLearningEligibility(){}
    // EXPERT family mastery maps to MASTER development in RangedBaselineDevelopment.
    static boolean utilityTier(String id,RangedDevelopmentLimits tier){
        return switch(id){
            case RangedUtilityRules.EYE -> tier!=RangedDevelopmentLimits.BEGINNER;
            case RangedFlightRules.ROOT -> switch(tier){
                case BEGINNER,INTERMEDIATE,ADVANCED -> false;
                default -> true;
            };
            default -> false;
        };
    }
    static boolean utilityUnlocked(ServerPlayer p,String id){
        if(!JudgmentAwakening.awakened(p))return RangedJobTrial.completedNativeJob(p);
        return !com.huntersandgates.platform.PowerOperations.suppressed(p)
                &&RangedLastJudgmentQualification.natural(p).filter(q->utilityTier(id,q.tier())).isPresent();
    }
    private static boolean adopted(ServerPlayer p){return p!=null&&p.server.isSameThread()&&PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==1;}
    private static RangedLegacyRoutes.Route baseline(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original)return null;
        var route=RangedLegacyRoutes.route(original.id()).orElse(null);return route!=null&&BASELINE.contains(route.destination())?route:null;
    }
    public static boolean available(ServerPlayer p,PowerCatalog.Ability original){
        if(!adopted(p))return false;
        if(RangedUtilityPlanning.available(p,original))return true;
        if(RangedAuthorityEligibility.available(p,original))return true;
        if(RangedVerdictEligibility.available(p,original))return true;
        if(RangedFlightPlanning.available(p,original))return true;
        var route=baseline(original);
        return route!=null&&(original.id().equals(route.destination().canonicalRoot)||HunterSkills.hasLearned(p,original.name()))
                &&RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent();
    }
    /** The original owner still performs native learn/equip synchronization.
     * Do not generate every retired alias or duplicate an already learned
     * consolidated root merely because its canonical name is different. */
    public static boolean automaticLearningAllowed(ServerPlayer p,PowerCatalog.Ability original){
        if(original==null)return false;
        if(RangedUtilityRules.mode(original.id()).isPresent())return RangedUtilityPlanning.available(p,original);
        if(!original.family().equals("sans")||RangedLegacyRoutes.nativeShadowOwned(original.id())||!adopted(p))return true;
        if(com.huntersandgates.families.sans.JudgmentHall.trialSkills(p).contains(original.id()))return true;
        if(RangedJobTrial.trialSkills(p).contains(original.id()))return true;
        if(RangedManifestationEligibility.available(p,original))return true;
        if(RangedAuthorityEligibility.available(p,original))return true;
        if(RangedVerdictEligibility.available(p,original))return true;
        if(RangedFlightPlanning.available(p,original))return true;
        var route=baseline(original);
        if(route==null||!original.id().equals(route.destination().canonicalRoot)||!available(p,original))return false;
        if(HunterSkills.hasLearned(p,original.name()))return true;
        return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==route.destination())
                .map(id->PowerCatalog.get().abilities().get(id)).filter(java.util.Objects::nonNull).noneMatch(a->HunterSkills.hasLearned(p,a.name()));
    }
}
