package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.AbstractRaidPressure.*;

class AbstractRaidPressureTest {
    private static final int[][] ROLES={{110,100,90},{75,155,70},{135,65,145},{125,70,120},{120,75,130},{55,125,95},{70,70,70}};
    private static final long[] THREATS={1100,2100,3800,6800,12000,21000,34000,55000,90000};
    private static Member member(int i,int role,long power,int fatigue,boolean injured,int skill){
        var r=ROLES[role];return new Member(new UUID(316,i),power,r[0],r[1],r[2],fatigue,skill,skill,injured);
    }
    @Test void pressureStagesRespectFatigueInjuryRolesAndNativeThreat(){
        for(int role=0;role<7;role++)for(long threat:THREATS)
            for(long power:new long[]{0,100,1000,10000,90000,250000,1_000_000_000L})
                for(int fatigue=0;fatigue<=100;fatigue++){
                    var roster=List.of(member(0,role,power,fatigue,false,70));
                    var result=assess(roster,threat,false);
                    assertTrue(result.pressurePercent()>=MIN_PRESSURE&&result.pressurePercent()<=MAX_PRESSURE);
                    assertEquals(3,result.stages().size());
                    assertTrue(assess(roster,threat,true).pressurePercent()>=result.pressurePercent());
                    assertTrue(assess(List.of(member(0,role,power,fatigue,true,70)),threat,false).pressurePercent()>=result.pressurePercent());
                    if(fatigue>0)assertTrue(result.pressurePercent()>=assess(List.of(member(0,role,power,fatigue-1,false,70)),threat,false).pressurePercent());
                }
        assertNotEquals(assess(List.of(member(0,0,10000,0,false,70)),10000,false),
                assess(List.of(member(0,5,10000,0,false,70)),10000,false));
    }
    @Test void boundedModelIsDeterministicAcrossRosterOrder(){
        var random=new Random(316);
        for(int i=0;i<10000;i++){
            var team=new ArrayList<Member>();int count=1+random.nextInt(50);
            for(int j=0;j<count;j++)team.add(member(j,random.nextInt(7),random.nextLong(1_000_000_001L),
                    random.nextInt(101),random.nextBoolean(),random.nextInt(101)));
            long required=THREATS[random.nextInt(9)];boolean red=random.nextBoolean();
            var result=assess(team,required,red);Collections.shuffle(team,random);
            assertEquals(result,assess(team,required,red));
        }
        var m=member(0,0,1000,0,false,70);
        assertThrows(IllegalArgumentException.class,()->assess(List.of(m,m),1100,false));
        assertThrows(UnsupportedOperationException.class,()->assess(List.of(m),1100,false).stages().clear());
    }
}
