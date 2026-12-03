package com.huntersandgates.families.sans;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.*;
import static com.huntersandgates.families.sans.SansBranchMastery.*;

public final class SansBranchMasteryChecks {
    private static int checks;
    private static long next=10;
    private static UUID id(){return new UUID(1,next++);}
    private static void check(boolean value){if(!value)throw new AssertionError("check "+checks);checks++;}
    public static void main(String[] args){
        var original=new MasteryChallenge("sans_transcendent",PowerMastery.TRANSCENDENT,Set.of(MasteryEvidence.Kind.BEAM),
                Set.of("sans_blaster_wall"),1,1,1,20,1,false);
        var normal=List.of(original);
        var expert=FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.EXPERT,List.of());
        var master=FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.MASTER,List.of("bone_barrage"));
        check(withCertificates(expert,normal)==normal);check(mask(expert)==0);
        var goals=withCertificates(master,normal);check(goals.size()==normal.size()+13);
        check(goals.getFirst()==original);check(requirements(Branch.OSTEOFORGE).size()==6);check(mask(master)==0);
        check(withCertificates(master,goals)==goals);
        var progress=master;long tick=1000;
        for(var entry:certificates()){
            var c=entry.challenge();
            String ability=c.abilities().stream().sorted().findFirst().orElseThrow();
            if(ability.equals("sans_blaster_wall"))ability=c.abilities().stream().filter(a->!a.equals("sans_blaster_wall")).findFirst().orElseThrow();
            var kind=c.kinds().iterator().next();
            var isolated=master;
            UUID target=id(),encounter=id();
            var invalid=new MasteryEvidence(id(),encounter,target,ability,kind,tick,5,true,true,false,c.tactics());
            check(isolated.observe(List.of(c),invalid)==isolated);
            var missingTactics=new MasteryEvidence(id(),encounter,target,ability,kind,tick,5,true,false,false,Set.of());
            check(isolated.observe(List.of(c),missingTactics)==isolated);
            var first=new MasteryEvidence(id(),encounter,target,ability,kind,tick,5,true,false,false,c.tactics());
            isolated=isolated.observe(List.of(c),first);
            check(isolated.evidence().containsKey(c.id()));check(isolated.observe(List.of(c),first)==isolated);
            var replayPair=new MasteryEvidence(id(),encounter,target,ability,kind,tick+c.minimumInterval(),5,true,false,false,c.tactics());
            check(isolated.observe(List.of(c),replayPair)==isolated);
            // Verified outcomes still obey the shared anti-farm rule: a new target/encounter pair, real time and event identity.
            for(int i=0;i<c.outcomes();i++){
                tick+=c.minimumInterval();
                var e=new MasteryEvidence(id(),id(),id(),ability,kind,tick,5,kind!=MasteryEvidence.Kind.HEAL,false,false,c.tactics());
                progress=progress.observe(goals,e);
            }
            check(progress.completed().contains(c.id()));check(!progress.evidence().containsKey(c.id()));
            check(progress.earned()==PowerMastery.MASTER);check(progress.legacyAbilities().contains("bone_barrage"));
            tick+=500;
        }
        check(mask(progress)==63);
        var all=new MasteryEvidence(id(),id(),id(),"sans_blaster_wall",MasteryEvidence.Kind.BEAM,tick+200,5,true,false,false,Set.of());
        progress=progress.observe(goals,all);check(progress.earned()==PowerMastery.TRANSCENDENT);check(mask(progress)==63);
        System.out.println("Sans branch mastery: "+checks+" checks passed");
    }
}
