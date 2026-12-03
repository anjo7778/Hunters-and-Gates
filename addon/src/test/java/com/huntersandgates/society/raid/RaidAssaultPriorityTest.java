package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidAssaultPriority.*;

class RaidAssaultPriorityTest {
    private static Target target(int id,double distance,boolean reviewed,int urgency,int focus,int hp,int threat){
        return new Target(new UUID(316,id),distance,reviewed,urgency,focus,hp,threat);
    }
    @Test void vulnerablePartyThreatOutranksFinishingAndUnreviewedEvidenceCannotRedirect(){
        var near=target(1,4,true,0,6,20,189);
        var farther=target(2,64,true,2,0,100,100);
        var hidden=target(3,25,false,2,6,20,189);
        assertEquals(farther.id(),prefer(List.of(near,farther,hidden),near.id()));
        assertNull(prefer(List.of(near,farther,hidden),hidden.id()));
        assertNull(prefer(List.of(near,near,farther),near.id()));
        assertNull(prefer(List.of(near,farther),new UUID(0,0)));
        var healthy=target(4,2,true,0,2,100,100);
        var wounded=target(5,9,true,0,2,20,100);
        assertEquals(wounded.id(),prefer(List.of(healthy,wounded),healthy.id()));
        var irrelevant=target(6,16,true,0,0,1,189);
        assertNull(prefer(List.of(healthy,irrelevant),healthy.id()));
    }
    private static int score(Target t){
        return t.urgency()*200+t.focus()*10
                +(t.focus()+t.urgency()>0&&t.healthPercent()<=20?15:0)
                +(t.urgency()>0?(t.nativeThreatPercent()-100)/5:0);
    }
    @Test void randomizedCandidateGroupsMatchIndependentOrderingAndBoundedFallback(){
        var rng=new Random(31662);
        for(int trial=0;trial<3000;trial++){
            var list=new ArrayList<Target>();
            for(int i=0,n=rng.nextInt(1,MAX_CANDIDATES+1);i<n;i++)
                list.add(target(i,rng.nextInt(785),rng.nextBoolean(),rng.nextInt(3),rng.nextInt(7),
                        rng.nextInt(1,101),rng.nextInt(100,190)));
            var baseline=list.stream().min(Comparator.comparingDouble(Target::distanceSquared)).orElseThrow();
            var expected=list.stream().filter(t->baseline.reviewed()&&t.reviewed()&&score(t)>=score(baseline)+15)
                    .sorted(Comparator.comparingInt(RaidAssaultPriorityTest::score).reversed()
                            .thenComparingDouble(Target::distanceSquared).thenComparing(Target::id))
                    .findFirst().map(Target::id).orElse(null);
            assertEquals(expected,prefer(list,baseline.id()));
            Collections.shuffle(list,rng);
            assertEquals(expected,prefer(list,baseline.id()));
        }
        var t=target(1,4,true,1,0,100,100);
        assertNull(prefer(Collections.nCopies(MAX_CANDIDATES+1,t),t.id()));
    }
}
