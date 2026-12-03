package com.huntersandgates.society.raid;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.TacticalActionPriority.*;

class ObservedRaidThreatTest {
    @Test void observedSignalsRespectNativeAffordabilityAndUnknownFallback(){
        var random=new Random(31654);
        for(int i=0;i<20000;i++){
            int hp=random.nextInt(101),enemy=random.nextInt(101),fatigue=random.nextInt(101),distance=random.nextInt(65),
                    count=random.nextInt(1,5),cost=random.nextInt(1,101);
            int armor=random.nextInt(-1,101),attack=random.nextInt(-1,1001);
            boolean ranged=random.nextBoolean(),focus=random.nextBoolean(),guard=random.nextBoolean();
            var threat=new ObservedRaidThreat(armor,attack,ranged,focus);
            var a=new Action(cost,random.nextBoolean(),random.nextBoolean(),random.nextBoolean(),random.nextBoolean(),
                    random.nextBoolean(),random.nextBoolean(),random.nextBoolean());
            var legacy=new Situation(hp,enemy,fatigue,distance,count,guard);
            var s=new Situation(hp,enemy,fatigue,distance,count,guard,threat);
            int expected=0;
            if(enemy>20){
                if(focus&&(distance<=6||ranged)){
                    if(a.protection())expected+=attack>=20?35:ranged?15:0;
                    if(a.control()&&distance<=6&&attack>=20)expected+=18;
                }
                if(armor>=15&&a.control()&&distance<=6)expected+=10;
            }
            if(cost>100-fatigue){assertEquals(Integer.MIN_VALUE,score(s,a));assertEquals(score(legacy,a),score(s,a));}
            else assertEquals(expected,score(s,a)-score(legacy,a));
        }
    }
    @Test void captureBoundsMissingAndExtremeAttributes(){
        assertEquals(ObservedRaidThreat.UNKNOWN,ObservedRaidThreat.capture(Double.NaN,Double.NaN,20,false,false));
        assertEquals(new ObservedRaidThreat(20,40,false,true),ObservedRaidThreat.capture(20,8,20,false,true));
        assertEquals(new ObservedRaidThreat(100,1000,true,true),
                ObservedRaidThreat.capture(Double.MAX_VALUE,Double.MAX_VALUE,Double.MIN_VALUE,true,true));
        assertEquals(-1,ObservedRaidThreat.capture(0,10,0,false,false).attackPercent());
        assertThrows(IllegalArgumentException.class,()->new ObservedRaidThreat(101,0,false,false));
    }
}
