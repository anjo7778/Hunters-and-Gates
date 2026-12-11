package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.progression.*;
import org.junit.jupiter.api.Test;

final class RangedWorkloadPricingTest {
    @org.junit.jupiter.api.Test void newAutomaticGeometryCountsStayBoundedAndRetainedOrManualCountsStayExact(){
        for(var type:RangedPreferences.BlasterType.values())for(int count=1;count<=72;count++){
            int minimum=type==RangedPreferences.BlasterType.MIXED?2:1;if(count<minimum)continue;
            var auto=RangedGasterPlanning.geometryCounts(count,true,type);
            assertEquals(count,auto.getFirst());assertEquals(minimum,auto.getLast());assertTrue(auto.size()<=7);
            for(int i=1;i<auto.size();i++)assertTrue(auto.get(i)<auto.get(i-1)&&auto.get(i)>=minimum);
            assertEquals(java.util.List.of(count),RangedGasterPlanning.geometryCounts(count,false,type));
        }
        assertEquals(java.util.List.of(4,2,1),RangedGasterPlanning.geometryCounts(4,true,RangedPreferences.BlasterType.STANDARD));
        assertEquals(java.util.List.of(3,2),RangedGasterPlanning.geometryCounts(3,true,RangedPreferences.BlasterType.MIXED));
        assertThrows(IllegalArgumentException.class,()->RangedGasterPlanning.geometryCounts(1,true,RangedPreferences.BlasterType.MIXED));
        assertThrows(IllegalArgumentException.class,()->RangedGasterPlanning.geometryCounts(73,true,RangedPreferences.BlasterType.STANDARD));
    }

    @Test void generalizedWorkPreservesExactGasterCompositionOutputAndNativePrice(){
        for(double intelligence:new double[]{0,100,1_000_000,1_000_000_000})for(int standard:new int[]{1,2,12})for(int titan:new int[]{0,1,8}){
            var snapshot=new RangedJudgmentBudget.Snapshot(intelligence,1_000_000_000,20,72,0,5);
            var gaster=RangedJudgmentBudget.quoteBlasters(snapshot,standard,titan,intelligence*.37,2,UncappedProgressionRules.Band.NOMINAL);
            var shared=RangedJudgmentBudget.quoteWorkload(snapshot,standard+3*titan,intelligence*.37,2,UncappedProgressionRules.Band.NOMINAL);
            var nativeCost=UncappedProgressionRules.quote(UncappedProgressionRules.Band.NOMINAL,
                    UncappedStatChannels.linearChannel(intelligence),UncappedStatChannels.linearChannel(intelligence*.37),(standard+3L*titan)*2);
            boolean expected=nativeCost.isPresent()&&nativeCost.getAsInt()<=snapshot.availableMana()-snapshot.dodgeReserve();
            assertEquals(expected,gaster.isPresent());assertEquals(expected,shared.isPresent());
            if(gaster.isPresent()){
                assertEquals(nativeCost.getAsInt(),gaster.get().nativeManaCost());
                assertEquals(gaster.get().nativeManaCost(),shared.get().nativeManaCost());
                assertEquals(gaster.get().capacityUsed(),shared.get().capacityUsed());assertEquals(gaster.get().outputRawIntelligence(),shared.get().outputRawIntelligence());
            }
        }
    }
    @Test void otherNodeWorkRetainsNativeReserveAndNeverTurnsForecastIntoCash(){
        var insufficient=new RangedJudgmentBudget.Snapshot(1000,20,20,384,0,1_000_000);
        assertTrue(RangedJudgmentBudget.quoteWorkload(insufficient,1,100,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
        var occupied=new RangedJudgmentBudget.Snapshot(1000,10000,20,384,380,5);
        assertTrue(RangedJudgmentBudget.quoteWorkload(occupied,8,100,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
    }
    @Test void zeroDamageMotionPaysActualDisplacementWorkWithoutSelectingDamagingIntelligence(){
        for(double actualIntelligence:new double[]{0,100,1_000_000,1_000_000_000})for(int displacementWork:new int[]{1,3,43}){
            var snapshot=new RangedJudgmentBudget.Snapshot(actualIntelligence,100_000,1000,displacementWork,0,0);
            var quote=RangedJudgmentBudget.quoteWorkload(snapshot,displacementWork,0,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
            assertEquals(20*displacementWork,quote.nativeManaCost());assertEquals(0,quote.outputRawIntelligence());
            var insufficient=new RangedJudgmentBudget.Snapshot(actualIntelligence,1000+quote.nativeManaCost()-1,1000,displacementWork,0,1_000_000);
            assertTrue(RangedJudgmentBudget.quoteWorkload(insufficient,displacementWork,0,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
        }
    }
    @Test void positiveWorkCannotBecomeAFreeOrUnrepresentableNativeDebit(){
        var snapshot=new RangedJudgmentBudget.Snapshot(1000,1e30,0,384,0,0);
        assertTrue(RangedJudgmentBudget.quoteWorkload(snapshot,1,1,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
        assertTrue(RangedJudgmentBudget.quoteWorkload(snapshot,0,1,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
        assertTrue(RangedJudgmentBudget.quoteWorkload(snapshot,1,Double.NaN,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
    }
    @Test void protectedEmergencyBankCanPayRealDefenseButCannotFundOrdinarySpending(){
        var protectedBank=new RangedJudgmentBudget.Snapshot(100,20,20,1,0,0);
        assertTrue(RangedJudgmentBudget.quoteWorkload(protectedBank,1,0,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
        var defenseBank=new RangedJudgmentBudget.Snapshot(100,20,0,1,0,0);
        assertEquals(20,RangedJudgmentBudget.quoteWorkload(defenseBank,1,0,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow().nativeManaCost());
        var noCash=new RangedJudgmentBudget.Snapshot(100,19,0,1,0,1_000_000);
        assertTrue(RangedJudgmentBudget.quoteWorkload(noCash,1,0,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
    }
}
