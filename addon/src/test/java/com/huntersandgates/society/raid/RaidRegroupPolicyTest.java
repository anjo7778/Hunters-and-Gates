package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidRegroupPolicy.*;

class RaidRegroupPolicyTest {
    private static Hunter h(int id,int hp,int fatigue,boolean engaged){return new Hunter(new UUID(1,id),hp,fatigue,engaged);}
    private static Enemy e(int id,boolean reviewed,boolean immediate){return new Enemy(new UUID(2,id),reviewed,immediate);}
    @Test void criticalOrHalfStrainedOnlyBeforeAnotherDistantFight(){
        var distant=List.of(e(1,true,false),e(2,true,false));
        assertTrue(defer(List.of(h(1,20,0,false),h(2,100,0,false),h(3,100,0,false)),distant));
        assertTrue(defer(List.of(h(1,35,0,false),h(2,100,85,false),h(3,100,0,false),h(4,100,0,false)),distant));
        assertFalse(defer(List.of(h(1,21,0,false),h(2,100,0,false),h(3,100,0,false)),distant));
        var wounded=List.of(h(1,20,0,false),h(2,100,0,false));
        assertFalse(defer(List.of(h(1,20,0,true),h(2,100,0,false)),distant));
        assertFalse(defer(wounded,List.of(e(1,false,false))));
        assertFalse(defer(wounded,List.of(e(1,true,true))));
        assertFalse(defer(wounded,List.of(e(1,true,false),e(1,true,false))));
        assertFalse(defer(List.of(wounded.getFirst(),wounded.getFirst()),distant));
        assertFalse(defer(wounded,List.of(new Enemy(wounded.getFirst().id(),true,false))));
        assertFalse(defer(wounded,List.of()));
        assertFalse(defer(List.of(wounded.getFirst()),distant));
    }
    @Test void verifiedWithdrawalDefersDistantPursuitWithoutInterruptingCombat(){
        var healthy=List.of(h(1,100,0,false),h(2,100,0,false));
        var distant=List.of(e(1,true,false));
        assertFalse(defer(healthy,distant));
        assertTrue(defer(healthy,distant,true));
        assertFalse(defer(healthy,List.of(e(1,true,true)),true));
        assertFalse(defer(healthy,List.of(e(1,false,false)),true));
        assertFalse(defer(List.of(h(1,100,0,true),healthy.getLast()),distant,true));
        assertFalse(defer(List.of(healthy.getFirst(),healthy.getFirst()),distant,true));
        assertFalse(defer(healthy,List.of(),true));
    }

    @Test void randomizedGroupsMatchIndependentEligibilityAndPreserveOrdering(){
        var rng=new Random(31666);
        for(int trial=0;trial<3000;trial++){
            var group=new ArrayList<Hunter>();var enemies=new ArrayList<Enemy>();
            for(int i=0,n=rng.nextInt(1,8);i<n;i++)group.add(h(i,rng.nextInt(1,101),rng.nextInt(101),rng.nextInt(5)==0));
            for(int i=0,n=rng.nextInt(1,6);i<n;i++)enemies.add(e(i,rng.nextInt(5)!=0,rng.nextInt(4)==0));
            boolean expected=group.size()>=2&&group.size()<=6&&enemies.size()<=MAX_ENEMIES
                    &&group.stream().noneMatch(Hunter::engaged)&&enemies.stream().allMatch(e->e.reviewed()&&!e.immediate())
                    &&(group.stream().anyMatch(h->h.healthPercent()<=20)
                        ||2*group.stream().filter(h->h.healthPercent()<=35||h.fatigue()>=85).count()>=group.size());
            assertEquals(expected,defer(group,enemies));
            Collections.shuffle(group,rng);Collections.shuffle(enemies,rng);
            assertEquals(expected,defer(group,enemies));
        }
    }
}
