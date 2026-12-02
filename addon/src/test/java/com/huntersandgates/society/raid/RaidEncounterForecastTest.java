package com.huntersandgates.society.raid;

import java.math.BigInteger;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RaidEncounterForecastTest {
    private static int expected(AbstractRaidPressure.Member m,int role,long requirement){
        return BigInteger.valueOf(m.nativePower())
                .multiply(BigInteger.valueOf(250L*role*(90+(m.discipline()+m.reliability())/10)))
                .divide(BigInteger.valueOf(requirement).multiply(BigInteger.valueOf(10000)))
                .max(BigInteger.ONE).min(BigInteger.valueOf(1000)).intValueExact();
    }
    @Test void seededNativeForecastsReplayAndRejectChangedOccupation(){
        var random=new Random(31651);
        for(int trial=0;trial<1000;trial++){
            var gate=new UUID(316,trial);long seed=random.nextLong(),start=random.nextLong(0,1000000000);
            long required=random.nextLong(1,1000000001);
            int rank=random.nextInt(1,10),interval=trial%2==0?100:400;
            long due=start+interval+1+random.nextLong(40000);boolean red=random.nextBoolean();
            var roster=new ArrayList<AbstractRaidPressure.Member>();
            for(int j=0,n=random.nextInt(1,51);j<n;j++)roster.add(new AbstractRaidPressure.Member(new UUID(trial,j),
                    random.nextLong(1,1000000001),random.nextInt(1,201),random.nextInt(1,201),random.nextInt(1,201),
                    random.nextInt(101),random.nextInt(101),random.nextInt(101),random.nextBoolean()));
            var initial=RaidEncounterForecast.begin(gate,seed,start,due,rank,required,red,interval,roster);
            for(int j=0;j<roster.size();j++){
                var m=roster.get(j);var s=initial.members().get(j);
                assertEquals(expected(m,m.offense(),required),s.offense());
                assertEquals(expected(m,m.endurance(),required),s.guard());
                assertEquals((m.reach()+1)/2,s.reach());
                assertEquals(m.injured()?65:100,s.condition());
                assertEquals(m.fatigue(),s.fatigue());
            }
            Collections.shuffle(roster,random);
            assertEquals(initial,RaidEncounterForecast.begin(gate,seed,start,due,rank,required,red,interval,roster));
            assertFalse(RaidEncounterForecast.matches(initial,gate,seed,due+1,rank,red,interval,roster));
            assertFalse(RaidEncounterForecast.matches(initial,gate,seed,due,rank,!red,interval,roster));
            assertFalse(RaidEncounterForecast.matches(initial,gate,seed+1,due,rank,red,interval,roster));
            var state=initial;
            for(long now=start;now<due+interval;now+=random.nextLong(1,interval*4L)){
                var next=ExpeditionProgress.advance(state,now,ExpeditionProgress.Order.CONTINUE).state();
                assertTrue(next.turn()-state.turn()<=1);
                assertEquals(next,ExpeditionProgress.load(ExpeditionProgress.save(next)));
                assertEquals(next,ExpeditionProgress.advance(next,now,ExpeditionProgress.Order.CONTINUE).state());
                assertTrue(RaidEncounterForecast.matches(next,gate,seed,due,rank,red,interval,roster));
                state=next;if(state.terminal())break;
            }
        }
    }
    @Test void refusesUnmeasuredOrTooShortAndBoundsLargePower(){
        var gate=new UUID(0,1);
        var member=new AbstractRaidPressure.Member(new UUID(0,2),1_000_000_000L,200,200,200,100,100,100,true);
        var roster=List.of(member);
        var max=RaidEncounterForecast.begin(gate,Long.MAX_VALUE,Long.MAX_VALUE-10000,Long.MAX_VALUE,9,1,true,400,roster);
        assertEquals(1000,max.members().getFirst().offense());
        assertThrows(IllegalArgumentException.class,()->RaidEncounterForecast.begin(gate,0,0,100,1,1,false,100,roster));
        assertThrows(IllegalArgumentException.class,()->RaidEncounterForecast.begin(gate,0,0,1000,1,1,false,100,List.of(member,member)));
        var zero=new AbstractRaidPressure.Member(member.id(),0,1,1,1,0,0,0,false);
        assertThrows(IllegalArgumentException.class,()->RaidEncounterForecast.begin(gate,0,0,1000,1,1,false,100,List.of(zero)));
    }
}
