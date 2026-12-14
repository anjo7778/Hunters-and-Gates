package com.huntersandgates.monarch;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.policy.*;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Common advancement for registered independent Vessel choices only.
 * Never manufactures a Job quest, a trial return, a God or a borrowed hit. */
public final class NaturalMonarchProgress {
    private NaturalMonarchProgress(){}
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static MonarchRoster.Definition holder(ServerPlayer p){
        if(p==null||!NaturalMonarchChoice.independent(p)||!MonarchEndgameQualification.rewardActor(p)
                ||MonarchAuthorityTrials.ownsReturn(p)||MonarchAuthorityTrials.observing(p))return null;
        var path=HunterAdvancements.definition(p).orElse(null);
        return path!=null&&MonarchAuthorityRules.IDENTITIES.contains(path.id())
                &&PowerPolicyServer.encounters(p,path.id())!=null?path:null;
    }
    public static boolean observing(LivingEntity actor){
        return actor instanceof ServerPlayer p&&holder(p)!=null;
    }
    public static void cleared(ServerPlayer p,UUID gate,int rank,boolean red){
        if(!CALLER.getCallerClass().getName().equals("com.nexshey.huntersociety.ranker.RankerCareerManager")
                ||gate==null||rank<1||rank>9||!red&&rank<4)return;
        var path=holder(p);
        if(path!=null)PowerPolicyServer.recordEncounter(p,path.id(),MonarchEncounters.Event.GATE,gate);
    }
    public static void paid(PowerMasteryEvents.AuthorityOutcome proof){
        if(CALLER.getCallerClass()!=PowerMasteryEvents.AuthorityOutcome.class||proof==null||!proof.current()
                ||!proof.hostile()||!proof.damaging()||!proof.originalLethal()||!(proof.actor() instanceof ServerPlayer p)
                ||!(proof.target() instanceof Mob mob)||!(mob instanceof Enemy)||mob.isNoAi()
                ||!mob.isDeadOrDying()||mob.getHealth()>0||mob.getKillCredit()!=p
                ||!Float.isFinite(mob.getMaxHealth())||mob.getMaxHealth()<100)return;
        var path=holder(p);
        var ability=com.huntersandgates.platform.PowerCatalog.get().abilities().get(proof.lease().abilityId());
        if(path==null||ability==null||!HunterAdvancements.supports(path,ability))return;
        PowerPolicyServer.recordEncounter(p,path.id(),mob.getMaxHealth()>=500
                ?MonarchEncounters.Event.APEX:MonarchEncounters.Event.ELITE,mob.getUUID());
    }
    static List<String> status(ServerPlayer p){
        if(!NaturalMonarchChoice.independent(p))return List.of();
        var path=holder(p);
        if(path==null)return List.of("Your independent progression record is unavailable. Check your active Survival claim.");
        String family=path.familyId();
        var progress=PowerProgression.get(p).map(book->book.families().get(family)).orElse(null);
        if(progress==null)return List.of("Your core mastery record is unavailable.");
        var row=PowerPolicyServer.encounters(p,path.id());
        var lines=new ArrayList<String>();
        var chain=PowerMasteryCatalog.challenges(family);
        lines.add(path.name()+" · "+progress.earned()+" mastery · "+family.replace('_',' '));
        PowerMasteryCatalog.entries(family).stream().filter(entry->!progress.completed().contains(entry.challenge().id()))
                .findFirst().ifPresent(entry->lines.add(entry.name()+" · "+entry.objective()));
        boolean core=completedCore(progress,chain)&&PowerProgression.effective(p,family)==PowerMastery.TRANSCENDENT;
        lines.add(row.objective(core));
        if(core&&row.covers(MonarchAuthorityJourney.Kind.COMPLETE))lines.add(row.divineObjective());
        lines.add("Clear B-rank or higher Gates or any Red Gate. Defeat hostile enemies with paid abilities. Elite foes have at least 100 maximum HP and apex foes have at least 500.");
        return List.copyOf(lines);
    }

    static boolean completedCore(FamilyProgress progress,List<MasteryChallenge> chain){
        if(progress==null||progress.earned()!=PowerMastery.TRANSCENDENT||chain.isEmpty())return false;
        var stages=EnumSet.of(PowerMastery.BEGINNER);
        for(var challenge:chain){
            if(!progress.completed().contains(challenge.id()))return false;
            stages.add(challenge.unlocks());
        }
        return stages.size()==PowerMastery.values().length;
    }
    /** A fresh read, not a claim or a grant. Recheck the live actor and the
     * same registration on every use, including callbacks during native hits. */
    public static Optional<UUID> divineRegistration(ServerPlayer p){
        return qualified(p).filter(MonarchEncounters::divine).map(MonarchEncounters::registration);
    }
    static Optional<MonarchEncounters> qualified(ServerPlayer p){
        var path=holder(p);if(path==null)return Optional.empty();
        var family=path.familyId();
        if(PowerProgression.effective(p,family)!=PowerMastery.TRANSCENDENT)return Optional.empty();
        var progress=PowerProgression.get(p).map(book->book.families().get(family)).orElse(null);
        if(!completedCore(progress,PowerMasteryCatalog.challenges(family)))return Optional.empty();
        return Optional.ofNullable(PowerPolicyServer.encounters(p,path.id())).filter(row->row.stage(true).isPresent());
    }
}
