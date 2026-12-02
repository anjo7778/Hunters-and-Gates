package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.ExpeditionProgress.*;
import static com.huntersandgates.society.raid.ForecastTechnique.Kind.*;

class ForecastTechniqueTest {
    private static ForecastTechnique.Loadout kit(int attack,int cover,int aCd,int cCd,int delay,int reach){
        return ForecastTechnique.Loadout.of(List.of(new ForecastTechnique("bolt",ATTACK,attack,aCd,reach,0),
                new ForecastTechnique("ward",PROTECTION,cover,cCd,0,0)),delay);
    }
    @Test void deterministicLocalTechniqueUseAndNoReplay(){
        var random=new Random(31652);
        for(int i=0;i<1000;i++){
            var plan=new Plan(new UUID(316,i),random.nextLong(),0,10000,10,4,
                    List.of(new Objective(100000,250,70),new Objective(100000,500,80)));
            var roster=new ArrayList<Member>();
            for(int j=0,n=random.nextInt(1,51);j<n;j++)roster.add(new Member(new UUID(i,j),
                    random.nextInt(1,1001),random.nextInt(1,1001),random.nextInt(101),random.nextInt(1,101),random.nextInt(101),
                    random.nextBoolean()?kit(random.nextInt(2,101),random.nextInt(2,101),random.nextInt(1,72001),
                            random.nextInt(1,72001),random.nextInt(1,1201),random.nextInt(101)):ForecastTechnique.Loadout.EMPTY));
            var state=start(plan,roster);Collections.shuffle(roster,random);assertEquals(state,start(plan,roster));
            for(long now=10;now<10100;now+=random.nextInt(10,300)){
                var order=random.nextInt(35)==0?Order.WITHDRAW:Order.CONTINUE;
                var step=advance(state,now,order);var next=step.state();
                assertEquals(step,advance(load(save(state)),now,order));
                assertEquals(next,load(save(next)));assertEquals(next,advance(next,now,order).state());
                for(int k=0;k<step.decisions().size();k++){
                    var before=state.members().get(k);var after=next.members().get(k);var d=step.decisions().get(k);
                    var kind=d.action()==Action.ATTACK?ATTACK:d.action()==Action.COVER?PROTECTION:null;
                    ForecastTechnique expected=null;
                    if(kind!=null&&before.condition()>0&&now>=before.loadout().readyAt())
                        for(var skill:before.loadout().skills())if(skill.kind()==kind&&now>=skill.readyAt()
                                &&skill.cost()<=100-before.fatigue())expected=skill;
                    assertTrue(after.condition()<=before.condition()&&after.fatigue()>=before.fatigue());
                    if(expected==null){assertTrue(d.technique().isEmpty());assertEquals(before.loadout(),after.loadout());}
                    else{
                        assertEquals(expected.id(),d.technique());assertEquals(expected.cost(),d.fatigueCost());
                        assertEquals(before.fatigue()+expected.cost(),after.fatigue());
                        assertEquals(now+before.loadout().delay(),after.loadout().readyAt());
                        for(int j=0;j<after.loadout().skills().size();j++){
                            var skill=after.loadout().skills().get(j);
                            assertEquals(skill.id().equals(expected.id())?now+expected.cooldown():
                                    before.loadout().skills().get(j).readyAt(),skill.readyAt());
                        }
                    }
                }
                state=next;if(state.terminal())break;
            }
        }
    }
    @Test void fullRosterCodecAndLegacyBytes(){
        var plan=new Plan(new UUID(0,1),1,0,1000,10,3,List.of(new Objective(100000,1,0)));
        var roster=new ArrayList<Member>();
        for(int i=0;i<MAX_MEMBERS;i++)roster.add(new Member(new UUID(0,i),1000,1000,100,100,0,
                ForecastTechnique.Loadout.of(List.of(new ForecastTechnique("a".repeat(80),ATTACK,100,72000,100,Long.MAX_VALUE),
                        new ForecastTechnique("b".repeat(80),PROTECTION,100,72000,100,Long.MAX_VALUE)),1200)));
        var state=start(plan,roster);byte[] bytes=save(state);
        assertTrue(bytes.length<=MAX_BYTES);assertEquals(state,load(bytes));
        for(int i=0;i<bytes.length;i++){
            var truncated=Arrays.copyOf(bytes,i);
            assertThrows(IllegalArgumentException.class,()->load(truncated));
        }
        assertThrows(IllegalArgumentException.class,()->load(Arrays.copyOf(bytes,bytes.length+1)));
        var legacy=save(start(plan,List.of(new Member(new UUID(0,2),100,50,0,100,0))));
        assertEquals(1,(int)legacy[3]);assertArrayEquals(legacy,save(load(legacy)));
        assertThrows(IllegalArgumentException.class,()->ForecastTechnique.Loadout.of(List.of(
                new ForecastTechnique("a",ATTACK,2,1,0,0),new ForecastTechnique("b",ATTACK,2,1,0,0)),1));
    }
}
