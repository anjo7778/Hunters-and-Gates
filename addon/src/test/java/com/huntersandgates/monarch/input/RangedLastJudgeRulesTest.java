package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedLastJudgeRules;
import com.huntersandgates.families.sans.ranged.RangedCapacityLedger;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.families.sans.ranged.RangedLastJudgeRules.*;
import static org.junit.jupiter.api.Assertions.*;

class RangedLastJudgeRulesTest {
    @Test void lowHealthNeverInventsResourceExhaustionOrAHealthFloor(){
        for(double hp:new double[]{600,480,372,270,168,72,1,0})
            assertNotEquals(Phase.EXHAUSTION,phase(Phase.JUDGMENT,hp,MAX_HEALTH,capacity()));
        assertEquals(Phase.FINAL_JUDGMENT,phase(Phase.JUDGMENT,0,MAX_HEALTH,capacity()));
        assertEquals(Phase.EXHAUSTION,phase(Phase.JUDGMENT,MAX_HEALTH,MAX_HEALTH,0));
        int edge=(int)(capacity()*.22);
        assertEquals(Phase.EXHAUSTION,phase(Phase.JUDGMENT,MAX_HEALTH,MAX_HEALTH,edge));
        assertEquals(Phase.JUDGMENT,phase(Phase.JUDGMENT,MAX_HEALTH,MAX_HEALTH,edge+1));
    }
    @Test void aStrongActualHitMaySkipEarlierPhasesWithoutExtraDamageOrLevelRequirements(){
        assertEquals(Phase.FINAL_JUDGMENT,phase(Phase.JUDGMENT,100,MAX_HEALTH,capacity()));
        assertEquals(Phase.FINAL_JUDGMENT,phase(Phase.FINAL_JUDGMENT,MAX_HEALTH,MAX_HEALTH,capacity()));
        assertTrue(interval(Phase.EXHAUSTION)>interval(Phase.JUDGMENT));
        assertTrue(interval(Phase.JUDGMENT)>interval(Phase.FINAL_JUDGMENT));
    }
    @Test void everyOriginalActionHasAPositiveFiniteQuoteAndActualClock(){
        for(var action:Action.values()){
            int cost=quote(action,1,RAW_OUTPUT);
            assertTrue(cost>0&&cost<capacity(),action.name());assertTrue(cooldown(action)>0,action.name());
        }
        assertEquals(19_000,capacity());
        assertEquals(3*quote(Action.GASTER,1,RAW_OUTPUT),quote(Action.PERSISTENT,3,RAW_OUTPUT));
        // One weighted native transaction rounds once: ceil(66.5 * 2)=133.
        // Two separate one-unit transactions instead each round to67.
        assertEquals(67,quote(Action.UPKEEP,1,RAW_OUTPUT));
        assertEquals(133,quote(Action.UPKEEP,2,RAW_OUTPUT));
    }
    @Test void aGatePrepaysItsExactFiniteFullWorkloadWithoutAFreeCapacityLane(){
        int beam=quote(Action.GASTER,1,RAW_OUTPUT),bone=quote(Action.BONES,1,RAW_OUTPUT);
        assertEquals(beam+2*beam+2*3*beam+12*bone,quote(Action.GATE,1,RAW_OUTPUT));
        assertEquals(-1,quote(Action.GATE,2,RAW_OUTPUT));
        var ledger=new RangedCapacityLedger(UUID.randomUUID(),UUID.randomUUID());
        var limits=new RangedCapacityLedger.Limits(BLASTER_POINTS,BONE_POINTS);
        var existing=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),5,0,limits,1).orElseThrow();
        var lease=ledger.commit(existing,limits,1).orElseThrow();
        assertTrue(ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),8,12,limits,1).isEmpty());
        ledger.release(lease);
        var gate=ledger.reserve(UUID.randomUUID(),UUID.randomUUID(),8,12,limits,2).orElseThrow();
        assertEquals(8,ledger.occupied().blasters());assertEquals(12,ledger.occupied().bones());
        ledger.abort(gate);assertEquals(0,ledger.occupied().sources());
    }
    @Test void malformedOrUnboundedInputCannotBecomeAFreeBossAction(){
        for(double value:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY,RAW_OUTPUT+1})
            for(var action:Action.values())assertEquals(-1,quote(action,1,value));
        for(int count:new int[]{-1,0,385,Integer.MAX_VALUE})assertEquals(-1,quote(Action.BONES,count,RAW_OUTPUT));
        for(int reserve:new int[]{-1,capacity()+1})assertThrows(IllegalArgumentException.class,
                ()->phase(Phase.JUDGMENT,MAX_HEALTH,MAX_HEALTH,reserve));
        assertThrows(IllegalArgumentException.class,()->phase(Phase.JUDGMENT,Double.NaN,MAX_HEALTH,capacity()));
    }
}
