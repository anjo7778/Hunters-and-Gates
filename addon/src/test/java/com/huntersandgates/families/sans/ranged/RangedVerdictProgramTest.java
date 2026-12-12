package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.progression.UncappedProgressionRules;
import org.junit.jupiter.api.Test;

final class RangedVerdictProgramTest {
    @Test void RealEqualSoulResistanceReducesTheSameFiniteMark(){
        assertEquals(10*Math.sqrt(101)*.5,RangedVerdictProgram.damage(10,100,100),1e-9);
        assertTrue(RangedVerdictProgram.damage(10,100,1000)<RangedVerdictProgram.damage(10,100,100));
    }
    @Test void MoreActualMarksIncreaseOnlyThePricedFiniteOutput(){
        assertEquals(2*RangedVerdictProgram.damage(8,100,50),RangedVerdictProgram.damage(16,100,50),1e-9);
    }
    @Test void ZeroNativeStatsAreNotImmunityOrInfiniteDamage(){
        assertEquals(.5,RangedVerdictProgram.damage(1,0,0));assertTrue(RangedVerdictProgram.damage(1,0,100)>0);
    }
    @Test void NumericalStressLevelsRemainFiniteWithoutGrantingRanks(){
        double previous=0;
        for(double stat:new double[]{10,50,100,250,1000,10000,100000,1000000,UncappedProgressionRules.MAX_EXACT_INTEGER_STAT}){
            double amount=RangedVerdictProgram.damage(32,stat,stat);assertTrue(Double.isFinite(amount)&&amount>previous&&amount<Float.MAX_VALUE);previous=amount;
        }
    }
    @Test void LateOutputCannotGrowBeyondItsActualOriginallyPaidExposure(){
        double budget=RangedVerdictProgram.damage(8,100,100);
        assertEquals(budget,RangedVerdictProgram.withinPaidBudget(budget,32,1000000,0));
        assertTrue(RangedVerdictProgram.withinPaidBudget(budget,4,100,100)<budget);
        assertTrue(RangedVerdictProgram.withinPaidBudget(budget,8,1,1000)<budget);
    }
    @Test void InvalidMarksCannotBecomeDamage(){
        for(double value:new double[]{0,-1,32.0001,Double.NaN,Double.POSITIVE_INFINITY})assertThrows(IllegalArgumentException.class,()->RangedVerdictProgram.damage(value,100,100));
    }
    @Test void InvalidNativeStatsCannotBecomeOutputOrAResistanceBypass(){
        for(double value:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY,UncappedProgressionRules.MAX_EXACT_INTEGER_STAT+2}){
            assertThrows(IllegalArgumentException.class,()->RangedVerdictProgram.damage(1,value,100));
            assertThrows(IllegalArgumentException.class,()->RangedVerdictProgram.damage(1,100,value));
        }
    }
    @Test void MissingOrUnrepresentablePaidBudgetCannotAuthorizeAnExposure(){
        for(double value:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE})
            assertThrows(IllegalArgumentException.class,()->RangedVerdictProgram.withinPaidBudget(value,1,100,100));
    }
}
