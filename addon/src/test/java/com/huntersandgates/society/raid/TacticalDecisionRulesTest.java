package com.huntersandgates.society.raid;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;
import static com.huntersandgates.society.raid.TacticalRaidReadiness.*;
import static com.huntersandgates.society.raid.TacticalActionPriority.*;

class TacticalDecisionRulesTest {
    private static long threshold(int rank){return new long[]{1100,2100,3800,6800,12000,21000,34000,55000,90000}[rank-1];}
    @Test void nativeThreatOnlyFallsAndActualSquadIsNeverTheWholeGuild(){
        var first=new UUID(1,1);var second=new UUID(1,2);
        for(var role:Role.values())for(int power=0;power<=20000;power+=500)for(int fatigue=0;fatigue<=100;fatigue+=5){
            var squad=List.of(new Member(first,role,power,fatigue,true));var squads=List.of(squad);
            var risk=bestRisk(squads,threshold(1));
            assertTrue(startChance(.7,risk)>=0&&startChance(.7,risk)<=.7);
            for(int rank=1;rank<=9;rank++){
                int actual=prepareThreat(squads,rank,TacticalDecisionRulesTest::threshold);
                assertTrue(actual>=1&&actual<=rank);
                assertTrue(actual==1||bestRisk(squads,threshold(actual)).ordinal()<=Risk.GUARDED.ordinal());
                for(int higher=actual+1;higher<=rank;higher++)assertTrue(bestRisk(squads,threshold(higher)).ordinal()>Risk.GUARDED.ordinal());
                var baseline=assess(squad,threshold(rank),Context.UNKNOWN);
                var worst=baseline.risk();
                for(var context:Context.values()){
                    var scenarioRisk=assess(squad,threshold(rank),context).risk();
                    if(scenarioRisk.ordinal()>worst.ordinal())worst=scenarioRisk;
                }
                assertEquals(baseline.ready()==1&&worst.ordinal()<Risk.CRITICAL.ordinal(),approveSelected(squad,threshold(rank)));
            }
        }
        var a=List.of(new Member(first,Role.FIGHTER,800,0,true));var b=List.of(new Member(second,Role.FIGHTER,800,0,true));
        assertEquals(bestRisk(List.of(a),1100),bestRisk(List.of(a,b),1100));
        assertTrue(approveSelected(List.of(new Member(first,Role.FIGHTER,100000,0,true)),90000));
        assertFalse(approveSelected(List.of(new Member(first,Role.FIGHTER,100000,0,true),
                new Member(second,Role.HEALER,1000,100,false)),1100));
    }
    @Test void hypotheticalMatchupsCannotCertifyAnUnscoutedGateOrWeakenRisk(){
        var id=new UUID(1,1);
        var fragile=List.of(new Member(id,Role.FIGHTER,700,0,true));
        var report=RaidContingency.assessUnscouted(fragile,1100);
        assertEquals(Risk.HIGH,report.baseline().risk());
        assertEquals(Risk.CRITICAL,report.worst());
        assertTrue(report.baseline().unscouted());
        assertEquals(4,report.scenarios().size());
        assertFalse(approveSelected(fragile,1100));
        assertFalse(approveSelected(List.of(),1100));
        var random=new java.util.Random(31655);
        for(int i=0;i<3000;i++){
            long required=threshold(random.nextInt(1,10));
            var roster=new java.util.ArrayList<Member>();
            for(int j=0,n=random.nextInt(1,51);j<n;j++)
                roster.add(new Member(new UUID(i,j),Role.values()[random.nextInt(Role.values().length)],
                        random.nextLong(0,required*2+1),random.nextInt(101),random.nextBoolean()));
            var actual=RaidContingency.assessUnscouted(roster,required);
            var expected=java.util.Arrays.stream(Context.values()).map(c->assess(roster,required,c).risk())
                    .max(java.util.Comparator.comparingInt(Enum::ordinal)).orElseThrow();
            assertEquals(expected,actual.worst());
            assertTrue(actual.worst().ordinal()>=actual.baseline().risk().ordinal());
            assertEquals(actual.allReady()&&expected.ordinal()<Risk.CRITICAL.ordinal(),approveSelected(roster,required));
            java.util.Collections.shuffle(roster,random);
            assertEquals(actual,RaidContingency.assessUnscouted(roster,required));
            var tired=roster.stream().map(m->new Member(m.id(),m.role(),m.nativePower(),
                    Math.min(100,m.fatigue()+1),m.ready())).toList();
            assertTrue(RaidContingency.assessUnscouted(tired,required).worst().ordinal()>=expected.ordinal());
        }
    }
    @Test void actualActionPreferencesPreserveResourceBudget(){
        for(int health=0;health<=100;health+=5)for(int target=0;target<=100;target+=5)
            for(int fatigue=0;fatigue<=100;fatigue+=5)for(int distance:new int[]{1,5,9,32})for(int count=1;count<=4;count++){
                var s=new Situation(health,target,fatigue,distance,count,false);
                var cheap=new Action(4,true,false,false,false,false,false,true);
                var costly=new Action(40,true,false,false,false,false,false,true);
                assertTrue(score(s,cheap)>=score(s,costly));
                if(costly.fatigueCost()>100-fatigue)assertEquals(Integer.MIN_VALUE,score(s,costly));
                var area=new Action(4,true,true,false,false,false,false,true);
                assertTrue(score(s,area)>=score(s,cheap));
                if(count>=2&&100-fatigue>=4)assertTrue(score(s,area)>score(s,cheap));
            }
        var danger=new Situation(15,80,10,4,1,false);
        assertTrue(score(danger,new Action(20,false,false,false,true,true,false,false))>
                score(danger,new Action(4,true,false,false,false,false,false,true)));
    }
}
