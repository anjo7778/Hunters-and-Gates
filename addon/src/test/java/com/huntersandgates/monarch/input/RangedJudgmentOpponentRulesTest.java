package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedLastJudgeRules;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.families.sans.ranged.RangedLastJudgeRules.*;
import static org.junit.jupiter.api.Assertions.*;

class RangedJudgmentOpponentRulesTest {
    @Test void originalLaterRosterGetsOnlyItsFixedAuthoredOpeningStagger(){
        assertEquals(0,openingDelay(BASELINE,0));
        assertEquals(30,openingDelay(BEYOND_CLASH,0));assertEquals(39,openingDelay(BEYOND_CLASH,1));assertEquals(48,openingDelay(BEYOND_CLASH,2));
        assertEquals(30,openingDelay(SOVEREIGN,0));assertEquals(30,openingDelay(DIVINE,0));
        for(int baseline:new int[]{BASELINE,BEYOND_CLASH,SOVEREIGN,DIVINE})
            for(int invalid:new int[]{-1,3,Integer.MAX_VALUE})assertThrows(IllegalArgumentException.class,()->openingDelay(baseline,invalid));
        assertThrows(IllegalArgumentException.class,()->openingDelay(2,0));
        assertThrows(IllegalArgumentException.class,()->openingDelay(SOVEREIGN,1));
    }
    @Test void authoredBodiesAreFixedAndPressureDoesNotAcquireABossReserve(){
        var last=opponent(BASELINE).orElseThrow();
        assertEquals(600,last.health());assertEquals(180,last.output());assertEquals(19_000,last.capacity());
        var clash=opponent(BEYOND_CLASH).orElseThrow();
        assertEquals(160,clash.health());assertEquals(250,clash.output());assertEquals(26_000,clash.capacity());
        var sovereign=opponent(SOVEREIGN).orElseThrow();
        assertEquals(700,sovereign.health());assertEquals(250,sovereign.output());assertEquals(26_000,sovereign.capacity());
        var divine=opponent(DIVINE).orElseThrow();
        assertEquals(1200,divine.health());assertEquals(450,divine.output());assertEquals(46_000,divine.capacity());
        for(int absent:new int[]{-1,0,2,6,Integer.MAX_VALUE})assertTrue(opponent(absent).isEmpty());
    }
    @Test void originalBaselineRetainsEveryPriceAndPhaseBoundary(){
        for(var action:Action.values())for(int count:new int[]{1,2,3,384})for(double output:new double[]{0,90,180})
            assertEquals(quote(action,count,output),quote(BASELINE,action,count,output));
        for(var previous:Phase.values())for(double hp:new double[]{600,480,372,270,168,72,0})for(int mana:new int[]{0,4180,4181,19_000})
            assertEquals(phase(previous,hp,MAX_HEALTH,mana),phase(BASELINE,previous,hp,MAX_HEALTH,mana));
        assertEquals(380,quote(BASELINE,Action.GASTER,1,180));
        assertEquals(200,quote(BASELINE,Action.BONES,3,180));
    }
    @Test void laterAuthoredSourcesKeepPositiveFullWorkPricesAndActualExhaustion(){
        for(int baseline:new int[]{BEYOND_CLASH,SOVEREIGN,DIVINE}){
            var fixed=opponent(baseline).orElseThrow();
            for(var action:Action.values())assertTrue(quote(baseline,action,1,fixed.output())>0);
            assertEquals(9*quote(baseline,Action.GASTER,1,fixed.output())+12*quote(baseline,Action.BONES,1,fixed.output()),
                    quote(baseline,Action.GATE,1,fixed.output()));
            assertNotEquals(Phase.EXHAUSTION,phase(baseline,Phase.JUDGMENT,0,fixed.health(),fixed.capacity()));
            assertEquals(Phase.EXHAUSTION,phase(baseline,Phase.JUDGMENT,fixed.health(),fixed.health(),0));
            assertEquals(-1,quote(baseline,Action.GASTER,1,fixed.output()+1));
            assertThrows(IllegalArgumentException.class,()->phase(baseline,Phase.JUDGMENT,fixed.health(),fixed.health(),fixed.capacity()+1));
        }
        assertEquals(-1,quote(2,Action.GASTER,1,250));
        assertEquals(-1,quote(DIVINE,Action.GATE,2,450));
    }
}
