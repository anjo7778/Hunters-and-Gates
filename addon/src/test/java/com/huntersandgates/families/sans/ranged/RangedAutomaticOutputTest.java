package com.huntersandgates.families.sans.ranged;
import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class RangedAutomaticOutputTest {
    private static RangedJudgmentBudget.Snapshot bank(double intelligence,double mana,double reserve,int capacity){
        return new RangedJudgmentBudget.Snapshot(intelligence,mana,reserve,capacity,0,0);
    }
    @Test void actualZeroRecoveryMaximizesUsefulOutputAtTheUnchangedMinimumPrice(){
        var s=bank(100,10000,320,8);
        var ordinary=RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,1000,false).orElseThrow();
        var conservative=RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,1000,true).orElseThrow();
        var minimum=RangedJudgmentBudget.quoteWorkload(s,1,0,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
        assertEquals(100,ordinary.outputRawIntelligence());assertTrue(ordinary.nativeManaCost()>minimum.nativeManaCost());
        assertEquals(minimum.nativeManaCost(),conservative.nativeManaCost());
        assertTrue(conservative.outputRawIntelligence()>0&&conservative.outputRawIntelligence()<100);
        assertEquals(20,conservative.nativeManaCost());
    }
    @Test void incompleteObservationDoesNotDeclareAZeroRecoveryPolicy(){
        var s=bank(100,10000,320,8);
        assertEquals(100,RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,1000,false).orElseThrow().outputRawIntelligence());
    }
    @Test void exactWeightedWorkloadAndOriginalReserveRemainMandatory(){
        var s=bank(100,1000,320,8);
        var actual=RangedAutomaticOutput.quote(s,3,1.5,UncappedProgressionRules.Band.NOMINAL,200,true).orElseThrow();
        var minimum=RangedJudgmentBudget.quoteWorkload(s,3,0,1.5,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
        assertEquals(minimum.nativeManaCost(),actual.nativeManaCost());assertEquals(90,actual.nativeManaCost());
        assertTrue(RangedAutomaticOutput.quote(s,3,1.5,UncappedProgressionRules.Band.NOMINAL,89,true).isEmpty());
        assertTrue(RangedAutomaticOutput.quote(bank(100,339,320,8),1,1,UncappedProgressionRules.Band.NOMINAL,19,true).isEmpty());
    }
    @Test void malformedAllowanceAndCapacityCannotProduceAPayablePlan(){
        var s=bank(100,1000,320,1);
        assertTrue(RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,Double.NaN,true).isEmpty());
        assertTrue(RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,681,true).isEmpty());
        assertTrue(RangedAutomaticOutput.quote(s,2,1,UncappedProgressionRules.Band.NOMINAL,500,true).isEmpty());
        assertTrue(RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,-1,true).isEmpty());
    }
    @Test void extremeRawIntelligenceCannotMakeTheNativePriceFreeOrUseUnpaidFullOutput(){
        var s=bank(UncappedProgressionRules.MAX_EXACT_INTEGER_STAT,10000,320,8);
        var actual=RangedAutomaticOutput.quote(s,1,1,UncappedProgressionRules.Band.NOMINAL,1000,true).orElseThrow();
        assertEquals(20,actual.nativeManaCost());assertTrue(actual.outputRawIntelligence()>=0&&actual.outputRawIntelligence()<100);
        assertEquals(actual,RangedJudgmentBudget.quoteWorkload(s,1,actual.outputRawIntelligence(),1,UncappedProgressionRules.Band.NOMINAL).orElseThrow());
    }
}
