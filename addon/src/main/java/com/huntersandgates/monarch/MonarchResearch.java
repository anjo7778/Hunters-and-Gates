package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** Earned specializations in the existing family portfolio; no second XP or resource balance. */
public final class MonarchResearch {
    public static final String PLAGUE_SYMBIOSIS="monarch_plague_symbiosis";
    public static final String PLAGUE_ORGANISMS="monarch_plague_organisms";
    public static final String PLAGUE_RECOVERY="monarch_plague_colony_recovery";
    public static final String CREATION_BLUEPRINT="monarch_creation_blueprint";
    public static final String CREATION_WORKSHOP="monarch_creation_workshop_craft";
    public static final String CREATION_ARTIFICER="monarch_creation_field_artificer";
    public static final String VOID_FOLD="monarch_void_fold";
    public static final String VOID_BOUNDARY="monarch_void_boundary";
    public static final String VOID_DRAG="monarch_void_spatial_drag";
    public static final String JUDGMENT_AID="monarch_judgment_reparative_verdict";
    private static final Map<String,String> FAMILIES=Map.of(
            PLAGUE_SYMBIOSIS,"poison",PLAGUE_ORGANISMS,"poison",PLAGUE_RECOVERY,"poison",
            CREATION_BLUEPRINT,"creation",CREATION_WORKSHOP,"creation",CREATION_ARTIFICER,"creation",
            VOID_FOLD,"dimensional_manipulation",VOID_BOUNDARY,"dimensional_manipulation",
            VOID_DRAG,"dimensional_manipulation",JUDGMENT_AID,"sans");
    private static final Map<String,List<MasteryChallenge>> CHALLENGES=Map.of(
            "plague",List.of(
                    challenge(PLAGUE_SYMBIOSIS,MasteryEvidence.Kind.DOMAIN,MonarchTechniques.PLAGUE_DOMAIN,12,3,3),
                    challenge(PLAGUE_ORGANISMS,MasteryEvidence.Kind.SUMMON_ASSIST,MonarchTechniques.PLAGUE_BROOD,12,3,3),
                    challenge(PLAGUE_RECOVERY,MasteryEvidence.Kind.DOMAIN,MonarchTechniques.PLAGUE_DOMAIN,12,4,3)),
            "creation",List.of(
                    challenge(CREATION_BLUEPRINT,MasteryEvidence.Kind.SUMMON_ASSIST,MonarchTechniques.CREATION_CONSTRUCT,12,3,3),
                    challenge(CREATION_WORKSHOP,MasteryEvidence.Kind.REPAIR,MonarchTechniques.CREATION_WORKSHOP,8,1,3),
                    challenge(CREATION_ARTIFICER,MasteryEvidence.Kind.REPAIR,MonarchTechniques.CREATION_WORKSHOP,10,3,3)),
            "void",List.of(
                    challenge(VOID_FOLD,MasteryEvidence.Kind.TELEPORT,MonarchTechniques.VOID_ROUTE,8,2,3),
                    challenge(VOID_BOUNDARY,MasteryEvidence.Kind.DOMAIN,MonarchTechniques.VOID_DOMAIN,12,3,3),
                    challenge(VOID_DRAG,MasteryEvidence.Kind.DOMAIN,MonarchTechniques.VOID_DOMAIN,12,4,3)),
            "judgment",List.of(new MasteryChallenge(JUDGMENT_AID,PowerMastery.MASTER,Set.of(MasteryEvidence.Kind.DOMAIN),
                    Set.of(MonarchTechniques.JUDGMENT_DOMAIN),12,4,3,100,1,false,
                    Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE,MasteryEvidence.Tactic.PAID_JUDGMENT_VERDICT))));

    private MonarchResearch() {}

    private static MasteryChallenge challenge(String id,MasteryEvidence.Kind kind,String ability,int outcomes,int targets,int encounters){
        return new MasteryChallenge(id,PowerMastery.MASTER,Set.of(kind),Set.of(ability),outcomes,targets,encounters,
                100,.5,false,Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE));
    }

    /** Future awards honor population/lifecycle pauses; previously earned certificates remain readable. */
    public static boolean mayEarn(LivingEntity actor,String monarchId){
        if(actor==null||monarchId==null||actor.getServer()==null||!actor.getServer().isSameThread()
                ||!actor.isAlive()||actor.isRemoved()||!PowerPolicyServer.healthy(actor.getServer())
                ||!MonarchWorldSettings.active(actor.getServer())
                ||MonarchNativeAccess.identity(actor).filter(monarchId::equals).isEmpty())return false;
        var definition=MonarchRoster.byId(monarchId).orElse(null);
        if(definition==null)return false;
        String family=actor instanceof HunterEntity?definition.npcFamilyId():definition.familyId();
        if(family.isEmpty()||!PowerProgression.owns(actor,family)
                ||PowerProgression.earned(actor,family).ordinal()<PowerMastery.MASTER.ordinal()
                ||PowerProgression.effective(actor,family).ordinal()<PowerMastery.MASTER.ordinal())return false;
        if(actor instanceof ServerPlayer player)return !player.isCreative()&&!player.isSpectator()
                &&!net.solocraft.api.HunterMana.isFree(player)
                &&com.huntersandgates.integration.NativeHunterAccess.isSystemPlayer(player)
                &&com.huntersandgates.integration.NativeHunterAccess.level(player)>=MonarchTechniques.PLAYER_LEVEL;
        return actor instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society")
                &&com.huntersandgates.society.NativeSocietyMonarchAccess.researchAllowed(hunter);
    }

    public static List<MasteryChallenge> withCertificates(LivingEntity actor,String family,List<MasteryChallenge> base){
        var identity=MonarchNativeAccess.identity(actor).orElse("");
        var added=CHALLENGES.get(identity);
        if(added==null||!mayEarn(actor,identity)||added.stream().noneMatch(c->family.equals(FAMILIES.get(c.id()))))return base;
        var result=new ArrayList<>(base);
        for(var challenge:added){
            if(challenge.id().equals(PLAGUE_RECOVERY)&&(!has(actor,PLAGUE_SYMBIOSIS)||!has(actor,PLAGUE_ORGANISMS)
                    ||!com.huntersandgates.platform.PowerRuntime.hasPaidMonarchOutcomeSource(actor,MonarchTechniques.PLAGUE_DOMAIN)))continue;
            if(challenge.id().equals(CREATION_ARTIFICER)&&(!has(actor,CREATION_BLUEPRINT)||!has(actor,CREATION_WORKSHOP)
                    ||!com.huntersandgates.platform.PowerRuntime.hasPaidMonarchOutcomeSource(actor,MonarchTechniques.CREATION_WORKSHOP)))continue;
            if(challenge.id().equals(VOID_DRAG)&&(!has(actor,VOID_FOLD)||!has(actor,VOID_BOUNDARY)
                    ||!com.huntersandgates.platform.PowerRuntime.hasPaidMonarchOutcomeSource(actor,MonarchTechniques.VOID_DOMAIN)))continue;
            if(challenge.id().equals(JUDGMENT_AID)&&(!judgmentPrerequisites(actor)
                    ||!com.huntersandgates.families.sans.MonarchJudgmentDomain.ownsPaidSource(actor,null)))continue;
            if(result.size()<64&&result.stream().noneMatch(c->c.id().equals(challenge.id())))result.add(challenge);
        }
        return List.copyOf(result);
    }

    private static boolean judgmentPrerequisites(LivingEntity actor){
        return MonarchLineages.has(actor,MonarchLineages.VERDICT)&&MonarchLineages.has(actor,MonarchLineages.GUARD)
                &&MonarchLineages.has(actor,MonarchLineages.DISCIPLINE);
    }

    public static boolean has(LivingEntity actor,String certificate){
        if(actor==null||certificate==null)return false;
        if(certificate.equals(PLAGUE_RECOVERY)&&(actor.getServer()==null||!actor.getServer().isSameThread()
                ||!PowerPolicyServer.healthy(actor.getServer())||MonarchNativeAccess.identity(actor).filter("plague"::equals).isEmpty()
                ||!PowerProgression.owns(actor,"poison")||PowerProgression.earned(actor,"poison").ordinal()<PowerMastery.MASTER.ordinal()
                ||PowerProgression.effective(actor,"poison").ordinal()<PowerMastery.MASTER.ordinal()
                ||!has(actor,PLAGUE_SYMBIOSIS)||!has(actor,PLAGUE_ORGANISMS)))return false;
        if(certificate.equals(CREATION_ARTIFICER)&&(actor.getServer()==null||!actor.getServer().isSameThread()
                ||!PowerPolicyServer.healthy(actor.getServer())||MonarchNativeAccess.identity(actor).filter("creation"::equals).isEmpty()
                ||!PowerProgression.owns(actor,"creation")||PowerProgression.earned(actor,"creation").ordinal()<PowerMastery.MASTER.ordinal()
                ||PowerProgression.effective(actor,"creation").ordinal()<PowerMastery.MASTER.ordinal()
                ||!has(actor,CREATION_BLUEPRINT)||!has(actor,CREATION_WORKSHOP)))return false;
        if(certificate.equals(VOID_DRAG)&&(actor.getServer()==null||!actor.getServer().isSameThread()
                ||!PowerPolicyServer.healthy(actor.getServer())||MonarchNativeAccess.identity(actor).filter("void"::equals).isEmpty()
                ||!PowerProgression.owns(actor,"dimensional_manipulation")
                ||PowerProgression.earned(actor,"dimensional_manipulation").ordinal()<PowerMastery.MASTER.ordinal()
                ||PowerProgression.effective(actor,"dimensional_manipulation").ordinal()<PowerMastery.MASTER.ordinal()
                ||!has(actor,VOID_FOLD)||!has(actor,VOID_BOUNDARY)))return false;
        if(certificate.equals(JUDGMENT_AID)&&!judgmentPrerequisites(actor))return false;
        String family=FAMILIES.get(certificate);
        return family!=null&&PowerProgression.get(actor).map(p->p.families().get(family))
                .map(p->p.completed().contains(certificate)).orElse(false);
    }

    public static List<MasteryChallenge> challenges(String monarchId){return CHALLENGES.getOrDefault(monarchId,List.of());}
}
