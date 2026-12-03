package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RaidDungeonProfileTest {
    @Test void reviewedDefinitionChangesOnlyBoundedLocalWorkload(){
        var random=new Random(31660);
        for(int i=0;i<2000;i++){
            int rank=random.nextInt(1,10),min=random.nextInt(1,Integer.MAX_VALUE),
                    max=random.nextInt(min,Integer.MAX_VALUE),types=random.nextInt(1,Integer.MAX_VALUE);
            boolean red=random.nextBoolean(),boss=random.nextBoolean(),nativeRed=random.nextBoolean();
            UUID gate=new UUID(316,i);long seed=random.nextLong();
            var roster=List.of(new AbstractRaidPressure.Member(new UUID(0,1),5000,100,100,100,0,50,50,false));
            var definition=new RaidDungeonProfile(RaidDungeonProfile.Source.DEFINITION,"dungeon/test_"+i,rank,red,
                    min,max,types,boss?"entity.slrdungeons.test_boss":"");
            var generic=RaidEncounterForecast.begin(gate,seed,0,10000,rank,1100,nativeRed,100,roster);
            var bound=RaidEncounterForecast.begin(gate,seed,0,10000,rank,1100,nativeRed,100,roster,
                    RaidDungeonProfile.bound(rank,definition.binding()));
            assertEquals(generic,bound);
            var state=RaidEncounterForecast.begin(gate,seed,0,10000,rank,1100,nativeRed,100,roster,definition);
            assertEquals(generic.members(),state.members());
            assertEquals(3,state.plan().objectives().size());
            int[] base=(red||nativeRed)?new int[]{360,600,840}:new int[]{300,500,700};
            int[] factors={100+2*Math.min(types-1,10),100+(int)Math.ceil(20.0*((double)max-min)/max),boss?110:100};
            for(int j=0;j<3;j++){
                var objective=state.plan().objectives().get(j);
                assertEquals((base[j]*factors[j]+99)/100,objective.work());
                assertEquals(80+rank*10+((red||nativeRed)?30:0)+50*j,objective.pressure());
                assertTrue(objective.work()>=generic.plan().objectives().get(j).work());
            }
            assertTrue(RaidEncounterForecast.matches(state,gate,seed,10000,rank,nativeRed,100,roster,definition));
            assertFalse(RaidEncounterForecast.matches(state,gate,seed,10000,rank,nativeRed,100,roster));
            assertEquals(state,ExpeditionProgress.load(ExpeditionProgress.save(state)));
        }
    }

    @Test void malformedOrExtremeDefinitionsCannotInventUnsupportedContent(){
        assertThrows(IllegalArgumentException.class,()->RaidDungeonProfile.unknown(0));
        assertThrows(IllegalArgumentException.class,()->RaidDungeonProfile.bound(1,""));
        assertThrows(IllegalArgumentException.class,()->RaidDungeonProfile.bound(1,"a:b"));
        assertThrows(IllegalArgumentException.class,()->new RaidDungeonProfile(RaidDungeonProfile.Source.DEFINITION,"x",1,false,0,1,1,""));
        assertThrows(IllegalArgumentException.class,()->new RaidDungeonProfile(RaidDungeonProfile.Source.DEFINITION,"x",1,false,2,1,1,""));
        assertThrows(IllegalArgumentException.class,()->new RaidDungeonProfile(RaidDungeonProfile.Source.DEFINITION,"x",1,false,1,1,0,""));
        assertThrows(IllegalArgumentException.class,()->new RaidDungeonProfile(RaidDungeonProfile.Source.BOUND_UNREVIEWED,"x",1,true,0,0,0,""));
        var extreme=new RaidDungeonProfile(RaidDungeonProfile.Source.DEFINITION,"max",9,true,1,Integer.MAX_VALUE,Integer.MAX_VALUE,"entity.test.boss");
        assertEquals(120,extreme.approachPercent());assertEquals(120,extreme.attritionPercent());assertEquals(110,extreme.objectivePercent());
    }
}
