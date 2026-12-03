package com.huntersandgates.society.raid;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.TacticalActionPriority.*;

class ObservedBossActivityTest {
    @Test void ordinaryOrUnsupportedTargetsAreNeutral(){
        assertEquals(ObservedBossActivity.UNKNOWN,NativeBossObservation.observe(null));
        assertEquals(ObservedBossActivity.UNKNOWN,NativeBossObservation.observe(new Object()));
        assertThrows(IllegalArgumentException.class,()->new ObservedBossActivity(-1,true,false));
        assertThrows(IllegalArgumentException.class,()->new ObservedBossActivity(-2,false,false));
    }
    @Test void observedActivityOnlyChangesAffordableDefensivePreferences(){
        var base=new ObservedRaidThreat(10,30,false,true,145);
        var guard=new Action(10,false,false,false,true,false,false,false);
        var attack=new Action(10,true,false,false,false,false,false,true);
        for(int phase=0;phase<8;phase++)for(boolean transitioning:new boolean[]{false,true})
            for(boolean busy:new boolean[]{false,true})for(int fatigue:new int[]{0,50,95})
                for(int hp:new int[]{20,21,100})for(int distance:new int[]{4,10}){
                    var activity=new ObservedBossActivity(phase,transitioning,busy);
                    var prior=new Situation(100,hp,fatigue,distance,1,false,base);
                    var observed=new Situation(100,hp,fatigue,distance,1,false,base.withBossActivity(activity));
                    int expected=fatigue>90?Integer.MIN_VALUE:score(prior,guard)
                            +(hp>20&&distance<=6?transitioning?20:busy?10:0:0);
                    assertEquals(expected,score(observed,guard));
                    assertEquals(score(prior,attack),score(observed,attack));
                    assertEquals(activity,base.withBossActivity(activity).withNativeThreat(1.35).boss());
                }
    }
}
