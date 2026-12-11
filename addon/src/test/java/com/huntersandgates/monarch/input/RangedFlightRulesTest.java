package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits;
import com.huntersandgates.families.sans.ranged.RangedFlightRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedFlightRulesTest {
    @Test void unboundedNativeStatsCannotCreateUnboundedFlightOrZeroWork(){
        for(var stage:RangedDevelopmentLimits.values())for(double movement:new double[]{Double.MIN_NORMAL,.01,.1,1,1_000,1_000_000}){
            float speed=RangedFlightRules.speed(stage,movement);
            assertTrue(Float.isFinite(speed)&&speed>0&&speed<=.060001f);
            int work=RangedFlightRules.workload(speed);assertTrue(work>=1&&work<=6);
            assertTrue(RangedFlightRules.maximumHeight(stage)>=4&&RangedFlightRules.maximumHeight(stage)<=64);
        }
    }
    @Test void invalidNativeMovementCannotBeTurnedIntoFreeOrUnlimitedFlight(){
        for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,0,-1})
            assertThrows(IllegalArgumentException.class,()->RangedFlightRules.speed(RangedDevelopmentLimits.BEGINNER,bad));
        for(float bad:new float[]{Float.NaN,Float.POSITIVE_INFINITY,0,-1,.061f})
            assertThrows(IllegalArgumentException.class,()->RangedFlightRules.workload(bad));
    }
    @Test void morePermittedSpeedCannotBeQuotedAsLessNativeWork(){
        int previous=0;float prior=0;
        for(var stage:RangedDevelopmentLimits.values()){
            float speed=RangedFlightRules.speed(stage,100);int work=RangedFlightRules.workload(speed);
            assertTrue(speed>=prior&&work>=previous);prior=speed;previous=work;
        }
        assertEquals(6,RangedFlightRules.workload(.06f));
    }
}
