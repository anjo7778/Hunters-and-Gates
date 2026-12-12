package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.skill.HunterSkills;

/** Read-only input to the ORIGINAL periodic player learning owner and native
 * cast gate. No list/slot/SP write, learned grant, job or Authority certificate.
 * Baseline roots use redesigned development; old per-technique level41/Expert
 * gates must not prevent a Beginner learning gravity/evasion before Job Change. */
public final class RangedLearningEligibility {
    private static final Set<RangedLegacyRoutes.Destination> BASELINE=Set.of(
            RangedLegacyRoutes.Destination.GASTER_DOMINION,RangedLegacyRoutes.Destination.BONE_DOMINION,
            RangedLegacyRoutes.Destination.SOUL_GRAVITY,RangedLegacyRoutes.Destination.AUTOMATIC_EVASION,
            RangedLegacyRoutes.Destination.SHORTCUT);
    private RangedLearningEligibility(){}
    private static boolean adopted(ServerPlayer p){return p!=null&&p.server.isSameThread()&&PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==1;}
    private static RangedLegacyRoutes.Route baseline(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original)return null;
        var route=RangedLegacyRoutes.route(original.id()).orElse(null);return route!=null&&BASELINE.contains(route.destination())?route:null;
    }
    public static boolean available(ServerPlayer p,PowerCatalog.Ability original){
        if(!adopted(p))return false;
        if(original!=null&&original.family().equals("sans")&&PowerCatalog.get().abilities().get(original.id())==original){
            var authority=RangedLegacyRoutes.route(original.id()).orElse(null);
            if(authority!=null&&authority.destination()==RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT)
                return RangedGatePlanning.qualified(p)&&(original.id().equals(authority.destination().canonicalRoot)||HunterSkills.hasLearned(p,original.name()))
                        &&RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent();
            if(authority!=null&&authority.destination()==RangedLegacyRoutes.Destination.JUDGMENT_HALL)
                return RangedManifestPlanning.hallQualified(p)&&(original.id().equals(authority.destination().canonicalRoot)||HunterSkills.hasLearned(p,original.name()))
                        &&RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent();
            if(authority!=null&&authority.destination()==RangedLegacyRoutes.Destination.MANIFESTATION)
                return RangedSovereignResistance.active(p)&&(original.id().equals(authority.destination().canonicalRoot)||HunterSkills.hasLearned(p,original.name()))
                        &&RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent();
            if(authority!=null&&authority.destination()==RangedLegacyRoutes.Destination.FINAL_VERDICT)
                return RangedVerdictPlanning.qualified(p)&&(original.id().equals(authority.destination().canonicalRoot)||HunterSkills.hasLearned(p,original.name()))
                        &&RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent();
        }
        var route=baseline(original);
        return route!=null&&(original.id().equals(route.destination().canonicalRoot)||HunterSkills.hasLearned(p,original.name()))
                &&RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent();
    }
    /** The original owner still performs native learn/equip synchronization.
     * Do not generate every retired alias or duplicate an already learned
     * consolidated root merely because its canonical name is different. */
    public static boolean automaticLearningAllowed(ServerPlayer p,PowerCatalog.Ability original){
        if(original==null)return false;
        if(!original.family().equals("sans")||!adopted(p))return true;
        // Retain the one original personal utility. It is never a starter,
        // never unlocked by the wheel, and still needs its native level and
        // mastery. Only the ordinary periodic learning owner writes a skill.
        if(original.id().equals(RangedLegacyRoutes.Destination.LEVITATION.canonicalRoot))
            return PowerCatalog.get().abilities().get(original.id())==original
                    &&RangedPlayerSessions.ready(p).filter(r->r.current(p)).isPresent()
                    &&com.huntersandgates.families.sans.SansRoadmapRules.eligible(p,original)
                    &&RangedCombatRuntime.levitationStudyRequested(p);
        // Optional awakened Eye keeps the one original Karma learning alias
        // and its EXISTING native mastery gate. Do not grant it as a starter,
        // generate retired aliases or infer any Authority from this skill.
        if(original.id().equals(RangedLegacyRoutes.Destination.KARMA.canonicalRoot))return RangedPlayerSessions.ready(p).filter(r->r.current(p)).isPresent()
                &&com.huntersandgates.progression.PowerProgression.earned(p,"sans").ordinal()>=original.requiredMastery().ordinal();
        if(original.id().equals(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot)){
            if(!available(p,original))return false;
            if(HunterSkills.hasLearned(p,original.name()))return true;
            return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT)
                    .map(id->PowerCatalog.get().abilities().get(id)).filter(java.util.Objects::nonNull).noneMatch(a->HunterSkills.hasLearned(p,a.name()));
        }
        if(original.id().equals(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot)){
            if(!available(p,original))return false;
            if(HunterSkills.hasLearned(p,original.name()))return true;
            return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.JUDGMENT_HALL)
                    .map(id->PowerCatalog.get().abilities().get(id)).filter(java.util.Objects::nonNull).noneMatch(a->HunterSkills.hasLearned(p,a.name()));
        }
        if(original.id().equals(RangedLegacyRoutes.Destination.MANIFESTATION.canonicalRoot)){
            if(!available(p,original))return false;
            if(HunterSkills.hasLearned(p,original.name()))return true;
            return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.MANIFESTATION)
                    .map(id->PowerCatalog.get().abilities().get(id)).filter(java.util.Objects::nonNull).noneMatch(a->HunterSkills.hasLearned(p,a.name()));
        }
        if(original.id().equals(RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot)){
            if(!available(p,original))return false;
            if(HunterSkills.hasLearned(p,original.name()))return true;
            return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.FINAL_VERDICT)
                    .map(id->PowerCatalog.get().abilities().get(id)).filter(java.util.Objects::nonNull).noneMatch(a->HunterSkills.hasLearned(p,a.name()));
        }
        var route=baseline(original);
        if(route==null||!original.id().equals(route.destination().canonicalRoot)||!available(p,original))return false;
        if(HunterSkills.hasLearned(p,original.name()))return true;
        return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==route.destination())
                .map(id->PowerCatalog.get().abilities().get(id)).filter(java.util.Objects::nonNull).noneMatch(a->HunterSkills.hasLearned(p,a.name()));
    }
}
