package com.huntersandgates.families.sans.ranged;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Compare equivalent real damage workloads, and bound the extra Verdict
 * against native health/output/resistance. No native ownership is simulated. */
class RangedKarmaRulesTest {
    @Test void subdividingUsefulDamageCannotMultiplyTheSharedRateLimit(){
        double joined=RangedKarmaRules.gain(100,100,0,1,false),split=0;
        for(int n=0;n<1000;n++)split+=RangedKarmaRules.gain(.1,100,split,1,false);
        assertEquals(5,joined,1e-12);assertEquals(joined,split,1e-10);
        assertEquals(0,RangedKarmaRules.gain(100,100,split,1.35,true),1e-12);
    }
    @Test void DomainAndRetaliationImproveAccrualButNotItsFiniteSharedCeiling(){
        double normal=RangedKarmaRules.gain(1,100,0,1,false);
        assertTrue(RangedKarmaRules.gain(1,100,0,1.35,true)>normal);
        assertEquals(1,RangedKarmaRules.gain(100,100,4,1.35,true),1e-12);
        assertEquals(25,RangedKarmaRules.maximum(100),1e-12);
        assertEquals(0,RangedKarmaRules.gain(0,100,0,1.35,true),1e-12);
    }
    @Test void InterruptedCombatDecaysAndEventuallyRetiresMarks(){
        assertEquals(12.5,RangedKarmaRules.decayed(25,200),1e-12);
        assertEquals(6.25,RangedKarmaRules.decayed(25,400),1e-12);
        assertEquals(0,RangedKarmaRules.decayed(25,RangedKarmaRules.MAX_IDLE_TICKS+1));
        assertThrows(IllegalArgumentException.class,()->RangedKarmaRules.decayed(1,-1));
    }
    @Test void VerdictCannotCreateDamageWithoutConsumedMarksOrSoulOutput(){
        assertEquals(0,RangedKarmaRules.verdict(0,1000,0));
        assertEquals(0,RangedKarmaRules.verdict(25,0,0));
        for(double health:new double[]{1,20,100,600,10000,1e8}){
            double marks=RangedKarmaRules.maximum(health);
            double damage=RangedKarmaRules.verdict(marks,1e12,0);
            assertTrue(damage>=0&&damage<=marks);
            assertTrue(damage*1.5<health,"Even full paid Manifestation must not turn bounded Karma into an automatic full-health kill");
        }
    }
    @Test void ActualOpposingSoulReducesDamageWithoutIncreasingTheQuote(){
        double ordinary=RangedKarmaRules.verdict(25,180,0);
        double equal=RangedKarmaRules.verdict(25,180,180);
        double stronger=RangedKarmaRules.verdict(25,180,1000);
        assertTrue(ordinary>equal&&equal>stronger&&stronger>0);
        assertTrue(RangedKarmaRules.verdict(10000,1,0)<RangedKarmaRules.verdict(10000,180,0));
    }
    @Test void NonfiniteAndNegativeQuantitiesNeverBecomeCombatResources(){
        for(double invalid:new double[]{-1,Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY}){
            assertThrows(IllegalArgumentException.class,()->RangedKarmaRules.maximum(invalid));
            assertThrows(IllegalArgumentException.class,()->RangedKarmaRules.gain(invalid,100,0,1,false));
            assertThrows(IllegalArgumentException.class,()->RangedKarmaRules.verdict(25,100,invalid));
        }
        assertThrows(IllegalArgumentException.class,()->RangedKarmaRules.gain(1,100,0,1.36,false));
    }
}
