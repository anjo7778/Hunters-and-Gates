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
        var goals=withCertificates(master,normal);check(goals.size()==normal.size()+7);
        check(goals.getFirst()==original);check(requirements(Branch.OSTEOFORGE).isEmpty());check(mask(master)==0);
        check(withCertificates(master,goals)==goals); // duplicate IDs cannot be added
        var progress=master;long tick=1000;
        for(var entry:certificates()){
            var c=entry.challenge();var targets=new ArrayList<UUID>();var encounters=new ArrayList<UUID>();
            for(int i=0;i<c.distinctTargets();i++)targets.add(id());
            for(int i=0;i<c.distinctEncounters();i++)encounters.add(id());
            String ability=c.abilities().stream().sorted().findFirst().orElseThrow();
            // Avoid also earning the normal Transcendent challenge during branch fixtures.
            if(ability.equals("sans_blaster_wall"))ability=c.abilities().stream().filter(a->!a.equals("sans_blaster_wall")).findFirst().orElseThrow();
            var kind=c.kinds().iterator().next();
            var invalid=new MasteryEvidence(id(),encounters.getFirst(),targets.getFirst(),ability,kind,tick,5,true,true,false,c.tactics());
            check(progress.observe(goals,invalid)==progress);
            var missingTactics=new MasteryEvidence(id(),encounters.getFirst(),targets.getFirst(),ability,kind,tick,5,true,false,false,Set.of());
            check(progress.observe(goals,missingTactics)==progress);
            // One target in one encounter may not be farmed by replaying a witness or using another ID.
            var first=new MasteryEvidence(id(),encounters.getFirst(),targets.getFirst(),ability,kind,tick,5,true,false,false,c.tactics());
            progress=progress.observe(goals,first);
            check(progress.evidence().containsKey(c.id()));
            check(progress.observe(goals,first)==progress);
            tick+=c.minimumInterval();
            var replayPair=new MasteryEvidence(id(),first.encounterId(),first.targetId(),ability,kind,tick,5,true,false,false,c.tactics());
            check(progress.observe(goals,replayPair)==progress);
            // Build real distinct encounter/target pairs, with enough distinct values.
            var pairs=new ArrayList<int[]>();
            for(int i=0;i<Math.max(targets.size(),encounters.size());i++)pairs.add(new int[]{i%targets.size(),i%encounters.size()});
            for(int t=0;t<targets.size();t++)for(int e=0;e<encounters.size();e++){
                final int a=t,b=e;if(pairs.stream().noneMatch(p->p[0]==a&&p[1]==b))pairs.add(new int[]{t,e});
            }
            for(int[] pair:pairs){
                if(progress.completed().contains(c.id()))break;
                if(pair[0]==0&&pair[1]==0)continue;
                tick+=c.minimumInterval();
                var evidence=new MasteryEvidence(id(),encounters.get(pair[1]),targets.get(pair[0]),ability,kind,tick,5,
                        kind!=MasteryEvidence.Kind.HEAL,false,false,c.tactics());
                progress=progress.observe(goals,evidence);
            }
            check(progress.completed().contains(c.id()));check(!progress.evidence().containsKey(c.id()));
            check(progress.earned()==PowerMastery.MASTER);check(progress.legacyAbilities().contains("bone_barrage"));
            tick+=500;
        }
        int expected=Branch.BONE.bit()|Branch.BLASTER.bit()|Branch.SOUL.bit()|Branch.SPATIAL.bit()|Branch.VITALITY.bit();
        check(mask(progress)==expected);check((mask(progress)&Branch.OSTEOFORGE.bit())==0);
        var all=new MasteryEvidence(id(),id(),id(),"sans_blaster_wall",MasteryEvidence.Kind.BEAM,tick+200,5,true,false,false,Set.of());
        progress=progress.observe(goals,all);check(progress.earned()==PowerMastery.TRANSCENDENT);check(mask(progress)==expected);
        System.out.println("Sans branch mastery: "+checks+" checks passed");
    }
}
