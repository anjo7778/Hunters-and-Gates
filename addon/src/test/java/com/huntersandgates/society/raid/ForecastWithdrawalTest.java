package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.ExpeditionProgress.*;
import static com.huntersandgates.society.raid.ForecastWithdrawal.*;

class ForecastWithdrawalTest {
    private static Plan plan(long seed,long due,int cadence,int exits,int pressure){
        return new Plan(new UUID(56,seed),seed,0,due,cadence,exits,
                List.of(new Objective(100000,pressure,80),new Objective(100000,pressure,80)));
    }
    private static Member member(int id,int condition,int fatigue,int guard){
        return new Member(new UUID(0,id),Math.max(1,guard-1),guard,60,condition,fatigue);
    }
    @Test void transportRequiresOneSurvivingCapableCarrierPerCasualty(){
        var p=plan(1,100,10,3,1);
        var state=start(p,List.of(member(1,0,0,100),member(2,100,0,100)));
        for(int tick=10;tick<=30;tick+=10){
            var result=ForecastWithdrawal.advance(state,tick);
            assertEquals(List.of(new Carry(new UUID(0,2),new UUID(0,1))),result.attempted());
            assertFalse(result.rescueNeeded());assertEquals(state.exitProgress()+1,result.step().state().exitProgress());
            state=load(save(result.step().state()));
        }
        assertEquals(Phase.WITHDRAWN,state.phase());
        assertEquals(0,state.members().getFirst().condition());
        assertEquals(24,state.members().getLast().fatigue());
        var stalled=start(p,List.of(member(1,0,0,100),member(2,0,0,100),member(3,100,0,100)));
        for(int tick=10;tick<=100;tick+=10){
            var result=ForecastWithdrawal.advance(stalled,tick);
            if(tick<100)assertTrue(result.rescueNeeded());
            stalled=result.step().state();assertEquals(0,stalled.exitProgress());
        }
        assertEquals(Phase.DEADLINE,stalled.phase());
        assertThrows(IllegalArgumentException.class,()->carriers(List.of(member(1,0,0,100),member(1,100,0,100))));
    }
    @Test void deterministicWithdrawalsConserveRosterAndNativeForecastCodec(){
        var random=new Random(31656);
        for(int trial=0;trial<1000;trial++){
            int cadence=random.nextInt(1,1201),exits=random.nextInt(1,8);
            long due=(long)cadence*random.nextInt(2,41)+1;
            var roster=new ArrayList<Member>();
            for(int j=0,n=random.nextInt(1,51);j<n;j++)roster.add(new Member(new UUID(trial,j),
                    random.nextInt(1,1001),random.nextInt(1,1001),random.nextInt(101),
                    j==0?random.nextInt(1,101):random.nextInt(101),random.nextInt(101)));
            var state=start(plan(trial,due,cadence,exits,random.nextInt(1,1001)),roster);
            for(long now=0;now<=due+cadence;now+=random.nextInt(1,cadence*2+1)){
                var result=ForecastWithdrawal.advance(state,now);var next=result.step().state();
                assertEquals(result,ForecastWithdrawal.advance(load(save(state)),now));
                assertEquals(next,load(save(next)));assertEquals(next,ForecastWithdrawal.advance(next,now).step().state());
                if(!result.step().decisions().isEmpty()&&result.reason()!=Reason.CONTINUE){
                    assertEquals(state.work(),next.work());assertEquals(state.objective(),next.objective());
                    var assigned=new HashMap<UUID,UUID>();var carriers=new HashSet<UUID>();
                    for(var pair:result.attempted()){
                        assertTrue(carriers.add(pair.carrier()));assertNull(assigned.put(pair.casualty(),pair.carrier()));
                        var c=state.members().stream().filter(m->m.id().equals(pair.carrier())).findFirst().orElseThrow();
                        assertTrue(c.condition()>=25&&c.fatigue()<=85);
                    }
                    var reverse=new ArrayList<>(state.members());Collections.reverse(reverse);
                    assertEquals(result.attempted(),ForecastWithdrawal.carriers(reverse));
                    var baseline=ExpeditionProgress.advance(state,now,Order.WITHDRAW).state();
                    var survivors=new HashSet<UUID>();next.members().forEach(m->{if(m.condition()>0)survivors.add(m.id());});
                    boolean stranded=false;
                    for(int k=0;k<next.members().size();k++){
                        var old=state.members().get(k);var m=next.members().get(k);
                        assertEquals(old.id(),m.id());assertEquals(baseline.members().get(k).condition(),m.condition());
                        assertEquals(Math.min(100,baseline.members().get(k).fatigue()+(carriers.contains(m.id())?3:0)),m.fatigue());
                        assertEquals(old.loadout(),m.loadout());
                        if(m.condition()==0&&!survivors.contains(assigned.get(m.id())))stranded=true;
                    }
                    assertEquals(stranded,result.rescueNeeded());
                    assertEquals(state.exitProgress()+(stranded?0:1),next.exitProgress());
                    if(stranded)assertNotEquals(Phase.WITHDRAWN,next.phase());
                }
                state=next;if(state.terminal())break;
            }
        }
    }
    @Test void withdrawalDecisionsHonorObservedTimeAndStrongSolos(){
        var p=plan(1,100,10,3,1);
        var strong=start(p,List.of(member(1,100,0,1000)));
        assertEquals(Reason.CONTINUE,reason(strong,9));assertEquals(Reason.CONTINUE,reason(strong,10));
        assertEquals(Reason.EXIT_WINDOW,reason(strong,70));assertEquals(Reason.CONTINUE,reason(strong,100));
        assertEquals(Reason.EXHAUSTION,reason(start(p,List.of(member(1,100,85,1000))),10));
        assertEquals(Reason.CRITICAL_CONDITION,reason(start(p,List.of(member(1,24,0,1000))),10));
    }
}
