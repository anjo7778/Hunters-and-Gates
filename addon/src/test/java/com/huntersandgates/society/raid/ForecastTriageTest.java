package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.ExpeditionProgress.*;
import static com.huntersandgates.society.raid.ForecastTechnique.Kind.*;

class ForecastTriageTest {
    private static ForecastTechnique.Loadout kit(ForecastTechnique.Kind kind,int cost,int cooldown,int recovery,long ready){
        return ForecastTechnique.Loadout.of(List.of(new ForecastTechnique("recovery",kind,cost,cooldown,0,ready,recovery)),20);
    }
    private static Plan plan(long seed){
        return new Plan(new UUID(316,seed),seed,0,2000,10,4,
                List.of(new Objective(100000,300,70),new Objective(100000,500,80)));
    }
    @Test void coordinatedRecoveryConservesConditionAndSpendsOneAction(){
        var random=new Random(31653);
        for(int trial=0;trial<500;trial++){
            var roster=new ArrayList<Member>();
            for(int i=0,n=random.nextInt(1,51);i<n;i++){
                int condition=i==0?random.nextInt(1,101):random.nextInt(101),type=random.nextInt(3);
                roster.add(new Member(new UUID(trial,i),random.nextInt(1,1001),random.nextInt(1,1001),
                        random.nextInt(101),condition,random.nextInt(101),type==0?ForecastTechnique.Loadout.EMPTY:
                        kit(type==1?SELF_HEAL:ALLY_HEAL,random.nextInt(2,41),random.nextInt(1,500),random.nextInt(1,17),random.nextInt(150))));
            }
            var state=start(plan(trial),roster);Collections.shuffle(roster,random);assertEquals(state,start(plan(trial),roster));
            for(long now=10;now<2100;now+=random.nextInt(10,100)){
                var order=random.nextInt(20)==0?Order.WITHDRAW:Order.CONTINUE;
                var result=advance(state,now,order);var next=result.state();
                assertEquals(result,advance(load(save(state)),now,order));
                assertEquals(next,load(save(next)));assertEquals(next,advance(next,now,order).state());
                var members=new HashMap<UUID,Member>();state.members().forEach(m->members.put(m.id(),m));
                var received=new HashMap<UUID,Integer>();var assigned=new HashMap<UUID,UUID>();
                var claimed=new HashSet<UUID>();boolean withdrawing=state.phase()==Phase.WITHDRAWING||order==Order.WITHDRAW;
                if(!withdrawing&&!result.decisions().isEmpty()){
                    for(var m:state.members())if(m.condition()>0&&m.condition()<=75&&m.loadout().choose(SELF_HEAL,m.fatigue(),now)!=null){
                        assigned.put(m.id(),m.id());claimed.add(m.id());
                    }
                    for(var m:state.members()){
                        if(m.condition()==0||assigned.containsKey(m.id())||m.loadout().choose(ALLY_HEAL,m.fatigue(),now)==null)continue;
                        Member best=null;
                        for(var t:state.members())if(t.condition()>0&&t.condition()<=75&&!t.id().equals(m.id())&&!claimed.contains(t.id())
                                &&(best==null||t.condition()<best.condition()||t.condition()==best.condition()&&t.id().compareTo(best.id())<0))best=t;
                        if(best!=null){assigned.put(m.id(),best.id());claimed.add(best.id());}
                    }
                }
                for(var d:result.decisions()){
                    assertEquals(assigned.get(d.member()),d.recipient());
                    if(d.action()!=Action.HEAL){assertEquals(0,d.healed());continue;}
                    var m=members.get(d.member());var t=members.get(d.recipient());
                    var skill=m.loadout().choose(m.id().equals(t.id())?SELF_HEAL:ALLY_HEAL,m.fatigue(),now);
                    assertNotNull(skill);assertFalse(withdrawing);assertEquals(0,d.work());
                    assertTrue(t.condition()>0&&t.condition()<=75);
                    assertEquals(skill.id(),d.technique());assertEquals(skill.cost(),d.fatigueCost());
                    assertEquals(Math.min(skill.recovery(),100-t.condition()),d.healed());
                    assertNull(received.putIfAbsent(t.id(),d.healed()));
                }
                for(int i=0;i<result.decisions().size();i++){
                    var m=state.members().get(i);var n=next.members().get(i);var d=result.decisions().get(i);
                    assertEquals(m.condition()+received.getOrDefault(m.id(),0)-d.conditionLoss(),n.condition());
                    assertTrue(n.fatigue()>=m.fatigue());if(m.condition()==0)assertEquals(0,n.condition());
                    if(d.action()==Action.HEAL){
                        assertEquals(m.fatigue()+d.fatigueCost(),n.fatigue());
                        assertEquals(now+20,n.loadout().readyAt());
                        assertEquals(now+m.loadout().skills().getFirst().cooldown(),n.loadout().skills().getFirst().readyAt());
                    }else assertEquals(m.loadout(),n.loadout());
                }
                state=next;if(state.terminal())break;
            }
        }
    }
    @Test void maximumRecoveryRosterAndLegacyCodecs(){
        var roster=new ArrayList<Member>();
        for(int i=0;i<MAX_MEMBERS;i++)roster.add(new Member(new UUID(0,i),100,100,100,100,0,
                ForecastTechnique.Loadout.of(List.of(new ForecastTechnique("a".repeat(80),ATTACK,2,100,100,0),
                        new ForecastTechnique("b".repeat(80),PROTECTION,2,100,0,0),
                        new ForecastTechnique("c".repeat(80),ALLY_HEAL,2,100,0,0,16)),20)));
        var state=start(plan(1),roster);byte[] bytes=save(state);
        assertEquals(3,(int)bytes[3]);assertTrue(bytes.length<=MAX_BYTES);assertEquals(state,load(bytes));
        for(int i=0;i<bytes.length;i++){var cut=Arrays.copyOf(bytes,i);assertThrows(IllegalArgumentException.class,()->load(cut));}
        assertThrows(IllegalArgumentException.class,()->load(Arrays.copyOf(bytes,bytes.length+1)));
        var future=bytes.clone();future[3]=4;assertThrows(IllegalArgumentException.class,()->load(future));
        var plain=new Member(new UUID(0,1),100,50,0,100,0);
        var armed=new Member(plain.id(),100,50,0,100,0,ForecastTechnique.Loadout.of(
                List.of(new ForecastTechnique("bolt",ATTACK,2,100,100,0)),20));
        for(var m:List.of(plain,armed)){byte[] old=save(start(plan(1),List.of(m)));assertArrayEquals(old,save(load(old)));}
        assertThrows(IllegalArgumentException.class,()->ForecastTechnique.Loadout.of(List.of(
                new ForecastTechnique("a",SELF_HEAL,2,100,0,0,8),new ForecastTechnique("b",ALLY_HEAL,2,100,0,0,8)),20));
    }
}
