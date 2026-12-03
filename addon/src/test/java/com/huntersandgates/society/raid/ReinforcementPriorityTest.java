package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

class ReinforcementPriorityTest {
    private static Member member(int id,Role role,long power,int fatigue,boolean ready){
        return new Member(new UUID(0,id),role,power,fatigue,ready);
    }
    @Test void complementaryReadyHunterCanOutrankRawPowerWithoutNewIdentities(){
        var assassin=member(1,Role.ASSASSIN,10000,0,true);
        var tank=member(2,Role.TANKER,9000,0,true);
        var stronger=member(3,Role.ASSASSIN,10000,0,true);
        var exhausted=member(4,Role.TANKER,100000,100,true);
        var unknown=member(5,Role.UNKNOWN,100000,0,true);
        assertEquals(List.of(tank.id(),stronger.id()),ReinforcementPriority.rank(List.of(assassin),List.of(stronger,exhausted,tank,unknown)));
        assertThrows(IllegalArgumentException.class,()->ReinforcementPriority.rank(List.of(assassin),List.of(assassin)));
        assertThrows(IllegalArgumentException.class,()->ReinforcementPriority.rank(List.of(),List.of(tank,tank)));
    }
    private static boolean usable(Member m){return m.ready()&&m.nativePower()>0&&m.fatigue()<95&&m.role()!=Role.UNKNOWN;}
    private static long[] axis(Member m){
        if(!usable(m))return new long[3];
        long p=Math.min(m.nativePower(),1_000_000_000L)*(100-m.fatigue()/2)/100;
        return new long[]{p*m.role().offense/100,p*m.role().endurance/100,p*m.role().reach/100};
    }
    private static long[] score(List<Member> roster,Member candidate){
        long[] totals=axis(candidate);
        for(var m:roster){var a=axis(m);for(int i=0;i<3;i++)totals[i]+=a[i];}
        for(int i=0;i<3;i++)totals[i]=totals[i]*100/(i==1?135:140);
        return new long[]{Math.min(totals[0],Math.min(totals[1],totals[2])),totals[0]+totals[1]+totals[2]};
    }
    @Test void randomizedRankMatchesIndependentAxisOracleAndNeverExceedsRosterLimit(){
        var random=new Random(31657);
        for(int trial=0;trial<1000;trial++){
            var existing=new ArrayList<Member>();var pool=new ArrayList<Member>();
            for(int i=0,n=random.nextInt(25);i<n;i++)existing.add(member(i,Role.values()[random.nextInt(7)],
                    random.nextLong(100000),random.nextInt(101),random.nextBoolean()));
            for(int i=0,n=random.nextInt(257);i<n;i++)pool.add(member(100+i,Role.values()[random.nextInt(7)],
                    random.nextInt(30)==0?Long.MAX_VALUE:random.nextLong(100000),random.nextInt(101),random.nextBoolean()));
            for(int round=0;round<4;round++){
                var order=ReinforcementPriority.rank(existing,pool);
                var expected=existing.size()==24?List.<Member>of():pool.stream().filter(ReinforcementPriorityTest::usable)
                        .sorted((a,b)->{
                            var sa=score(existing,a);var sb=score(existing,b);
                            int cmp=Long.compare(sb[0],sa[0]);if(cmp==0)cmp=Long.compare(sb[1],sa[1]);
                            if(cmp==0)cmp=Integer.compare(a.fatigue(),b.fatigue());
                            return cmp==0?a.id().compareTo(b.id()):cmp;
                        }).toList();
                assertEquals(expected.stream().map(Member::id).toList(),order);
                Collections.shuffle(existing,random);Collections.shuffle(pool,random);
                assertEquals(order,ReinforcementPriority.rank(existing,pool));
                if(expected.isEmpty())break;
                existing.add(expected.getFirst());pool.remove(expected.getFirst());
            }
        }
    }
}
