package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.ExpeditionProgress.*;

class ExpeditionProgressTest {
    @Test void deterministicReplayAndReloadConserveConditionAndObservedTime(){
        var random=new Random(316);
        for(int i=0;i<4000;i++){
            var objectives=new ArrayList<Objective>();
            for(int j=0,n=1+random.nextInt(32);j<n;j++)
                objectives.add(new Objective(1+random.nextInt(100000),1+random.nextInt(1000),random.nextInt(101)));
            var plan=new Plan(new UUID(316,i),random.nextLong(),100,5000,10,1+random.nextInt(20),objectives);
            var roster=new ArrayList<Member>();
            for(int j=0,n=1+random.nextInt(50);j<n;j++)
                roster.add(new Member(new UUID(i,j),1+random.nextInt(1000),1+random.nextInt(1000),
                        random.nextInt(101),1+random.nextInt(100),random.nextInt(101)));
            var state=start(plan,roster);Collections.shuffle(roster,random);
            assertEquals(state,start(plan,roster));
            for(long tick=100;tick<=5000;tick+=10+random.nextInt(100)){
                var order=random.nextInt(50)==0?Order.WITHDRAW:Order.CONTINUE;
                var step=advance(state,tick,order);var next=step.state();
                assertEquals(step,advance(load(save(state)),tick,order));
                assertEquals(next,load(save(next)));
                assertArrayEquals(save(next),save(load(save(next))));
                assertEquals(next,advance(next,tick,order).state());
                assertTrue(next.turn()>=state.turn()&&next.turn()-state.turn()<=1);
                for(int k=0;k<next.members().size();k++){
                    var before=state.members().get(k);var after=next.members().get(k);
                    assertEquals(before.id(),after.id());
                    assertTrue(after.condition()<=before.condition());
                    assertTrue(after.fatigue()>=before.fatigue());
                }
                if(state.phase()==Phase.WITHDRAWING){
                    assertNotEquals(Phase.ACTIVE,next.phase());
                    assertEquals(state.objective(),next.objective());
                }
                state=next;
                if(state.terminal()){
                    assertEquals(state,advance(state,Long.MAX_VALUE,Order.CONTINUE).state());
                    break;
                }
            }
        }
    }
    @Test void objectivesWithdrawalAndDeadlineRemainDistinct(){
        var plan=new Plan(new UUID(0,0),9,0,100,10,3,List.of(new Objective(1,1,0),new Objective(1,1,0)));
        var member=new Member(new UUID(1,1),100,50,100,100,0);
        var initial=start(plan,List.of(member));var a=advance(initial,10,Order.CONTINUE).state();
        assertEquals(1,a.objective());assertEquals(Phase.ACTIVE,a.phase());
        assertEquals(Phase.OBJECTIVES_COMPLETE,advance(a,20,Order.CONTINUE).state().phase());
        var b=advance(initial,10,Order.WITHDRAW).state();assertEquals(Phase.WITHDRAWING,b.phase());
        b=advance(b,20,Order.CONTINUE).state();assertEquals(Phase.WITHDRAWING,b.phase());
        b=advance(b,30,Order.CONTINUE).state();assertEquals(Phase.WITHDRAWN,b.phase());
        assertEquals(Phase.DEADLINE,advance(initial,100,Order.CONTINUE).state().phase());
        assertEquals(initial,advance(initial,9,Order.CONTINUE).state());
        assertThrows(IllegalArgumentException.class,()->start(plan,List.of(member,member)));
        byte[] bytes=save(initial);
        for(int i=0;i<bytes.length;i++){
            byte[] truncated=Arrays.copyOf(bytes,i);
            assertThrows(IllegalArgumentException.class,()->load(truncated));
        }
        assertThrows(IllegalArgumentException.class,()->load(Arrays.copyOf(bytes,bytes.length+1)));
        bytes[3]=2;assertThrows(IllegalArgumentException.class,()->load(bytes));
    }
}
